package moon.action.game.battle

import moon.action.game.math.Vec3
import moon.action.game.scene.Camera
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Player-adjustable battle camera: multipliers / offsets on top of the default rig ("Reset" restores the tuned framing). */
object CameraSettings {
    var distance = 1.0
    var height = 1.0
    var side = 0.0
    var fov = 48.0
    var shake = true
    /** Called after any change (the app persists the values). */
    var onChange: (() -> Unit)? = null

    data class Preset(val id: String, val zh: String, val en: String, val distance: Double, val height: Double, val side: Double, val fov: Double)

    val presets = listOf(
        Preset("default", "默认", "Default", 1.0, 1.0, 0.0, 48.0),
        Preset("close", "近景", "Close", 0.7, 0.8, 0.0, 50.0),
        Preset("far", "远景", "Wide", 1.35, 1.2, 0.0, 50.0),
        Preset("shoulder", "越肩", "Shoulder", 0.6, 0.6, 1.0, 52.0),
        Preset("top", "俯视", "High", 1.0, 1.6, 0.0, 48.0),
    )

    fun apply(p: Preset) {
        distance = p.distance; height = p.height; side = p.side; fov = p.fov
        onChange?.invoke()
    }

    fun reset() = apply(presets[0])
}

/**
 * Dynamic battle camera: a fixed spring-damped over-the-shoulder rig (DBL style), dash FOV nudge, special / ultimate
 * side-on close-up, clash orbit, rush wide shot, shake and impact kick. Everything is smoothed with a critically damped
 * spring; there are no hard cuts.
 */
class BattleCameraController {
    data class Context(
        val player: Vec3,
        val enemy: Vec3,
        val gap: Double,
        /** 0…1: player is comboing / player is being comboed. */
        val comboW: Double,
        val guardW: Double,
        /** Side doing a special / ultimate startup (close-up), if any. */
        val closeUpSide: Int?,
        val closeUpChest: Vec3,
        val now: Double,
        /** Player model scale (look height): bigger fighters push the camera back. */
        val playerScale: Double = 1.0,
        /** Strike clash in progress: point where the fists meet (low side-on orbit). */
        val clashCenter: Vec3? = null,
        /** Rising Rush in progress (wide side shot of the exchange). */
        val rush: Boolean = false,
    )

    var pos = Vec3(0.0, 3.0, -9.0); private set
    var look = Vec3(0.0, 1.2, 0.0); private set
    var fov = 48.0; private set
    private var velPos = Vec3.ZERO
    private var velLook = Vec3.ZERO
    private var velFov = 0.0

    var shake = 0.0
    private var shakeT = 0.0
    var kick = Vec3.ZERO

    private var dashUntil = 0.0
    private var closeUpStart = -1.0
    private var lastNow = 0.0

    object FOV {
        const val neutral = 48.0
        const val dash = 56.0
        const val vanish = 50.0
        const val closeUp = 38.0
    }

    val isDashing: Boolean get() = lastNow < dashUntil

    /** Forward dash / strike rush: wider FOV for speed. */
    fun dashPulse(now: Double, duration: Double) { dashUntil = max(dashUntil, now + duration + 0.12) }

    fun snap(c: Context) {
        val t = target(c)
        pos = t.first; look = t.second; fov = t.third
        velPos = Vec3.ZERO; velLook = Vec3.ZERO; velFov = 0.0
    }

    /** Advance and write to the camera. */
    fun update(c: Context, dt: Double, cam: Camera) {
        lastNow = c.now
        val t = target(c)
        val stiff = if (c.closeUpSide != null) 8.0 else 4.5
        spring(pos, velPos, t.first, stiff, dt).let { pos = it.first; velPos = it.second }
        spring(look, velLook, t.second, stiff * 1.2, dt).let { look = it.first; velLook = it.second }
        spring(Vec3(fov, 0.0, 0.0), Vec3(velFov, 0.0, 0.0), Vec3(t.third, 0.0, 0.0), 8.0, dt).let { fov = it.first.x; velFov = it.second.x }
        var p = pos + kick
        kick = kick * max(0.0, 1 - dt * 12)
        // Shake: smooth low-frequency wobble, capped and quickly damped.
        shake = if (CameraSettings.shake) min(shake, 0.12) else 0.0
        shakeT += dt
        if (shake > 0.001) {
            val k = shakeT * 38
            p = p + Vec3(sin(k) * 0.8, sin(k * 1.31 + 1.7), sin(k * 0.77 + 0.4) * 0.5) * shake
            shake *= max(0.0, 1 - dt * 12)
        }
        cam.lookAt(p, look)
        cam.fov = fov
    }

    private fun target(c: Context): Triple<Vec3, Vec3, Double> {
        val p = c.player; val e = c.enemy
        // Fixed rig axis: the arena's z axis (player side → enemy side).
        val f = Vec3(0.0, 0.0, 1.0)
        val right = Vec3(-1.0, 0.0, 0.0)
        c.clashCenter?.let { cc ->
            val a = c.now * 0.35
            val dir = Vec3(cos(a) * 0.95 + 0.05, 0.0, sin(a) * 0.3).normalized()
            return Triple(cc + dir * 5.2 + Vec3(0.0, 0.6, 0.0), cc + Vec3(0.0, -0.1, 0.0), 44.0)
        }
        if (c.rush) {
            val mid = (p + e) / 2.0
            return Triple(mid + Vec3(4.6, 2.0, -0.6), mid + Vec3(0.0, 1.2, 0.0), 55.0)
        }
        c.closeUpSide?.let { s ->
            if (closeUpStart < 0) closeUpStart = c.now
            val a = if (s == 0) p else e
            val fw = if (s == 0) f else -f
            val side = if (s == 0) right else -right
            // Side-on (70° → 85° off the facing axis): neither fighter can stand between the lens and the attacker.
            val orbit = PI * 70 / 180 + min(1.0, (c.now - closeUpStart) / 0.9) * (PI / 12)
            val dir = fw * cos(orbit) + side * sin(orbit)
            return Triple(a + dir * 3.0 + Vec3(0.0, 0.9, 0.0), c.closeUpChest + fw * 0.4 + Vec3(0.0, 0.2, 0.0), FOV.closeUp)
        }
        closeUpStart = -1.0
        // Rig: pulled well back and above, looking down, so the whole player stands at screen centre above the cards.
        val drift = Vec3((p.x + e.x) * 0.25, 0.0, 0.0)
        val k = max(1.0, c.playerScale)
        val guardPull = c.guardW * (1 - c.comboW)
        val back = (7.2 - c.comboW * 0.6 + guardPull * 0.6) * k * CameraSettings.distance
        val shift = -right * CameraSettings.side
        var position = Vec3(0.0, 3.2 * k * CameraSettings.height, p.z - back) + drift + right * (0.8 * k) + shift
        val lookAt = Vec3(0.0, -0.2, p.z + 1.8) + drift - right * 0.2 + shift
        var fov = CameraSettings.fov
        if (isDashing) fov += 4
        position = position + Vec3(0.0, guardPull * 0.2, 0.0)
        return Triple(position, lookAt, fov)
    }

    companion object {
        /** Critically damped spring (no overshoot). Returns (position, velocity). */
        fun spring(x: Vec3, v: Vec3, target: Vec3, omega: Double, dt: Double): Pair<Vec3, Vec3> {
            val f = 1 + 2 * dt * omega
            val oo = omega * omega
            val hoo = dt * oo
            val det = 1 / (f + dt * hoo)
            val nx = (x * f + v * dt + target * (dt * hoo)) * det
            val nv = (v + (target - x) * hoo) * det
            return nx to nv
        }
    }
}

/**
 * Pure gesture state machine for the battle arena: a drag commits once it crosses 30 dp (dominant axis picks ←/→ evade,
 * ↑ dash, ↓ step back); a touch held 0.22 s within 22 dp becomes a charge; a true tap is a basic attack.
 */
class ArenaGesture {
    sealed class Action {
        data class Evade(val lateral: Double) : Action()
        data object Dash : Action()
        data object StepBack : Action()
        data object Basic : Action()
        data object ChargeStart : Action()
        data object ChargeEnd : Action()
    }

    companion object {
        const val swipeThreshold = 30.0
        const val chargeSlop = 22.0
        const val chargeDelay = 0.22

        private fun swipe(dx: Double, dy: Double): Action =
            if (kotlin.math.abs(dx) >= kotlin.math.abs(dy)) Action.Evade(if (dx > 0) 1.0 else -1.0) else if (dy < 0) Action.Dash else Action.StepBack
    }

    private class Track(val sx: Double, val sy: Double, val time: Double) {
        var committed = false
        var charging = false
    }

    private val tracks = HashMap<Long, Track>()
    val activeCount: Int get() = tracks.size
    val isCharging: Boolean get() = tracks.values.any { it.charging }

    fun began(id: Long, x: Double, y: Double, time: Double) { tracks[id] = Track(x, y, time) }

    fun moved(id: Long, x: Double, y: Double): Action? {
        val t = tracks[id] ?: return null
        if (t.committed || t.charging) return null
        val dx = x - t.sx; val dy = y - t.sy
        if (hypot(dx, dy) < swipeThreshold) return null
        t.committed = true
        return swipe(dx, dy)
    }

    /** Polled every frame: promotes a still touch to a charge. */
    fun tick(time: Double, location: (Long) -> Pair<Double, Double>?): Action? {
        if (isCharging) return null
        for ((id, t) in tracks) {
            if (t.committed || t.charging || time - t.time < chargeDelay) continue
            val p = location(id) ?: continue
            if (hypot(p.first - t.sx, p.second - t.sy) < chargeSlop) {
                t.charging = true
                return Action.ChargeStart
            }
        }
        return null
    }

    fun ended(id: Long, x: Double, y: Double): Action? {
        val t = tracks.remove(id) ?: return null
        if (t.charging) return Action.ChargeEnd
        if (t.committed) return null
        val dx = x - t.sx; val dy = y - t.sy
        if (hypot(dx, dy) >= swipeThreshold) return swipe(dx, dy)
        return Action.Basic
    }

    fun cancelled(id: Long): Action? {
        val t = tracks.remove(id) ?: return null
        return if (t.charging) Action.ChargeEnd else null
    }

    fun reset() = tracks.clear()
}
