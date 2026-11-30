package moon.action.game.mesh

import moon.action.game.SpeedClass
import moon.action.game.VisualDef
import moon.action.game.math.Color4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.math.smoothstep
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Procedural fighter skeleton: 13 bones in skeleton (root) space at bind pose. Faces +Z. */
object FighterSkeleton {
    const val HOVER = 0.28

    // Bone indices
    const val HIPS = 0; const val SPINE = 1; const val HEAD = 2; const val SH_L = 3; const val EL_L = 4; const val FS_L = 5
    const val SH_R = 6; const val EL_R = 7; const val FS_R = 8; const val HP_L = 9; const val KN_L = 10; const val HP_R = 11; const val KN_R = 12

    val names = listOf("hips", "spine", "head", "shoulderL", "elbowL", "fistL", "shoulderR", "elbowR", "fistR", "hipL", "kneeL", "hipR", "kneeR")
    val parents = intArrayOf(-1, HIPS, SPINE, SPINE, SH_L, EL_L, SPINE, SH_R, EL_R, HIPS, HP_L, HIPS, HP_R)

    /** Local offsets from each bone's parent (hips relative to the body node, which sits at HOVER). */
    fun localOffsets(bulk: Double): List<Vec3> = listOf(
        Vec3(0.0, 0.95, 0.0), Vec3(0.0, 0.07, 0.0), Vec3(0.0, 0.74, 0.01),
        Vec3(0.27 * bulk, 0.47, 0.0), Vec3(0.0, -0.3, 0.0), Vec3(0.0, -0.32, 0.01),
        Vec3(-0.27 * bulk, 0.47, 0.0), Vec3(0.0, -0.3, 0.0), Vec3(0.0, -0.32, 0.01),
        Vec3(0.1 * bulk, -0.05, 0.0), Vec3(0.0, -0.44, 0.0), Vec3(-0.1 * bulk, -0.05, 0.0), Vec3(0.0, -0.44, 0.0),
    )

    /** Bind-pose positions in root space (body offset included). */
    fun bindPositions(bulk: Double): List<Vec3> {
        val local = localOffsets(bulk)
        val out = ArrayList<Vec3>()
        for (i in local.indices) {
            val parent = if (parents[i] < 0) Vec3(0.0, HOVER, 0.0) else out[parents[i]]
            out += parent + local[i]
        }
        return out
    }
}

/** Material slots of the procedural fighter. */
object Slot {
    const val SKIN = 0; const val PRIMARY = 1; const val SECONDARY = 2; const val ACCENT = 3; const val HAIR = 4; const val WHITE = 5
    const val IRIS = 6; const val DARK = 7; const val COAT = 8; const val BOOTS = 9; const val BROW = 10
}

/** Toon material description for one slot. */
data class SlotMaterial(val color: Color4, val rim: Boolean = true, val emission: Color4 = Color4.BLACK)

class FighterMeshResult(val mesh: MeshData, val hull: MeshData, val materials: Map<Int, SlotMaterial>, val bindPositions: List<Vec3>)

/** Builds the anime-styled procedural body: skinned torso / limbs, face, hair, outfit pieces and outline hull. */
class FighterMesh(private val def: VisualDef) {
    companion object {
        /** Outline hull offset along the normal (metres). */
        const val OUTLINE = 0.009

        // Built meshes are immutable, so battles / home / viewer share them (keyed by the full visual definition, so an
        // edited custom look builds anew). Access-ordered LRU.
        private val cache = object : LinkedHashMap<VisualDef, FighterMeshResult>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<VisualDef, FighterMeshResult>?) = size > 24
        }

        /** Cached build (thread-safe; may be called from a background thread to prewarm). */
        fun of(def: VisualDef): FighterMeshResult {
            synchronized(cache) { cache[def]?.let { return it } }
            val r = FighterMesh(def).build()
            synchronized(cache) { cache[def] = r }
            return r
        }

        /** Build meshes ahead of time (call off the main thread). */
        fun prewarm(defs: Collection<VisualDef>) { for (d in defs) runCatching { of(d) } }
    }

    private var rng: ULong = run {
        var h = 1469598103934665603uL
        def.id.codePoints().forEach { h = (h xor it.toULong()) * 1099511628211uL }
        h or 1uL
    }

    private fun rand(lo: Double, hi: Double): Double {
        rng = rng * 6364136223846793005uL + 1442695040888963407uL
        val u = ((rng shr 33) and 0xFFFFFFuL).toDouble() / 0xFFFFFF.toDouble()
        return lo + (hi - lo) * u
    }

    private fun v(x: Double, y: Double, z: Double) = Vec3(x, y, z)
    private fun Bd(a: Int, b: Int? = null, t: Double = 0.0) = MeshBuilder.Bind(a, b, t)

    fun build(): FighterMeshResult {
        val L = def.look
        val b = L.bulk
        val S = Slot
        val B = FighterSkeleton
        val mb = MeshBuilder()
        for (s in listOf(S.WHITE, S.IRIS, S.DARK, S.BROW)) mb.disableOutline(s)
        val bones = FighterSkeleton.bindPositions(b)
        val hipsP = bones[B.HIPS]
        val spineP = bones[B.SPINE]
        val headP = bones[B.HEAD]

        // ---- Torso (pelvis → chest → neck base), blended hips/spine
        val ys = listOf(-0.13, -0.05, 0.03, 0.11, 0.23, 0.35, 0.47, 0.55, 0.61)
        val rad = listOf(0.12 * b to 0.095, 0.165 * b to 0.115, 0.158 * b to 0.11, 0.138 * b to 0.1, 0.165 * b to 0.118, 0.2 * b to 0.13,
            0.205 * b to 0.125, 0.165 * b to 0.105, 0.07 to 0.065)
        val zs = listOf(0.0, 0.0, 0.0, 0.0, 0.005, 0.012, 0.008, 0.0, 0.0)
        val path = ys.mapIndexed { i, y -> hipsP + v(0.0, y, zs[i]) }
        val binds = ys.map { y -> Bd(B.HIPS, B.SPINE, smoothstep(0.0, 0.18, y)) }
        mb.loft(path, rad, binds, listOf(S.SECONDARY, S.SECONDARY, S.ACCENT, S.PRIMARY, S.PRIMARY, S.PRIMARY, S.PRIMARY, S.PRIMARY), sides = 20, capStart = true)

        // Lapels / collar detail
        for (s in listOf(1.0, -1.0)) {
            mb.strand(spineP + v(s * 0.11, 0.53, 0.07), spineP + v(s * 0.08, 0.46, 0.125), spineP + v(s * 0.03, 0.36, 0.14), spineP + v(0.0, 0.28, 0.14),
                width = 0.03, flatten = 0.3, taper = 0.4, bind = Bd(B.SPINE), slot = S.ACCENT, segments = 5, sides = 5, ref = v(0.0, 0.0, 1.0))
        }
        // Neck
        mb.loft(listOf(spineP + v(0.0, 0.55, 0.0), spineP + v(0.0, 0.63, 0.005), headP + v(0.0, -0.1, 0.0)),
            listOf(0.062 to 0.058, 0.055 to 0.052, 0.055 to 0.05), listOf(Bd(B.SPINE), Bd(B.SPINE, B.HEAD, 0.5), Bd(B.HEAD)), listOf(S.SKIN), sides = 12)

        // ---- Head (anime proportions: wide cranium, narrow V jaw)
        mb.ellipsoid(headP, v(0.152, 0.17, 0.162), Bd(B.HEAD), S.SKIN, rings = 18, sides = 22) { u ->
            var x = u.x; var z = u.z
            if (u.y < 0) {
                val k = (-u.y).pow(1.3)
                x *= 1 - 0.36 * L.jaw * k
                if (z > 0) z *= 1 + 0.07 * k
            }
            if (z < 0) z *= 1.05
            Vec3(x, u.y, z)
        }
        for (s in listOf(1.0, -1.0)) {
            mb.ellipsoid(headP + v(s * 0.147, -0.012, -0.01), v(0.024, 0.042, 0.03), Bd(B.HEAD), S.SKIN, rings = 6, sides = 8)
        }
        mb.ellipsoid(headP + v(0.0, -0.035, 0.153), v(0.014, 0.022, 0.018), Bd(B.HEAD), S.SKIN, rings = 5, sides = 8)
        buildFace(mb, headP)
        buildHair(mb, headP)

        // ---- Arms
        for ((s, sh, el, fs) in listOf(listOf(1, B.SH_L, B.EL_L, B.FS_L), listOf(-1, B.SH_R, B.EL_R, B.FS_R))) {
            val sd = s.toDouble()
            val s0 = bones[sh]; val e = bones[el]; val f = bones[fs]
            val sleeve = L.sleeves
            val segSlots = listOf(if (sleeve >= 1) S.PRIMARY else S.SKIN, if (sleeve >= 1) S.PRIMARY else S.SKIN,
                if (sleeve >= 2) S.PRIMARY else S.SKIN, if (sleeve >= 2) S.PRIMARY else S.SKIN)
            mb.loft(listOf(s0 + v(0.0, 0.03, 0.0), s0 + v(0.0, -0.13, 0.0), e, e + v(0.0, -0.14, 0.0), f + v(0.0, 0.065, 0.0)),
                listOf(0.082 * b to 0.078 * b, 0.07 * b to 0.068 * b, 0.057 * b to 0.055 * b, 0.058 * b to 0.054 * b, 0.044 to 0.04),
                listOf(Bd(sh), Bd(sh), Bd(sh, el, 0.5), Bd(el), Bd(el, fs, 0.3)), segSlots, sides = 14)
            // Sleeve cuff / wristband
            mb.loft(listOf(f + v(0.0, 0.09, 0.0), f + v(0.0, 0.035, 0.0)), listOf(0.052 to 0.049, 0.05 to 0.047), listOf(Bd(el), Bd(el, fs, 0.5)),
                listOf(S.ACCENT), sides = 12)
            val fistSlot = if (L.gloves) S.ACCENT else S.SKIN
            mb.ellipsoid(f + v(0.0, -0.012, 0.012), v(0.056 * b, 0.062, 0.068), Bd(fs), fistSlot, rings = 8, sides = 12)
            mb.ellipsoid(f + v(-sd * 0.038, 0.0, 0.04), v(0.022, 0.03, 0.024), Bd(fs), fistSlot, rings = 5, sides = 8)
            if (L.shoulderPads) mb.ellipsoid(s0 + v(sd * 0.035, 0.04, 0.0), v(0.115, 0.07, 0.115), Bd(sh), S.ACCENT, rings = 8, sides = 14)
        }

        // ---- Legs + boots
        for ((hp, kn) in listOf(B.HP_L to B.KN_L, B.HP_R to B.KN_R)) {
            val h = bones[hp]; val k = bones[kn]
            val a = k + v(0.0, -0.4, 0.0)
            mb.loft(listOf(h + v(0.0, 0.06, 0.0), h + v(0.0, -0.12, 0.0), k, k + v(0.0, -0.14, 0.0), a + v(0.0, 0.08, 0.0)),
                listOf(0.105 * b to 0.11 * b, 0.093 * b to 0.096 * b, 0.067 * b to 0.07 * b, 0.072 * b to 0.077 * b, 0.058 to 0.06),
                listOf(Bd(hp), Bd(hp), Bd(hp, kn, 0.5), Bd(kn), Bd(kn)), listOf(S.SECONDARY), sides = 14)
            mb.loft(listOf(k + v(0.0, -0.2, 0.0), a + v(0.0, 0.02, 0.0), a + v(0.0, -0.05, 0.0)), listOf(0.074 to 0.078, 0.066 to 0.07, 0.064 to 0.07),
                listOf(Bd(kn), Bd(kn), Bd(kn)), listOf(S.BOOTS), sides = 14, capEnd = true)
            mb.ellipsoid(a + v(0.0, -0.07, 0.055), v(0.068, 0.052, 0.135), Bd(kn), S.BOOTS, rings = 8, sides = 14)
            mb.loft(listOf(k + v(0.0, -0.17, 0.0), k + v(0.0, -0.22, 0.0)), listOf(0.082 to 0.086, 0.08 to 0.084), listOf(Bd(kn), Bd(kn)), listOf(S.ACCENT), sides = 14)
        }

        // ---- Outfit pieces
        if (L.coat) for (s in listOf(1.0, -1.0)) {
            mb.strand(hipsP + v(s * 0.1 * b, 0.06, -0.1), hipsP + v(s * 0.12 * b, -0.15, -0.14), hipsP + v(s * 0.13 * b, -0.38, -0.17),
                hipsP + v(s * 0.12 * b, -0.62, -0.2), width = 0.1, flatten = 0.15, taper = 0.35, bind = Bd(B.HIPS), slot = S.COAT, segments = 6, sides = 8,
                ref = v(0.0, 0.0, -1.0))
        }
        if (L.cape) {
            mb.strand(spineP + v(0.0, 0.5, -0.13), spineP + v(0.0, 0.2, -0.2), hipsP + v(0.0, -0.3, -0.27), hipsP + v(0.0, -0.72, -0.32),
                width = 0.24, flatten = 0.1, taper = -0.25, bind = Bd(B.SPINE), slot = S.COAT, segments = 8, sides = 10, ref = v(0.0, 0.0, -1.0))
        }
        if (L.scarf) {
            val ring = (0..12).map { i -> val a = i / 12.0 * 2 * PI; spineP + v(cos(a) * 0.088, 0.56, sin(a) * 0.082) }
            mb.loft(ring, List(ring.size) { 0.036 to 0.03 }, List(ring.size) { Bd(B.SPINE) }, listOf(S.ACCENT), sides = 8, ref = v(0.0, 1.0, 0.0))
            mb.strand(spineP + v(0.05, 0.54, -0.08), spineP + v(0.09, 0.42, -0.2), spineP + v(0.12, 0.25, -0.28), spineP + v(0.16, 0.08, -0.36),
                width = 0.05, flatten = 0.3, taper = 0.3, bind = Bd(B.SPINE), slot = S.ACCENT, segments = 6, sides = 6, ref = v(0.0, 0.0, -1.0))
        }
        if (L.headband) {
            val ring = (0..14).map { i -> val a = i / 14.0 * 2 * PI; headP + v(cos(a) * 0.165, 0.075 + sin(a) * 0.012, sin(a) * 0.172 - 0.01) }
            mb.loft(ring, List(ring.size) { 0.012 to 0.025 }, List(ring.size) { Bd(B.HEAD) }, listOf(S.ACCENT), sides = 6, ref = v(0.0, 1.0, 0.0))
            for (s in listOf(1.0, -1.0)) {
                mb.strand(headP + v(s * 0.03, 0.07, -0.18), headP + v(s * 0.07, 0.03, -0.26), headP + v(s * 0.1, -0.06, -0.3), headP + v(s * 0.12, -0.16, -0.32),
                    width = 0.025, flatten = 0.3, taper = 0.2, bind = Bd(B.HEAD), slot = S.ACCENT, segments = 5, sides = 5, ref = v(0.0, 0.0, -1.0))
            }
        }
        // Belt sash
        mb.strand(hipsP + v(0.13 * b, 0.07, 0.06), hipsP + v(0.16 * b, 0.0, 0.07), hipsP + v(0.17 * b, -0.1, 0.06), hipsP + v(0.17 * b, -0.2, 0.05),
            width = 0.03, flatten = 0.3, taper = 0.2, bind = Bd(B.HIPS), slot = S.ACCENT, segments = 4, sides = 5, ref = v(1.0, 0.0, 0.0))

        val mats = mapOf(
            S.SKIN to SlotMaterial(L.skin), S.PRIMARY to SlotMaterial(L.primary), S.SECONDARY to SlotMaterial(L.secondary),
            S.ACCENT to SlotMaterial(L.accent), S.HAIR to SlotMaterial(L.hair), S.WHITE to SlotMaterial(Color4.WHITE, rim = false, emission = Color4.white(0.35)),
            S.IRIS to SlotMaterial(L.eyes, rim = false, emission = L.eyes.darker(0.6)), S.DARK to SlotMaterial(Color4.white(0.12), rim = false),
            S.COAT to SlotMaterial(L.primary.darker(0.15)), S.BOOTS to SlotMaterial(L.accent.darker(0.35)), S.BROW to SlotMaterial(L.hair.darker(0.45), rim = false),
        )
        val (mesh, hull) = mb.build(OUTLINE)
        return FighterMeshResult(mesh, hull, mats, bones)
    }

    private fun buildFace(mb: MeshBuilder, headP: Vec3) {
        val L = def.look
        val B = FighterSkeleton
        val sharp = if (L.eyeShape < 0) def.speed == SpeedClass.FAST else L.eyeShape == 1
        val e = L.eyeScale
        for (s in listOf(1.0, -1.0)) {
            val q = Quat.axisAngle(v(0.0, 1.0, 0.0), s * 0.4)
            val c = headP + v(s * 0.058 * L.eyeGap, -0.008, 0.138)
            mb.ellipsoid(c, v(0.036 * e, (if (sharp) 0.036 else 0.043) * e, 0.012), Bd(B.HEAD), Slot.WHITE, rings = 6, sides = 12,
                rotation = q * Quat.axisAngle(v(0.0, 0.0, 1.0), if (sharp) -s * 0.18 else 0.0))
            mb.ellipsoid(c + q.act(v(-s * 0.004, -0.002, 0.008) * e), v(0.022 * e, (if (sharp) 0.03 else 0.035) * e, 0.01), Bd(B.HEAD), Slot.IRIS,
                rings = 6, sides = 12, rotation = q)
            mb.ellipsoid(c + q.act(v(-s * 0.009, -0.006, 0.014) * e), v(0.011 * e, 0.016 * e, 0.006), Bd(B.HEAD), Slot.DARK, rings = 4, sides = 8, rotation = q)
            mb.ellipsoid(c + q.act(v(s * 0.006, 0.012, 0.017) * e), v(0.007 * e, 0.009 * e, 0.004), Bd(B.HEAD), Slot.WHITE, rings = 4, sides = 6, rotation = q)
            // Brow (follows eye size/spacing; tilt: + fierce, - soft)
            val lift = (e - 1) * 0.04
            val inner = headP + v(s * 0.028 * L.eyeGap, 0.048 + lift - L.browTilt * 0.012, 0.152)
            val outer = headP + v(s * 0.095 * L.eyeGap, (if (sharp) 0.07 else 0.058) + lift + L.browTilt * 0.014, 0.128)
            mb.strand(inner, inner + (outer - inner) * 0.33 + v(0.0, 0.006, 0.004), inner + (outer - inner) * 0.66 + v(0.0, 0.006, 0.002), outer,
                width = 0.011, flatten = 0.5, taper = 0.6, bind = Bd(B.HEAD), slot = Slot.BROW, segments = 4, sides = 5, ref = v(0.0, 0.0, 1.0))
        }
        mb.ellipsoid(headP + v(0.0, -0.095, 0.142), v(0.022, 0.0045, 0.006), Bd(B.HEAD), Slot.DARK, rings = 4, sides = 8)
    }

    private fun buildHair(mb: MeshBuilder, headP: Vec3) {
        val B = FighterSkeleton
        val style = def.look.hairStyle
        val small = style == 10 || style == 8
        val capC = headP + if (small) v(0.0, 0.025, -0.01) else v(0.0, 0.045, -0.022)
        val capR = if (small) v(0.158, 0.158, 0.168) else v(0.168, 0.165, 0.176)
        mb.ellipsoid(capC, capR, Bd(B.HEAD), Slot.HAIR, rings = 14, sides = 20)

        fun dirFrom(lat: Double, lon: Double) = v(sin(lon) * cos(lat), sin(lat), cos(lon) * cos(lat))
        fun lock(anchor: Vec3, dir: Vec3, len: Double, w: Double, bend: Vec3 = Vec3.ZERO, flat: Double = 0.55) {
            val a = anchor.normalized()
            val A = capC + a * capR * 0.93
            val d = dir.normalized()
            mb.strand(A - d * 0.02, A + d * len * 0.33, A + d * len * 0.66 + bend * len * 0.4, A + d * len + bend * len * 0.6,
                width = w, flatten = flat, bind = Bd(B.HEAD), slot = Slot.HAIR, segments = 7, sides = 6, ref = (A - headP).normalized())
        }
        fun bangs(n: Int = 5, length: Double = 0.15, sweep: Double = 0.0) {
            for (i in 0 until n) {
                val x = (i.toDouble() / max(1, n - 1) - 0.5) * 0.9
                lock(v(x, 0.62, 0.78), v(x * 0.6 + sweep, -0.88, 0.48), length * rand(0.85, 1.15), 0.042, bend = v(sweep, -0.2, 0.2))
            }
        }
        val deg = PI / 180
        when (style) {
            1 -> { // long straight
                var lon = 70.0
                while (lon <= 290.0) {
                    val a = dirFrom(0.15, lon * deg)
                    lock(a, v(a.x * 0.25, -1.0, a.z * 0.2), rand(0.5, 0.62), 0.07, bend = v(a.x * 0.15, 0.0, a.z * 0.1))
                    lon += 18
                }
                for (s in listOf(1.0, -1.0)) lock(v(s * 0.9, 0.2, 0.4), v(s * 0.15, -1.0, 0.15), 0.4, 0.05)
                bangs(5, 0.15, 0.25)
            }
            2 -> { // flat top
                mb.ellipsoid(headP + v(0.0, 0.15, -0.02), v(0.172, 0.085, 0.172), Bd(B.HEAD), Slot.HAIR, rings = 8, sides = 18) { u ->
                    Vec3(u.x, if (u.y > 0) minOf(u.y, 0.55) else u.y, u.z)
                }
                for (s in listOf(1.0, -1.0)) lock(v(s * 0.95, 0.0, 0.25), v(0.0, -1.0, 0.1), 0.07, 0.035)
            }
            3 -> { // ponytail
                bangs(4, 0.13, -0.2)
                val tie = headP + v(0.0, 0.07, -0.19)
                mb.ellipsoid(tie, v(0.045, 0.045, 0.04), Bd(B.HEAD), Slot.ACCENT, rings = 6, sides = 10)
                for ((dx, w) in listOf(0.0 to 0.08, 0.035 to 0.05, -0.035 to 0.05)) {
                    mb.strand(tie, tie + v(dx, 0.03, -0.13), tie + v(dx * 1.5, -0.2, -0.22), tie + v(dx, -0.5, -0.16), width = w, flatten = 0.6,
                        bind = Bd(B.HEAD), slot = Slot.HAIR, segments = 8, sides = 6, ref = v(0.0, 0.0, -1.0))
                }
                for (s in listOf(1.0, -1.0)) lock(v(s * 0.9, 0.15, 0.4), v(s * 0.1, -1.0, 0.2), 0.22, 0.04)
            }
            4 -> { // swept-back blades
                repeat(10) {
                    val lat = rand(0.1, 0.8)
                    val lon = rand(110.0, 250.0) * deg
                    val a = dirFrom(lat, lon)
                    lock(a, v(a.x * 0.45, 0.2 + lat * 0.2, -1.0), rand(0.34, 0.46), 0.06, bend = v(0.0, -0.15, 0.0), flat = 0.4)
                }
                for (s in listOf(1.0, -1.0)) lock(v(s * 0.7, 0.5, 0.5), v(s * 0.5, 0.25, -1.0), 0.3, 0.05, flat = 0.4)
                lock(v(0.2, 0.6, 0.75), v(0.4, -0.85, 0.4), 0.17, 0.045)
            }
            5 -> { // flame crest
                repeat(9) {
                    val a = dirFrom(rand(0.6, 1.3), rand(-120.0, 120.0) * deg)
                    lock(a, a + v(0.0, 1.3, -0.25), rand(0.3, 0.44), 0.07, bend = v(0.0, 0.25, -0.1))
                }
                var lon = 120.0
                while (lon <= 240.0) {
                    val a = dirFrom(0.3, lon * deg)
                    lock(a, a + v(0.0, 0.6, -0.4), 0.26, 0.065)
                    lon += 30
                }
                bangs(3, 0.13)
            }
            6 -> { // bob
                var lon = 55.0
                while (lon <= 305.0) {
                    val a = dirFrom(0.3, lon * deg)
                    lock(a, v(a.x * 0.2, -1.0, a.z * 0.2), 0.21, 0.085, bend = v(-a.x * 0.35, 0.0, -a.z * 0.35), flat = 0.45)
                    lon += 16
                }
                bangs(6, 0.14)
            }
            7 -> { // twin tails
                bangs(5, 0.14)
                for (s in listOf(1.0, -1.0)) {
                    val tie = headP + v(s * 0.15, 0.1, -0.08)
                    mb.ellipsoid(tie, v(0.04, 0.04, 0.04), Bd(B.HEAD), Slot.ACCENT, rings = 6, sides = 10)
                    mb.strand(tie, tie + v(s * 0.1, 0.02, -0.05), tie + v(s * 0.15, -0.3, -0.08), tie + v(s * 0.1, -0.62, -0.04), width = 0.075, flatten = 0.6,
                        bind = Bd(B.HEAD), slot = Slot.HAIR, segments = 8, sides = 6, ref = v(s, 0.0, 0.0))
                }
            }
            8 -> { // mohawk ridge
                for (i in 0 until 8) {
                    val ang = (-20 + i * 30.0) * deg
                    val a = v(0.0, cos(ang), -sin(ang))
                    lock(a, a + v(0.0, 0.7, 0.0), rand(0.17, 0.24), 0.05, flat = 0.25)
                }
            }
            9 -> { // shaggy
                repeat(16) {
                    val a = dirFrom(rand(0.1, 0.9), rand(-170.0, 170.0) * deg)
                    if (!(a.z > 0.55 && a.y < 0.6)) {
                        lock(a, a * 0.5 + v(rand(-0.2, 0.2), -0.85, 0.0), rand(0.17, 0.26), 0.055, bend = v(rand(-0.3, 0.3), 0.0, rand(-0.2, 0.2)))
                    }
                }
                bangs(5, 0.16, rand(-0.3, 0.3))
            }
            10 -> {} // close crop
            11 -> { // wild mane
                repeat(14) {
                    val a = dirFrom(rand(-0.1, 0.85), rand(90.0, 270.0) * deg)
                    lock(a, a + v(0.0, 0.1, -0.7), rand(0.34, 0.5), 0.08, bend = v(0.0, -0.25, -0.1))
                }
                repeat(5) {
                    val a = dirFrom(rand(0.8, 1.3), rand(-60.0, 60.0) * deg)
                    lock(a, a + v(0.0, 0.6, -0.5), rand(0.25, 0.32), 0.07)
                }
                bangs(4, 0.17, 0.15)
            }
            else -> { // 0: spiky swept-back
                for (lat in listOf(0.35, 0.75)) {
                    var lon = -150.0
                    while (lon <= 150.0) {
                        if (!(lat < 0.5 && abs(lon) < 45)) {
                            val a = dirFrom(lat, lon * deg)
                            lock(a, a * 0.6 + v(0.0, 0.55, -0.6), rand(0.24, 0.32), 0.065, bend = v(0.0, 0.3, -0.2))
                        }
                        lon += 30
                    }
                }
                lock(v(0.0, 1.0, 0.0), v(0.0, 1.0, -0.3), 0.3, 0.07, bend = v(0.0, 0.1, -0.3))
                bangs(3, 0.15)
            }
        }
    }
}
