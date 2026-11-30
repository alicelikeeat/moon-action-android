package moon.action.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moon.action.app.data.Store
import moon.action.core.Bead
import moon.action.core.CustomFighterSpec
import moon.action.core.Difficulty
import moon.action.core.Element
import moon.action.core.EquipGrade
import moon.action.core.EquipStat
import moon.action.core.EquipmentCatalog
import moon.action.core.FighterDef
import moon.action.core.FighterLoadout
import moon.action.core.FighterRoster
import moon.action.core.Progression
import moon.action.core.Rarity
import moon.action.core.SplitMix64
import moon.action.core.Tag
import moon.action.core.TeamBuild
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.VisualRoster
import moon.action.game.LookSpec
import moon.action.game.Palette
import moon.action.game.anim.FightStyle
import moon.action.game.anim.Moves
import moon.action.game.audio.Feedback
import moon.action.game.battle.BackdropScene
import java.text.NumberFormat

private fun num(v: Double): String = NumberFormat.getIntegerInstance().format(v.toLong())

@Composable
fun HubScreen(app: AppState, initialTab: Int) {
    val backdrop = remember { BackdropScene(0) }
    DisposableEffect(backdrop) {
        app.show(stageOf(backdrop.scene) { backdrop.update(it) })
        onDispose { }
    }
    @Suppress("UNUSED_VARIABLE") val v = Store.version.intValue
    var tab by remember { mutableStateOf(initialTab) }
    var detail by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CustomFighterSpec?>(null) }
    var editingLook by remember { mutableStateOf<LookSpec?>(null) }
    // Show the focused fighter in 3D behind the panel (live preview while editing).
    val focus = detail ?: Store.save.team.firstOrNull()
    val e = editing
    LaunchedEffect(focus, e?.lookTemplate, e?.element, editingLook, e != null, Store.version.intValue) {
        if (e != null) {
            val base = VisualRoster.byID(e.lookTemplate)
            val look = editingLook?.toLook() ?: base.look.copy(aura = CoreVisuals.color(e.element))
            backdrop.show(base.copy(id = e.id, look = look), if (editingLook != null) e.id else e.lookTemplate)
        } else {
            val d = focus?.let { FighterRoster.byID(it) }
            backdrop.show(d?.let { CoreVisuals.visual(it) }, d?.let { CoreVisuals.modelKey(it) })
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0x59000000)).safeDrawingPadding().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).glass(14.dp).clickable {
                when {
                    detail != null -> detail = null
                    editing != null -> editing = null
                    else -> app.go(Route.Home)
                }
            }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.ArrowBack, null, tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            val tabs = listOf(Lang.t("编队", "Team"), Lang.t("角色", "Fighters"), Lang.t("装备", "Gear"), Lang.t("新建", "Create"))
            Row(Modifier.glass(18.dp).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { i, t -> Chip(t, tab == i, { tab = i; detail = null; editing = null }) }
            }
        }
        MaterialsBar()
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f)) {
            when {
                detail != null -> CharacterDetail(app, detail!!) { detail = null }
                tab == 0 -> TeamTab(app)
                tab == 1 -> FighterList { detail = it }
                tab == 2 -> GearTab(app)
                else -> if (editing != null) CreatorEditor(app, editing!!, editingLook, { editing = it }, { editingLook = it }) { editing = null }
                else CreatorList({ editing = it; editingLook = Store.customLooks[it.id] }) { detail = it }
            }
        }
    }
}

@Composable
private fun MaterialsBar() {
    val m = Store.save.materials
    Row(Modifier.fillMaxWidth().glass(14.dp).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("📘 ${num(m.expBooks.toDouble())}", color = Color(0xFF7FC8FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("✦ ${num(m.starSouls.toDouble())}", color = UI.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("◆ ${m.reforgeStones}", color = Color(0xFFC49BFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(Lang.f("home.stage", Store.save.stage), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

// MARK: Team

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamTab(app: AppState) {
    val s = Store.save
    val team = s.team.mapNotNull { FighterRoster.byID(it) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().glass().padding(12.dp)) {
            SectionTitle(Lang.t("出战队伍（第一位为队长）", "Battle team (first = leader)"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 3) {
                    val d = team.getOrNull(i)
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0x22FFFFFF))
                        .clickable(enabled = d != null) { d?.let { removeOrLead(it.id) } }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (d != null) {
                            Portrait(Lang.name(d), d.element, 52.dp)
                            Text(Lang.name(d), color = Color.White, fontSize = 11.sp, maxLines = 1)
                            Row { RarityBadge(d.rarity); Spacer(Modifier.width(4.dp)); ElementBadge(d.element) }
                            Text(if (i == 0) Lang.t("队长", "Leader") else Lang.t("点击设为队长/移出", "Tap: lead / remove"), color = if (i == 0) UI.accent else UI.text3, fontSize = 9.sp)
                        } else Text(Lang.t("空位", "Empty"), color = UI.text3, fontSize = 12.sp, modifier = Modifier.padding(24.dp))
                    }
                }
            }
            team.firstOrNull()?.let { lead ->
                val z = lead.zAbility
                Text(Lang.t("队长技：${z.tag.nameZH} 标签全队 +${(z.value(s.progress(lead.id).stars) * 100).toInt()}%",
                    "Leader skill: ${z.tag.name.lowercase()} team +${(z.value(s.progress(lead.id).stars) * 100).toInt()}%"), color = UI.text2, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(12.dp)) {
            SectionTitle(Lang.t("选择角色加入", "Add fighters"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (d in FighterRoster.everyone) {
                    val inTeam = d.id in s.team
                    Column(Modifier.width(72.dp).clip(RoundedCornerShape(12.dp)).background(if (inTeam) UI.accent.copy(alpha = 0.25f) else Color(0x18FFFFFF))
                        .clickable { if (inTeam) removeOrLead(d.id) else add(d.id) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Portrait(Lang.name(d), d.element, 40.dp)
                        Text(Lang.name(d).substringAfter("·"), color = Color.White, fontSize = 10.sp, maxLines = 1)
                        Text("Lv.${s.progress(d.id).level}", color = UI.text2, fontSize = 9.sp)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(12.dp)) {
            SectionTitle(Lang.t("难度", "Difficulty"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (d in Difficulty.entries) Chip(if (Lang.zh) d.nameZH else d.raw.replaceFirstChar { it.uppercase() }, s.difficulty == d.raw, {
                    Store.edit { difficulty = d.raw }
                })
            }
            SectionTitle(Lang.f("home.stage", s.stage) + " · " + Lang.t("敌方", "Enemies"))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (e in Store.enemyLoadouts()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Portrait(Lang.name(e.def), e.def.element, 40.dp)
                    Text("Lv.${e.level} · ${e.stars}★", color = UI.text2, fontSize = 9.sp)
                }
            }
        }
        GlassButton(Lang.s("home.battle"), Modifier.fillMaxWidth(), Icons.Filled.PlayArrow, primary = true, subtitle = Lang.f("home.stage", s.stage),
            size = 18.sp, enabled = team.isNotEmpty()) { app.go(Route.Battle()) }
        Spacer(Modifier.height(12.dp))
    }
}

private fun add(id: String) {
    if (Store.save.team.size >= 3 || id in Store.save.team) return
    Store.edit { team.add(id) }
}

private fun removeOrLead(id: String) {
    val t = Store.save.team
    val i = t.indexOf(id)
    if (i < 0) return
    Store.edit { if (i == 0 || team.size == 1) team.removeAt(i) else { team.removeAt(i); team.add(0, id) } }
}

// MARK: Fighters

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FighterList(open: (String) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in FighterRoster.everyone) {
                val p = Store.save.progress(d.id)
                Column(Modifier.width(104.dp).glass(16.dp).clickable { open(d.id) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Portrait(Lang.name(d), d.element, 54.dp)
                    Text(Lang.name(d), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically) { RarityBadge(d.rarity); Spacer(Modifier.width(4.dp)); ElementBadge(d.element) }
                    Text("Lv.${p.level}  ${p.stars}★", color = UI.text2, fontSize = 10.sp)
                    if (Store.Models.hasModel(CoreVisuals.modelKey(d))) Text(Lang.t("3D 模型", "3D model"), color = UI.energy, fontSize = 9.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun ModelButtons(app: AppState, id: String) {
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            Store.Models.import(ctx, uri, id)
            app.feedback.haptic(Feedback.Haptic.SUCCESS)
            Toast.makeText(ctx, Lang.t("模型已导入", "Model imported"), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, e.message ?: Lang.s("model.failed"), Toast.LENGTH_LONG).show()
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassButton(if (Store.Models.hasModel(id)) Lang.s("model.replace") else Lang.s("model.import"), Modifier.weight(1f), Icons.Filled.FileUpload, size = 13.sp) {
            picker.launch(arrayOf("*/*"))
        }
        if (Store.Models.hasModel(id)) GlassButton(Lang.s("model.remove"), Modifier.weight(1f), Icons.Filled.Delete, size = 13.sp) {
            Store.Models.removeAny(id)
        } else if (Store.Models.hasBundled(id)) GlassButton(Lang.s("model.restore"), Modifier.weight(1f), size = 13.sp) {
            Store.Models.setBundled(id, true)
        }
    }
    Text(Lang.t("支持 .glb / .gltf / .fbx，以及打包贴图的 .zip（Tripo 导出）", "Supports .glb / .gltf / .fbx, or a .zip with textures (Tripo export)"),
        color = UI.text3, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun CharacterDetail(app: AppState, id: String, back: () -> Unit) {
    val d = FighterRoster.byID(id) ?: return back()
    val s = Store.save
    val p = s.progress(id)
    val stats = TeamBuild.finalStats(listOf(s.loadout(id) ?: FighterLoadout(d, p.level, p.stars)))[0]
    var picking by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(220.dp))
        Column(Modifier.fillMaxWidth().glass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.name(d), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp)); RarityBadge(d.rarity); Spacer(Modifier.width(4.dp)); ElementBadge(d.element)
            }
            Text(d.roleZH + "  ·  " + d.tags.joinToString(" / ") { if (Lang.zh) it.nameZH else it.name.lowercase() }, color = UI.text2, fontSize = 11.sp)
            Text("Lv.${p.level} / ${Progression.MAX_LEVEL}   ${"★".repeat(minOf(p.stars, 14))}", color = UI.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Stat(Lang.t("体力", "HP"), stats.hp); Stat(Lang.t("打击", "STR"), stats.strikeAtk); Stat(Lang.t("射击", "BLA"), stats.blastAtk); Stat(Lang.t("防御", "DEF"), stats.defense)
            }
            Text(Lang.t("风格：", "Style: ") + FightStyle.of(CoreVisuals.visual(d)).let { if (Lang.zh) it.nameZH else it.nameEN }, color = UI.text2, fontSize = 11.sp)
        }
        Column(Modifier.fillMaxWidth().glass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(Lang.t("升级（经验书 ${num(s.materials.expBooks.toDouble())}）", "Level up (books ${num(s.materials.expBooks.toDouble())})"))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (n in listOf(1, 10, 100, 1000)) Chip("+$n", false, { Store.edit { levelUp(id, n) }; app.feedback.haptic(Feedback.Haptic.SELECT) })
                Chip(Lang.t("满级", "MAX"), false, { Store.edit { maxLevel(id) }; app.feedback.haptic(Feedback.Haptic.SUCCESS) })
            }
            val cost = Progression.starCost(p.stars)
            GlassButton(Lang.t("升星（$cost 星魂）", "Star up ($cost souls)"), Modifier.fillMaxWidth(), size = 13.sp,
                enabled = p.stars < Progression.MAX_STARS && s.materials.starSouls >= cost) {
                Store.edit { starUp(id) }
                app.feedback.haptic(Feedback.Haptic.SUCCESS)
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(Lang.t("装备栏", "Equipment"))
            val unlocked = Progression.equipmentSlots(p.level)
            for (slot in 0 until 3) {
                val item = p.equipped.getOrNull(slot)?.let { eid -> s.inventory.firstOrNull { it.id == eid } }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x1AFFFFFF))
                    .clickable(enabled = slot < unlocked) { picking = slot }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${slot + 1}", color = UI.text3, fontSize = 12.sp, modifier = Modifier.width(18.dp))
                    if (slot >= unlocked) Text(Lang.t("Lv.${if (slot == 1) 1000 else 3000} 解锁", "Unlocks at Lv.${if (slot == 1) 1000 else 3000}"), color = UI.text3, fontSize = 12.sp)
                    else if (item != null) ItemSummary(item) else Text(Lang.t("点击装备", "Tap to equip"), color = UI.text2, fontSize = 12.sp)
                }
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(14.dp)) {
            SectionTitle(Lang.t("3D 模型", "3D model"))
            val key = CoreVisuals.modelKey(d)
            Text(if (Store.Models.isUserImported(key)) Lang.s("model.custom") else if (Store.Models.hasModel(key)) Lang.s("model.bundled") else Lang.s("model.procedural"),
                color = UI.text2, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            ModelButtons(app, key)
            Spacer(Modifier.height(6.dp))
            GlassButton(Lang.s("home.viewer"), Modifier.fillMaxWidth(), Icons.Filled.ViewInAr, size = 13.sp) { app.go(Route.Viewer(id)) }
        }
        Spacer(Modifier.height(16.dp))
    }
    picking?.let { slot ->
        Modal({ picking = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Lang.t("选择装备", "Choose equipment"), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                val usable = s.inventory.filter { it.template?.canEquip(d) == true }
                if (usable.isEmpty()) Text(Lang.t("没有可用装备", "No usable equipment"), color = UI.text2, fontSize = 12.sp)
                for (item in usable) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x1AFFFFFF))
                    .clickable { Store.edit { equip(item.id, id, slot) }; picking = null }.padding(10.dp)) { ItemSummary(item) }
                GlassButton(Lang.t("卸下", "Unequip"), Modifier.fillMaxWidth(), size = 13.sp) { Store.edit { unequip(id, slot) }; picking = null }
            }
        }
    }
}

@Composable
private fun Stat(label: String, v: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = UI.text3, fontSize = 10.sp)
        Text(num(v), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun gradeColor(g: EquipGrade) = when (g) {
    EquipGrade.B -> Color(0xFF9AA3B5); EquipGrade.A -> Color(0xFF7FC8FF); EquipGrade.S -> Color(0xFFC49BFF)
    EquipGrade.Z -> UI.accent; EquipGrade.Z_PLUS -> Color(0xFFFF8A5C); EquipGrade.GODLY -> Color(0xFFFF4A6A)
}

private fun beadColor(b: Bead) = when (b) { Bead.GREEN -> Color(0xFF7EE2A8); Bead.GOLD -> UI.accent; Bead.RED -> Color(0xFFFF5A5A) }

private fun statName(st: EquipStat) = if (Lang.zh) st.nameZH else st.name.lowercase().replace('_', ' ')

@Composable
private fun ItemSummary(item: moon.action.core.EquipmentItem) {
    val t = item.template ?: return
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.grade.label, color = gradeColor(item.grade), fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(26.dp))
            Text(if (Lang.zh) t.nameZH else t.nameEN, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        t.slots.forEachIndexed { i, slot ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(beadColor(item.bead(i))))
                Spacer(Modifier.width(6.dp))
                Text("${statName(slot.stat)} +${"%.1f".format(item.value(i) * 100)}%", color = UI.text2, fontSize = 10.sp)
            }
        }
    }
}

// MARK: Gear

@Composable
private fun GearTab(app: AppState) {
    val s = Store.save
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Lang.t("重铸第 2/3 槽：普通 1 石，保底（不降）3 石", "Reforge slot 2/3: normal 1 stone, secure (never lower) 3 stones"), color = UI.text2, fontSize = 11.sp)
        for (item in s.inventory.sortedByDescending { it.grade.ordinal }) {
            Column(Modifier.fillMaxWidth().glass(16.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ItemSummary(item)
                val wearer = s.fighters.entries.firstOrNull { item.id in it.value.equipped }?.key?.let { FighterRoster.byID(it) }
                if (wearer != null) Text(Lang.t("装备者：", "Worn by: ") + Lang.name(wearer), color = UI.energy, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (slot in 1..2) {
                        Chip(Lang.t("重铸 ${slot + 1}", "Reroll ${slot + 1}"), false, {
                            Store.edit { reforge(item.id, slot, false, SplitMix64(System.nanoTime())) }
                            app.feedback.haptic(Feedback.Haptic.SELECT)
                        })
                        Chip(Lang.t("保底 ${slot + 1}", "Secure ${slot + 1}"), false, {
                            Store.edit { reforge(item.id, slot, true, SplitMix64(System.nanoTime())) }
                            app.feedback.haptic(Feedback.Haptic.SELECT)
                        })
                    }
                }
            }
        }
        Text(Lang.t("共 ${s.inventory.size} 件 · 模板 ${EquipmentCatalog.all.size} 种", "${s.inventory.size} items · ${EquipmentCatalog.all.size} templates"), color = UI.text3, fontSize = 10.sp)
        Spacer(Modifier.height(16.dp))
    }
}

// MARK: Create

@Composable
private fun CreatorList(edit: (CustomFighterSpec) -> Unit, open: (String) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassButton(Lang.t("新建角色", "New fighter"), Modifier.fillMaxWidth(), primary = true) {
            edit(CustomFighterSpec(CustomFighterSpec.newID(), Lang.t("新角色", "New Fighter"), lookTemplate = "kai"))
        }
        for (sp in Store.customSpecs) {
            Row(Modifier.fillMaxWidth().glass(16.dp).clickable { edit(sp) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Portrait(sp.nameZH, sp.element, 44.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (Lang.zh) sp.nameZH else sp.nameEN, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("${sp.rarity.label} · ${sp.role.nameZH} · ${sp.moveStyle}", color = UI.text2, fontSize = 11.sp)
                }
                Chip(Lang.t("培养", "Train"), false, { open(sp.id) })
            }
        }
        if (Store.customSpecs.isEmpty()) Text(Lang.t("还没有自建角色。属性、卡组、必杀、究极、主能力都会按你的选择自动生成并平衡。",
            "No custom fighters yet. Stats, deck, special, ultimate and main ability are generated and balanced from your choices."), color = UI.text2, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatorEditor(app: AppState, spec: CustomFighterSpec, look: LookSpec?, update: (CustomFighterSpec) -> Unit, setLook: (LookSpec?) -> Unit,
                          close: () -> Unit) {
    fun set(f: CustomFighterSpec.() -> Unit) = update(spec.copy().apply(f))
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().glass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(Lang.t("名字", "Name"))
            Field(spec.nameZH, Lang.t("中文名", "Chinese name")) { v -> set { nameZH = v } }
            Field(spec.nameEN, Lang.t("英文名", "English name")) { v -> set { nameEN = v } }
            Field(spec.title, Lang.t("称号（可选）", "Title (optional)")) { v -> set { title = v } }
        }
        Column(Modifier.fillMaxWidth().glass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(Lang.t("属性 · 稀有度 · 定位", "Element · rarity · role"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (e in Element.entries) Chip(Lang.element(e), spec.element == e, { set { element = e } })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (r in Rarity.entries) Chip(r.label, spec.rarity == r, { set { rarity = r } }) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (r in CustomFighterSpec.Role.entries) Chip(if (Lang.zh) r.nameZH else r.name.lowercase(), spec.role == r, { set { role = r } })
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(Lang.t("动作风格", "Move style"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (st in FightStyle.entries) Chip(if (Lang.zh) st.nameZH else st.nameEN, spec.moveStyle == st.key, { set { moveStyle = st.key } })
            }
            SectionTitle(Lang.t("外观模板", "Look"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (vd in VisualRoster.all) Column(Modifier.clip(RoundedCornerShape(12.dp))
                    .border(if (spec.lookTemplate == vd.id) 2.dp else 0.dp, UI.accent, RoundedCornerShape(12.dp)).clickable { set { lookTemplate = vd.id } }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(vd.look.hair.compose()).border(3.dp, vd.look.primary.compose(), CircleShape))
                    Text(Lang.shortName(vd), color = Color.White, fontSize = 9.sp)
                }
            }
            SectionTitle(Lang.t("标签", "Tags"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (t in Tag.entries) Chip(if (Lang.zh) t.nameZH else t.name.lowercase(), t in spec.tags, {
                    set { tags = if (t in tags) tags - t else (tags + t).take(3) }
                })
            }
            SectionTitle(Lang.t("胜利动画", "Victory"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(Lang.t("自动", "Auto"), spec.victory == null, { set { victory = null } })
                for (vic in Moves.victories) Chip(if (Lang.zh) vic.zh else vic.en, spec.victory == vic.id, { set { victory = vic.id } })
            }
        }
        LookEditor(spec, look, setLook)
        val def: FighterDef = FighterRoster.make(spec)
        Column(Modifier.fillMaxWidth().glass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionTitle(Lang.t("自动生成", "Generated"))
            Text("HP ${num(def.benchmark.hp)} · STR ${num(def.benchmark.strikeAtk)} · BLA ${num(def.benchmark.blastAtk)} · DEF ${num(def.benchmark.defense)}", color = UI.text2, fontSize = 11.sp)
            for (c in def.deck + def.ultimate) Text("• ${Lang.card(c)}  (${c.kind.name.lowercase()} · ${c.cost} Ki · ${c.hits} hits)", color = UI.text2, fontSize = 11.sp)
            Text(Lang.t("独特槽：", "Gauge: ") + (def.gauge?.nameZH ?: "—"), color = UI.text2, fontSize = 11.sp)
        }
        if (Store.spec(spec.id) != null) Column(Modifier.fillMaxWidth().glass().padding(12.dp)) {
            SectionTitle(Lang.t("3D 模型", "3D model"))
            ModelButtons(app, spec.id)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton(Lang.s("creator.save"), Modifier.weight(1f), primary = true) {
                Store.saveSpec(spec, look)
                app.feedback.haptic(Feedback.Haptic.SUCCESS)
                close()
            }
            if (Store.spec(spec.id) != null) GlassButton(Lang.s("creator.delete"), Modifier.weight(1f), Icons.Filled.Delete) {
                Store.deleteSpec(spec.id)
                close()
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Field(value: String, hint: String, onChange: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (value.isEmpty()) Text(hint, color = UI.text3, fontSize = 14.sp)
        BasicTextField(value, onChange, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 14.sp), cursorBrush = SolidColor(UI.accent),
            modifier = Modifier.fillMaxWidth())
    }
}

/** Character creator: body, face, hair, outfit and colours (same controls as the iOS creator). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookEditor(spec: CustomFighterSpec, look: LookSpec?, setLook: (LookSpec?) -> Unit) {
    Column(Modifier.fillMaxWidth().glass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Lang.t("外观定制", "Look editor"), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Chip(if (look == null) Lang.t("使用模板", "Template") else Lang.t("自定义", "Custom"), look != null, {
                setLook(if (look == null) LookSpec.of(VisualRoster.byID(spec.lookTemplate).look.copy(aura = CoreVisuals.color(spec.element))) else null)
            })
        }
        if (look == null) {
            Text(Lang.t("打开自定义后可调整体型、脸型、发型、服装和配色", "Switch to Custom to edit body, face, hair, outfit and colours"), color = UI.text3, fontSize = 11.sp)
            return@Column
        }
        var tab by remember { mutableStateOf(0) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("creator.tab.body", "creator.tab.face", "creator.tab.hair", "creator.tab.outfit").forEachIndexed { i, k -> Chip(Lang.s(k), tab == i, { tab = i }) }
        }
        when (tab) {
            0 -> {
                LookSlider(Lang.s("creator.height"), look.height, 0.86, 1.14) { setLook(look.copy(height = it)) }
                LookSlider(Lang.s("creator.bulk"), look.bulk, 0.8, 1.28) { setLook(look.copy(bulk = it)) }
                Swatches(Lang.s("creator.skin"), Palette.skin, look.skin) { setLook(look.copy(skin = it)) }
                Swatches(Lang.s("creator.aura"), Palette.aura, look.aura) { setLook(look.copy(aura = it)) }
            }
            1 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(Lang.t("自动", "Auto"), look.eyeShape < 0, { setLook(look.copy(eyeShape = -1)) })
                    Chip(Lang.s("creator.eye.round"), look.eyeShape == 0, { setLook(look.copy(eyeShape = 0)) })
                    Chip(Lang.s("creator.eye.sharp"), look.eyeShape == 1, { setLook(look.copy(eyeShape = 1)) })
                }
                LookSlider(Lang.s("creator.eyeSize"), look.eyeScale, 0.8, 1.3) { setLook(look.copy(eyeScale = it)) }
                LookSlider(Lang.s("creator.eyeGap"), look.eyeGap, 0.86, 1.14) { setLook(look.copy(eyeGap = it)) }
                LookSlider(Lang.s("creator.brow"), look.browTilt, -1.0, 1.0) { setLook(look.copy(browTilt = it)) }
                LookSlider(Lang.s("creator.jaw"), look.jaw, 0.55, 1.45) { setLook(look.copy(jaw = it)) }
                Swatches(Lang.s("creator.eyeColor"), Palette.eyes, look.eyes) { setLook(look.copy(eyes = it)) }
            }
            2 -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until Palette.hairStyles) Chip(Lang.s("creator.hair.$i"), look.hairStyle == i, { setLook(look.copy(hairStyle = i)) })
                }
                Swatches(Lang.s("creator.hairColor"), Palette.hair, look.hair) { setLook(look.copy(hair = it)) }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..2) Chip(Lang.s("creator.sleeve.$i"), look.sleeves == i, { setLook(look.copy(sleeves = i)) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(Lang.s("creator.coat"), look.coat, { setLook(look.copy(coat = !look.coat)) })
                    Chip(Lang.s("creator.scarf"), look.scarf, { setLook(look.copy(scarf = !look.scarf)) })
                    Chip(Lang.s("creator.pads"), look.shoulderPads, { setLook(look.copy(shoulderPads = !look.shoulderPads)) })
                    Chip(Lang.s("creator.gloves"), look.gloves, { setLook(look.copy(gloves = !look.gloves)) })
                    Chip(Lang.s("creator.cape"), look.cape, { setLook(look.copy(cape = !look.cape)) })
                    Chip(Lang.s("creator.headband"), look.headband, { setLook(look.copy(headband = !look.headband)) })
                }
                Swatches(Lang.s("creator.primary"), Palette.cloth, look.primary) { setLook(look.copy(primary = it)) }
                Swatches(Lang.s("creator.secondary"), Palette.cloth, look.secondary) { setLook(look.copy(secondary = it)) }
                Swatches(Lang.s("creator.accent"), Palette.cloth, look.accent) { setLook(look.copy(accent = it)) }
            }
        }
    }
}

@Composable
private fun LookSlider(title: String, v: Double, lo: Double, hi: Double, set: (Double) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 12.sp, modifier = Modifier.width(72.dp))
        androidx.compose.material3.Slider(v.toFloat(), { set(it.toDouble()) }, valueRange = lo.toFloat()..hi.toFloat(), modifier = Modifier.weight(1f),
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = UI.accent, activeTrackColor = UI.accent))
        Text("%.2f".format(v), color = UI.text2, fontSize = 11.sp, modifier = Modifier.width(40.dp))
    }
}

@Composable
private fun Swatches(title: String, colors: List<Int>, selected: Int, set: (Int) -> Unit) {
    Text(title, color = UI.text2, fontSize = 11.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (c in colors) Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or c))
            .border(if (c == selected) 3.dp else 1.dp, if (c == selected) UI.accent else Color(0x55FFFFFF), CircleShape).clickable { set(c) })
    }
}
