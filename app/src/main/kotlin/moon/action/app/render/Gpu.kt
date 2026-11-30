package moon.action.app.render

import android.content.Context
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.Material
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.VertexBuffer
import moon.action.game.math.Color4
import moon.action.game.mesh.MeshData
import moon.action.game.scene.Tex
import moon.action.game.scene.Textures
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

internal fun direct(bytes: Int): ByteBuffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())

/** sRGB → linear for material parameters. */
internal fun lin(c: Double): Float = (if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)).toFloat()
internal fun Color4.linR() = lin(r)
internal fun Color4.linG() = lin(g)
internal fun Color4.linB() = lin(b)

/** Compiled materials (assets/materials/<name>.filamat, built by matc on CI). */
class Materials(context: Context, private val engine: Engine) {
    private val cache = HashMap<String, Material>()
    private val assets = context.assets

    fun get(name: String): Material = cache.getOrPut(name) {
        val bytes = assets.open("materials/$name.filamat").use { it.readBytes() }
        val buf = direct(bytes.size).put(bytes).also { it.flip() }
        Material.Builder().payload(buf, bytes.size).build(engine)
    }

    fun destroy() {
        for (m in cache.values) engine.destroyMaterial(m)
        cache.clear()
    }
}

/** Procedural textures uploaded once. */
class TextureCache(private val engine: Engine) {
    private val cache = HashMap<Tex, Texture>()
    val sampler = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.REPEAT)
    val clampSampler = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE)

    fun get(t: Tex): Texture = cache.getOrPut(t) {
        val img = Textures.image(t)
        val levels = (31 - Integer.numberOfLeadingZeros(maxOf(img.w, img.h))) + 1
        val srgb = t == Tex.SKY || t == Tex.GROUND || t == Tex.NONE
        val tex = Texture.Builder().width(img.w).height(img.h).levels(levels).sampler(Texture.Sampler.SAMPLER_2D)
            .format(if (srgb) Texture.InternalFormat.SRGB8_A8 else Texture.InternalFormat.RGBA8).build(engine)
        val buf = direct(img.rgba.size).put(img.rgba).also { it.flip() }
        tex.setImage(engine, 0, Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE))
        tex.generateMipmaps(engine)
        tex
    }

    fun samplerFor(t: Tex) = if (t == Tex.GROUND || t == Tex.SKY) sampler else clampSampler

    fun destroy() {
        for (t in cache.values) engine.destroyTexture(t)
        cache.clear()
    }
}

/** GPU copy of a [MeshData]: one vertex buffer (position, tangent frame, uv, optional bones) + one index buffer of all slots. */
class GpuMesh(engine: Engine, val data: MeshData) {
    val vb: VertexBuffer
    val ib: IndexBuffer
    /** slot → (offset, count) into the index buffer */
    val ranges = LinkedHashMap<Int, Pair<Int, Int>>()
    // Skinned meshes are posed on the CPU (DynamicMesh); the shared buffer never carries bone attributes.
    val skinned = false
    var lastUsed = 0L

    init {
        val n = data.vertexCount
        val pos = direct(n * 12).also { b -> for (f in data.positions) b.putFloat(f); b.flip() }
        val tan = direct(n * 16).also { b ->
            for (i in 0 until n) {
                val q = tangentQuat(data.normals[i * 3], data.normals[i * 3 + 1], data.normals[i * 3 + 2])
                for (c in q) b.putFloat(c)
            }
            b.flip()
        }
        val uv = direct(n * 8).also { b ->
            val u = data.uvs
            if (u != null) for (f in u) b.putFloat(f) else repeat(n * 2) { b.putFloat(0f) }
            b.flip()
        }
        val builder = VertexBuffer.Builder().vertexCount(n).bufferCount(if (skinned) 5 else 3)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4, 0, 16)
            .attribute(VertexBuffer.VertexAttribute.UV0, 2, VertexBuffer.AttributeType.FLOAT2, 0, 8)
        if (skinned) {
            builder.attribute(VertexBuffer.VertexAttribute.BONE_INDICES, 3, VertexBuffer.AttributeType.USHORT4, 0, 8)
                .attribute(VertexBuffer.VertexAttribute.BONE_WEIGHTS, 4, VertexBuffer.AttributeType.FLOAT4, 0, 16)
        }
        vb = builder.build(engine)
        vb.setBufferAt(engine, 0, pos)
        vb.setBufferAt(engine, 1, tan)
        vb.setBufferAt(engine, 2, uv)
        if (skinned) {
            val j = data.joints!!
            val w = data.weights!!
            val jb = direct(n * 8).also { b -> for (s in j) b.putShort(s); b.flip() }
            val wb = direct(n * 16).also { b -> for (f in w) b.putFloat(f); b.flip() }
            vb.setBufferAt(engine, 3, jb)
            vb.setBufferAt(engine, 4, wb)
        }
        var total = 0
        for ((_, idx) in data.slots) total += idx.size
        val ibuf = direct(maxOf(3, total) * 4)
        var off = 0
        for ((slot, idx) in data.slots) {
            ranges[slot] = off to idx.size
            for (k in idx) ibuf.putInt(k)
            off += idx.size
        }
        if (total == 0) repeat(3) { ibuf.putInt(0) }
        ibuf.flip()
        ib = IndexBuffer.Builder().indexCount(maxOf(3, total)).bufferType(IndexBuffer.Builder.IndexType.UINT).build(engine)
        ib.setBuffer(engine, ibuf)
    }

    fun destroy(engine: Engine) {
        engine.destroyVertexBuffer(vb)
        engine.destroyIndexBuffer(ib)
    }

    companion object {
        /** Tangent-frame quaternion (x, y, z, w) whose +Z is the normal. */
        fun tangentQuat(nx: Float, ny: Float, nz: Float): FloatArray {
            var l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1e-8f) l = 1f
            val n = floatArrayOf(nx / l, ny / l, nz / l)
            // Tangent: any vector perpendicular to n.
            val ref = if (abs(n[1]) < 0.99f) floatArrayOf(0f, 1f, 0f) else floatArrayOf(1f, 0f, 0f)
            var t = cross(ref, n)
            t = norm(t)
            val b = cross(n, t)
            // Rotation matrix with columns t, b, n → quaternion.
            val m00 = t[0]; val m10 = t[1]; val m20 = t[2]
            val m01 = b[0]; val m11 = b[1]; val m21 = b[2]
            val m02 = n[0]; val m12 = n[1]; val m22 = n[2]
            val tr = m00 + m11 + m22
            var qx: Float; var qy: Float; var qz: Float; var qw: Float
            if (tr > 0) {
                val s = sqrt(tr + 1f) * 2
                qw = 0.25f * s; qx = (m21 - m12) / s; qy = (m02 - m20) / s; qz = (m10 - m01) / s
            } else if (m00 > m11 && m00 > m22) {
                val s = sqrt(1f + m00 - m11 - m22) * 2
                qw = (m21 - m12) / s; qx = 0.25f * s; qy = (m01 + m10) / s; qz = (m02 + m20) / s
            } else if (m11 > m22) {
                val s = sqrt(1f + m11 - m00 - m22) * 2
                qw = (m02 - m20) / s; qx = (m01 + m10) / s; qy = 0.25f * s; qz = (m12 + m21) / s
            } else {
                val s = sqrt(1f + m22 - m00 - m11) * 2
                qw = (m10 - m01) / s; qx = (m02 + m20) / s; qy = (m12 + m21) / s; qz = 0.25f * s
            }
            if (qw < 0) { qx = -qx; qy = -qy; qz = -qz; qw = -qw }
            if (qw < 1e-4f) qw = 1e-4f
            return floatArrayOf(qx, qy, qz, qw)
        }

        private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        private fun norm(a: FloatArray): FloatArray {
            val l = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).coerceAtLeast(1e-8f)
            return floatArrayOf(a[0] / l, a[1] / l, a[2] / l)
        }
    }
}

/** Shared GPU meshes (primitives and fighter bodies are reused across nodes and frames). */
class MeshCache(private val engine: Engine) {
    private val map = IdentityHashMap<MeshData, GpuMesh>()
    var frame = 0L

    fun get(d: MeshData): GpuMesh = map.getOrPut(d) { GpuMesh(engine, d) }.also { it.lastUsed = frame }

    /** Free meshes no node has used for a while (after their renderables were destroyed). */
    fun collect(keepFrames: Long = 600) {
        val dead = map.entries.filter { frame - it.value.lastUsed > keepFrames }
        for (e in dead) { e.value.destroy(engine); map.remove(e.key) }
    }

    fun destroy() {
        for (m in map.values) m.destroy(engine)
        map.clear()
    }
}

/**
 * Per-instance vertex buffer whose positions / normals are rewritten every frame (CPU skinning). Uses a ring of upload
 * buffers because Filament reads them asynchronously on its render thread.
 */
class DynamicMesh(private val engine: Engine, val vertexCount: Int, uvs: FloatArray?, slots: List<IntArray>) {
    val vb: VertexBuffer = VertexBuffer.Builder().vertexCount(maxOf(1, vertexCount)).bufferCount(3)
        .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
        .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4, 0, 16)
        .attribute(VertexBuffer.VertexAttribute.UV0, 2, VertexBuffer.AttributeType.FLOAT2, 0, 8)
        .build(engine)
    val ib: IndexBuffer
    /** primitive i → (offset, count) */
    val ranges = ArrayList<Pair<Int, Int>>()
    private val n = maxOf(1, vertexCount)
    private val posRing = Array(3) { direct(n * 12) }
    private val tanRing = Array(3) { direct(n * 16) }
    private val tan = FloatArray(n * 4)
    private var slot = 0

    init {
        val uv = direct(n * 8)
        if (uvs != null && uvs.size >= n * 2) uv.asFloatBuffer().put(uvs, 0, n * 2) else uv.asFloatBuffer().put(FloatArray(n * 2))
        vb.setBufferAt(engine, 2, uv)
        var total = 0
        for (s in slots) total += s.size
        val ibuf = direct(maxOf(3, total) * 4)
        val ints = ibuf.asIntBuffer()
        var off = 0
        for (s in slots) { ranges += off to s.size; ints.put(s); off += s.size }
        if (total == 0) ints.put(intArrayOf(0, 0, 0))
        ib = IndexBuffer.Builder().indexCount(maxOf(3, total)).bufferType(IndexBuffer.Builder.IndexType.UINT).build(engine)
        ib.setBuffer(engine, ibuf)
        val zeros = FloatArray(n * 3)
        upload(zeros, zeros.copyOf().also { for (i in 0 until n) it[i * 3 + 2] = 1f })
    }

    /** Upload posed positions and (unnormalised) normals, xyz per vertex. */
    fun upload(pos: FloatArray, nrm: FloatArray) {
        moon.action.game.Workers.forRange(n) { from, to ->
            for (i in from until to) tangentQuatInto(nrm[i * 3], nrm[i * 3 + 1], nrm[i * 3 + 2], tan, i * 4)
        }
        val p = posRing[slot]; val t = tanRing[slot]
        slot = (slot + 1) % posRing.size
        p.clear(); t.clear()
        p.asFloatBuffer().put(pos, 0, n * 3)
        t.asFloatBuffer().put(tan, 0, n * 4)
        vb.setBufferAt(engine, 0, p)
        vb.setBufferAt(engine, 1, t)
    }

    /** Positions only (unlit meshes such as outline hulls don't need a tangent frame). */
    fun uploadPositions(pos: FloatArray) {
        val p = posRing[slot]
        slot = (slot + 1) % posRing.size
        p.clear()
        p.asFloatBuffer().put(pos, 0, n * 3)
        vb.setBufferAt(engine, 0, p)
    }

    fun destroy() {
        engine.destroyVertexBuffer(vb)
        engine.destroyIndexBuffer(ib)
    }

    companion object {
        /** Allocation-free version of [GpuMesh.tangentQuat]. */
        fun tangentQuatInto(nx0: Float, ny0: Float, nz0: Float, out: FloatArray, o: Int) {
            var l = sqrt(nx0 * nx0 + ny0 * ny0 + nz0 * nz0)
            if (l < 1e-8f) { out[o] = 0f; out[o + 1] = 0f; out[o + 2] = 0f; out[o + 3] = 1f; return }
            val nx = nx0 / l; val ny = ny0 / l; val nz = nz0 / l
            // t = normalize(ref × n), ref = up unless n is (nearly) vertical.
            var tx: Float; var ty: Float; var tz: Float
            if (abs(ny) < 0.99f) { tx = nz; ty = 0f; tz = -nx } else { tx = 0f; ty = -nz; tz = ny }
            l = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-8f)
            tx /= l; ty /= l; tz /= l
            val bx = ny * tz - nz * ty; val by = nz * tx - nx * tz; val bz = nx * ty - ny * tx
            val m00 = tx; val m10 = ty; val m20 = tz
            val m01 = bx; val m11 = by; val m21 = bz
            val m02 = nx; val m12 = ny; val m22 = nz
            val tr = m00 + m11 + m22
            var qx: Float; var qy: Float; var qz: Float; var qw: Float
            if (tr > 0) {
                val s = sqrt(tr + 1f) * 2
                qw = 0.25f * s; qx = (m21 - m12) / s; qy = (m02 - m20) / s; qz = (m10 - m01) / s
            } else if (m00 > m11 && m00 > m22) {
                val s = sqrt(1f + m00 - m11 - m22) * 2
                qw = (m21 - m12) / s; qx = 0.25f * s; qy = (m01 + m10) / s; qz = (m02 + m20) / s
            } else if (m11 > m22) {
                val s = sqrt(1f + m11 - m00 - m22) * 2
                qw = (m02 - m20) / s; qx = (m01 + m10) / s; qy = 0.25f * s; qz = (m12 + m21) / s
            } else {
                val s = sqrt(1f + m22 - m00 - m11) * 2
                qw = (m10 - m01) / s; qx = (m02 + m20) / s; qy = (m12 + m21) / s; qz = 0.25f * s
            }
            if (qw < 0) { qx = -qx; qy = -qy; qz = -qz; qw = -qw }
            if (qw < 1e-4f) qw = 1e-4f
            out[o] = qx; out[o + 1] = qy; out[o + 2] = qz; out[o + 3] = qw
        }
    }
}
