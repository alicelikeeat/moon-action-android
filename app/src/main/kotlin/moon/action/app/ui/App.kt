package moon.action.app.ui

import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import moon.action.app.audio.AppFeedback
import moon.action.app.data.Store
import moon.action.app.render.FilamentHost
import moon.action.app.render.Stage3D
import moon.action.game.scene.Scene

/** App screens (same flow as iOS: home → hub → battle → result; gallery; creator; help). */
sealed class Route {
    data object Home : Route()
    data class Hub(val tab: Int = 0) : Route()
    data class Battle(val seed: Long = System.nanoTime()) : Route()
    data class Result(val won: Boolean, val legendary: Boolean, val damage: Int) : Route()
    data class Viewer(val focus: String? = null) : Route()
}

/** Global UI helpers: the 3D host, feedback and a frame clock that drives per-frame recomposition. */
class AppState(val host: FilamentHost, val feedback: AppFeedback) {
    var route by mutableStateOf<Route>(Route.Home)
    /** Screenshot / demo mode (intent extra "demo"): battles auto-play. */
    var demo: String? = null
    val frame = mutableLongStateOf(0L)

    fun go(r: Route) { route = r }

    /** Make `stage` the rendered 3D content. */
    fun show(stage: Stage3D?) { host.stage = stage }
}

fun stageOf(scene: Scene, update: (Double) -> Unit) = object : Stage3D {
    override val scene = scene
    override fun update(dt: Double) = update(dt)
}

@Composable
fun MoonApp(host: FilamentHost, feedback: AppFeedback, demo: String? = null) {
    val app = remember {
        AppState(host, feedback).also {
            it.demo = demo
            it.route = when (demo) {
                "battle" -> Route.Battle(42)
                "viewer" -> Route.Viewer("sera")
                "hub" -> Route.Hub(0)
                "creator" -> Route.Hub(3)
                else -> Route.Home
            }
        }
    }
    DisposableEffect(Unit) {
        host.onFrame = { app.frame.longValue++ }
        onDispose { host.onFrame = null }
    }
    // Read the store version so language / settings changes recompose everything.
    @Suppress("UNUSED_VARIABLE") val v = Store.version.intValue
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { ctx -> SurfaceView(ctx).also { host.attach(it) } }, modifier = Modifier.fillMaxSize())
        when (val r = app.route) {
            Route.Home -> HomeScreen(app)
            is Route.Hub -> HubScreen(app, r.tab)
            is Route.Battle -> BattleScreen(app, r)
            is Route.Result -> ResultScreen(app, r)
            is Route.Viewer -> ViewerScreen(app, r.focus)
        }
    }
    BackHandler(enabled = app.route != Route.Home && app.route !is Route.Battle) {
        app.go(if (app.route is Route.Result) Route.Hub() else Route.Home)
    }
}
