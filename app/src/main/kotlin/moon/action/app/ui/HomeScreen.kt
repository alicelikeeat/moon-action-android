package moon.action.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MobileOff
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moon.action.app.data.Store
import moon.action.core.FighterRoster
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.audio.Feedback
import moon.action.game.battle.Cheats
import moon.action.game.battle.HomeScene

@Composable
fun HomeScreen(app: AppState) {
    val home = remember {
        val defs = Store.save.team.mapNotNull { FighterRoster.byID(it) }
        HomeScene(defs.map { CoreVisuals.visual(it) }, defs.map { CoreVisuals.modelKey(it) })
    }
    DisposableEffect(home) {
        app.show(stageOf(home.scene) { home.update(it) })
        onDispose { }
    }
    @Suppress("UNUSED_VARIABLE") val v = Store.version.intValue
    var help by remember { mutableStateOf(false) }
    var cheats by remember { mutableStateOf(false) }
    val s = Store.save
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.glass(18.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(Icons.Filled.EmojiEvents, null, tint = UI.accent, modifier = Modifier.padding(end = 6.dp))
                Text(Lang.f("home.record", s.wins, s.losses), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.glass(19.dp).clickable { Store.toggleLanguage() }.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Text(if (Lang.zh) "EN" else "中文", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(8.dp))
            IconChip(if (Store.particlesOn) Icons.Filled.AutoAwesome else Icons.Filled.Block, { Store.particlesOn = !Store.particlesOn; app.feedback.haptic(Feedback.Haptic.SELECT) })
            Spacer(Modifier.width(8.dp))
            IconChip(if (Store.hapticsOn) Icons.Filled.Vibration else Icons.Filled.MobileOff, {
                Store.hapticsOn = !Store.hapticsOn
                app.feedback.haptic(Feedback.Haptic.SELECT)
            })
            Spacer(Modifier.width(8.dp))
            IconChip(if (Store.soundOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff, { Store.soundOn = !Store.soundOn })
        }
        Column(Modifier.fillMaxWidth().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            OutlinedText("MOON ACTION", 30.sp, weight = FontWeight.Bold, italic = false)
            Box(Modifier.padding(vertical = 8.dp).width(48.dp).height(2.dp).background(UI.accent))
            Text(Lang.s("app.subtitle"), color = UI.text2, fontSize = 11.sp, letterSpacing = 3.sp)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(Lang.s("home.battle"), Modifier.fillMaxWidth(), Icons.Filled.PlayArrow, primary = true, subtitle = Lang.f("home.stage", s.stage), size = 19.sp) {
                app.go(Route.Hub(0))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(Lang.s("home.fighters"), Modifier.weight(1f), Icons.Filled.Group) { app.go(Route.Hub(1)) }
                GlassButton(Lang.t("装备", "Gear"), Modifier.weight(1f), Icons.Filled.AutoFixHigh) { app.go(Route.Hub(2)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(Lang.s("home.viewer"), Modifier.weight(1f), Icons.Filled.ViewInAr) { app.go(Route.Viewer()) }
                GlassButton(Lang.s("home.creator"), Modifier.weight(1f), Icons.Filled.Brush) { app.go(Route.Hub(3)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(Lang.s("home.cheats"), Modifier.weight(1f), tint = if (Cheats.anyOn) Color(0xFFC49BFF) else null, size = 13.sp) { cheats = true }
                GlassButton(Lang.s("home.help"), Modifier.weight(1f), Icons.Filled.HelpOutline, size = 13.sp) { help = true }
            }
            Text(Lang.s("home.footer") + "  ·  Android " + moon.action.app.BuildConfig.VERSION_NAME, color = UI.text3, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        if (help) Modal({ help = false }) { HelpContent { help = false } }
        if (cheats) Modal({ cheats = false }) { CheatsContent(app) { cheats = false } }
    }
}

@Composable
fun Modal(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Box(Modifier.padding(20.dp).glass(26.dp, strong = true).clickable(enabled = false) {}.padding(20.dp)) { content() }
    }
}

@Composable
private fun HelpContent(done: () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Lang.s("help.title"), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        val lines = listOf(
            Lang.t("拳卡（红）：冲刺近身 6–8 连打；0.5 秒内再出卡会追击继续连击。", "STRIKE (red): dash in for a 6–8 hit rush; play the next card within 0.5 s to chase and keep the combo."),
            Lang.t("射卡（金）：气弹连射。必杀（蓝）：专属必杀技。特殊卡（绿）：回复 / 护盾 / 气力等。", "BLAST (gold): ki volleys. SPECIAL (blue): signature art. ARTS (green): heal, shield, Ki…"),
            Lang.t("主能力解锁后抽出究极卡（紫）。", "Main ability draws the ULTIMATE card (purple) once unlocked."),
            Lang.t("左右滑动：瞬移闪避（看到“!”时，闪避槽满）。上滑冲刺 · 下滑后撤 · 点击普攻 · 长按聚气。", "Swipe ←/→ to vanish when \"!\" warns you (full vanish gauge). ↑ dash · ↓ back · tap: basic · hold: charge."),
            Lang.t("瞬移之后看反应：点拳打断拳卡起手，拳卡打断射击起手。", "After a vanish it's a read: a tap beats a strike startup, a strike beats a blast startup."),
            Lang.t("被连击时点队友头像：援护换人；同类型援护会把对手击退。", "Being comboed? Tap a teammate to cover-change; a matching cover tag knocks the attacker away."),
            Lang.t("同时出拳卡触发炸裂冲击：点屏幕锁定数值，大者胜。", "Simultaneous strikes clash: tap to lock the bar, higher wins."),
            Lang.t("集齐 7 颗能量球发动升龙冲击：对手要从 4 张中猜中你的卡。", "Collect 7 orbs for the RISING RUSH: the defender must guess 1 of 4 cards."),
            Lang.t("连击越长伤害越低：卡序 100→50%，10 连击后每击 −2.5%。", "Combo scaling: card order 100→50 %, then −2.5 % per hit after 10."),
        )
        for (l in lines) Text("•  $l", color = UI.text2, fontSize = 13.sp)
        GlassButton(Lang.s("ok"), Modifier.fillMaxWidth(), primary = true, onClick = done)
    }
}

@Composable
private fun CheatsContent(app: AppState, done: () -> Unit) {
    var tick by remember { mutableStateOf(0) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Lang.s("cheat.title"), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        Text(Lang.s("cheat.note"), color = UI.text2, fontSize = 11.sp)
        val toggles = listOf(
            Triple("god", { Cheats.god }, { b: Boolean -> Cheats.god = b }),
            Triple("energy", { Cheats.energy }, { b: Boolean -> Cheats.energy = b }),
            Triple("dodge", { Cheats.dodge }, { b: Boolean -> Cheats.dodge = b }),
            Triple("oneHit", { Cheats.oneHit }, { b: Boolean -> Cheats.oneHit = b }),
            Triple("freezeAI", { Cheats.freezeAI }, { b: Boolean -> Cheats.freezeAI = b }),
        )
        for ((k, g, st) in toggles) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Lang.s("cheat.$k"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(Lang.s("cheat.$k.d"), color = UI.text2, fontSize = 10.sp)
                }
                Switch(tick >= 0 && g(), { st(it); tick++ }, colors = SwitchDefaults.colors(checkedTrackColor = UI.accent))
            }
        }
        GlassButton(Lang.t("全员满级", "Max all levels"), Modifier.fillMaxWidth(), size = 13.sp) {
            Store.edit { for (f in FighterRoster.everyone) maxLevel(f.id) }
            app.feedback.haptic(Feedback.Haptic.SUCCESS)
        }
        GlassButton(Lang.t("材料 +10000", "Materials +10000"), Modifier.fillMaxWidth(), size = 13.sp) {
            Store.edit { materials.expBooks += 10000; materials.starSouls += 2000; materials.reforgeStones += 200 }
            app.feedback.haptic(Feedback.Haptic.SUCCESS)
        }
        GlassButton(Lang.s("cheat.done"), Modifier.fillMaxWidth(), primary = true, onClick = done)
    }
}
