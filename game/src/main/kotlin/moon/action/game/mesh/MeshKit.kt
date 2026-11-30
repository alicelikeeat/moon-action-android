package moon.action.game.mesh

import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * CPU mesh: positions + normals (+ optional uv, 2 bone influences, vertex colours), triangles grouped per material slot.
 * The renderer uploads it as one vertex buffer with one primitive per slot.
 */
class MeshData(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray? = null,
    val joints: ShortArray? = null,
    val weights: FloatArray? = null,
    /** slot → triangle indices */
    val slots: Map<Int, IntArray>,
) {
    val vertexCount: Int get() = positions.size / 3

    fun boundsMin(): Vec3 {
        var x = Float.MAX_VALUE; var y = Float.MAX_VALUE; var z = Float.MAX_VALUE
        for (i in 0 until vertexCount) {
            x = minOf(x, positions[i * 3]); y = minOf(y, positions[i * 3 + 1]); z = minOf(z, positions[i * 3 + 2])
        }
        return Vec3(x.toDouble(), y.toDouble(), z.toDouble())
    }

    fun boundsMax(): Vec3 {
        var x = -Float.MAX_VALUE; var y = -Float.MAX_VALUE; var z = -Float.MAX_VALUE
        for (i in 0 until vertexCount) {
            x = maxOf(x, positions[i * 3]); y = maxOf(y, positions[i * 3 + 1]); z = maxOf(z, positions[i * 3 + 2])
        }
        return Vec3(x.toDouble(), y.toDouble(), z.toDouble())
    }
}

/**
 * MeshKit — a small procedural modeling system (port of the iOS MeshKit).
 * Builds smooth, skinned (bone-weighted) meshes from lofted cross-sections, deformable ellipsoids and Bézier hair
 * strands, then outputs one mesh with a primitive per material slot plus an inverted-hull outline mesh.
 */
class MeshBuilder {
    class Vertex(var p: Vec3, var n: Vec3, val b0: Int, val b1: Int, val w0: Double, val w1: Double)

    /** A bone influence: (bone A, bone B, weight of B). */
    class Bind(a: Int, b: Int? = null, t: Double = 0.0) {
        val a = a
        val b = b ?: a
        val t = if (b == null) 0.0 else t
    }

    val verts = ArrayList<Vertex>()
    private val slots = LinkedHashMap<Int, ArrayList<Int>>()
    private val noOutline = mutableSetOf<Int>()

    fun disableOutline(slot: Int) { noOutline += slot }

    private fun addVertex(p: Vec3, n: Vec3, bind: Bind): Int {
        verts += Vertex(p, n, bind.a, bind.b, 1 - bind.t, bind.t)
        return verts.size - 1
    }

    private fun slotList(s: Int) = slots.getOrPut(s) { ArrayList() }

    /** Adds a triangle, fixing winding so its face normal agrees with the vertices' outward normals. */
    private fun tri(a: Int, b: Int, c: Int, slot: Int) {
        val pa = verts[a].p; val pb = verts[b].p; val pc = verts[c].p
        val fn = (pb - pa).cross(pc - pa)
        val out = verts[a].n + verts[b].n + verts[c].n
        val l = slotList(slot)
        if (fn.dot(out) >= 0) { l += a; l += b; l += c } else { l += a; l += c; l += b }
    }

    companion object {
        private fun frame(t: Vec3, ref: Vec3): Pair<Vec3, Vec3> {
            var r = ref - t * ref.dot(t)
            if (r.length < 1e-3) {
                val alt = if (abs(t.x) < 0.9) Vec3(1.0, 0.0, 0.0) else Vec3(0.0, 0.0, 1.0)
                r = alt - t * alt.dot(t)
            }
            val z = r.normalized()
            val x = t.cross(z).normalized()
            return x to z
        }
    }

    /** Lofted tube through `path` with elliptical sections (rx along side axis, rz along `ref` axis). */
    fun loft(path: List<Vec3>, radii: List<Pair<Double, Double>>, binds: List<Bind>, ringSlots: List<Int>, sides: Int = 14,
             ref: Vec3 = Vec3(0.0, 0.0, 1.0), capStart: Boolean = false, capEnd: Boolean = false, offsets: List<Pair<Double, Double>>? = null) {
        val n = path.size
        if (n < 2) return
        val rings = ArrayList<IntArray>()
        var prevZ: Vec3? = null
        for (i in 0 until n) {
            val t0 = if (i == 0) path[1] - path[0] else if (i == n - 1) path[n - 1] - path[n - 2] else path[i + 1] - path[i - 1]
            val t = t0.normalized()
            val (x, z) = frame(t, prevZ ?: ref)
            prevZ = z
            val (rx, rz) = radii[i]
            val off = offsets?.get(i) ?: (0.0 to 0.0)
            val center = path[i] + x * off.first + z * off.second
            rings += IntArray(sides) { j ->
                val a = j.toDouble() / sides * 2 * PI
                val p = center + x * (cos(a) * rx) + z * (sin(a) * rz)
                val nrm = (x * (cos(a) / max(rx, 1e-4)) + z * (sin(a) / max(rz, 1e-4))).normalized()
                addVertex(p, nrm, binds[i])
            }
        }
        for (i in 0 until n - 1) {
            val s = ringSlots[minOf(i, ringSlots.size - 1)]
            for (j in 0 until sides) {
                val j2 = (j + 1) % sides
                tri(rings[i][j], rings[i + 1][j], rings[i + 1][j2], s)
                tri(rings[i][j], rings[i + 1][j2], rings[i][j2], s)
            }
        }
        if (capStart) cap(rings[0], path[0], (path[0] - path[1]).normalized(), binds[0], ringSlots[0])
        if (capEnd) cap(rings[n - 1], path[n - 1], (path[n - 1] - path[n - 2]).normalized(), binds[n - 1], ringSlots[minOf(n - 2, ringSlots.size - 1)])
    }

    private fun cap(ring: IntArray, center: Vec3, normal: Vec3, bind: Bind, slot: Int) {
        val c = addVertex(center, normal, bind)
        val l = slotList(slot)
        for (j in ring.indices) {
            val a = ring[j]; val b = ring[(j + 1) % ring.size]
            val pa = verts[a].p; val pb = verts[b].p; val pc = verts[c].p
            val fn = (pb - pa).cross(pc - pa)
            if (fn.dot(normal) >= 0) { l += a; l += b; l += c } else { l += a; l += c; l += b }
        }
    }

    /** Ellipsoid with optional deformation applied to unit-sphere coordinates. */
    fun ellipsoid(center: Vec3, radii: Vec3, bind: Bind, slot: Int, rings: Int = 12, sides: Int = 16, rotation: Quat = Quat.IDENTITY,
                  deform: ((Vec3) -> Vec3)? = null) {
        val grid = ArrayList<IntArray>()
        for (i in 0..rings) {
            val vv = i.toDouble() / rings
            val lat = -PI / 2 + vv * PI
            grid += IntArray(sides + 1) { j ->
                val u = j.toDouble() / sides * 2 * PI
                var unit = Vec3(cos(lat) * sin(u), sin(lat), cos(lat) * cos(u))
                if (deform != null) unit = deform(unit)
                val local = unit * radii
                val p = center + rotation.act(local)
                val nrm = rotation.act(unit / radii).normalized()
                addVertex(p, nrm, bind)
            }
        }
        for (i in 0 until rings) for (j in 0 until sides) {
            val a = grid[i][j]; val b = grid[i + 1][j]; val c = grid[i + 1][j + 1]; val d = grid[i][j + 1]
            tri(a, b, c, slot)
            tri(a, c, d, slot)
        }
    }

    /** Tapered, slightly flattened strand along a cubic Bézier (anime hair locks, scarf tails…). */
    fun strand(p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3, width: Double, flatten: Double = 0.6, taper: Double = 1.0, bind: Bind, slot: Int,
               segments: Int = 7, sides: Int = 6, ref: Vec3) {
        val path = ArrayList<Vec3>()
        val radii = ArrayList<Pair<Double, Double>>()
        for (i in 0..segments) {
            val t = i.toDouble() / segments
            val mt = 1 - t
            path += p0 * (mt * mt * mt) + p1 * (3 * mt * mt * t) + p2 * (3 * mt * t * t) + p3 * (t * t * t)
            val r = width * max(0.02, 1 - taper * t.pow(1.15))
            radii += r to r * flatten
        }
        loft(path, radii, List(path.size) { bind }, listOf(slot), sides, ref, capStart = true)
    }

    private fun recomputeNormals() {
        val acc = Array(verts.size) { Vec3.ZERO }
        for ((_, idx) in slots) {
            var k = 0
            while (k + 2 < idx.size) {
                val a = idx[k]; val b = idx[k + 1]; val c = idx[k + 2]
                val fn = (verts[b].p - verts[a].p).cross(verts[c].p - verts[a].p)
                acc[a] = acc[a] + fn; acc[b] = acc[b] + fn; acc[c] = acc[c] + fn
                k += 3
            }
        }
        for (i in verts.indices) if (acc[i].length > 1e-9) verts[i].n = acc[i].normalized()
    }

    private fun data(offset: Double, slotMap: Map<Int, IntArray>): MeshData {
        val pos = FloatArray(verts.size * 3)
        val nrm = FloatArray(verts.size * 3)
        val jnt = ShortArray(verts.size * 4)
        val wgt = FloatArray(verts.size * 4)
        verts.forEachIndexed { i, v ->
            val p = v.p + v.n * offset
            pos[i * 3] = p.x.toFloat(); pos[i * 3 + 1] = p.y.toFloat(); pos[i * 3 + 2] = p.z.toFloat()
            nrm[i * 3] = v.n.x.toFloat(); nrm[i * 3 + 1] = v.n.y.toFloat(); nrm[i * 3 + 2] = v.n.z.toFloat()
            jnt[i * 4] = v.b0.toShort(); jnt[i * 4 + 1] = v.b1.toShort()
            wgt[i * 4] = v.w0.toFloat(); wgt[i * 4 + 1] = v.w1.toFloat()
        }
        return MeshData(pos, nrm, null, jnt, wgt, slotMap)
    }

    /** Final skinned mesh and its outline hull (outline excludes slots flagged with [disableOutline]). */
    fun build(outlineWidth: Double): Pair<MeshData, MeshData> {
        recomputeNormals()
        val keys = slots.keys.sorted()
        val mesh = data(0.0, keys.associateWith { slots[it]!!.toIntArray() })
        val hullIdx = keys.filter { it !in noOutline }.flatMap { slots[it]!! }.toIntArray()
        // The hull is drawn with front faces culled: reverse winding so its back faces point at the camera.
        for (i in hullIdx.indices step 3) { val t = hullIdx[i + 1]; hullIdx[i + 1] = hullIdx[i + 2]; hullIdx[i + 2] = t }
        val hull = data(outlineWidth, mapOf(0 to hullIdx))
        return mesh to hull
    }

    /** Static (unskinned) build for props. */
    fun buildStatic(): MeshData {
        recomputeNormals()
        val keys = slots.keys.sorted()
        val m = data(0.0, keys.associateWith { slots[it]!!.toIntArray() })
        return MeshData(m.positions, m.normals, null, null, null, m.slots)
    }
}
