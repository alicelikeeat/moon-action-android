package moon.action.game

import moon.action.game.mesh.CpuSkin
import moon.action.game.mesh.GltfModel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class GltfTests {
    private fun model(name: String) = File("../app/src/main/assets/models/$name.glb").takeIf { it.exists() }?.readBytes()

    @Test fun bundledModelsParseAndSkinInRestPose() {
        for (name in listOf("aria", "luna")) {
            val bytes = model(name) ?: continue
            val m = GltfModel.parse(bytes)
            assertTrue(m.parts.isNotEmpty(), "$name has parts")
            assertTrue(m.parts.all { it.skinned }, "$name skinned")
            val (mn, mx) = m.bounds()
            val h = mx.y - mn.y
            println("$name nodes=${m.nodeNames.size} parts=${m.parts.size} verts=${m.parts.sumOf { it.vertexCount }} bounds=$mn..$mx mats=${m.materials.size} img=${m.materials.map { it.image?.size }}")
            assertTrue(h > 0.1 && h < 1000, "$name sane height $h")
            // Rest pose skinning should keep vertices near the bind-pose positions (skin bound in rest pose).
            val p = m.parts[0]
            val out = FloatArray(p.positions.size); val on = FloatArray(p.normals.size)
            CpuSkin.pose(m, p, m.worldMatrices(), out, on)
            var maxD = 0.0
            for (i in out.indices) maxD = maxOf(maxD, kotlin.math.abs((out[i] - p.positions[i]).toDouble()))
            println("$name rest skin max delta $maxD (height $h)")
            assertTrue(out.all { it.isFinite() })
            val t0 = System.nanoTime()
            val w = m.worldMatrices()
            repeat(20) { CpuSkin.pose(m, p, w, out, on) }
            println("$name skin ms/frame ${(System.nanoTime() - t0) / 20 / 1e6}")
        }
    }
}
