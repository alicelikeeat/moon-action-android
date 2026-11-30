package moon.action.game

import moon.action.core.Difficulty
import moon.action.core.FighterLoadout
import moon.action.core.FighterRoster
import moon.action.game.anim.Animator
import moon.action.game.anim.FightStyle
import moon.action.game.anim.MoveData
import moon.action.game.anim.Moves
import moon.action.game.anim.SFX
import moon.action.game.anim.Signatures
import moon.action.game.anim.ViewerMoves
import moon.action.game.audio.Feedback
import moon.action.game.audio.Synth
import moon.action.game.battle.BattleDirector
import moon.action.game.battle.FighterView
import moon.action.game.math.Mat4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.mesh.FighterMesh
import moon.action.game.mesh.Primitives
import moon.action.game.scene.Renderable
import moon.action.game.scene.Tex
import moon.action.game.scene.Textures
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MathTests {
    @Test fun eulerMatchesSceneKitOrder() {
        // Pure yaw of 90° turns +Z into +X.
        val q = Quat.euler(Vec3(0.0, PI / 2, 0.0))
        val v = q.act(Vec3(0.0, 0.0, 1.0))
        assertTrue(abs(v.x - 1) < 1e-9 && abs(v.z) < 1e-9)
        // TRS then inverse is identity.
        val m = Mat4.trs(Vec3(1.0, 2.0, 3.0), Quat.euler(Vec3(0.3, -0.7, 1.1)), Vec3(2.0, 2.0, 2.0))
        val p = Vec3(0.4, -1.0, 2.0)
        val back = m.inverse().transformPoint(m.transformPoint(p))
        assertTrue((back - p).length < 1e-9)
    }
}

class AnimationTests {
    @Test fun everyClipHasKeysAndImpactWithinDuration() {
        val clips = ViewerMoves.clips.values + Moves.victories.map { it.clip } + listOf(MoveData.sidestep(1.0), MoveData.hitSpin(-1.0), MoveData.sideFlip(1.0))
        assertTrue(clips.size >= 70, "viewer moves ${clips.size}")
        for (c in clips) {
            assertTrue(c.keys.isNotEmpty(), c.name)
            assertTrue(c.impact <= c.duration + 1e-9, "${c.name} impact ${c.impact} > ${c.duration}")
        }
        assertTrue(ViewerMoves.moveCount >= 80, "viewer catalog ${ViewerMoves.moveCount}")
    }

    @Test fun animatorPlaysImpactAndReturnsToStance() {
        val a = Animator(MoveData.jab.keys.first().pose)
        var impacts = 0
        a.onImpact = { impacts++ }
        a.play(MoveData.jab)
        repeat(60) { a.tick(1.0 / 60) }
        assertEquals(1, impacts)
        assertTrue(a.idling, "settled back into the guard")
    }

    @Test fun strikeCardsNeverRepeatAMoveWithinEightHits() {
        for (v in VisualRoster.all) {
            val sig = Signatures.of("x.s1", v)
            assertTrue(sig.strikes.size >= 8, "${v.id} style ${FightStyle.of(v)} has ${sig.strikes.size} strikes")
            assertEquals(sig.strikes.size, sig.strikes.map { it.name }.toSet().size)
        }
    }
}

class MeshTests {
    @Test fun everyRosterFighterBuildsAValidSkinnedMesh() {
        for (v in VisualRoster.all) {
            val r = FighterMesh(v).build()
            val m = r.mesh
            assertTrue(m.vertexCount > 3000, "${v.id}: ${m.vertexCount} verts")
            assertTrue(m.positions.none { it.isNaN() } && m.normals.none { it.isNaN() })
            for ((_, idx) in m.slots) assertTrue(idx.all { it in 0 until m.vertexCount })
            val joints = m.joints!!
            assertTrue(joints.all { it in 0..12 })
            assertTrue(r.hull.slots[0]!!.isNotEmpty())
            val h = m.boundsMax().y - m.boundsMin().y
            assertTrue(h in 2.0..2.6, "${v.id} height $h")
        }
    }

    @Test fun primitivesAreClosedAndFinite() {
        for (m in listOf(Primitives.sphere(1.0), Primitives.cylinder(1.0, 0.5, 2.0), Primitives.torus(1.0, 0.1), Primitives.box(1.0, 2.0, 3.0),
            Primitives.pyramid(1.0, 1.0, 1.0), Primitives.skyDome(10.0), Primitives.disc(5.0, 2.0))) {
            assertTrue(m.positions.none { it.isNaN() })
            assertTrue(m.slots[0]!!.size % 3 == 0)
        }
    }

    @Test fun texturesRasterise() {
        for (t in Tex.entries) {
            val img = Textures.image(t)
            assertEquals(img.w * img.h * 4, img.rgba.size)
        }
    }
}

class AudioTests {
    @Test fun everySoundSynthesizes() {
        for (s in SFX.entries) {
            val x = Synth.samples(s)
            assertTrue(x.size > 500, "$s")
            assertTrue(x.all { it in -1f..1f })
        }
    }
}

class DirectorTests {
    private class Count : Feedback {
        var sounds = 0
        override fun sound(s: SFX, pitch: Double) { sounds++ }
    }

    @Test fun autoBattlePlaysToTheEndWithFullPresentation() {
        val fb = Count()
        val p = listOf(FighterLoadout(FighterRoster.kross), FighterLoadout(FighterRoster.kai), FighterLoadout(FighterRoster.lan))
        val e = listOf(FighterLoadout(FighterRoster.sephi), FighterLoadout(FighterRoster.nova), FighterLoadout(FighterRoster.sera))
        val d = BattleDirector(p, e, Difficulty.CHALLENGE, 7, progression = true, fb = fb, autoPlay = true)
        var result: Boolean? = null
        d.onFinish = { won, _, _ -> result = won }
        var frames = 0
        var maxNodes = 0
        var popups = 0
        while (result == null && frames < 60 * 300) {
            d.update(1.0 / 60)
            frames++
            popups = maxOf(popups, d.overlay.popups.size)
            if (frames % 120 == 0) {
                var n = 0
                d.scene.root.visit { n++ }
                maxNodes = maxOf(maxNodes, n)
                // Every visible particle quad is finite.
                d.scene.root.visit { node ->
                    (node.renderable as? Renderable.Particles)?.system?.quads()?.forEach { q -> assertTrue(!q.center.x.isNaN()) }
                }
            }
        }
        assertTrue(d.finished, "battle finished after $frames frames")
        assertTrue(result != null, "result screen reached")
        assertTrue(fb.sounds > 50)
        assertTrue(popups > 0)
        assertTrue(maxNodes < 6000, "scene stays bounded: $maxNodes nodes")
        assertTrue(!d.scene.camera.position.x.isNaN())
    }

    @Test fun fighterViewAnimatesAllViewerMoves() {
        val v = FighterView(VisualRoster.aria)
        for (c in ViewerMoves.clips.values) {
            v.play(c)
            repeat(30) { v.tick(1.0 / 60) }
        }
        v.victory()
        repeat(60) { v.tick(1.0 / 60) }
        assertTrue(!v.root.worldPosition.x.isNaN())
    }
}
