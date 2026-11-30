package moon.action.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import moon.action.app.audio.AppFeedback
import moon.action.app.data.Store
import moon.action.app.render.FilamentHost
import moon.action.app.ui.MoonApp

class MainActivity : ComponentActivity() {
    private lateinit var host: FilamentHost
    private lateinit var feedback: AppFeedback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        Store.init(this)
        host = FilamentHost(this)
        if (intent?.getStringExtra("pp") == "off") host.postProcessing = false
        feedback = AppFeedback(this)
        setContent { MoonApp(host, feedback, intent?.getStringExtra("demo")) }
    }

    override fun onResume() {
        super.onResume()
        host.start()
    }

    override fun onPause() {
        super.onPause()
        AppEvents.onPause?.invoke()
        host.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        feedback.release()
        host.destroy()
    }
}

/** Lifecycle hooks screens can listen to (the battle pauses when the app goes to the background). */
object AppEvents {
    var onPause: (() -> Unit)? = null
}
