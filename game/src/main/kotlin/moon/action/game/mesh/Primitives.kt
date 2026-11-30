package moon.action.game.mesh

import moon.action.game.math.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Primitive meshes (one slot, with normals and UVs) for scenery and effects. */
object Primitives {
    private class B {
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val uv = ArrayList<Float>(); val idx = ArrayList<Int>()
        fun v(pos: Vec3, nrm: Vec3, u: Double, w: Double): Int {
            p += pos.x.toFloat(); p += pos.y.toFloat(); p += pos.z.toFloat()
            n += nrm.x.toFloat(); n += nrm.y.toFloat(); n += nrm.z.toFloat()
            uv += u.toFloat(); uv += w.toFloat()
            return p.size / 3 - 1
        }
        fun t(a: Int, b: Int, c: Int) { idx += a; idx += b; idx += c }
        fun build() = MeshData(p.toFloatArray(), n.toFloatArray(), uv.toFloatArray(), null, null, mapOf(0 to idx.toIntArray()))
    }

    private val cache = HashMap<String, MeshData>()

    @Synchronized
    private fun cached(key: String, f: () -> MeshData) = cache.getOrPut(key, f)

    /** Square plane in XY facing +Z (billboards, rings, smears). */
    fun plane(w: Double = 1.0, h: Double = 1.0): MeshData = cached("plane$w,$h") {
        B().apply {
            val a = v(Vec3(-w / 2, -h / 2, 0.0), Vec3(0.0, 0.0, 1.0), 0.0, 1.0)
            val b = v(Vec3(w / 2, -h / 2, 0.0), Vec3(0.0, 0.0, 1.0), 1.0, 1.0)
            val c = v(Vec3(w / 2, h / 2, 0.0), Vec3(0.0, 0.0, 1.0), 1.0, 0.0)
            val d = v(Vec3(-w / 2, h / 2, 0.0), Vec3(0.0, 0.0, 1.0), 0.0, 0.0)
            t(a, b, c); t(a, c, d)
        }.build()
    }

    fun sphere(r: Double = 1.0, rings: Int = 16, sides: Int = 24): MeshData = cached("sphere$r,$rings,$sides") {
        B().apply {
            for (i in 0..rings) for (j in 0..sides) {
                val lat = -PI / 2 + i.toDouble() / rings * PI
                val lon = j.toDouble() / sides * 2 * PI
                val n = Vec3(cos(lat) * sin(lon), sin(lat), cos(lat) * cos(lon))
                v(n * r, n, j.toDouble() / sides, 1 - i.toDouble() / rings)
            }
            val row = sides + 1
            for (i in 0 until rings) for (j in 0 until sides) {
                val a = i * row + j; val b = a + row
                t(a, a + 1, b + 1); t(a, b + 1, b)
            }
        }.build()
    }

    /** Cylinder along +Y centred on the origin, optionally capped; cone when [top] ≠ [bottom]. */
    fun cylinder(bottom: Double, top: Double, height: Double, sides: Int = 24, caps: Boolean = true): MeshData = cached("cyl$bottom,$top,$height,$sides,$caps") {
        B().apply {
            val slope = (bottom - top) / height
            for (j in 0..sides) {
                val a = j.toDouble() / sides * 2 * PI
                val n = Vec3(cos(a), slope, sin(a)).normalized()
                v(Vec3(cos(a) * bottom, -height / 2, sin(a) * bottom), n, j.toDouble() / sides, 1.0)
                v(Vec3(cos(a) * top, height / 2, sin(a) * top), n, j.toDouble() / sides, 0.0)
            }
            for (j in 0 until sides) {
                val a = j * 2; t(a, a + 1, a + 3); t(a, a + 3, a + 2)
            }
            if (caps) {
                for ((y, r, up) in listOf(Triple(-height / 2, bottom, -1.0), Triple(height / 2, top, 1.0))) {
                    if (r <= 1e-6) continue
                    val c = v(Vec3(0.0, y, 0.0), Vec3(0.0, up, 0.0), 0.5, 0.5)
                    val ring = (0..sides).map { j -> val a = j.toDouble() / sides * 2 * PI; v(Vec3(cos(a) * r, y, sin(a) * r), Vec3(0.0, up, 0.0), 0.5 + cos(a) / 2, 0.5 + sin(a) / 2) }
                    for (j in 0 until sides) if (up > 0) t(c, ring[j + 1], ring[j]) else t(c, ring[j], ring[j + 1])
                }
            }
        }.build()
    }

    /** Torus in the XZ plane. */
    fun torus(ring: Double, pipe: Double, rs: Int = 32, ps: Int = 10): MeshData = cached("torus$ring,$pipe,$rs,$ps") {
        B().apply {
            for (i in 0..rs) for (j in 0..ps) {
                val u = i.toDouble() / rs * 2 * PI; val w = j.toDouble() / ps * 2 * PI
                val c = Vec3(cos(u) * ring, 0.0, sin(u) * ring)
                val n = Vec3(cos(u) * cos(w), sin(w), sin(u) * cos(w))
                v(c + n * pipe, n, i.toDouble() / rs, j.toDouble() / ps)
            }
            val row = ps + 1
            for (i in 0 until rs) for (j in 0 until ps) {
                val a = i * row + j; val b = a + row
                t(a, a + 1, b + 1); t(a, b + 1, b)
            }
        }.build()
    }

    fun box(w: Double, h: Double, d: Double): MeshData = cached("box$w,$h,$d") {
        B().apply {
            val faces = listOf(
                Vec3(1.0, 0.0, 0.0) to Vec3(0.0, 1.0, 0.0), Vec3(-1.0, 0.0, 0.0) to Vec3(0.0, 1.0, 0.0), Vec3(0.0, 1.0, 0.0) to Vec3(0.0, 0.0, 1.0),
                Vec3(0.0, -1.0, 0.0) to Vec3(0.0, 0.0, 1.0), Vec3(0.0, 0.0, 1.0) to Vec3(0.0, 1.0, 0.0), Vec3(0.0, 0.0, -1.0) to Vec3(0.0, 1.0, 0.0),
            )
            val half = Vec3(w / 2, h / 2, d / 2)
            for ((n, up) in faces) {
                val r = up.cross(n)
                val c = n * half
                val ext = { a: Double, b: Double -> c + r * half * a + up * half * b }
                val i0 = v(ext(-1.0, -1.0), n, 0.0, 1.0); val i1 = v(ext(1.0, -1.0), n, 1.0, 1.0)
                val i2 = v(ext(1.0, 1.0), n, 1.0, 0.0); val i3 = v(ext(-1.0, 1.0), n, 0.0, 0.0)
                t(i0, i1, i2); t(i0, i2, i3)
            }
        }.build()
    }

    /** Four-sided pyramid with its base on y = 0. */
    fun pyramid(w: Double, h: Double, l: Double): MeshData = cached("pyr$w,$h,$l") {
        B().apply {
            val apex = Vec3(0.0, h, 0.0)
            val c = listOf(Vec3(-w / 2, 0.0, -l / 2), Vec3(w / 2, 0.0, -l / 2), Vec3(w / 2, 0.0, l / 2), Vec3(-w / 2, 0.0, l / 2))
            for (k in 0..3) {
                val a = c[k]; val b = c[(k + 1) % 4]
                val n = (b - a).cross(apex - a).normalized() * -1.0
                t(v(a, n, 0.0, 1.0), v(apex, n, 0.5, 0.0), v(b, n, 1.0, 1.0))
            }
            val dn = Vec3(0.0, -1.0, 0.0)
            val i = c.map { v(it, dn, 0.0, 0.0) }
            t(i[0], i[1], i[2]); t(i[0], i[2], i[3])
        }.build()
    }

    /** Large ground disc with tiled UVs. */
    fun disc(radius: Double, tiles: Double, sides: Int = 64): MeshData = cached("disc$radius,$tiles") {
        B().apply {
            val up = Vec3(0.0, 1.0, 0.0)
            val c = v(Vec3.ZERO, up, 0.0, 0.0)
            val ring = (0..sides).map { j ->
                val a = j.toDouble() / sides * 2 * PI
                v(Vec3(cos(a) * radius, 0.0, sin(a) * radius), up, cos(a) * tiles / 2, sin(a) * tiles / 2)
            }
            for (j in 0 until sides) t(c, ring[j + 1], ring[j])
        }.build()
    }

    /** Inside-facing sky dome (UV v = 0 at the zenith, 0.5 at the horizon). */
    fun skyDome(radius: Double): MeshData = cached("sky$radius") {
        B().apply {
            val rings = 24; val sides = 48
            for (i in 0..rings) for (j in 0..sides) {
                val lat = PI / 2 - i.toDouble() / rings * PI
                val lon = j.toDouble() / sides * 2 * PI
                val n = Vec3(cos(lat) * sin(lon), sin(lat), cos(lat) * cos(lon))
                v(n * radius, -n, j.toDouble() / sides, i.toDouble() / rings)
            }
            val row = sides + 1
            for (i in 0 until rings) for (j in 0 until sides) {
                val a = i * row + j; val b = a + row
                t(a, a + 1, b + 1); t(a, b + 1, b)
            }
        }.build()
    }

    @Suppress("unused")
    private fun len(x: Double, y: Double) = sqrt(x * x + y * y)
}
