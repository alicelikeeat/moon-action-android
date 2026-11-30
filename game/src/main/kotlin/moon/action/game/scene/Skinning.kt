package moon.action.game.scene

import moon.action.game.math.Mat4
import moon.action.game.mesh.CpuSkin

/**
 * Per-instance CPU skinning state for a skinned [Renderable.Mesh], allocation-free per frame.
 *  - Skips work when the pose is unchanged (frozen afterimages, paused scenes).
 *  - Outline hulls ([Renderable.Mesh.outlineOf]) reuse their body's result: the hull is the body pushed out along the
 *    normal, and linear-blend skinning is linear, so skinned hull = skinned body + offset × skinned normal (exact).
 */
class MeshSkinner(val r: Renderable.Mesh) {
    val pos = FloatArray(r.mesh.positions.size)
    val nrm = FloatArray(r.mesh.normals.size)
    private val boneCount = r.skin?.bones?.size ?: 0
    private val joints: IntArray = r.mesh.joints?.let { j -> IntArray(j.size) { k -> j[k].toInt().coerceIn(0, maxOf(0, boneCount - 1)) } } ?: IntArray(0)
    private val mats = FloatArray(maxOf(1, boneCount) * 16)
    private val prev = FloatArray(maxOf(1, boneCount) * 16)
    private val tmp = DoubleArray(16)
    private var valid = false
    /** Frame stamp of the last [pose] (so a hull can ask its body to be posed first in the same frame). */
    var stamp = -1L; private set
    /** Bumped whenever [pos] / [nrm] change. */
    var version = 0; private set
    /** The node this mesh hangs on (set by the renderer each frame). */
    var node: Node? = null

    /** Pose for this frame; returns true when the output changed. */
    fun pose(frame: Long): Boolean {
        if (stamp == frame) return false
        val skin = r.skin ?: return false
        val n = node ?: return false
        stamp = frame
        val meshInv = n.worldMatrix.inverse()
        for (k in 0 until boneCount) mul3(meshInv, skin.bones[k].worldMatrix, skin.inverseBind[k], k * 16)
        if (valid && mats.contentEquals(prev)) return false
        System.arraycopy(mats, 0, prev, 0, mats.size)
        CpuSkin.skin(r.mesh.positions, r.mesh.normals, joints, r.mesh.weights!!, mats, pos, nrm, if (maxInfluences() <= 2) 2 else 4)
        valid = true
        version++
        return true
    }

    private var lastSrcVersion = -1

    /** Outline hull: derive from the body's skinned output. Returns true when the output changed. */
    fun outlineFrom(src: MeshSkinner, offset: Float, frame: Long): Boolean {
        src.pose(frame)
        stamp = frame
        if (src.version == lastSrcVersion && valid) return false
        lastSrcVersion = src.version
        val n = minOf(pos.size, src.pos.size) / 3
        for (i in 0 until n) {
            val nx = src.nrm[i * 3]; val ny = src.nrm[i * 3 + 1]; val nz = src.nrm[i * 3 + 2]
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            val k = if (l > 1e-8f) offset / l else 0f
            pos[i * 3] = src.pos[i * 3] + nx * k; pos[i * 3 + 1] = src.pos[i * 3 + 1] + ny * k; pos[i * 3 + 2] = src.pos[i * 3 + 2] + nz * k
            nrm[i * 3] = nx; nrm[i * 3 + 1] = ny; nrm[i * 3 + 2] = nz
        }
        valid = true
        version++
        return true
    }

    private var influences = -1
    private fun maxInfluences(): Int {
        if (influences < 0) {
            val w = r.mesh.weights
            influences = if (w == null) 1 else (0 until w.size / 4).maxOfOrNull { v -> (0..3).count { w[v * 4 + it] != 0f } }?.let { m ->
                // Weights for influences 3/4 are zero in procedural meshes (2-bone binds).
                if ((0 until w.size / 4).all { v -> w[v * 4 + 2] == 0f && w[v * 4 + 3] == 0f }) 2 else maxOf(2, m)
            } ?: 1
        }
        return influences
    }

    /** out[off..off+16) = a × b × c (column-major), no allocation. */
    private fun mul3(a: Mat4, b: Mat4, c: Mat4, off: Int) {
        val am = a.m; val bm = b.m; val cm = c.m
        for (col in 0..3) for (row in 0..3) {
            var s = 0.0
            for (k in 0..3) s += am[k * 4 + row] * bm[col * 4 + k]
            tmp[col * 4 + row] = s
        }
        for (col in 0..3) for (row in 0..3) {
            var s = 0.0
            for (k in 0..3) s += tmp[k * 4 + row] * cm[col * 4 + k]
            mats[off + col * 4 + row] = s.toFloat()
        }
    }
}
