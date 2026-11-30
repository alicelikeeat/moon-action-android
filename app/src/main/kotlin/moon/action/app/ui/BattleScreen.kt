package moon.action.app.ui

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moon.action.app.AppEvents
import moon.action.app.data.Store
import moon.action.core.CardKind
import moon.action.core.Input
import moon.action.core.UniqueGaugeType
import moon.action.core.Zone
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.audio.Feedback
import moon.action.game.battle.BattleDirector
import moon.action.game.battle.CameraSettings
import moon.action.game.battle.HudState
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val fmt: NumberFormat = NumberFormat.getIntegerInstance()

@OptIn(ExperimentalComposeUiApi::class)
@SuppressLint("ReturnFromAwaitPointerEventScope")
@Composable
fun BattleScreen(app: AppState, route: Route.Battle) {
    val director = remember(route) {
        BattleDirector(Store.save.teamLoadouts, Store.enemyLoadouts(), Store.difficulty, route.seed, progression = true, fb = app.feedback,
            autoPlay = app.demo == "battle").also { d ->
            d.onFinish = { won, lf, dmg -> app.go(Route.Result(won, lf, dmg)) }
            d.onQuit = { app.go(Route.Home) }
        }
    }
    DisposableEffect(director) {
        app.show(stageOf(director.scene) { dt ->
            director.aspect = app.host.aspect
            director.update(dt)
        })
        AppEvents.onPause = { director.setPaused(true) }
        onDispose {
            AppEvents.onPause = null
            app.feedback.chargeHaptic(false)
        }
    }
    BackHandler { director.setPaused(!director.paused) }
    // The HUD recomposes only when its values change (checked once per frame); the animated effects live in
    // FxUnder / FxOver, the only parts that read the frame clock.
    val hudKey = remember(director) { mutableStateOf(HudKey(director.hud, director.auto, director.paused)) }
    LaunchedEffect(director) {
        while (true) {
            withFrameNanos { }
            val k = HudKey(director.hud, director.auto, director.paused)
            if (k != hudKey.value) hudKey.value = k
        }
    }
    val density = LocalDensity.current.density
    val key = hudKey.value
    val hud = key.hud
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth; val h = maxHeight
        // Gesture layer (under the HUD): swipe ↑ dash, ↓ back, ←/→ vanish, tap attack, hold charge.
        Box(Modifier.fillMaxSize().pointerInteropFilter { ev ->
            val i = ev.actionIndex
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                    director.touchBegan(ev.getPointerId(i).toLong(), ev.getX(i) / density.toDouble(), ev.getY(i) / density.toDouble())
                MotionEvent.ACTION_MOVE -> for (k in 0 until ev.pointerCount)
                    director.touchMoved(ev.getPointerId(k).toLong(), ev.getX(k) / density.toDouble(), ev.getY(k) / density.toDouble())
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                    director.touchEnded(ev.getPointerId(i).toLong(), ev.getX(i) / density.toDouble(), ev.getY(i) / density.toDouble())
                MotionEvent.ACTION_CANCEL -> for (k in 0 until ev.pointerCount) director.touchCancelled(ev.getPointerId(k).toLong())
            }
            true
        })
        FxUnder(app, director, w, h)
        // HUD
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopHud(director, hud)
            Spacer(Modifier.weight(1f))
            BottomHud(director, hud)
        }
        FxOver(app, director)
        if (hud.rushMode == HudState.RushMode.PICK || hud.rushMode == HudState.RushMode.GUESS) RushOverlay(director, hud)
        if (key.paused) PauseOverlay(app, director)
    }
}

/** What the HUD shows; compared each frame so the HUD only recomposes on change. */
private data class HudKey(val hud: HudState, val auto: Boolean, val paused: Boolean)

/** Per-frame effects under the HUD: speed lines, warning edges, popups, banners, "!" warning, combo counter, callouts. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FxUnder(app: AppState, director: BattleDirector, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp) {
    @Suppress("UNUSED_VARIABLE") val frame = app.frame.longValue
    val ov = director.overlay
    val now = director.wallTime
    // Speed lines
    if (now < ov.speedLinesUntil) SpeedLines(now)
    // Warning edges
    val warn = director.warning
    if (warn.visible) {
        val a = 0.35f + 0.35f * abs(sin(now * 18)).toFloat()
        Box(Modifier.fillMaxSize().border(9.dp, Color(0xFFFF3B30).copy(alpha = a)))
    }
    // Popups (damage numbers / status), banners
    for (p in ov.popups) {
        val age = (now - p.born).toFloat()
        val pop = if (age < 0.12f) 1.5f - 0.5f * (age / 0.12f) else 1f
        val fade = if (age < 0.27f) 1f else (1f - (age - 0.27f) / 0.5f).coerceIn(0f, 1f)
        val rise = if (age < 0.27f) 0f else (age - 0.27f) / 0.5f * 36f
        Text(p.text, color = p.color.compose(), fontSize = (p.size * 1.25).sp, fontWeight = FontWeight.Black,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, style = androidx.compose.ui.text.TextStyle(shadow = outlineShadow),
            modifier = Modifier.offset(w * p.x.toFloat() - 60.dp, h * p.y.toFloat() - 16.dp - rise.dp).width(120.dp).scale(pop).graphicsLayer { alpha = fade },
            textAlign = TextAlign.Center, maxLines = 1)
    }
    // One banner at a time (a newer one replaces the old); long names shrink to stay on one line.
    ov.banners.lastOrNull()?.let { b ->
        val age = (now - b.born).toFloat()
        val a = if (age < 0.18f) age / 0.18f else if (age < 0.98f) 1f else (1f - (age - 0.98f) / 0.3f).coerceIn(0f, 1f)
        val sc = if (age < 0.18f) 1.3f - 0.3f * (age / 0.18f) else 1f
        val spacing = if (Lang.zh) 3f else 4f
        // Rough width: ~0.62 em per Latin glyph (1 em for CJK) plus letter spacing; fit within the screen minus margins.
        val em = if (Lang.zh) 1f else 0.62f
        val fit = ((w.value - 32f) / (b.text.length * (b.size.toFloat() * em + spacing))).coerceAtMost(1f)
        Text(b.text, color = b.color.compose(), fontSize = (b.size * fit).sp, fontWeight = FontWeight.Bold, letterSpacing = (spacing * fit).sp,
            style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 0f), 12f)),
            maxLines = 1, softWrap = false,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = h * 0.36f - 20.dp).scale(sc).graphicsLayer { alpha = a })
    }
    // Warning "!" over the player + what to do
    if (warn.visible) {
        val pulse = 1f + 0.2f * sin(now * 30).toFloat()
        Text("!", color = Color(0xFFFF5A4A), fontSize = 58.sp, fontWeight = FontWeight.Black, style = androidx.compose.ui.text.TextStyle(shadow = outlineShadow),
            modifier = Modifier.offset(w * warn.x.toFloat() - 12.dp, h * warn.y.toFloat() - 36.dp).scale(pulse))
        Text(warn.hint, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, style = androidx.compose.ui.text.TextStyle(shadow = outlineShadow),
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().offset(y = h * warn.y.toFloat() + 30.dp))
    }
    // Combo counter
    val c = director.combo
    if (c.visible) {
        val grow = ((now - c.grewAt) / 0.16).coerceIn(0.0, 1.0).toFloat()
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 14.dp).offset(y = (-70).dp).scale(1.35f - 0.35f * grow), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.Bottom) {
                OutlinedText("${c.hits}", 46.sp, if (c.mine) UI.accent else UI.hpEnemy)
                OutlinedText(" " + Lang.t("连击", "Combo"), 15.sp, weight = FontWeight.ExtraBold)
            }
            val k = ((100 - c.scale) / 70f).coerceIn(0f, 1f)
            OutlinedText(Lang.t("伤害修正 ", "DMG ") + "${c.scale}%", 14.sp, lerpColor(Color.White, Color(0xFFFF5A4A), k), FontWeight.ExtraBold)
        }
    }
    // Callouts (upper left)
    Column(Modifier.safeDrawingPadding().padding(start = 12.dp, top = 132.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (cl in ov.callouts) {
            val age = (now - cl.born).toFloat()
            val a = if (age < 0.15f) age / 0.15f else if (age < 1.6f) 1f else (1f - (age - 1.6f) / 0.3f).coerceIn(0f, 1f)
            Box(Modifier.offset(x = (if (age < 0.15f) -20f * (1 - age / 0.15f) else 0f).dp).graphicsLayer { alpha = a }
                .clip(RoundedCornerShape(4.dp)).background(Color(0x73000000)).border(1.dp, cl.color.compose().copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(cl.text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Per-frame effects over the HUD: letterbox, flash, clash bar. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FxOver(app: AppState, director: BattleDirector) {
    @Suppress("UNUSED_VARIABLE") val frame = app.frame.longValue
    val ov = director.overlay
    val hud = director.hud
    if (ov.letterbox) {
        Box(Modifier.fillMaxWidth().height(70.dp).background(Color.Black).align(Alignment.TopCenter))
        Box(Modifier.fillMaxWidth().height(70.dp).background(Color.Black).align(Alignment.BottomCenter))
    }
    if (ov.flash > 0.01) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = ov.flash.toFloat().coerceIn(0f, 1f))))
    hud.clashBar?.let { ClashOverlay(it, hud.clashLocked, director.wallTime) }
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)

@Composable
private fun SpeedLines(t: Double) {
    Canvas(Modifier.fillMaxSize()) {
        val r = Random((t * 20).toInt())
        val c = Offset(size.width / 2, size.height * 0.45f)
        val maxR = size.height
        repeat(48) {
            val a = r.nextDouble() * Math.PI * 2
            val r0 = maxR * (0.28f + r.nextFloat() * 0.2f)
            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color.White.copy(alpha = 0.25f + r.nextFloat() * 0.25f), c + dir * r0, c + dir * maxR, strokeWidth = 1.5f + r.nextFloat() * 2.5f)
        }
    }
}

@Composable
private fun SlantBar(fraction: Double, height: androidx.compose.ui.unit.Dp, skew: Float, modifier: Modifier = Modifier) {
    val f = fraction.toFloat().coerceIn(0f, 1f)
    val color = hpColor(fraction)
    Canvas(modifier.height(height)) {
        fun slant(w: Float): Path = Path().apply {
            moveTo(skew, 0f); lineTo(w, 0f); lineTo(w - skew, size.height); lineTo(0f, size.height); close()
        }
        drawPath(slant(size.width), Color.Black.copy(alpha = 0.55f))
        if (f > 0) drawPath(slant(maxOf(skew * 2, size.width * f)), color)
        drawPath(slant(size.width), Color.White.copy(alpha = 0.35f), style = Stroke(1.6f))
    }
}

@Composable
private fun TopHud(d: BattleDirector, hud: HudState) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedText("${hud.timer}", 30.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0x73000000)).clickable { d.setPaused(true) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Pause, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
                Box(Modifier.height(30.dp).clip(CircleShape).background(if (d.auto) UI.accent.copy(alpha = 0.85f) else Color(0x73000000)).clickable { d.toggleAuto() }
                    .padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                    Text(if (d.auto) Lang.t("自动中", "AUTO") else Lang.t("自动", "AUTO"), color = if (d.auto) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(Modifier.clip(CircleShape).background(Color(0x73000000)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(when (hud.zone) { Zone.CLOSE -> Lang.t("近距离", "CLOSE"); Zone.MID -> Lang.t("中距离", "MID"); Zone.LONG -> Lang.t("远距离", "LONG") },
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.widthIn(max = 280.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SlantBar(hud.enemy.hp.toDouble() / maxOf(1, hud.enemy.maxHP), 14.dp, 20f, Modifier.width(260.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ElementBadge(hud.enemy.element)
                Text(hud.enemy.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                OutlinedText(fmt.format(hud.enemy.hp), 14.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Portrait(hud.enemy.name, hud.enemy.element, 50.dp)
                for (b in hud.enemyBench) Portrait(b.name, b.element, 38.dp, hp = b.hp, ko = b.ko)
            }
        }
    }
}

private fun gaugeColor(g: UniqueGaugeType) = when (g) {
    UniqueGaugeType.ATTACK -> Color(1f, 0.45f, 0.25f)
    UniqueGaugeType.AUTO_EVADE -> Color(0.85f, 0.9f, 1f)
    UniqueGaugeType.COUNTER -> Color(0.8f, 0.6f, 1f)
    UniqueGaugeType.RELEASE -> Color(0.4f, 0.75f, 1f)
}

private fun kindName(k: CardKind) = when (k) {
    CardKind.STRIKE -> Lang.t("打击", "STRIKE"); CardKind.BLAST -> Lang.t("射击", "BLAST"); CardKind.SPECIAL -> Lang.t("必杀", "SPECIAL")
    CardKind.SUPPORT -> Lang.t("特殊", "ARTS"); CardKind.ULTIMATE -> Lang.t("究极", "ULTIMATE")
}

private fun kindSymbol(k: CardKind) = when (k) {
    CardKind.STRIKE -> "✊"; CardKind.BLAST -> "✺"; CardKind.SPECIAL -> "✦"; CardKind.SUPPORT -> "✚"; CardKind.ULTIMATE -> "🔥"
}

@Composable
private fun BottomHud(d: BattleDirector, hud: HudState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (b in hud.bench) BenchButton(b, hud.switchCooldown, hud.locked) { d.input(Input.SwitchTo(b.index)) }
                if (hud.locked) Text(if (hud.switchCooldown == 0) Lang.t("点头像援护", "TAP TO COVER") else Lang.t("受击中", "COMBO'D"),
                    color = Color(1f, 0.48f, 0.44f), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hud.abilityIn >= 0) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (hud.abilityReady) UI.accent else Color(0x80000000))
                        .clickable(enabled = hud.abilityReady) { d.input(Input.MainAbilityInput) }, contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Star, null, tint = if (hud.abilityReady) Color.Black else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                            Text(if (hud.abilityReady) Lang.t("主能力", "ABL") else "${hud.abilityIn}", color = if (hud.abilityReady) Color.Black else Color.White.copy(alpha = 0.7f),
                                fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                if (hud.canRush) Box(Modifier.height(30.dp).clip(CircleShape).background(UI.accent).clickable { d.input(Input.RisingRush) }.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Text(Lang.t("升龙", "RUSH"), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until 7) {
                        val on = 6 - i < hud.orbs
                        Box(Modifier.size(15.dp).clip(CircleShape)
                            .background(if (on) Brush.radialGradient(listOf(Color(1f, 0.85f, 0.4f), Color(0xFFFF9800))) else Brush.radialGradient(listOf(Color(0x1FFFFFFF), Color(0x0FFFFFFF))))
                            .border(0.6.dp, Color(0x40FFFFFF), CircleShape))
                    }
                }
            }
        }
        if (hud.rushMode != HudState.RushMode.NONE) {
            Text(when (hud.rushMode) {
                HudState.RushMode.PICK -> Lang.t("升龙冲击！选择一张卡 · PICK A CARD", "RISING RUSH! Pick a card")
                HudState.RushMode.GUESS -> Lang.t("对手升龙！猜中他的卡 · GUESS 1 OF 4", "ENEMY RUSH! Guess 1 of 4")
                else -> Lang.t("升龙冲击 · RISING RUSH", "RISING RUSH")
            }, color = UI.accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, style = androidx.compose.ui.text.TextStyle(shadow = outlineShadow),
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        VanishGauge(hud.vanish)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.width(84.dp), verticalAlignment = Alignment.Bottom) {
                KiRing(hud.ki / 100.0)
                OutlinedText("${hud.ki}", 22.sp)
            }
            Row(Modifier.weight(1f).graphicsLayer { rotationZ = -3f; translationY = 8f }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (i in 0 until 4) CardSlot(hud.cards[i], Modifier.weight(1f)) { d.playSlot(i) }
            }
        }
        hud.gaugeType?.let { g ->
            Row(Modifier.padding(start = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (hud.overload) Lang.t("超载", "OVERLOAD") else if (Lang.zh) g.nameZH else g.name.replace('_', ' '), color = gaugeColor(g), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color(0x26FFFFFF))) {
                    Box(Modifier.fillMaxWidth(if (hud.overload) 1f else hud.gauge / 100f).fillMaxHeight().clip(CircleShape).background(gaugeColor(g)))
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Portrait(hud.player.name, hud.player.element, 56.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(hud.player.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    ElementBadge(hud.player.element)
                    Spacer(Modifier.weight(1f))
                    OutlinedText(fmt.format(hud.player.hp), 15.sp)
                }
                SlantBar(hud.player.hp.toDouble() / maxOf(1, hud.player.maxHP), 14.dp, 20f, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun BenchButton(b: HudState.BenchVM, cooldown: Int, highlight: Boolean, tap: () -> Unit) {
    Box(Modifier.size(50.dp).border(if (highlight && cooldown == 0 && !b.ko) 2.dp else 0.dp, UI.accent, CircleShape)
        .clickable(enabled = !b.ko && cooldown == 0, onClick = tap), contentAlignment = Alignment.Center) {
        Portrait(b.name, b.element, 46.dp, ko = b.ko)
        Canvas(Modifier.size(50.dp)) {
            drawArc(Color(0.49f, 0.89f, 0.66f), -90f, (360 * b.hp).toFloat(), false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(2f, 2f), size = Size(size.width - 4f, size.height - 4f))
        }
        if (!b.ko && cooldown > 0) Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0x8C000000)), contentAlignment = Alignment.Center) {
            Text("$cooldown", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun VanishGauge(value: Int) {
    val ready = value >= 100
    val c = Color(0.45f, 0.85f, 1f)
    Row(Modifier.fillMaxWidth().glass(20.dp, tint = if (ready) c else null).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("🏃", fontSize = 12.sp)
        Text(Lang.t("瞬移", "VANISH"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Color(0x1FFFFFFF))) {
            Box(Modifier.fillMaxWidth(minOf(100, value) / 100f).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(c.copy(alpha = 0.7f), c))))
        }
        Text(if (ready) Lang.t("可瞬移", "READY") else "$value%", color = if (ready) c else Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.width(52.dp), textAlign = TextAlign.End)
    }
}

@Composable
private fun KiRing(v: Double) {
    val col = Color(0.25f, 0.9f, 0.85f)
    Canvas(Modifier.size(40.dp)) {
        drawCircle(Color(0x33000000))
        drawCircle(Color(0x1FFFFFFF), style = Stroke(5.dp.toPx()))
        drawArc(col, -90f, (360 * v.coerceIn(0.0, 1.0)).toFloat(), false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun CardSlot(card: HudState.CardVM?, modifier: Modifier, tap: () -> Unit) {
    val tint = card?.let { CoreVisuals.kindColor(it.kind).compose() } ?: Color.Gray
    val playable = card?.playable == true
    Box(modifier.aspectRatio(0.72f).scale(if (playable) 1f else 0.96f).graphicsLayer { alpha = if (playable) 1f else 0.45f }
        .glass(14.dp, tint = tint).border(1.2.dp, tint.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
        .clickable(enabled = card != null, onClick = tap)) {
        if (card == null) {
            Text("…", color = Color.White.copy(alpha = 0.5f), modifier = Modifier.align(Alignment.Center))
        } else Column(Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0x8C000000)), contentAlignment = Alignment.Center) {
                    Text("${card.cost}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.weight(1f))
                if (card.orb) Text("✪", color = UI.accent, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(kindSymbol(card.kind), color = tint, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            Text(kindName(card.kind), color = tint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(card.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun ClashOverlay(v: Int, locked: Int?, now: Double) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(horizontal = 28.dp).offset(y = (-40).dp).glass(28.dp, Color(0xFFFF9800)).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedText(Lang.t("炸裂冲击", "CLASH"), 30.sp, Color(0xFFFFD54F))
            Box(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(Color(0x1FFFFFFF))) {
                Box(Modifier.fillMaxWidth(v / 999f).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFFF9800), Color(0xFFFFEB3B), Color.White))))
                Box(Modifier.fillMaxWidth(0.9f).fillMaxHeight()) { Box(Modifier.align(Alignment.CenterEnd).width(2.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.8f))) }
            }
            Text("$v", color = if (locked != null) UI.accent else Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
            val pulse = if (locked == null) 1f + 0.12f * ((sin(now * 12.6) + 1) / 2).toFloat() else 1f
            Text(if (locked != null) Lang.t("已锁定！等待对手", "LOCKED! waiting…") else Lang.t("点击屏幕锁定！", "TAP TO LOCK!"), color = Color.White, fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold, modifier = Modifier.scale(pulse))
        }
    }
}

@Composable
private fun RushOverlay(d: BattleDirector, hud: HudState) {
    val guessing = hud.rushMode == HudState.RushMode.GUESS
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(horizontal = 16.dp).offset(y = (-30).dp).glass(28.dp, strong = true).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedText(if (guessing) Lang.t("对手升龙冲击！", "ENEMY RISING RUSH!") else Lang.t("升龙冲击！", "RISING RUSH!"), 24.sp, Color(0xFFFFC107))
            Text(if (guessing) Lang.t("猜中对手选的卡就能弹反", "Guess the card to parry") else Lang.t("选一张卡，对手猜中会被弹反", "Pick a card — if they guess it, you're parried"),
                color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until 4) {
                    val c = hud.cards[i]
                    Column(Modifier.weight(1f).height(96.dp).glass(16.dp, if (guessing) Color(0xFF9C27B0) else Color(0xFFFF9800)).clickable { d.playSlot(i) }.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        if (guessing) Text("?", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                        else if (c != null) {
                            Text(kindSymbol(c.kind), fontSize = 22.sp, color = Color.White)
                            Text(c.name, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
                        } else Text("—", color = Color.White)
                    }
                }
            }
            if (guessing) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
                    Box(Modifier.fillMaxWidth((hud.rushTimeLeft / 3).toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(Color(0xFFFFEB3B)))
                }
                Text("%.1f s".format(hud.rushTimeLeft), color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PauseOverlay(app: AppState, d: BattleDirector) {
    var tuning by remember { mutableStateOf(false) }
    var camTick by remember { mutableStateOf(0) }
    // Settings below are plain fields: bumping camTick recomposes the menu so their labels update.
    @Suppress("UNUSED_VARIABLE") val tick = camTick
    Box(Modifier.fillMaxSize().background(if (tuning) Color.Transparent else Color(0x73000000)).clickable(enabled = !tuning) {}) {
        if (!tuning) Column(Modifier.align(Alignment.Center).width(300.dp).glass(28.dp, strong = true).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Lang.t("已暂停", "Paused"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            GlassButton(Lang.t("继续", "Resume"), Modifier.fillMaxWidth(), primary = true) { d.setPaused(false) }
            GlassButton(Lang.t("自定义视角", "Camera view"), Modifier.fillMaxWidth()) { tuning = true }
            GlassButton(if (Store.particlesOn) Lang.t("粒子特效：开", "Particles: On") else Lang.t("粒子特效：关", "Particles: Off"), Modifier.fillMaxWidth()) {
                Store.particlesOn = !Store.particlesOn
                for (side in d.models) for (m in side) m.refreshAura()
                camTick++
                app.feedback.haptic(Feedback.Haptic.SELECT)
            }
            GlassButton(if (Store.hapticsOn) Lang.t("震动：开", "Vibration: On") else Lang.t("震动：关", "Vibration: Off"), Modifier.fillMaxWidth()) {
                Store.hapticsOn = !Store.hapticsOn
                camTick++
                app.feedback.haptic(Feedback.Haptic.SELECT)
            }
            GlassButton(Lang.t("退出战斗", "Quit"), Modifier.fillMaxWidth()) { d.quit() }
        } else Column(Modifier.align(Alignment.BottomCenter).padding(12.dp).glass(24.dp, strong = true).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            @Suppress("UNUSED_VARIABLE") val t = camTick
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("自定义视角 · 实时预览", "Camera view · live preview"), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(Lang.t("恢复默认", "Reset"), color = UI.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { CameraSettings.reset(); camTick++ })
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in CameraSettings.presets) Chip(if (Lang.zh) p.zh else p.en, false, { CameraSettings.apply(p); camTick++; app.feedback.haptic(Feedback.Haptic.SELECT) })
            }
            CamSlider(Lang.t("距离", "Distance"), CameraSettings.distance, 0.5f..1.7f, "×%.2f") { CameraSettings.distance = it; CameraSettings.onChange?.invoke(); camTick++ }
            CamSlider(Lang.t("高度", "Height"), CameraSettings.height, 0.4f..1.8f, "×%.2f") { CameraSettings.height = it; CameraSettings.onChange?.invoke(); camTick++ }
            CamSlider(Lang.t("左右", "Side"), CameraSettings.side, -2f..2f, "%+.1f m") { CameraSettings.side = it; CameraSettings.onChange?.invoke(); camTick++ }
            CamSlider(Lang.t("视野", "FOV"), CameraSettings.fov, 36f..66f, "%.0f°") { CameraSettings.fov = it; CameraSettings.onChange?.invoke(); camTick++ }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("命中震屏", "Screen shake"), color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(CameraSettings.shake, { CameraSettings.shake = it; CameraSettings.onChange?.invoke(); camTick++ }, colors = SwitchDefaults.colors(checkedTrackColor = UI.accent))
            }
            GlassButton(Lang.t("完成", "Done"), Modifier.fillMaxWidth(), primary = true) { tuning = false }
        }
    }
}

@Composable
private fun CamSlider(title: String, v: Double, range: ClosedFloatingPointRange<Float>, f: String, set: (Double) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(56.dp))
        Slider(v.toFloat(), { set(it.toDouble()) }, valueRange = range, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = UI.accent, activeTrackColor = UI.accent))
        Text(f.format(v), color = Color.White, fontSize = 11.sp, modifier = Modifier.width(56.dp), textAlign = TextAlign.End)
    }
}

@Suppress("unused")
private fun keepRotate(m: Modifier) = m.rotate(0f)
