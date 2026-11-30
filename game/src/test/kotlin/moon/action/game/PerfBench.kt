package moon.action.game

import moon.action.core.Difficulty
import moon.action.core.FighterLoadout
import moon.action.core.FighterRoster
import moon.action.game.audio.Feedback
import moon.action.game.anim.SFX
import moon.action.game.battle.BattleDirector
import moon.action.game.scene.MeshSkinner
import moon.action.game.scene.Node
import moon.action.game.scene.Renderable
import java.lang.management.ManagementFactory
import kotlin.test.Test

/**
 * Frame-cost benchmark (not a pass/fail test): a full auto battle plus a stand-in for the renderer's per-frame CPU work
 * (world matrices / opacity of every node, CPU skinning of every skinned mesh, particle quads). Prints µs and KB per frame.
 */
class PerfBench {
    private object Quiet : Feedback { override fun sound(s: SFX, pitch: Double) {} }

    /** What SceneSync does on the CPU each frame, minus the Filament calls. */
    private class RenderSim {
        val skinners = HashMap<Renderable.Mesh, MeshSkinner>()
        val qbs = HashMap<Any, moon.action.game.scene.ParticleSystem.QuadBuffer>()
        var frame = 0L
        var sink = 0.0
        var skinnedThisFrame = 0
        fun skinOnly(root: Node) { frame(root) }
        fun frame(root: Node) {
            frame++
            skinnedThisFrame = 0
            root.visit { n ->
                val r = n.renderable ?: return@visit
                val hidden = n.worldHidden || n.worldOpacity <= 0.01
                if (hidden) return@visit
                val w = n.worldMatrix
                sink += w.m[12]
                when (r) {
                    is Renderable.Mesh -> {
                        if (r.skin == null) return@visit
                        val sk = skinners.getOrPut(r) { MeshSkinner(r) }
                        sk.node = n
                        val src = r.outlineOf?.let { o -> skinners.getOrPut(o) { MeshSkinner(o) } }
                        val changed = if (src != null) sk.outlineFrom(src, r.outlineOffset, frame) else sk.pose(frame)
                        if (changed) { skinnedThisFrame++; sink += sk.pos[0] }
                    }
                    is Renderable.Particles -> { val qb = qbs.getOrPut(r.system) { moon.action.game.scene.ParticleSystem.QuadBuffer() }; r.system.quadsInto(qb, 400); for (i in 0 until qb.count) sink += qb.size[i] }
                    else -> {}
                }
            }
        }
    }

    private fun allocated(): Long = (ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean).getThreadAllocatedBytes(Thread.currentThread().id)

    @Test fun battleFrameCost() {
        val p = listOf(FighterLoadout(FighterRoster.kross), FighterLoadout(FighterRoster.kai), FighterLoadout(FighterRoster.lan))
        val e = listOf(FighterLoadout(FighterRoster.sephi), FighterLoadout(FighterRoster.nova), FighterLoadout(FighterRoster.sera))
        // Warm-up battle (JIT / class loading / mesh caches), then measure a fresh battle.
        run {
            val w = BattleDirector(p, e, Difficulty.CHALLENGE, 3, progression = true, fb = Quiet, autoPlay = true)
            val ws = RenderSim()
            repeat(3600) { if (!w.finished) { w.update(1.0 / 60); ws.frame(w.scene.root) } }
        }
        val d = BattleDirector(p, e, Difficulty.CHALLENGE, 7, progression = true, fb = Quiet, autoPlay = true)
        val sim = RenderSim()
        val frames = 1800
        var upd = 0L; var ren = 0L; var worst = 0L; var aU = 0L; var aR = 0L
        // Stack sampler: what is the main thread doing during spike frames?
        val me = Thread.currentThread()
        val samples = java.util.concurrent.ConcurrentLinkedQueue<Pair<Long, Array<StackTraceElement>>>()
        val sampling = java.util.concurrent.atomic.AtomicBoolean(true)
        val sampler = Thread { while (sampling.get()) { samples += System.nanoTime() to me.stackTrace; Thread.sleep(0, 200_000) } }.apply { isDaemon = true; start() }
        val hot = HashMap<String, Int>()
        repeat(frames) {
            val b0 = allocated()
            val t0 = System.nanoTime()
            d.update(1.0 / 60)
            val t1 = System.nanoTime()
            val b1 = allocated()
            sim.frame(d.scene.root)
            val t2 = System.nanoTime()
            aU += b1 - b0; aR += allocated() - b1
            upd += t1 - t0; ren += t2 - t1; worst = maxOf(worst, t2 - t0)
            if (t2 - t0 > 2_000_000) {
                for ((t, st) in samples) if (t in t0..t2) {
                    val key = st.filter { it.className.startsWith("moon.action") && !it.className.contains("PerfBench") }.take(4)
                        .joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName + ":" + it.lineNumber }
                    if (key.isNotEmpty()) hot[key] = (hot[key] ?: 0) + 1
                }
            }
            samples.clear()
            if (t2 - t0 > 2_000_000) println("PERF spike frame $it: update ${(t1 - t0) / 1000} µs render ${(t2 - t1) / 1000} µs alloc ${(allocated() - b0) / 1024} KB")
        }
        sampling.set(false); sampler.join()
        for ((k, v) in hot.entries.sortedByDescending { it.value }.take(15)) println("PERF hot $v  $k")
        var nodes = 0; var skinned = 0; var verts = 0; var parts = 0
        d.scene.root.visit { n -> nodes++
            (n.renderable as? Renderable.Mesh)?.let { r -> if (r.skin != null && !n.worldHidden) { skinned++; verts += r.mesh.vertexCount } }
            (n.renderable as? Renderable.Particles)?.let { parts += it.system.quads().size } }
        println("PERF skinned meshes $skinned, skinned verts $verts, live particles $parts")
        val ts = System.nanoTime(); repeat(200) { sim.skinOnly(d.scene.root) }; println("PERF skin-only ${(System.nanoTime() - ts) / 200 / 1000} µs")
        println("PERF battle: update ${upd / frames / 1000} µs, render-sim ${ren / frames / 1000} µs, worst ${worst / 1000} µs, " +
            "alloc update ${aU / frames / 1024} KB + render ${aR / frames / 1024} KB per frame, nodes $nodes, sink ${sim.sink.toInt() % 7}")
    }
}

class BuildBench {
    @Test fun meshBuildAndBattleSetup() {
        repeat(2) { round ->
            val t0 = System.nanoTime()
            for (v in VisualRoster.all.take(6)) moon.action.game.mesh.FighterMesh(v).build()
            val t1 = System.nanoTime()
            val p = listOf(FighterLoadout(FighterRoster.kross), FighterLoadout(FighterRoster.kai), FighterLoadout(FighterRoster.lan))
            val e = listOf(FighterLoadout(FighterRoster.sephi), FighterLoadout(FighterRoster.nova), FighterLoadout(FighterRoster.sera))
            BattleDirector(p, e, Difficulty.CHALLENGE, 7, progression = true, autoPlay = true)
            val t2 = System.nanoTime()
            println("PERF build round $round: 6 fighter meshes ${(t1 - t0) / 1_000_000} ms, BattleDirector setup ${(t2 - t1) / 1_000_000} ms")
        }
    }
}
