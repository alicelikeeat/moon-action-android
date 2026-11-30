package moon.action.app.ui

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moon.action.app.data.Store
import moon.action.core.FighterRoster
import moon.action.core.SplitMix64
import moon.action.core.UserSaveData
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.anim.FightStyle
import moon.action.game.anim.ViewerMoves
import moon.action.game.audio.Feedback
import moon.action.game.battle.BackdropScene
import moon.action.game.battle.ViewerScene
import kotlin.math.hypot

@Composable
fun ResultScreen(app: AppState, r: Route.Result) {
    val backdrop = remember { BackdropScene(0) }
    val stageBefore = remember { Store.save.stage }
    val rewards: UserSaveData.Rewards = remember(r) {
        var out: UserSaveData.Rewards? = null
        Store.edit { out = reward(r.won, SplitMix64(System.nanoTime())) }
        if (r.won) app.feedback.haptic(Feedback.Haptic.SUCCESS)
        out!!
    }
    DisposableEffect(backdrop) {
        Store.save.team.firstOrNull()?.let { FighterRoster.byID(it) }?.let { backdrop.show(CoreVisuals.visual(it), CoreVisuals.modelKey(it)) }
        app.show(stageOf(backdrop.scene) { backdrop.update(it) })
        onDispose { }
    }
    Box(Modifier.fillMaxSize().background(Color(0x59000000)).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).glass(28.dp, strong = true).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedText(if (r.won) Lang.s("result.victory") else Lang.s("result.defeat"), 34.sp, if (r.won) UI.accent else UI.hpEnemy)
            if (r.legendary) OutlinedText("LEGENDARY FINISH", 18.sp, UI.accent)
            Text(Lang.f("home.stage", stageBefore) + if (r.won) "  ✓" else "", color = Color.White, fontSize = 14.sp)
            Text(Lang.t("造成伤害 ", "Damage dealt ") + java.text.NumberFormat.getIntegerInstance().format(r.damage), color = UI.text2, fontSize = 13.sp)
            Column(Modifier.fillMaxWidth().glass(16.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Lang.t("奖励", "Rewards"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("📘 ${Lang.t("经验书", "EXP books")} +${rewards.books}", color = Color(0xFF7FC8FF), fontSize = 13.sp)
                Text("✦ ${Lang.t("星魂", "Star souls")} +${rewards.souls}", color = UI.accent, fontSize = 13.sp)
                if (rewards.stones > 0) Text("◆ ${Lang.t("重铸石", "Reforge stones")} +${rewards.stones}", color = Color(0xFFC49BFF), fontSize = 13.sp)
                rewards.item?.let { item -> item.template?.let { Text("🎁 " + (if (Lang.zh) it.nameZH else it.nameEN) + " · ${item.grade.label}", color = Color.White, fontSize = 13.sp) } }
            }
            GlassButton(Lang.s("result.continue"), Modifier.fillMaxWidth(), primary = true) { app.go(Route.Hub(0)) }
            GlassButton(Lang.t("再战一场", "Battle again"), Modifier.fillMaxWidth()) { app.go(Route.Battle()) }
        }
    }
}

/** Model gallery: orbit / pinch / pan, every move grouped by category, framing, turntable, demo loop, aura, model import. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@SuppressLint("ClickableViewAccessibility")
@Composable
fun ViewerScreen(app: AppState, focus: String?) {
    val ids = remember { FighterRoster.everyone.map { it.id } + moon.action.game.VisualRoster.all.map { "visual:" + it.id } }
    var index by remember { mutableIntStateOf(maxOf(0, ids.indexOf(focus ?: ""))) }
    val viewer = remember { ViewerScene(app.feedback) }
    var touching by remember { mutableStateOf(false) }
    @Suppress("UNUSED_VARIABLE") val v = Store.version.intValue
    val id = ids[index]
    val visual = if (id.startsWith("visual:")) moon.action.game.VisualRoster.byID(id.removePrefix("visual:")) else CoreVisuals.visual(FighterRoster.byID(id)!!)
    val key = if (id.startsWith("visual:")) id.removePrefix("visual:") else CoreVisuals.modelKey(FighterRoster.byID(id)!!)
    LaunchedEffect(index, Store.version.intValue) { viewer.load(visual, key) }
    DisposableEffect(viewer) {
        app.show(stageOf(viewer.scene) { viewer.update(it, touching) })
        onDispose { }
    }
    // Status text (current move, model load state) only needs ~4 updates a second, not a recomposition per frame.
    val slowTick by remember { androidx.compose.runtime.derivedStateOf { app.frame.longValue / 15 } }
    @Suppress("UNUSED_VARIABLE") val tick = slowTick
    val density = LocalDensity.current.density
    var category by remember { mutableStateOf(ViewerMoves.categories[0].id) }
    var last by remember { mutableStateOf<String?>(null) }
    var lastX by remember { mutableStateOf(0f) }
    var lastY by remember { mutableStateOf(0f) }
    var pinch by remember { mutableStateOf(0f) }
    var midY by remember { mutableStateOf(0f) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().pointerInteropFilter { ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { touching = true; lastX = ev.x; lastY = ev.y }
                MotionEvent.ACTION_POINTER_DOWN -> if (ev.pointerCount >= 2) {
                    pinch = hypot(ev.getX(0) - ev.getX(1), ev.getY(0) - ev.getY(1)); midY = (ev.getY(0) + ev.getY(1)) / 2
                }
                MotionEvent.ACTION_MOVE -> if (ev.pointerCount >= 2) {
                    val span = hypot(ev.getX(0) - ev.getX(1), ev.getY(0) - ev.getY(1)).coerceAtLeast(10f)
                    val my = (ev.getY(0) + ev.getY(1)) / 2
                    if (pinch > 0) viewer.zoom((span / pinch).toDouble(), ((my - midY) / density).toDouble())
                    pinch = span; midY = my
                } else {
                    viewer.orbit(((ev.x - lastX) / density).toDouble(), ((ev.y - lastY) / density).toDouble())
                    lastX = ev.x; lastY = ev.y
                }
                MotionEvent.ACTION_POINTER_UP -> { pinch = 0f; val k = if (ev.actionIndex == 0) 1 else 0; lastX = ev.getX(k); lastY = ev.getY(k) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { touching = false; pinch = 0f }
            }
            true
        })
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).glass(14.dp).clickable { app.go(Route.Home) }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.ArrowBack, null, tint = Color.White) }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(40.dp).glass(14.dp).clickable { index = (index - 1 + ids.size) % ids.size }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.ChevronLeft, null, tint = Color.White)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (Lang.zh) visual.nameZH else visual.nameEN, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    val m = viewer.model
                    val info = (if (Lang.zh) visual.titleZH else visual.titleEN) + " · " + FightStyle.of(visual).let { if (Lang.zh) it.nameZH else it.nameEN } + " · " +
                        (if (m?.isImported == true) Lang.f("viewer.bones", m.importedBones ?: 0) else Lang.s("viewer.procedural"))
                    Text(info, color = UI.text2, fontSize = 10.sp, maxLines = 1)
                }
                Box(Modifier.size(40.dp).glass(14.dp).clickable { index = (index + 1) % ids.size }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(Lang.s("viewer.full"), false, { viewer.frame(ViewerScene.Framing.FULL) })
                Chip(Lang.s("viewer.upper"), false, { viewer.frame(ViewerScene.Framing.UPPER) })
                Chip(Lang.s("viewer.face"), false, { viewer.frame(ViewerScene.Framing.FACE) })
                Chip(Lang.s("viewer.turn"), viewer.turntable, { viewer.turntable = !viewer.turntable })
                Chip(Lang.s("viewer.loop"), viewer.looping, { viewer.looping = !viewer.looping })
                Chip(Lang.s("viewer.aura"), viewer.auraOn, { viewer.setAura(!viewer.auraOn) })
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth().glass(26.dp).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in ViewerMoves.categories) Chip(if (Lang.zh) c.zh else c.en, category == c.id, { category = c.id; app.feedback.haptic(Feedback.Haptic.SELECT) })
                }
                val moves = ViewerMoves.categories.first { it.id == category }.moves
                Column(Modifier.height(148.dp).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                        for (mv in moves) Box(Modifier.weight(1f).height(40.dp).glass(14.dp, tint = if (last == mv.id) UI.accent else null)
                            .clickable { last = mv.id; viewer.play(mv.id) }, contentAlignment = Alignment.Center) {
                            Text(if (Lang.zh) mv.zh else mv.en, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 14.dp)) { ModelButtons(app, key) }
            }
            Text(Lang.s("viewer.hint"), color = UI.text3, fontSize = 10.sp, modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}
