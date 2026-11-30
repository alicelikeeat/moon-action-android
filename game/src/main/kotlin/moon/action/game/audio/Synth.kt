package moon.action.game.audio

import moon.action.game.anim.SFX
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** All sound effects are synthesized at launch — no audio assets ship with the game (same recipes as iOS). */
object Synth {
    const val RATE = 22050
    private val rnd = Random(9)

    fun volume(s: SFX): Double = when (s) {
        SFX.UI, SFX.CARD -> 0.35
        SFX.WHOOSH -> 0.28
        SFX.CHARGE -> 0.3
        SFX.BEAM, SFX.ULTIMATE, SFX.EXPLODE -> 0.55
        else -> 0.45
    }

    private fun gen(dur: Double, f: (Double, Double) -> Double): FloatArray {
        val n = (dur * RATE).toInt()
        return FloatArray(n) { i -> val t = i.toDouble() / RATE; f(t, t / dur).toFloat() }
    }

    private fun noise() = rnd.nextDouble() * 2 - 1
    private fun chirp(t: Double, f0: Double, f1: Double, dur: Double) = sin(2 * PI * (f0 * t + (f1 - f0) * t * t / (2 * dur)))

    /** Mono float samples in −1…1 at [RATE], volume applied. */
    fun samples(s: SFX): FloatArray {
        val raw = when (s) {
            SFX.HIT -> gen(0.12) { t, p -> (noise() * 0.55 + chirp(t, 220.0, 90.0, 0.12) * 0.7) * (1 - p).pow(3) }
            SFX.HEAVY -> gen(0.3) { t, p -> (noise() * 0.6 + chirp(t, 160.0, 45.0, 0.3) * 0.9) * (1 - p).pow(2.2) }
            SFX.BLAST -> gen(0.3) { t, p -> (chirp(t, 900.0, 180.0, 0.3) * 0.55 + noise() * 0.3) * (1 - p).pow(1.6) }
            SFX.BEAM -> gen(1.1) { t, p ->
                val env = min(1.0, p * 12) * (1 - p).pow(0.8)
                (noise() * 0.45 + sin(2 * PI * 110 * t) * 0.4 + sin(2 * PI * 223 * t) * 0.2) * env
            }
            SFX.DODGE -> gen(0.18) { t, p -> noise() * 0.5 * sin(PI * p) + chirp(t, 300.0, 1400.0, 0.18) * 0.15 * (1 - p) }
            SFX.CARD -> gen(0.05) { t, p -> sin(2 * PI * 1300 * t) * (1 - p).pow(2) * 0.6 }
            SFX.UI -> gen(0.08) { t, p -> sin(2 * PI * 880 * t) * (1 - p).pow(2) * 0.6 }
            SFX.KO -> gen(0.8) { t, p -> (chirp(t, 400.0, 60.0, 0.8) * 0.6 + noise() * 0.3) * (1 - p).pow(1.5) }
            SFX.CHARGE -> gen(0.5) { t, p -> (chirp(t, 120.0, 520.0, 0.5) * 0.4 + noise() * 0.15) * sin(PI * p) }
            SFX.EXPLODE -> gen(0.9) { t, p -> (noise() * 0.8 + sin(2 * PI * 55 * t) * 0.6) * (1 - p).pow(2) }
            SFX.WHOOSH -> gen(0.16) { t, p -> noise() * 0.5 * sin(PI * p) * (0.6 + 0.4 * sin(2 * PI * (300 + 900 * p) * t)) }
            SFX.CRACK -> gen(0.09) { t, p -> (noise() * 0.8 + sin(2 * PI * 1800 * t) * 0.3) * (1 - p).pow(5) }
            SFX.THUD -> gen(0.22) { t, p -> (sin(2 * PI * (90 - 40 * p) * t) * 1.0 + noise() * 0.25) * (1 - p).pow(2.5) }
            SFX.SLAP -> gen(0.1) { t, p -> (noise() * 0.7 + chirp(t, 600.0, 250.0, 0.1) * 0.4) * (1 - p).pow(3.5) }
            SFX.ZAP -> gen(0.25) { t, p -> (sin(2 * PI * 1400 * t) * (if (sin(2 * PI * 60 * t) > 0) 0.5 else -0.5) + noise() * 0.2) * (1 - p).pow(1.8) }
            SFX.BOOM -> gen(0.45) { t, p -> (chirp(t, 260.0, 50.0, 0.45) * 0.8 + noise() * 0.45) * (1 - p).pow(1.4) }
            SFX.ULTIMATE -> gen(1.0) { t, p ->
                (sin(2 * PI * 220 * t) * 0.3 + sin(2 * PI * 330 * t) * 0.25 + sin(2 * PI * 440 * t) * 0.2) * min(1.0, p * 6) * (1 - p).pow(1.2)
            }
        }
        val v = volume(s).toFloat()
        for (i in raw.indices) raw[i] = raw[i].coerceIn(-1f, 1f) * v
        return raw
    }

    /** 16-bit PCM little-endian WAV bytes (for players that want files). */
    fun wav(samples: FloatArray): ByteArray {
        val dataSize = samples.size * 2
        val out = java.io.ByteArrayOutputStream(44 + dataSize)
        fun u32(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF); out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF) }
        fun u16(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
        out.write("RIFF".toByteArray()); u32(36 + dataSize); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); u32(16); u16(1); u16(1); u32(RATE); u32(RATE * 2); u16(2); u16(16)
        out.write("data".toByteArray()); u32(dataSize)
        for (x in samples) u16((x.coerceIn(-1f, 1f) * 32000).toInt())
        return out.toByteArray()
    }
}

/** Sound / haptics sink implemented by the app (no-op in tests). */
interface Feedback {
    fun sound(s: SFX, pitch: Double = 1.0) {}
    /** light / medium / heavy / rigid / select / success */
    fun haptic(kind: Haptic, intensity: Double = 1.0) {}
    fun chargeHaptic(on: Boolean) {}
    val hapticsEnabled: Boolean get() = true

    enum class Haptic { LIGHT, MEDIUM, HEAVY, RIGID, SELECT, SUCCESS }

    companion object {
        val NONE = object : Feedback {}
    }
}
