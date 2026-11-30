@file:Suppress("EnumEntryName", "FunctionName")

package moon.action.game.anim

import moon.action.game.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin

/** Skeleton joints animated by the move set (same names as the iOS game). */
enum class Joint { spine, head, shoulderL, elbowL, shoulderR, elbowR, hipL, kneeL, hipR, kneeR }

typealias J = Joint
typealias Pose = Map<Joint, Vec3>

fun P(vararg e: Pair<Joint, Vec3>): Pose = mapOf(*e)
fun v(x: Number, y: Number, z: Number) = Vec3(x.toDouble(), y.toDouble(), z.toDouble())

/** Easing applied over the segment that ends at a key. */
enum class Ease {
    linear, inOut, out, inQuad,
    /** very fast start, long settle (strikes) */
    snap;

    fun f(x: Double): Double {
        val t = x.coerceIn(0.0, 1.0)
        return when (this) {
            linear -> t
            inOut -> t * t * (3 - 2 * t)
            out -> 1 - (1 - t) * (1 - t)
            inQuad -> t * t
            snap -> 1 - (1 - t).pow(4)
        }
    }
}

/** One keyframe: joint rotations (unlisted joints carry over), plus optional body offset / rotation. */
data class Key(
    val t: Double,
    val pose: Pose = emptyMap(),
    /** offset from the hover rest position (x right, y up, z forward) */
    val body: Vec3? = null,
    /** body euler (lean / spin / tumble) */
    val rot: Vec3? = null,
    val ease: Ease = Ease.out,
)

/** A move: anticipation → strike (impact) → hold → automatic blend back to the guard stance. */
data class Clip(
    val name: String,
    val keys: List<Key>,
    /** time of the hit / release frame */
    val impact: Double = 0.0,
    /** stay on the last key until another clip plays */
    val hold: Boolean = false,
    val loop: Boolean = false,
    /** time to settle back into the stance afterwards */
    val blendOut: Double = 0.16,
) {
    val duration: Double get() = keys.lastOrNull()?.t ?: 0.0
}

/**
 * Plays clips on a fighter's joints + body. Driven by game time (`tick(dt)`), so hit stop and slow motion freeze /
 * slow animation exactly like the rest of the fight. Output: [cur] joint eulers, [curBody] offset, [curRot] body euler.
 */
class Animator(initial: Pose = emptyMap()) {
    private class Track(val times: List<Double>, val values: List<Vec3>, val eases: List<Ease>)

    private var tracks: Map<Joint, Track> = emptyMap()
    private var bodyTrack: Track? = null
    private var rotTrack: Track? = null
    var clip: Clip? = null; private set
    private var t = 0.0
    private var idleT = 0.0
    var idling = true; private set

    /** Current values (what is on screen). */
    val cur: MutableMap<Joint, Vec3> = Joint.entries.associateWith { initial[it] ?: Vec3.ZERO }.toMutableMap()
    var curBody = Vec3.ZERO; private set
    var curRot = Vec3.ZERO; private set

    var base: Pose = Poses.stance

    val playing: String? get() = if (idling) null else clip?.name
    val isHolding: Boolean get() = !idling && (clip?.hold == true || clip?.loop == true)

    /** Called once when a clip passes its impact frame (squash & stretch, sparks, etc.). */
    var onImpact: ((Clip) -> Unit)? = null
    private var impactFired = false

    /** Snap every channel to a pose (no blend). */
    fun set(pose: Pose) {
        for ((j, v) in pose) cur[j] = v
        curBody = Vec3.ZERO
        curRot = Vec3.ZERO
        idling = true
        clip = null
    }

    fun play(c0: Clip, speed: Double = 1.0) {
        var c = juice(c0)
        if (speed != 1.0) c = c.copy(keys = c.keys.map { it.copy(t = it.t / speed) }, impact = c.impact / speed, blendOut = c.blendOut / speed)
        // Automatic return to the guard stance (unless the clip holds or loops).
        if (!c.hold && !c.loop) {
            // Settle to the nearest whole turn so spins / flips never unwind on the way back.
            val lastRot = c.keys.lastOrNull { it.rot != null }?.rot ?: Vec3.ZERO
            val turn = 2 * PI
            val rest = Vec3(round(lastRot.x / turn) * turn, round(lastRot.y / turn) * turn, round(lastRot.z / turn) * turn)
            c = c.copy(keys = c.keys + Key(c.duration + c.blendOut, base, body = Vec3.ZERO, rot = rest, ease = Ease.inOut))
        }
        clip = c
        t = 0.0
        impactFired = c.impact <= 0
        idling = false
        build(c)
    }

    private fun build(c: Clip) {
        val tr = mutableMapOf<Joint, Track>()
        for (j in Joint.entries) {
            val times = mutableListOf(0.0)
            val values = mutableListOf(cur[j] ?: Vec3.ZERO)
            val eases = mutableListOf(Ease.linear)
            var last = base[j] ?: (cur[j] ?: Vec3.ZERO)
            c.keys.forEachIndexed { i, k ->
                val v = k.pose[j] ?: (if (i == 0) last else values.last())
                last = v
                times += maxOf(k.t, 1e-3)
                values += unwrapNear(v, values.last())
                eases += k.ease
            }
            tr[j] = Track(times, values, eases)
        }
        tracks = tr
        fun channel(start: Vec3, pick: (Key) -> Vec3?): Track {
            val times = mutableListOf(0.0)
            val values = mutableListOf(start)
            val eases = mutableListOf(Ease.linear)
            c.keys.forEachIndexed { i, k ->
                values += pick(k) ?: (if (i == 0) Vec3.ZERO else values.last())
                times += maxOf(k.t, 1e-3)
                eases += k.ease
            }
            return Track(times, values, eases)
        }
        bodyTrack = channel(curBody) { it.body }
        rotTrack = channel(curRot) { it.rot }
    }

    /** Keep joint rotations on the short way round when blending from the current value. */
    private fun unwrapNear(v: Vec3, ref: Vec3): Vec3 {
        val o = doubleArrayOf(v.x, v.y, v.z)
        for (i in 0..2) {
            while (o[i] - ref[i] > PI) o[i] -= 2 * PI
            while (o[i] - ref[i] < -PI) o[i] += 2 * PI
        }
        return Vec3(o[0], o[1], o[2])
    }

    private fun sample(tr: Track, time: Double): Vec3 {
        val lastT = tr.times.lastOrNull() ?: return Vec3.ZERO
        if (time >= lastT) return tr.values.last()
        var i = 1
        while (i < tr.times.size && tr.times[i] < time) i++
        val t0 = tr.times[i - 1]
        val t1 = tr.times[i]
        val x = (time - t0) / maxOf(1e-4, t1 - t0)
        return Vec3.mix(tr.values[i - 1], tr.values[i], tr.eases[i].f(x))
    }

    fun tick(dt: Double) {
        if (dt <= 0) return
        val c = clip
        if (idling) {
            idleT += dt
            idle(dt)
        } else if (c != null) {
            t += dt
            val total = c.keys.lastOrNull()?.t ?: 0.0
            // Loops cycle between their first and last key (the blend-in from the previous pose plays once).
            if (c.loop && t > total) {
                val first = c.keys.firstOrNull()?.t ?: 0.0
                t = first + (t - total) % maxOf(total - first, 0.01)
            }
            if (!impactFired && t >= c.impact) {
                impactFired = true
                onImpact?.invoke(c)
            }
            for ((j, tr) in tracks) cur[j] = sample(tr, t)
            bodyTrack?.let { curBody = sample(it, t) }
            rotTrack?.let { curRot = sample(it, t) }
            if (!c.hold && !c.loop && t >= total) {
                // Normalise spins (e.g. a 360° kick) so the next blend does not unwind them.
                curRot = curRot.map { Math.IEEEremainder(it, 2 * PI) }
                idling = true
                idleT = 0.0
            }
        }
    }

    /** Guard stance with breathing and a light bounce (fighting-game idle). */
    private fun idle(dt: Double) {
        val k = min(1.0, dt * 10)
        val s = sin(idleT * 2.4)
        for (j in Joint.entries) {
            var target = base[j] ?: Vec3.ZERO
            when (j) {
                Joint.spine -> target = target.copy(x = target.x + 0.03 * s)
                Joint.shoulderL, Joint.shoulderR -> target = target.copy(x = target.x + 0.04 * s)
                Joint.kneeL, Joint.kneeR -> target = target.copy(x = target.x + 0.05 * (s + 1))
                else -> {}
            }
            cur[j] = Vec3.mix(cur[j] ?: target, target, k)
        }
        curBody = Vec3.mix(curBody, Vec3(0.0, 0.03 * s - 0.02, 0.0), k)
        curRot = Vec3.mix(curRot, Vec3.ZERO, k)
    }

    companion object {
        /**
         * Fighting-game polish applied to every move automatically: attacks get deeper anticipation, an overshoot on the
         * impact frame that settles into the authored hold, and a slightly longer follow-through; hit reactions get a
         * bigger first snap and a body shove away from the hit.
         */
        fun juice(c0: Clip): Clip {
            val base = Poses.stance
            fun amp(pose: Pose, k: Double): Pose = pose.mapValues { (j, v) ->
                val b = base[j] ?: Vec3.ZERO
                val a = b + (v - b) * k
                when (j) {
                    Joint.elbowL, Joint.elbowR -> a.copy(x = a.x.coerceIn(-2.6, 0.0))
                    Joint.kneeL, Joint.kneeR -> a.copy(x = a.x.coerceIn(0.0, 2.6))
                    else -> a.map { it.coerceIn(-3.1, 3.1) }
                }
            }
            val keys = c0.keys.toMutableList()
            var blendOut = c0.blendOut
            val reaction = c0.name.startsWith("hit") || c0.name == "launched" || c0.name == "trip" || c0.name == "slam"
            val iImpact = keys.indexOfFirst { abs(it.t - c0.impact) < 1e-6 }
            if (c0.impact > 0 && !c0.loop && !c0.hold && iImpact >= 0) {
                // Anticipation: every key before impact winds up further and sinks / pulls back a touch.
                for (i in 0 until iImpact) {
                    val b = keys[i].body ?: Vec3.ZERO
                    keys[i] = keys[i].copy(pose = amp(keys[i].pose, 1.3), body = b + Vec3(0.0, -0.035, -0.04))
                }
                // Impact overshoot: push past the authored pose and lunge, then let the next key settle back.
                val k = keys[iImpact]
                keys[iImpact] = k.copy(pose = amp(k.pose, 1.18), body = (k.body ?: Vec3.ZERO) + Vec3(0.0, -0.02, 0.07))
                if (iImpact + 1 == keys.size) keys += k.copy(t = k.t + 0.07, ease = Ease.out)
                blendOut += 0.04
            } else if (reaction && keys.isNotEmpty()) {
                val k = keys[0]
                keys[0] = k.copy(pose = amp(k.pose, 1.3), body = (k.body ?: Vec3.ZERO) + Vec3(0.0, -0.02, -0.12), ease = Ease.snap)
            }
            return c0.copy(keys = keys, blendOut = blendOut)
        }
    }
}
