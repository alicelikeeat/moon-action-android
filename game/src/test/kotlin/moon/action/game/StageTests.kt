package moon.action.game

import moon.action.game.anim.ViewerMoves
import moon.action.game.battle.BackdropScene
import moon.action.game.battle.HomeScene
import moon.action.game.battle.Retargeter
import moon.action.game.battle.ViewerScene
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.scene.ModelBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StageTests {
    @Test fun homeViewerAndBackdropRun() {
        val home = HomeScene(listOf(VisualRoster.aria, VisualRoster.kai, VisualRoster.luna), listOf("aria", "kai", "luna"))
        repeat(400) { home.update(1.0 / 60) }
        val viewer = ViewerScene()
        viewer.load(VisualRoster.mira)
        for (c in ViewerMoves.categories) for (m in c.moves) {
            viewer.play(m.id)
            repeat(20) { viewer.update(1.0 / 60, false) }
        }
        viewer.looping = true
        repeat(600) { viewer.update(1.0 / 60, false) }
        val b = BackdropScene()
        b.show(VisualRoster.nova)
        repeat(60) { b.update(1.0 / 60) }
        assertTrue(!viewer.scene.camera.position.y.isNaN())
    }

    @Test fun lookSpecRoundTrips() {
        for (v in VisualRoster.all) {
            val back = LookSpec.of(v.look).toLook()
            assertEquals(LookSpec.of(v.look), LookSpec.of(back))
        }
    }

    @Test fun retargeterMapsAMixamoSkeleton() {
        // Hips → Spine → Neck → Head, arms and legs hanging in a T-ish pose.
        val names = listOf("mixamorig:Hips", "mixamorig:Spine", "mixamorig:Neck", "mixamorig:Head",
            "mixamorig:LeftArm", "mixamorig:LeftForeArm", "mixamorig:LeftHand", "mixamorig:RightArm", "mixamorig:RightForeArm", "mixamorig:RightHand",
            "mixamorig:LeftUpLeg", "mixamorig:LeftLeg", "mixamorig:LeftFoot", "mixamorig:RightUpLeg", "mixamorig:RightLeg", "mixamorig:RightFoot")
        val parents = intArrayOf(-1, 0, 1, 2, 1, 4, 5, 1, 7, 8, 0, 10, 11, 0, 13, 14)
        val t = listOf(Vec3(0.0, 1.0, 0.0), Vec3(0.0, 0.1, 0.0), Vec3(0.0, 0.5, 0.0), Vec3(0.0, 0.1, 0.0),
            Vec3(0.2, 0.45, 0.0), Vec3(0.3, 0.0, 0.0), Vec3(0.3, 0.0, 0.0), Vec3(-0.2, 0.45, 0.0), Vec3(-0.3, 0.0, 0.0), Vec3(-0.3, 0.0, 0.0),
            Vec3(0.1, -0.05, 0.0), Vec3(0.0, -0.45, 0.0), Vec3(0.0, -0.45, 0.0), Vec3(-0.1, -0.05, 0.0), Vec3(0.0, -0.45, 0.0), Vec3(0.0, -0.45, 0.0))
        val b = ModelBinding().apply {
            jointNames = names; jointParents = parents; restTranslation = t
            restRotation = List(names.size) { Quat.IDENTITY }; restScale = List(names.size) { Vec3.ONE }
        }
        val r = Retargeter(b)
        assertEquals(10, r.mappedCount)
        assertTrue(r.isValid)
        // With the rig at rest (identity joints), the T-pose arm is corrected to hang down: the hand ends below the shoulder.
        r.sync { Quat.IDENTITY }
        val shoulder = r.position(4)
        val hand = r.position(6)
        assertTrue(hand.y < shoulder.y - 0.4, "arm hangs down: shoulder ${shoulder.y} hand ${hand.y}")
    }
}
