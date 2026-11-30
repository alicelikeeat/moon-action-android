package moon.action.game.scene

import moon.action.game.math.Color4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class EmitterShape { POINT, SPHERE_SURFACE, SPHERE_VOLUME, CYLINDER_SURFACE, CYLINDER_VOLUME, BOX_VOLUME }

/** Keyframed ramp over a particle's life (0…1). */
class Ramp<T>(val values: List<T>, times: List<Double>? = null, private val mix: (T, T, Double) -> T) {
    private val times = times ?: values.indices.map { if (values.size <= 1) 0.0 else it.toDouble() / (values.size - 1) }

    fun at(t: Double): T {
        if (values.size == 1 || t <= times.first()) return values.first()
        if (t >= times.last()) return values.last()
        var i = 1
        while (i < times.size && times[i] < t) i++
        val t0 = times[i - 1]; val t1 = times[i]
        return mix(values[i - 1], values[i], (t - t0) / max(1e-6, t1 - t0))
    }

    companion object {
        fun numbers(vararg v: Double, times: List<Double>? = null) = Ramp(v.toList(), times) { a, b, t -> a + (b - a) * t }
        fun colors(vararg c: Color4, times: List<Double>? = null) = Ramp(c.toList(), times) { a, b, t -> a.mix(b, t) }
    }
}

/**
 * CPU particle system modelled on SCNParticleSystem: emission rate / duration, life, velocity with spread, damping,
 * acceleration, emitter shapes, colour / opacity / size ramps, stretch along velocity, additive or alpha blending.
 * Particles live in world space (they stay behind when the emitter moves).
 */
class ParticleSystem(
    val tex: Tex = Tex.SPARK,
    var birthRate: Double = 0.0,
    /** seconds of emission; ≤ 0 = forever */
    val emissionDuration: Double = 0.0,
    val life: Double = 0.5,
    val lifeVariation: Double = 0.0,
    val velocity: Double = 1.0,
    val velocityVariation: Double = 0.0,
    /** local emission direction (normalised); spread in degrees around it (180 = all directions) */
    val direction: Vec3 = Vec3(0.0, 1.0, 0.0),
    val spread: Double = 0.0,
    val size: Double = 0.1,
    val sizeVariation: Double = 0.0,
    val stretch: Double = 0.0,
    val additive: Boolean = true,
    val baseColor: Color4 = Color4.WHITE,
    val damping: Double = 0.0,
    val acceleration: Vec3 = Vec3.ZERO,
    val shape: EmitterShape = EmitterShape.POINT,
    /** sphere radius / cylinder radius / box half-size x */
    val shapeRadius: Double = 0.0,
    /** cylinder height / box y size */
    val shapeHeight: Double = 0.0,
    val shapeDepth: Double = 0.0,
    /** emit along the surface normal (sphere / cylinder) instead of [direction] */
    val alongNormal: Boolean = false,
    val angleVariation: Double = 0.0,
    val angularVelocityVariation: Double = 0.0,
    val colorRamp: Ramp<Color4>? = null,
    val opacityRamp: Ramp<Double>? = null,
    val sizeRamp: Ramp<Double>? = null,
    /** particles follow the emitter node instead of staying in world space */
    val local: Boolean = false,
    val maxParticles: Int = 400,
) {
    class P(pos: Vec3, vel: Vec3, val life: Double, val size: Double, var angle: Double, val spin: Double) {
        // Plain doubles: the per-frame integration allocates nothing.
        var px = pos.x; var py = pos.y; var pz = pos.z
        var vx = vel.x; var vy = vel.y; var vz = vel.z
        val pos: Vec3 get() = Vec3(px, py, pz)
        val vel: Vec3 get() = Vec3(vx, vy, vz)
        var age = 0.0
    }

    val particles = ArrayList<P>()
    private var elapsed = 0.0
    private var carry = 0.0
    private var lastOrigin: Vec3? = null
    private val rnd = Random(Random.nextInt())

    /** Frame output read by the renderer: world-space quads. */
    class Quad(val center: Vec3, val size: Double, val color: Color4, val angle: Double, val stretchDir: Vec3, val stretchLen: Double)

    val emitting: Boolean get() = birthRate > 0 && (emissionDuration <= 0 || elapsed < emissionDuration)
    val isDone: Boolean get() = !emitting && particles.isEmpty() && emissionDuration > 0

    private fun r(v: Double) = (rnd.nextDouble() * 2 - 1) * v

    private fun randomDir(axis: Vec3, spreadDeg: Double): Vec3 {
        val a = axis.normalized()
        if (spreadDeg >= 179.9) {
            val z = rnd.nextDouble() * 2 - 1
            val t = rnd.nextDouble() * 2 * PI
            val s = sqrt(1 - z * z)
            return Vec3(s * cos(t), s * sin(t), z)
        }
        val maxA = Math.toRadians(spreadDeg)
        val cosA = cos(maxA)
        val z = cosA + (1 - cosA) * rnd.nextDouble()
        val t = rnd.nextDouble() * 2 * PI
        val s = sqrt(max(0.0, 1 - z * z))
        val local = Vec3(s * cos(t), s * sin(t), z)
        return Quat.between(Vec3(0.0, 0.0, 1.0), a).act(local)
    }

    private fun spawn(origin: Vec3, rot: Quat, scale: Double) {
        var p = Vec3.ZERO
        var n = direction
        when (shape) {
            EmitterShape.POINT -> {}
            EmitterShape.SPHERE_SURFACE, EmitterShape.SPHERE_VOLUME -> {
                val d = randomDir(Vec3.UP, 180.0)
                val rr = if (shape == EmitterShape.SPHERE_VOLUME) shapeRadius * Math.cbrt(rnd.nextDouble()) else shapeRadius
                p = d * rr
                n = d
            }
            EmitterShape.CYLINDER_SURFACE, EmitterShape.CYLINDER_VOLUME -> {
                val a = rnd.nextDouble() * 2 * PI
                val rr = if (shape == EmitterShape.CYLINDER_VOLUME) shapeRadius * sqrt(rnd.nextDouble()) else shapeRadius
                p = Vec3(cos(a) * rr, (rnd.nextDouble() - 0.5) * shapeHeight, sin(a) * rr)
                n = Vec3(cos(a), 0.0, sin(a))
            }
            EmitterShape.BOX_VOLUME -> p = Vec3(r(shapeRadius), r(shapeHeight / 2), r(shapeDepth))
        }
        val dir = if (alongNormal) n else randomDir(direction, spread)
        val speed = velocity + r(velocityVariation)
        val worldP = origin + rot.act(p * scale)
        val worldV = rot.act(dir) * (speed * scale)
        particles += P(worldP, worldV, max(0.02, life + r(lifeVariation)), max(0.001, (size + r(sizeVariation)) * scale),
            r(Math.toRadians(angleVariation)), r(Math.toRadians(angularVelocityVariation)))
    }

    fun step(dt: Double, node: Node) {
        if (dt <= 0) return
        val wm = node.worldMatrix
        val origin = wm.translation
        val rot = node.worldOrientation
        val sc = Vec3(wm[0, 0], wm[1, 0], wm[2, 0]).length
        if (local) {
            val last = lastOrigin
            if (last != null) {
                val d = origin - last
                for (p in particles) { p.px += d.x; p.py += d.y; p.pz += d.z }
            }
        }
        lastOrigin = origin
        if (emitting && !node.worldHidden) {
            carry += birthRate * dt * ParticleSettings.density
            var n = carry.toInt()
            carry -= n
            n = min(n, maxParticles - particles.size)
            repeat(max(0, n)) { spawn(origin, rot, sc) }
        }
        elapsed += dt
        val damp = max(0.0, 1 - damping * dt)
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.age += dt
            if (p.age >= p.life) { it.remove(); continue }
            val ac = acceleration
            p.vx = (p.vx + ac.x * dt) * damp; p.vy = (p.vy + ac.y * dt) * damp; p.vz = (p.vz + ac.z * dt) * damp
            p.px += p.vx * dt; p.py += p.vy * dt; p.pz += p.vz * dt
            p.angle += p.spin * dt
        }
    }

    /** Reusable struct-of-arrays output for [quadsInto] (no per-particle objects). */
    class QuadBuffer {
        var count = 0
        var cx = DoubleArray(0); var cy = DoubleArray(0); var cz = DoubleArray(0)
        var size = DoubleArray(0); var angle = DoubleArray(0)
        var r = FloatArray(0); var g = FloatArray(0); var b = FloatArray(0); var a = FloatArray(0)
        var sx = DoubleArray(0); var sy = DoubleArray(0); var sz = DoubleArray(0); var slen = DoubleArray(0)
        fun ensure(n: Int) {
            if (cx.size >= n) return
            val c = maxOf(n, cx.size * 2, 16)
            cx = DoubleArray(c); cy = DoubleArray(c); cz = DoubleArray(c); size = DoubleArray(c); angle = DoubleArray(c)
            r = FloatArray(c); g = FloatArray(c); b = FloatArray(c); a = FloatArray(c)
            sx = DoubleArray(c); sy = DoubleArray(c); sz = DoubleArray(c); slen = DoubleArray(c)
        }
    }

    /** Fill [out] with the current quads (ramps applied, colours in sRGB 0…1), at most [max]. Allocation-free except ramps. */
    fun quadsInto(out: QuadBuffer, max: Int = Int.MAX_VALUE) {
        val n = minOf(max, particles.size)
        out.ensure(n)
        out.count = n
        for (i in 0 until n) {
            val p = particles[i]
            val t = p.age / p.life
            val c0 = colorRamp?.at(t)
            val cr = (c0?.r ?: 1.0) * baseColor.r; val cg = (c0?.g ?: 1.0) * baseColor.g; val cb = (c0?.b ?: 1.0) * baseColor.b
            val op = opacityRamp?.at(t) ?: 1.0
            out.cx[i] = p.px; out.cy[i] = p.py; out.cz[i] = p.pz
            out.size[i] = p.size * (sizeRamp?.at(t) ?: 1.0)
            out.angle[i] = p.angle
            out.r[i] = cr.toFloat(); out.g[i] = cg.toFloat(); out.b[i] = cb.toFloat()
            out.a[i] = ((c0?.a ?: 1.0) * baseColor.a * op).toFloat()
            val speed = sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz)
            if (speed > 1e-4) { out.sx[i] = p.vx / speed; out.sy[i] = p.vy / speed; out.sz[i] = p.vz / speed } else { out.sx[i] = 0.0; out.sy[i] = 1.0; out.sz[i] = 0.0 }
            out.slen[i] = speed * stretch
        }
    }

    /** Current quads with ramps applied. */
    fun quads(): List<Quad> = particles.map { p ->
        val t = p.age / p.life
        val c0 = colorRamp?.at(t) ?: Color4.WHITE
        val base = Color4(c0.r * baseColor.r, c0.g * baseColor.g, c0.b * baseColor.b, c0.a * baseColor.a)
        val op = opacityRamp?.at(t) ?: 1.0
        val sz = p.size * (sizeRamp?.at(t) ?: 1.0)
        val speed = p.vel.length
        Quad(p.pos, sz, base.copy(a = base.a * op), p.angle, if (speed > 1e-4) p.vel / speed else Vec3.UP, speed * stretch)
    }

}

/** Player setting: particle effects on / off (sparks, smoke, dust, auras, embers). */
object ParticleSettings {
    @Volatile var enabled = true
    /** Emission multiplier (0…1) lowered automatically on devices that can't hold the frame rate. */
    @Volatile var density = 1.0
    var onChange: (() -> Unit)? = null
}
