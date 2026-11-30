package moon.action.game.battle

import moon.action.game.VisualDef
import moon.action.game.anim.MoveData
import moon.action.game.anim.Moves
import moon.action.game.anim.Poses
import moon.action.game.anim.SFX
import moon.action.game.anim.ViewerMoves
import moon.action.game.audio.Feedback
import moon.action.game.math.Color4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.mesh.Primitives
import moon.action.game.scene.Actions
import moon.action.game.scene.Material
import moon.action.game.scene.Node
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Simple scheduler of delayed closures (viewer combos, demos). */
class Timeline {
    private class Item(var left: Double, val fn: () -> Unit)
    private val items = ArrayList<Item>()
    fun after(sec: Double, fn: () -> Unit) { items += Item(sec, fn) }
    fun cancelAll() = items.clear()
    fun tick(dt: Double) {
        if (items.isEmpty()) return
        for (i in items.toList()) i.left -= dt
        val due = items.filter { it.left <= 0 }
        items.removeAll(due.toSet())
        for (d in due) d.fn()
    }
}

/** Home screen backdrop: the team posing in the arena with a slow orbiting camera and a demo move every few seconds. */
class HomeScene(team: List<VisualDef>, modelKeys: List<String>) {
    val arena = Arena(0)
    val scene get() = arena.scene
    private val models = ArrayList<FighterView>()
    private var t = 0.0
    private var nextMove = 2.0
    private var moveIndex = 0

    init {
        val spots = listOf(Vec3(0.0, 0.0, 0.0), Vec3(-1.7, 0.0, -1.6), Vec3(1.8, 0.0, -1.9))
        team.take(3).forEachIndexed { i, v ->
            val m = FighterView(v, modelKeys.getOrElse(i) { v.id })
            m.root.position = spots[i]
            m.root.setEuler(Vec3(0.0, if (i == 0) 0.15 else if (i == 1) 0.35 else -0.35, 0.0))
            m.setAura(if (i == 0) 2 else 1)
            arena.world.add(m.root)
            models += m
        }
    }

    fun update(dt: Double) {
        t += dt
        val a = sin(t * 0.18) * 0.45
        scene.camera.lookAt(Vec3(sin(a) * 5.6, 1.7, cos(a) * 5.6), Vec3(0.0, 1.45, 0.0))
        scene.camera.fov = 58.0
        val lead = models.firstOrNull()
        if (t > nextMove && lead != null) {
            nextMove = t + 2.6
            moveIndex++
            when (moveIndex % 3) {
                0 -> lead.attack(moveIndex)
                1 -> lead.blast()
                else -> lead.finisher()
            }
        }
        for (m in models) m.tick(dt)
        scene.update(dt)
        scene.orientBillboards()
    }
}

/** Static arena backdrop for menus (hub, results), optionally with one fighter on a pedestal. */
class BackdropScene(theme: Int = 0) {
    val arena = Arena(theme)
    val scene get() = arena.scene
    private var fighter: FighterView? = null
    private var t = 0.0

    init {
        scene.camera.lookAt(Vec3(0.0, 2.2, -7.0), Vec3(0.0, 1.4, 0.0))
        scene.camera.fov = 58.0
    }

    /** Show a fighter (or none) in front of the camera. */
    fun show(v: VisualDef?, modelKey: String? = null) {
        fighter?.root?.removeFromParent()
        fighter = v?.let { FighterView(it, modelKey ?: it.id) }?.also {
            it.root.position = Vec3(0.0, 0.0, -2.6)
            it.root.setEuler(Vec3(0.0, Math.PI + 0.25, 0.0))
            it.setAura(1)
            arena.world.add(it.root)
        }
    }

    fun update(dt: Double) {
        t += dt
        fighter?.tick(dt)
        scene.update(dt)
        scene.orientBillboards()
    }
}

/**
 * Model gallery: orbit / pinch-zoom / pan any fighter, play every move (≈ 90), framing presets, turntable, demo loop
 * and aura toggle. Port of the iOS ViewerScreen.
 */
class ViewerScene(private val fb: Feedback = Feedback.NONE) {
    val arena = Arena(3)
    val scene get() = arena.scene
    private val fx = Node("fx")
    private val timeline = Timeline()
    var model: FighterView? = null; private set
    private var yaw = 0.0; private var pitch = 0.08; private var dist = 4.4; private var lookY = 1.1
    var tYaw = 0.0; var tPitch = 0.08; var tDist = 4.4; var tLookY = 1.1
    var turntable = false
    var looping = false
    var auraOn = true
    private var loopStep = 0
    private var nextLoop = 0.0
    private var clock = 0.0
    private val rnd = Random(3)

    enum class Framing { FULL, UPPER, FACE }

    init {
        arena.world.add(fx)
        val ped = VFX.meshNode(Primitives.cylinder(1.1, 1.1, 0.06, 40), Material.toon(Color4.hex(0x1A1D28), rim = false))
        ped.add(VFX.meshNode(Primitives.torus(1.1, 0.01, 64, 6), Material.energy(Theme.accent)).also { it.position = Vec3(0.0, 0.03, 0.0) })
        ped.position = Vec3(0.0, 0.03, 0.0)
        arena.world.add(ped)
        applyCamera(true, 1.0)
    }

    private val height: Double get() = 2.15 * (model?.def?.look?.height ?: 1.0)

    fun load(v: VisualDef, modelKey: String = v.id) {
        timeline.cancelAll()
        fx.children.toList().forEach { it.removeFromParent() }
        model?.root?.removeFromParent()
        val m = FighterView(v, modelKey)
        m.root.position = Vec3(0.0, 0.06, 0.0)
        m.setAura(if (auraOn) 1 else 0)
        arena.world.add(m.root)
        model = m
        frame(Framing.FULL)
    }

    fun frame(f: Framing) {
        when (f) {
            Framing.FULL -> { tLookY = height * 0.5; tDist = 4.4 }
            Framing.UPPER -> { tLookY = height * 0.74; tDist = 2.1 }
            Framing.FACE -> { tLookY = height * 0.9; tDist = 0.95 }
        }
        tPitch = if (f == Framing.FACE) 0.02 else 0.08
    }

    fun setAura(on: Boolean) { auraOn = on; model?.setAura(if (on) 1 else 0) }

    private fun forward(): Vec3 = model?.root?.worldForward?.normalized() ?: Vec3(0.0, 0.0, 1.0)

    private fun shoot(color: Color4) {
        val m = model ?: return
        val start = m.handWorld
        val p = VFX.projectile(color, 0.22)
        p.position = start
        fx.add(p)
        VFX.muzzle(start, color, 1.1, fx)
        fb.sound(SFX.BLAST)
        p.run(Actions.sequence(Actions.moveTo(start + forward() * 9.0, 0.45), Actions.remove()))
    }

    private fun beam(color: Color4) {
        val m = model ?: return
        m.apply(Poses.beamCharge, 0.15)
        val orb = VFX.chargeIn(color, 1.2)
        m.fistR.add(orb)
        orb.children.firstOrNull { it.name == "orb" }?.run(Actions.scaleTo(2.2, 0.9))
        timeline.after(0.9) {
            orb.removeFromParent()
            m.apply(Poses.beamFire, 0.08)
            val start = m.handWorld
            val holder = VFX.beam(color, 0.32, 12.0)
            holder.position = start
            holder.orientation = Quat.between(Vec3.UP, forward())
            holder.scale = Vec3(1.0, 0.01, 1.0)
            fx.add(holder)
            holder.run(Actions.custom(0.16) { n, x -> n.scale = Vec3(1.0, max(0.01, x), 1.0) })
            fb.sound(SFX.BEAM)
            timeline.after(1.1) {
                holder.run(Actions.sequence(Actions.fadeOut(0.2), Actions.remove()))
                m.stance()
            }
        }
    }

    fun play(move: String) {
        val m = model ?: return
        val color = m.def.look.aura
        val aura = if (auraOn) 1 else 0
        fun pm() = if (rnd.nextBoolean()) 1.0 else -1.0
        when {
            move == "stance" -> m.stance()
            move == "idle" -> m.playIdleFlourish()
            move == "jab" -> m.attack(0)
            move == "cross" -> m.attack(1)
            move == "kick" -> m.attack(2)
            move == "upper" -> m.attack(3)
            move == "spin" -> m.attack(4)
            move == "combo" -> {
                for (i in 0 until 5) timeline.after(i * 0.3) { m.attack(i) }
                timeline.after(1.6) { m.finisher() }
            }
            move == "dash" -> { m.dash(); m.afterimage(fx); timeline.after(0.45) { m.stance() } }
            move == "blast" -> { m.blast(); timeline.after(0.06) { shoot(color) } }
            move == "charge" -> {
                m.apply(Poses.charge, 0.2)
                m.setAura(2)
                timeline.after(1.6) { m.setAura(3); m.stance(); timeline.after(0.5) { m.setAura(aura) } }
            }
            move == "beam" -> beam(color)
            move == "hurt" -> m.hurt(false)
            move == "heavy" -> m.hurt(true)
            move == "ko" -> { m.ko(); timeline.after(2.2) { m.revive(); m.setAura(aura) } }
            move == "victory" -> { m.victory(); timeline.after(2.4) { m.stance() } }
            move == "special" -> {
                m.play(MoveData.specialCharge)
                m.setAura(3)
                timeline.after(0.9) {
                    m.play(MoveData.specialFire)
                    beam(color)
                    timeline.after(1.4) { m.setAura(aura); m.stance() }
                }
            }
            move.startsWith("victory:") -> Moves.victories.firstOrNull { "victory:" + it.id == move }?.let { v ->
                m.setAura(1)
                m.play(v.clip)
                timeline.after(2.6) { m.stance() }
            }
            move == "flip" -> m.play(MoveData.sideFlip(pm()))
            move == "side" -> m.play(MoveData.sidestep(pm()))
            move == "spinHit" -> m.play(MoveData.hitSpin(pm()))
            move.startsWith("clip:") -> ViewerMoves.clips[move.removePrefix("clip:")]?.let { c ->
                m.play(c)
                if (c.hold) timeline.after(1.4) { m.stance() }
            }
            move.startsWith("shot:") -> ViewerMoves.clips[move.removePrefix("shot:")]?.let { c ->
                m.play(c)
                timeline.after(c.impact) { shoot(color) }
            }
        }
    }

    private val loopMoves = listOf("jab", "cross", "kick", "upper", "spin", "blast", "dash", "charge", "beam", "heavy", "victory")

    fun update(dt: Double, touching: Boolean) {
        clock += dt
        timeline.tick(dt)
        if (turntable && !touching) tYaw += dt * 0.45
        if (looping && clock >= nextLoop) {
            val mv = loopMoves[loopStep % loopMoves.size]
            loopStep++
            nextLoop = clock + if (mv in listOf("charge", "beam", "victory")) 3.0 else 1.3
            play(mv)
        }
        applyCamera(false, dt)
        model?.tick(dt)
        scene.update(dt)
        scene.orientBillboards()
    }

    private fun applyCamera(snap: Boolean, dt: Double) {
        val k = if (snap) 1.0 else min(1.0, dt * 10)
        yaw += (tYaw - yaw) * k
        pitch += (tPitch - pitch) * k
        dist += (tDist - dist) * k
        lookY += (tLookY - lookY) * k
        val target = Vec3(0.0, lookY, 0.0)
        val off = Vec3(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch)) * dist
        var pos = target + off
        pos = pos.copy(y = max(0.12, pos.y))
        scene.camera.lookAt(pos, target)
        scene.camera.fov = 48.0
    }

    // Touch: drag orbit, pinch zoom + vertical pan.
    fun orbit(dx: Double, dy: Double) {
        tYaw -= dx * 0.012
        tPitch = (tPitch + dy * 0.007).coerceIn(-0.5, 1.3)
    }

    fun zoom(scale: Double, panY: Double) {
        tDist = (tDist / scale).coerceIn(0.45, 10.0)
        tLookY = (tLookY + panY * 0.003 * max(1.0, tDist)).coerceIn(0.0, height * 1.1)
    }

    fun resetView() { tYaw = 0.0; frame(Framing.FULL) }
}

/** Cheat toggles (player side only), persisted by the app. */
object Cheats {
    var god = false
    var energy = false
    var dodge = false
    var oneHit = false
    var freezeAI = false
    val anyOn: Boolean get() = god || energy || dodge || oneHit || freezeAI
}
