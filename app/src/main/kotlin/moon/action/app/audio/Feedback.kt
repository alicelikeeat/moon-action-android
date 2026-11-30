package moon.action.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import moon.action.app.data.Store
import moon.action.game.anim.SFX
import moon.action.game.audio.Feedback
import moon.action.game.audio.Synth
import java.io.File

/** Synthesized SFX (written once as WAV, played through SoundPool with per-card pitch) + vibration haptics. */
class AppFeedback(context: Context) : Feedback {
    private val pool = SoundPool.Builder().setMaxStreams(10)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = HashMap<SFX, Int>()
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    private var charging = false

    init {
        val dir = File(context.cacheDir, "sfx").also { it.mkdirs() }
        Thread {
            for (s in SFX.entries) {
                val f = File(dir, "${s.name.lowercase()}.wav")
                if (!f.exists()) f.writeBytes(Synth.wav(Synth.samples(s)))
                ids[s] = pool.load(f.path, 1)
            }
        }.start()
    }

    override fun sound(s: SFX, pitch: Double) {
        if (!Store.soundOn) return
        val id = ids[s] ?: return
        pool.play(id, 1f, 1f, 1, 0, pitch.toFloat().coerceIn(0.5f, 2f))
    }

    override val hapticsEnabled: Boolean get() = Store.hapticsOn

    override fun haptic(kind: Feedback.Haptic, intensity: Double) {
        if (!Store.hapticsOn) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val (ms, amp) = when (kind) {
            Feedback.Haptic.LIGHT -> 12L to 70
            Feedback.Haptic.SELECT -> 8L to 50
            Feedback.Haptic.MEDIUM -> 20L to 130
            Feedback.Haptic.RIGID -> 16L to 180
            Feedback.Haptic.HEAVY -> 34L to 230
            Feedback.Haptic.SUCCESS -> 40L to 160
        }
        try {
            v.vibrate(VibrationEffect.createOneShot(ms, (amp * intensity).toInt().coerceIn(1, 255)))
        } catch (_: Exception) {}
    }

    override fun chargeHaptic(on: Boolean) {
        if (on == charging) return
        charging = on
        val v = vibrator ?: return
        if (!Store.hapticsOn || !v.hasVibrator()) { v.cancel(); return }
        try {
            if (on) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 30, 50), intArrayOf(0, 60, 0), 1)) else v.cancel()
        } catch (_: Exception) {}
    }

    fun release() = pool.release()
}
