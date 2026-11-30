package moon.action.game.mesh

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import moon.action.game.math.Mat4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.math.rotationQuat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

/**
 * Minimal glTF 2.0 / GLB reader for character models: node hierarchy, triangle primitives (position, normal, uv0,
 * joints0, weights0) and skins. Everything is skinned on the CPU by [CpuSkin], so no GPU skinning variant is needed
 * (some GLES drivers / emulators cannot link Filament's 256-bone skinning shaders).
 */
class GltfModel(
    val nodeNames: List<String>,
    val parents: IntArray,
    val restT: List<Vec3>,
    val restR: List<Quat>,
    val restS: List<Vec3>,
    val parts: List<Part>,
    val materials: List<MaterialInfo>,
) {
    class MaterialInfo(val name: String, val color: FloatArray, val image: ByteArray?, val alphaBlend: Boolean)

    /** One triangle primitive. Skinned parts carry 4 joints / weights per vertex; [jointNodes] maps skin joint → node. */
    class Part(
        val node: Int,
        val positions: FloatArray,
        val normals: FloatArray,
        val uvs: FloatArray?,
        val indices: IntArray,
        val material: Int,
        val joints: IntArray?,
        val weights: FloatArray?,
        val jointNodes: IntArray?,
        val inverseBind: List<Mat4>?,
    ) {
        val vertexCount get() = positions.size / 3
        val skinned get() = joints != null && jointNodes != null
    }

    /** Model-space matrices of every node for the given local transforms (null entries = rest). */
    fun worldMatrices(localT: Array<Vec3?>? = null, localR: Array<Quat?>? = null): Array<Mat4> {
        val out = arrayOfNulls<Mat4>(parents.size)
        fun world(i: Int): Mat4 {
            out[i]?.let { return it }
            val local = Mat4.trs(localT?.getOrNull(i) ?: restT[i], localR?.getOrNull(i) ?: restR[i], restS[i])
            val p = parents[i]
            val w = if (p >= 0) world(p) * local else local
            out[i] = w
            return w
        }
        for (i in parents.indices) world(i)
        @Suppress("UNCHECKED_CAST")
        return out as Array<Mat4>
    }

    /** Model-space bounds in the rest pose. */
    fun bounds(): Pair<Vec3, Vec3> {
        val w = worldMatrices()
        var mn = Vec3(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE)
        var mx = Vec3(-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE)
        for (p in parts) {
            val pos = FloatArray(p.positions.size)
            val nrm = FloatArray(p.normals.size)
            CpuSkin.pose(this, p, w, pos, nrm)
            for (i in 0 until p.vertexCount) {
                val v = Vec3(pos[i * 3].toDouble(), pos[i * 3 + 1].toDouble(), pos[i * 3 + 2].toDouble())
                mn = Vec3(minOf(mn.x, v.x), minOf(mn.y, v.y), minOf(mn.z, v.z))
                mx = Vec3(maxOf(mx.x, v.x), maxOf(mx.y, v.y), maxOf(mx.z, v.z))
            }
        }
        if (mn.x > mx.x) return Vec3.ZERO to Vec3.ONE
        return mn to mx
    }

    companion object {
        /** Parse GLB bytes or .gltf JSON; [resolve] loads external URIs (relative to the model). */
        fun parse(bytes: ByteArray, resolve: (String) -> ByteArray? = { null }): GltfModel {
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val json: JsonObject
            var bin: ByteArray? = null
            if (bytes.size > 20 && bb.getInt(0) == 0x46546C67) {
                val jl = bb.getInt(12)
                json = Json.parseToJsonElement(String(bytes, 20, jl, Charsets.UTF_8)).jsonObject
                var off = 20 + ((jl + 3) and 3.inv())
                while (off + 8 <= bytes.size) {
                    val len = bb.getInt(off); val type = bb.getInt(off + 4)
                    if (type == 0x004E4942) { bin = bytes.copyOfRange(off + 8, minOf(bytes.size, off + 8 + len)); break }
                    off += 8 + ((len + 3) and 3.inv())
                }
            } else json = Json.parseToJsonElement(String(bytes, Charsets.UTF_8)).jsonObject
            return Reader(json, bin, resolve).read()
        }

        fun dataUri(uri: String): ByteArray? =
            if (uri.startsWith("data:")) Base64.getMimeDecoder().decode(uri.substringAfter(",")) else null
    }

    private class Reader(val j: JsonObject, val bin: ByteArray?, val resolve: (String) -> ByteArray?) {
        val buffers = HashMap<Int, ByteArray?>()

        fun arr(o: JsonObject?, k: String): JsonArray = (o?.get(k) as? JsonArray) ?: JsonArray(emptyList())
        fun obj(e: JsonElement?): JsonObject? = e as? JsonObject
        fun int(o: JsonObject?, k: String, d: Int = -1): Int = (o?.get(k) as? JsonPrimitive)?.intOrNull ?: d
        fun dbl(e: JsonElement?, d: Double): Double = (e as? JsonPrimitive)?.doubleOrNull ?: d
        fun str(o: JsonObject?, k: String): String = (o?.get(k) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: ""

        fun buffer(i: Int): ByteArray? = buffers.getOrPut(i) {
            val b = obj(arr(j, "buffers").getOrNull(i)) ?: return@getOrPut null
            val uri = str(b, "uri")
            when {
                uri.isEmpty() -> bin
                uri.startsWith("data:") -> dataUri(uri)
                else -> resolve(java.net.URLDecoder.decode(uri, "UTF-8"))
            }
        }

        fun view(i: Int): Triple<ByteArray, Int, Int>? {
            val v = obj(arr(j, "bufferViews").getOrNull(i)) ?: return null
            val data = buffer(int(v, "buffer", 0)) ?: return null
            return Triple(data, int(v, "byteOffset", 0), int(v, "byteStride", 0))
        }

        /** Accessor as floats (normalised integer types are mapped to 0..1 / -1..1; others converted as-is). */
        fun floats(index: Int): Pair<FloatArray, Int>? {
            val a = obj(arr(j, "accessors").getOrNull(index)) ?: return null
            val comps = when (str(a, "type")) { "SCALAR" -> 1; "VEC2" -> 2; "VEC3" -> 3; "VEC4" -> 4; "MAT4" -> 16; "MAT3" -> 9; else -> 1 }
            val count = int(a, "count", 0)
            val ct = int(a, "componentType", 5126)
            val normalized = (a["normalized"] as? JsonPrimitive)?.content == "true"
            val size = when (ct) { 5120, 5121 -> 1; 5122, 5123 -> 2; else -> 4 }
            val out = FloatArray(count * comps)
            val bv = int(a, "bufferView")
            if (bv >= 0) {
                val (data, vOff, stride0) = view(bv) ?: return null
                val stride = if (stride0 > 0) stride0 else size * comps
                val base = vOff + int(a, "byteOffset", 0)
                val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count) for (c in 0 until comps) {
                    val o = base + i * stride + c * size
                    if (o + size > data.size) continue
                    out[i * comps + c] = when (ct) {
                        5126 -> bb.getFloat(o)
                        5121 -> (data[o].toInt() and 0xFF).let { if (normalized) it / 255f else it.toFloat() }
                        5120 -> data[o].toInt().let { if (normalized) maxOf(it / 127f, -1f) else it.toFloat() }
                        5123 -> (bb.getShort(o).toInt() and 0xFFFF).let { if (normalized) it / 65535f else it.toFloat() }
                        5122 -> bb.getShort(o).toInt().let { if (normalized) maxOf(it / 32767f, -1f) else it.toFloat() }
                        5125 -> (bb.getInt(o).toLong() and 0xFFFFFFFFL).toFloat()
                        else -> 0f
                    }
                }
            }
            // Sparse substitution.
            obj(a["sparse"])?.let { sp ->
                val n = int(sp, "count", 0)
                val idx = obj(sp["indices"]); val vals = obj(sp["values"])
                val (id, io, _) = view(int(idx, "bufferView")) ?: return@let
                val (vd, vo, _) = view(int(vals, "bufferView")) ?: return@let
                val ibb = ByteBuffer.wrap(id).order(ByteOrder.LITTLE_ENDIAN)
                val vbb = ByteBuffer.wrap(vd).order(ByteOrder.LITTLE_ENDIAN)
                val ict = int(idx, "componentType", 5125)
                val i0 = io + int(idx, "byteOffset", 0); val v0 = vo + int(vals, "byteOffset", 0)
                for (k in 0 until n) {
                    val target = when (ict) { 5121 -> id[i0 + k].toInt() and 0xFF; 5123 -> ibb.getShort(i0 + k * 2).toInt() and 0xFFFF; else -> ibb.getInt(i0 + k * 4) }
                    for (c in 0 until comps) if (ct == 5126 && target in 0 until count) out[target * comps + c] = vbb.getFloat(v0 + (k * comps + c) * 4)
                }
            }
            return out to comps
        }

        fun ints(index: Int): IntArray? = floats(index)?.first?.let { f -> IntArray(f.size) { f[it].toInt() } }

        fun read(): GltfModel {
            val nodes = arr(j, "nodes")
            val n = nodes.size
            val parents = IntArray(n) { -1 }
            for (i in 0 until n) for (c in arr(obj(nodes[i]), "children")) {
                val ci = (c as? JsonPrimitive)?.intOrNull ?: continue
                if (ci in 0 until n) parents[ci] = i
            }
            val names = ArrayList<String>(); val rt = ArrayList<Vec3>(); val rr = ArrayList<Quat>(); val rs = ArrayList<Vec3>()
            for (i in 0 until n) {
                val o = obj(nodes[i])
                names += str(o, "name")
                val m = arr(o, "matrix")
                if (m.size == 16) {
                    val mat = Mat4(DoubleArray(16) { dbl(m[it], 0.0) })
                    rt += mat.translation
                    rs += Vec3(Vec3(mat[0, 0], mat[1, 0], mat[2, 0]).length, Vec3(mat[0, 1], mat[1, 1], mat[2, 1]).length, Vec3(mat[0, 2], mat[1, 2], mat[2, 2]).length)
                    rr += mat.rotationQuat()
                } else {
                    val t = arr(o, "translation"); val r = arr(o, "rotation"); val s = arr(o, "scale")
                    rt += Vec3(dbl(t.getOrNull(0), 0.0), dbl(t.getOrNull(1), 0.0), dbl(t.getOrNull(2), 0.0))
                    rr += Quat(dbl(r.getOrNull(0), 0.0), dbl(r.getOrNull(1), 0.0), dbl(r.getOrNull(2), 0.0), dbl(r.getOrNull(3), 1.0))
                    rs += Vec3(dbl(s.getOrNull(0), 1.0), dbl(s.getOrNull(1), 1.0), dbl(s.getOrNull(2), 1.0))
                }
            }
            val skins = arr(j, "skins").map { s ->
                val so = obj(s)
                val jn = arr(so, "joints").map { (it as? JsonPrimitive)?.intOrNull ?: 0 }.toIntArray()
                val ibmAcc = int(so, "inverseBindMatrices")
                val ibm = if (ibmAcc >= 0) floats(ibmAcc)?.first else null
                jn to List(jn.size) { k -> if (ibm != null && ibm.size >= (k + 1) * 16) Mat4(DoubleArray(16) { ibm[k * 16 + it].toDouble() }) else Mat4() }
            }
            val parts = ArrayList<Part>()
            val meshes = arr(j, "meshes")
            for (i in 0 until n) {
                val o = obj(nodes[i])
                val mi = int(o, "mesh")
                if (mi !in 0 until meshes.size) continue
                val skin = skins.getOrNull(int(o, "skin"))
                for (p in arr(obj(meshes[mi]), "primitives")) {
                    val po = obj(p) ?: continue
                    val mode = int(po, "mode", 4)
                    if (mode != 4 && mode != 5 && mode != 6) continue
                    val at = obj(po["attributes"]) ?: continue
                    val pos = floats(int(at, "POSITION"))?.first ?: continue
                    val vc = pos.size / 3
                    var idx = if (int(po, "indices") >= 0) ints(int(po, "indices")) ?: continue else IntArray(vc) { it }
                    idx = when (mode) {
                        5 -> IntArray(maxOf(0, idx.size - 2) * 3).also { out -> for (k in 0 until idx.size - 2) {
                            val a = idx[k]; val b = idx[k + 1]; val c = idx[k + 2]
                            if (k % 2 == 0) { out[k * 3] = a; out[k * 3 + 1] = b; out[k * 3 + 2] = c } else { out[k * 3] = b; out[k * 3 + 1] = a; out[k * 3 + 2] = c }
                        } }
                        6 -> IntArray(maxOf(0, idx.size - 2) * 3).also { out -> for (k in 0 until idx.size - 2) { out[k * 3] = idx[0]; out[k * 3 + 1] = idx[k + 1]; out[k * 3 + 2] = idx[k + 2] } }
                        else -> idx
                    }
                    idx = idx.filter { it in 0 until vc }.let { l -> l.subList(0, l.size - l.size % 3).toIntArray() }
                    val nrm = floats(int(at, "NORMAL"))?.first?.takeIf { it.size == pos.size } ?: flatNormals(pos, idx)
                    val uv = floats(int(at, "TEXCOORD_0"))?.first?.takeIf { it.size == vc * 2 }
                    var joints: IntArray? = null; var weights: FloatArray? = null
                    if (skin != null && int(at, "JOINTS_0") >= 0 && int(at, "WEIGHTS_0") >= 0) {
                        val jj = ints(int(at, "JOINTS_0")); val ww = floats(int(at, "WEIGHTS_0"))?.first
                        if (jj != null && ww != null && jj.size == vc * 4 && ww.size == vc * 4) {
                            for (v in 0 until vc) {
                                var s = 0f
                                for (k in 0..3) { if (jj[v * 4 + k] !in skin.first.indices) ww[v * 4 + k] = 0f; s += ww[v * 4 + k] }
                                if (s > 1e-6f) for (k in 0..3) ww[v * 4 + k] /= s else { ww[v * 4] = 1f; jj[v * 4] = 0 }
                                for (k in 0..3) if (jj[v * 4 + k] !in skin.first.indices) jj[v * 4 + k] = 0
                            }
                            joints = jj; weights = ww
                        }
                    }
                    parts += Part(i, pos, nrm, uv, idx, int(po, "material", 0), joints, weights,
                        if (joints != null) skin!!.first else null, if (joints != null) skin!!.second else null)
                }
            }
            val mats = arr(j, "materials").map { m ->
                val mo = obj(m)
                val pbr = obj(mo?.get("pbrMetallicRoughness"))
                val f = arr(pbr, "baseColorFactor")
                val color = FloatArray(4) { dbl(f.getOrNull(it), 1.0).toFloat() }
                val texIndex = int(obj(pbr?.get("baseColorTexture")), "index")
                val src = if (texIndex >= 0) int(obj(arr(j, "textures").getOrNull(texIndex)), "source") else -1
                MaterialInfo(str(mo, "name"), color, if (src >= 0) image(src) else null, str(mo, "alphaMode") == "BLEND")
            }
            return GltfModel(names, parents, rt, rr, rs, parts, mats)
        }

        fun image(i: Int): ByteArray? {
            val img = obj(arr(j, "images").getOrNull(i)) ?: return null
            val uri = str(img, "uri")
            if (uri.isNotEmpty()) return dataUri(uri) ?: resolve(java.net.URLDecoder.decode(uri, "UTF-8"))
            val v = obj(arr(j, "bufferViews").getOrNull(int(img, "bufferView"))) ?: return null
            val data = buffer(int(v, "buffer", 0)) ?: return null
            val o = int(v, "byteOffset", 0)
            return data.copyOfRange(o, minOf(data.size, o + int(v, "byteLength", 0)))
        }

        fun flatNormals(pos: FloatArray, idx: IntArray): FloatArray {
            val n = FloatArray(pos.size)
            for (t in idx.indices step 3) {
                val a = idx[t] * 3; val b = idx[t + 1] * 3; val c = idx[t + 2] * 3
                val ux = pos[b] - pos[a]; val uy = pos[b + 1] - pos[a + 1]; val uz = pos[b + 2] - pos[a + 2]
                val vx = pos[c] - pos[a]; val vy = pos[c + 1] - pos[a + 1]; val vz = pos[c + 2] - pos[a + 2]
                val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
                for (k in intArrayOf(a, b, c)) { n[k] += nx; n[k + 1] += ny; n[k + 2] += nz }
            }
            return n
        }
    }
}

/** CPU linear-blend skinning into caller-owned arrays. */
object CpuSkin {
    /**
     * Skin [positions]/[normals] (4 influences per vertex) with column-major joint matrices [mats] (16 floats each).
     * Normals are transformed by the same matrices (fine for rigid / uniformly scaled joints) and left unnormalised.
     */
    fun skin(positions: FloatArray, normals: FloatArray, joints: IntArray, weights: FloatArray, mats: FloatArray,
             outPos: FloatArray, outNrm: FloatArray, influences: Int = 4) {
        // Big meshes (imported models) are split across the worker pool.
        moon.action.game.Workers.forRange(positions.size / 3) { from, to ->
            skinRange(positions, normals, joints, weights, mats, outPos, outNrm, influences, from, to)
        }
    }

    fun skinRange(positions: FloatArray, normals: FloatArray, joints: IntArray, weights: FloatArray, mats: FloatArray,
                  outPos: FloatArray, outNrm: FloatArray, influences: Int, from: Int, to: Int) {
        for (v in from until to) {
            val px = positions[v * 3]; val py = positions[v * 3 + 1]; val pz = positions[v * 3 + 2]
            val nx = normals[v * 3]; val ny = normals[v * 3 + 1]; val nz = normals[v * 3 + 2]
            var ox = 0f; var oy = 0f; var oz = 0f; var mx = 0f; var my = 0f; var mz = 0f
            for (k in 0 until influences) {
                val w = weights[v * 4 + k]
                if (w == 0f) continue
                val o = joints[v * 4 + k] * 16
                ox += w * (mats[o] * px + mats[o + 4] * py + mats[o + 8] * pz + mats[o + 12])
                oy += w * (mats[o + 1] * px + mats[o + 5] * py + mats[o + 9] * pz + mats[o + 13])
                oz += w * (mats[o + 2] * px + mats[o + 6] * py + mats[o + 10] * pz + mats[o + 14])
                mx += w * (mats[o] * nx + mats[o + 4] * ny + mats[o + 8] * nz)
                my += w * (mats[o + 1] * nx + mats[o + 5] * ny + mats[o + 9] * nz)
                mz += w * (mats[o + 2] * nx + mats[o + 6] * ny + mats[o + 10] * nz)
            }
            outPos[v * 3] = ox; outPos[v * 3 + 1] = oy; outPos[v * 3 + 2] = oz
            outNrm[v * 3] = mx; outNrm[v * 3 + 1] = my; outNrm[v * 3 + 2] = mz
        }
    }

    /** Joint matrices of a glTF part (node world × inverse bind) flattened for [skin]. */
    fun jointMatrices(part: GltfModel.Part, world: Array<Mat4>, out: FloatArray = FloatArray(part.jointNodes!!.size * 16)): FloatArray {
        val jn = part.jointNodes!!
        for (k in jn.indices) {
            val m = (world[jn[k]] * part.inverseBind!![k]).m
            for (c in 0 until 16) out[k * 16 + c] = m[c].toFloat()
        }
        return out
    }

    /** Model-space pose of a part (skinned, or the node's rigid transform). */
    fun pose(model: GltfModel, part: GltfModel.Part, world: Array<Mat4>, outPos: FloatArray, outNrm: FloatArray) {
        if (part.skinned) {
            skin(part.positions, part.normals, part.joints!!, part.weights!!, jointMatrices(part, world), outPos, outNrm)
        } else {
            val m = FloatArray(16).also { val w = world[part.node].m; for (c in 0 until 16) it[c] = w[c].toFloat() }
            val n = part.vertexCount
            val j = IntArray(n * 4); val w = FloatArray(n * 4).also { for (v in 0 until n) it[v * 4] = 1f }
            skin(part.positions, part.normals, j, w, m, outPos, outNrm, 1)
        }
    }
}
