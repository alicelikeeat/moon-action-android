package moon.action.game.scene

import moon.action.game.math.Color4
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Simple RGBA float canvas used to rasterise the procedural VFX / arena textures (premultiplied output). */
class Raster(val w: Int, val h: Int) {
    val px = FloatArray(w * h * 4)

    fun fill(c: Color4) {
        for (i in 0 until w * h) { px[i * 4] = c.r.toFloat(); px[i * 4 + 1] = c.g.toFloat(); px[i * 4 + 2] = c.b.toFloat(); px[i * 4 + 3] = c.a.toFloat() }
    }

    /** Source-over blend of a straight-alpha colour at a pixel. */
    fun blend(x: Int, y: Int, c: Color4, a: Double) {
        if (x < 0 || y < 0 || x >= w || y >= h || a <= 0) return
        val i = (y * w + x) * 4
        val sa = (c.a * a).toFloat().coerceIn(0f, 1f)
        px[i] = c.r.toFloat() * sa + px[i] * (1 - sa)
        px[i + 1] = c.g.toFloat() * sa + px[i + 1] * (1 - sa)
        px[i + 2] = c.b.toFloat() * sa + px[i + 2] * (1 - sa)
        px[i + 3] = sa + px[i + 3] * (1 - sa)
    }

    private fun stops(t: Double, s: List<Pair<Double, Double>>): Double {
        if (t <= s.first().first) return s.first().second
        for (k in 1 until s.size) if (t <= s[k].first) {
            val (t0, a0) = s[k - 1]; val (t1, a1) = s[k]
            return a0 + (a1 - a0) * (t - t0) / max(1e-6, t1 - t0)
        }
        return s.last().second
    }

    /** Radial gradient of white alpha stops (location, alpha), drawn over. */
    fun radial(cx: Double, cy: Double, radius: Double, s: List<Pair<Double, Double>>, color: Color4 = Color4.WHITE, extend: Boolean = false) {
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, (cx + radius).toInt() + 1)
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, (cy + radius).toInt() + 1)
        for (y in y0..y1) for (x in x0..x1) {
            val d = sqrt((x + 0.5 - cx) * (x + 0.5 - cx) + (y + 0.5 - cy) * (y + 0.5 - cy)) / radius
            if (d > 1 && !extend) continue
            blend(x, y, color, stops(min(d, 1.0), s))
        }
    }

    fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double, c: Color4) {
        for (y in max(0, (cy - ry).toInt())..min(h - 1, (cy + ry).toInt())) for (x in max(0, (cx - rx).toInt())..min(w - 1, (cx + rx).toInt())) {
            val dx = (x + 0.5 - cx) / rx; val dy = (y + 0.5 - cy) / ry
            if (dx * dx + dy * dy <= 1) blend(x, y, c, 1.0)
        }
    }

    /** Even-odd polygon fill. */
    fun polygon(pts: List<Pair<Double, Double>>, c: Color4) {
        val yMin = max(0, pts.minOf { it.second }.toInt()); val yMax = min(h - 1, pts.maxOf { it.second }.toInt() + 1)
        for (y in yMin..yMax) {
            val sy = y + 0.5
            val xs = ArrayList<Double>()
            for (k in pts.indices) {
                val (ax, ay) = pts[k]; val (bx, by) = pts[(k + 1) % pts.size]
                if ((ay <= sy && by > sy) || (by <= sy && ay > sy)) xs += ax + (sy - ay) / (by - ay) * (bx - ax)
            }
            xs.sort()
            var k = 0
            while (k + 1 < xs.size) {
                for (x in max(0, floor(xs[k]).toInt())..min(w - 1, floor(xs[k + 1]).toInt())) if (x + 0.5 >= xs[k] && x + 0.5 <= xs[k + 1]) blend(x, y, c, 1.0)
                k += 2
            }
        }
    }

    /** RGBA8 premultiplied bytes. */
    fun bytes(): ByteArray {
        val b = ByteArray(w * h * 4)
        for (i in 0 until w * h) {
            val a = px[i * 4 + 3].coerceIn(0f, 1f)
            b[i * 4] = (px[i * 4].coerceIn(0f, 1f) * a * 255).toInt().toByte()
            b[i * 4 + 1] = (px[i * 4 + 1].coerceIn(0f, 1f) * a * 255).toInt().toByte()
            b[i * 4 + 2] = (px[i * 4 + 2].coerceIn(0f, 1f) * a * 255).toInt().toByte()
            b[i * 4 + 3] = (a * 255).toInt().toByte()
        }
        return b
    }
}

/** Procedural textures (same designs as the iOS VFX / Toon images). */
object Textures {
    class Image(val w: Int, val h: Int, val rgba: ByteArray, val repeat: Boolean = false)

    private val cache = HashMap<String, Image>()

    @Synchronized
    fun image(t: Tex, theme: ArenaTheme = ArenaTheme.themes[0]): Image =
        cache.getOrPut(t.name + if (t == Tex.GROUND || t == Tex.SKY) theme.name else "") { make(t, theme) }

    private fun make(t: Tex, theme: ArenaTheme): Image = when (t) {
        Tex.NONE -> Raster(4, 4).run { fill(Color4.WHITE); Image(4, 4, bytes()) }
        Tex.GLOW, Tex.SHADOW -> Raster(64, 64).run { radial(32.0, 32.0, 32.0, listOf(0.0 to 1.0, 0.3 to 0.45, 1.0 to 0.0)); Image(64, 64, bytes()) }
        Tex.SPARK -> Raster(64, 16).run {
            for (y in 0 until 16) for (x in 0 until 64) {
                val u = (x + 0.5) / 64
                blend(x, y, Color4.WHITE, 1 - kotlin.math.abs(u - 0.5) * 2)
            }
            Image(64, 16, bytes())
        }
        Tex.STARBURST -> Raster(256, 256).run {
            val s = 256.0; val c = s / 2
            radial(c, c, s * 0.22, listOf(0.0 to 1.0, 1.0 to 0.0))
            for (i in 0 until 12) {
                val a = i / 12.0 * 2 * PI + if (i % 2 == 0) 0.0 else 0.12
                val len = s * if (i % 2 == 0) 0.49 else 0.3
                val wd = s * 0.035
                polygon(listOf(c + cos(a + PI / 2) * wd to c + sin(a + PI / 2) * wd, c + cos(a) * len to c + sin(a) * len,
                    c + cos(a - PI / 2) * wd to c + sin(a - PI / 2) * wd), Color4.WHITE)
            }
            Image(256, 256, bytes())
        }
        Tex.RING -> Raster(256, 256).run { radial(128.0, 128.0, 128.0, listOf(0.72 to 0.0, 0.86 to 1.0, 1.0 to 0.0)); Image(256, 256, bytes()) }
        Tex.FLAME -> Raster(128, 128).run {
            val s = 128.0
            // Teardrop outline (two cubic curves), filled with a soft radial gradient.
            fun bez(p0: Pair<Double, Double>, p1: Pair<Double, Double>, p2: Pair<Double, Double>, p3: Pair<Double, Double>) = (0..20).map { k ->
                val u = k / 20.0; val m = 1 - u
                (m * m * m * p0.first + 3 * m * m * u * p1.first + 3 * m * u * u * p2.first + u * u * u * p3.first) to
                    (m * m * m * p0.second + 3 * m * m * u * p1.second + 3 * m * u * u * p2.second + u * u * u * p3.second)
            }
            val pts = bez(s * 0.5 to s * 0.02, s * 0.95 to s * 0.5, s * 0.85 to s * 0.98, s * 0.5 to s * 0.98) +
                bez(s * 0.5 to s * 0.98, s * 0.15 to s * 0.98, s * 0.05 to s * 0.5, s * 0.5 to s * 0.02)
            val mask = Raster(128, 128).also { it.polygon(pts, Color4.WHITE) }
            for (y in 0 until 128) for (x in 0 until 128) {
                if (mask.px[(y * 128 + x) * 4 + 3] <= 0f) continue
                val d = sqrt((x - s / 2) * (x - s / 2) + (y - s * 0.7) * (y - s * 0.7)) / (s * 0.6)
                blend(x, y, Color4.WHITE, 1 - 0.75 * min(1.0, d))
            }
            Image(128, 128, bytes())
        }
        Tex.SMOKE -> Raster(128, 128).run {
            var gen = 7uL
            fun rnd(): Double { gen = gen * 6364136223846793005uL + 1442695040888963407uL; return ((gen shr 33) and 0xFFFFuL).toDouble() / 0xFFFF }
            repeat(26) {
                val r = 128 * (0.12 + rnd() * 0.2)
                val x = 64 + (rnd() - 0.5) * 128 * 0.45
                val y = 64 + (rnd() - 0.5) * 128 * 0.45
                radial(x, y, r, listOf(0.0 to 0.35, 1.0 to 0.0))
            }
            Image(128, 128, bytes())
        }
        Tex.STREAK -> Raster(32, 256).run {
            for (y in 0 until 256) for (x in 0 until 32) {
                val v = 1 - kotlin.math.abs((y + 0.5) / 256 - 0.5) * 2
                val u = 1 - kotlin.math.abs((x + 0.5) / 32 - 0.5) * 2
                blend(x, y, Color4.WHITE, v * u)
            }
            Image(32, 256, bytes())
        }
        Tex.CRESCENT -> Raster(256, 256).run {
            for (i in 0 until 24) {
                val t = i / 24.0
                val a0 = -PI * 0.15 - t * 0.9
                val lw = 26 * (1 - t) + 2
                var a = a0 - 0.08
                while (a <= a0) {
                    val x = 128 + cos(a) * 100; val y = 128 + sin(a) * 100
                    radial(x, y, lw / 2, listOf(0.0 to 0.9 * (1 - t), 0.8 to 0.9 * (1 - t), 1.0 to 0.0))
                    a += 0.01
                }
            }
            Image(256, 256, bytes())
        }
        Tex.GROUND -> Raster(512, 512).run {
            val base = theme.ground
            fill(base)
            val rnd = Random(11)
            repeat(160) {
                val r = 12 + rnd.nextDouble() * 58
                val x = -20 + rnd.nextDouble() * 532; val y = -20 + rnd.nextDouble() * 532
                val shade = if (rnd.nextBoolean()) base.darker(0.05 + rnd.nextDouble() * 0.13) else base.lighter(0.04 + rnd.nextDouble() * 0.08)
                ellipse(x + r, y + r, r, r * (0.5 + rnd.nextDouble() * 0.5), shade.alpha(0.55))
            }
            val crack = base.darker(0.35).alpha(0.6)
            repeat(26) {
                var x = rnd.nextDouble() * 512; var y = rnd.nextDouble() * 512
                repeat(5) {
                    val nx = x + rnd.nextDouble() * 80 - 40; val ny = y + rnd.nextDouble() * 80 - 40
                    for (k in 0..40) { val u = k / 40.0; ellipse(x + (nx - x) * u, y + (ny - y) * u, 1.0, 1.0, crack) }
                    x = nx; y = ny
                }
            }
            Image(512, 512, bytes(), repeat = true)
        }
        Tex.SKY -> Raster(512, 256).run {
            val top = theme.skyTop; val hor = theme.horizon
            val st = listOf(0.0 to top, 0.32 to top.mix(hor, 0.45), 0.5 to hor, 0.56 to hor.darker(0.4))
            for (y in 0 until 256) {
                val v = (y + 0.5) / 256
                var c = st.last().second
                for (k in 1 until st.size) if (v <= st[k].first) { c = st[k - 1].second.mix(st[k].second, (v - st[k - 1].first) / (st[k].first - st[k - 1].first)); break }
                for (x in 0 until 512) blend(x, y, c, 1.0)
            }
            val rnd = Random(5)
            repeat(260) {
                val x = rnd.nextDouble() * 512; val y = rnd.nextDouble() * 256 * 0.42
                val r = 0.3 + rnd.nextDouble() * 0.8
                ellipse(x, y, r, r, Color4.white(1.0, (0.3 + rnd.nextDouble() * 0.65) * (1 - y / (256 * 0.5))))
            }
            Image(512, 256, bytes())
        }
    }
}

/** Arena colour themes (same as iOS). */
data class ArenaTheme(val name: String, val skyTop: Color4, val horizon: Color4, val ground: Color4, val rock: Color4, val mesa: Color4,
                      val key: Color4, val ambient: Color4, val moon: Color4) {
    companion object {
        private fun h(x: Int) = Color4.hex(x)
        val themes = listOf(
            ArenaTheme("night", h(0x0A0F2E), h(0x5A4A9A), h(0x4A4560), h(0x3A3550), h(0x2E2A48), h(0xDCE3FF), h(0x58608F), h(0xF4F1DE)),
            ArenaTheme("dusk", h(0x2A0F2E), h(0xE07A4A), h(0x7A5040), h(0x5A3A34), h(0x4A2C30), h(0xFFD0A0), h(0x80506A), h(0xFFE2B0)),
            ArenaTheme("sea", h(0x05213A), h(0x3FA3B5), h(0x4B6A6A), h(0x355252), h(0x264248), h(0xE0FFF8), h(0x4A7A88), h(0xE5FBFF)),
            ArenaTheme("ash", h(0x16161E), h(0x6E6E8A), h(0x55555E), h(0x45454E), h(0x36363F), h(0xF0F0FF), h(0x606075), h(0xE8E8FF)),
        )
    }
}
