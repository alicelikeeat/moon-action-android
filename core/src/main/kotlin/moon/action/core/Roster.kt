package moon.action.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

enum class CardKind(val defaultCost: Int) {
    /** red: dash in, multi-hit melee */
    STRIKE(20),
    /** yellow: volley of energy shots */
    BLAST(30),
    /** blue: special move (beam / rush) */
    SPECIAL(50),
    /** green: special arts (heal, buff, Ki, counter…) */
    SUPPORT(20),
    /** purple: only drawn through a main ability, once per battle */
    ULTIMATE(20),
}

/** Green-card effects. */
sealed class SupportEffect {
    /** +Ki and the next strike card deals bonus damage. */
    data class KiCharge(val ki: Double, val nextStrikeBonus: Double) : SupportEffect()
    /** Damage reduction for a duration; pushes back an adjacent opponent. */
    data class Shield(val reduction: Double, val duration: Double) : SupportEffect()
    /** Refill the vanish gauge by a fraction (0…1). */
    data class VanishRefill(val fraction: Double) : SupportEffect()
    /** Heal every living teammate by a fraction of max HP. */
    data class TeamHeal(val fraction: Double) : SupportEffect()
    /** Counter stance: the next hit taken is negated and stuns the attacker. */
    data class FreezeCounter(val window: Double, val stun: Double) : SupportEffect()
    /** +Ki and remove the opponent's buffs. */
    data class KiBurst(val ki: Double) : SupportEffect()
    /** +Ki and cover nullification for a while. */
    data class KiCoverNull(val ki: Double, val duration: Double) : SupportEffect()
    /** Gravity field: pull the opponent in and bind them (stunned, comboable). */
    data class GravityBind(val duration: Double) : SupportEffect()
}

data class ArtsCard(
    val id: String,
    val nameEN: String,
    val nameZH: String,
    val kind: CardKind,
    val cost: Int = kind.defaultCost,
    /** Damage multiplier of the whole card (split over its hits). */
    val power: Double = 1.0,
    val hits: Int = 1,
    val support: SupportEffect? = null,
    /** Strike that breaks through blasts (super armor during its dash). */
    val superArmor: Boolean = false,
) {
    companion object {
        fun of(id: String, en: String, zh: String, kind: CardKind, cost: Int? = null, power: Double = 1.0, hits: Int = 1,
               support: SupportEffect? = null, superArmor: Boolean = false) =
            ArtsCard(id, en, zh, kind, cost ?: kind.defaultCost, power, hits, support, superArmor)
    }
}

/** A card instance in hand (may carry an energy orb for the rush gauge). */
data class HandCard(val id: Int, val card: ArtsCard, val orb: Boolean)

/** Main ability: unlocks after `unlockTime` seconds, once per fighter per battle. */
data class MainAbility(
    var unlockTime: Double,
    var drawUltimate: Boolean = false,
    var heal: Double = 0.0,
    var ki: Double = 0.0,
    var purgeEnemyBuffs: Boolean = false,
    var fillGauge: Boolean = false,
    var enemySwitchDelay: Double = 0.0,
    var fasterDraw: Boolean = false,
    var blastHand: Boolean = false,
    var teamDamageUp: Double = 0.0,
    var teamDamageDuration: Double = 0.0,
    var transformStats: Double = 0.0,
)

/** Special cover tag: switching in during an opponent's card of this kind knocks the opponent away (once per combo). */
enum class CoverTag { NONE, STRIKE, BLAST }

sealed class Passive {
    data class BlastDiscount(val amount: Int) : Passive()
    data object VanishCrit : Passive()
    data class Tenacity(val heal: Double) : Passive()
    data class SwitchOutKi(val ki: Double) : Passive()
    data class CoverDamageCut(val cut: Double) : Passive()
}

data class FighterDef(
    val id: String,
    val nameEN: String,
    val nameZH: String,
    val roleZH: String,
    val rarity: Rarity,
    val element: Element,
    val tags: List<Tag>,
    /** Stats at Lv.5000 / 7★ (the brief's benchmark); Lv.1 / 1★ base is derived from it. */
    val benchmark: StatBlock,
    /** Seconds a hand slot takes to refill after a card is played. */
    val drawSpeed: Double,
    val deck: List<ArtsCard>,
    val ultimate: ArtsCard,
    val ability: MainAbility,
    val cover: CoverTag,
    val gauge: UniqueGaugeType?,
    val zAbility: ZAbility,
    val passives: List<Passive>,
) {
    fun has(p: Passive): Boolean = p in passives
    val blastDiscount: Int get() = passives.filterIsInstance<Passive.BlastDiscount>().firstOrNull()?.amount ?: 0
    val tenacityHeal: Double? get() = passives.filterIsInstance<Passive.Tenacity>().firstOrNull()?.heal

    /** Lv.1 / 1★ base stats: benchmark ÷ (level factor 10 × star factor 1.18). */
    val baseLv1: StatBlock get() = benchmark.scaled(1 / (Progression.levelFactor(5000) * Progression.starFactor(7)))

    /** Benchmark HP (Lv.5000 / 7★). */
    val maxHP: Double get() = benchmark.hp

    val isCustom: Boolean get() = FighterRoster.isCustom(id)
}

/** Six original fighters: 2 UL, 2 LL (Legendary Finish), 2 SP — one per element. */
object FighterRoster {
    private fun strike(id: String, en: String, zh: String, p: Double = 1.1, h: Int = 6, armor: Boolean = false) =
        ArtsCard(id, en, zh, CardKind.STRIKE, power = p, hits = h, superArmor = armor)
    private fun blast(id: String, en: String, zh: String, p: Double = 1.2, h: Int = 6) =
        ArtsCard(id, en, zh, CardKind.BLAST, power = p, hits = h)
    private fun special(id: String, en: String, zh: String, p: Double = 3.0, h: Int = 8) =
        ArtsCard(id, en, zh, CardKind.SPECIAL, power = p, hits = h)
    private fun green(id: String, en: String, zh: String, e: SupportEffect, cost: Int = 20) =
        ArtsCard(id, en, zh, CardKind.SUPPORT, cost = cost, power = 0.0, hits = 0, support = e)
    private fun ult(id: String, en: String, zh: String, p: Double = 5.0) =
        ArtsCard(id, en, zh, CardKind.ULTIMATE, power = p, hits = 10)
    private fun ability(t: Double, build: MainAbility.() -> Unit) = MainAbility(t).apply(build)

    val kross = FighterDef(
        "kross", "Star God Kross", "星神·克洛斯", "究极近战", Rarity.UL, Element.RED,
        listOf(Tag.STAR_WARRIOR, Tag.ULTIMATE_FORM, Tag.MELEE),
        StatBlock(2_650_000.0, 275_000.0, 235_000.0, 175_000.0), 0.85,
        listOf(strike("kross.s1", "Star Fist Barrage", "星拳连打", 1.1, 8), strike("kross.s2", "Crimson Knee", "赤红膝撞", 1.2, 6),
            blast("kross.b1", "Nova Spread", "新星散弹"), special("kross.sp", "Crimson Lotus Slash", "红莲斩", 3.2),
            green("kross.g", "Star Command", "星神号令", SupportEffect.KiCoverNull(30.0, 10.0))),
        ult("kross.ult", "Star Core Annihilation", "星核终焉爆", 5.6),
        ability(25.0) { drawUltimate = true; heal = 0.3; purgeEnemyBuffs = true },
        CoverTag.STRIKE, UniqueGaugeType.COUNTER, ZAbility(Tag.STAR_WARRIOR, listOf(0.20, 0.24, 0.27, 0.30)), emptyList())

    val sephi = FighterDef(
        "sephi", "Aurora Sephi", "极光·瑟菲", "灵能远程", Rarity.UL, Element.BLU,
        listOf(Tag.STAR_WARRIOR, Tag.PSYCHIC, Tag.RANGED),
        StatBlock(2_580_000.0, 240_000.0, 282_000.0, 172_000.0), 0.85,
        listOf(strike("sephi.s1", "Aurora Palm", "极光掌", 1.0, 7), blast("sephi.b1", "Prism Rain", "棱光雨"),
            blast("sephi.b2", "Star Needles", "星针", 1.3), special("sephi.sp", "Aurora Star-Piercer", "极光贯星炮", 3.1),
            green("sephi.g", "Gravity Field", "重力领域", SupportEffect.GravityBind(2.0))),
        ult("sephi.ult", "Heaven-Splitting Slash", "苍穹裂界斩", 5.5),
        ability(25.0) { drawUltimate = true; fillGauge = true; enemySwitchDelay = 3.0 },
        CoverTag.BLAST, UniqueGaugeType.AUTO_EVADE, ZAbility(Tag.PSYCHIC, listOf(0.20, 0.24, 0.27, 0.30)), emptyList())

    val kai = FighterDef(
        "kai", "Blazeblade Kai", "炎刃·凯", "烈焰爆发", Rarity.LL, Element.PUR,
        listOf(Tag.STAR_WARRIOR, Tag.FLAME, Tag.BURST),
        StatBlock(2_480_000.0, 262_000.0, 245_000.0, 166_000.0), 0.85,
        listOf(strike("kai.s1", "Flame Fang Barrage", "炎牙连斩", 1.1, 7, armor = true), strike("kai.s2", "Ember Breaker", "余烬崩拳", 1.2, 6),
            blast("kai.b1", "Cinder Shot", "炎弹"), special("kai.sp", "Burst Dragon Fang", "爆裂龙牙突", 3.0),
            green("kai.g", "Flame Charge", "烈焰充能", SupportEffect.KiCharge(35.0, 0.3), cost = 15)),
        ult("kai.ult", "Blazing Meteor Slash", "炽星流星斩", 5.4),
        ability(20.0) { drawUltimate = true; heal = 0.25; fasterDraw = true },
        CoverTag.STRIKE, UniqueGaugeType.ATTACK, ZAbility(Tag.FLAME, listOf(0.18, 0.22, 0.25, 0.28)), emptyList())

    val nova = FighterDef(
        "nova", "Thunder Nova", "雷霆·诺瓦", "雷霆压制", Rarity.LL, Element.YEL,
        listOf(Tag.MECH_WARRIOR, Tag.THUNDER, Tag.SUPPRESSION),
        StatBlock(2_450_000.0, 238_000.0, 268_000.0, 168_000.0), 0.85,
        listOf(strike("nova.s1", "Spark Jab", "电光刺拳", 1.0, 6), blast("nova.b1", "Volt Barrage", "雷电连射"),
            blast("nova.b2", "Rail Shot", "电磁轨炮", 1.3), special("nova.sp", "High-Voltage Railgun", "高压磁轨炮", 3.1),
            green("nova.g", "EM Pulse", "电磁脉冲", SupportEffect.FreezeCounter(2.5, 2.0))),
        ult("nova.ult", "Thousand-Thunder Matrix", "千雷裁决矩阵", 5.4),
        ability(20.0) { drawUltimate = true; blastHand = true; ki = 45.0 },
        CoverTag.BLAST, UniqueGaugeType.RELEASE, ZAbility(Tag.MECH_WARRIOR, listOf(0.18, 0.22, 0.25, 0.28)), emptyList())

    val lan = FighterDef(
        "lan", "Gale Lan", "疾风·岚", "均衡辅助", Rarity.SP, Element.GRN,
        listOf(Tag.STAR_WARRIOR, Tag.SUPPORT),
        StatBlock(2_420_000.0, 232_000.0, 230_000.0, 164_000.0), 0.85,
        listOf(strike("lan.s1", "Wind Palm", "风掌", 1.0, 6), strike("lan.s2", "Cyclone Kick", "旋风腿", 1.15, 8),
            blast("lan.b1", "Gale Disc", "疾风轮"), special("lan.sp", "Cyclone Combo Wave", "旋风连击波", 2.8),
            green("lan.g", "Healing Wind", "治愈之风", SupportEffect.TeamHeal(0.15))),
        ult("lan.ult", "Sky Requiem", "天籁镇魂", 4.8),
        ability(15.0) { teamDamageUp = 0.25; teamDamageDuration = 20.0 },
        CoverTag.NONE, null, ZAbility(Tag.SUPPORT, listOf(0.14, 0.17, 0.20, 0.22)),
        listOf(Passive.SwitchOutKi(30.0), Passive.CoverDamageCut(0.35)))

    val sera = FighterDef(
        "sera", "Starlight Sera", "星辉·塞拉", "全能主角", Rarity.SP, Element.LGT,
        listOf(Tag.STAR_WARRIOR, Tag.PROTAGONIST),
        StatBlock(2_500_000.0, 248_000.0, 248_000.0, 169_000.0), 0.85,
        listOf(strike("sera.s1", "Starfall Combo", "星落连击", 1.1, 8), strike("sera.s2", "Nova Knee", "新星膝撞", 1.2, 7),
            blast("sera.b1", "Comet Shots", "彗星弹"), special("sera.sp", "Starlight Impact", "星辉冲击波", 3.0),
            green("sera.g", "Ki Burst", "气功爆发", SupportEffect.KiBurst(30.0))),
        ult("sera.ult", "Supernova Finale", "超新星终章", 5.0),
        ability(15.0) { transformStats = 0.2; heal = 0.3; ki = 40.0 },
        CoverTag.STRIKE, null, ZAbility(Tag.STAR_WARRIOR, listOf(0.14, 0.17, 0.20, 0.22)),
        listOf(Passive.Tenacity(0.25)))

    val all: List<FighterDef> = listOf(kross, sephi, kai, nova, lan, sera)

    /** Built-in plus player-created fighters. */
    val everyone: List<FighterDef> get() = all + CustomRegistry.defs

    fun byID(id: String): FighterDef? = everyone.firstOrNull { it.id == id }

    /** Replace the registered player-created fighters (call at launch and after edits). */
    fun registerCustom(specs: List<CustomFighterSpec>) = CustomRegistry.set(specs.map(::make))

    fun isCustom(id: String): Boolean = id.startsWith(CustomFighterSpec.PREFIX)

    /** Generate a complete, balanced fighter from a spec. */
    fun make(s: CustomFighterSpec): FighterDef {
        val base = when (s.rarity) {
            Rarity.UL -> StatBlock(2_600_000.0, 258_000.0, 258_000.0, 173_000.0)
            Rarity.LL -> StatBlock(2_460_000.0, 250_000.0, 256_000.0, 167_000.0)
            Rarity.SP -> StatBlock(2_450_000.0, 240_000.0, 239_000.0, 166_000.0)
        }
        val b = when (s.role) {
            CustomFighterSpec.Role.BALANCED -> base
            CustomFighterSpec.Role.STRIKER -> StatBlock(base.hp * 0.97, base.strikeAtk * 1.1, base.blastAtk * 0.92, base.defense)
            CustomFighterSpec.Role.SHOOTER -> StatBlock(base.hp * 0.97, base.strikeAtk * 0.92, base.blastAtk * 1.1, base.defense)
            CustomFighterSpec.Role.TANK -> StatBlock(base.hp * 1.15, base.strikeAtk * 0.93, base.blastAtk * 0.93, base.defense * 1.12)
            CustomFighterSpec.Role.SUPPORT -> StatBlock(base.hp * 1.05, base.strikeAtk * 0.95, base.blastAtk * 0.95, base.defense * 1.05)
        }
        val id = s.id
        fun card(k: String, kind: CardKind, en: String, zh: String, power: Double, hits: Int, armor: Boolean = false,
                 support: SupportEffect? = null, cost: Int? = null) =
            ArtsCard.of("$id.$k", en, zh, kind, cost, power, hits, support, armor)
        val role = s.role
        val strikeHeavy = role == CustomFighterSpec.Role.STRIKER || role == CustomFighterSpec.Role.TANK
        val blastHeavy = role == CustomFighterSpec.Role.SHOOTER
        val deck = mutableListOf(
            card("s1", CardKind.STRIKE, "Rush Combo", "疾风连打", 1.1, if (strikeHeavy) 8 else 6, armor = role == CustomFighterSpec.Role.TANK),
            if (blastHeavy) card("b2", CardKind.BLAST, "Spread Volley", "散射连弹", 1.25, 6)
            else card("s2", CardKind.STRIKE, "Breaker Kick", "破势踢", 1.2, 7),
            card("b1", CardKind.BLAST, "Ki Volley", "气弹连射", 1.2, 6),
            card("sp", CardKind.SPECIAL, "Signature Strike", "${s.nameZH}·必杀", if (s.rarity == Rarity.SP) 2.9 else 3.1, 8),
        )
        val green = when (role) {
            CustomFighterSpec.Role.BALANCED -> SupportEffect.KiBurst(30.0)
            CustomFighterSpec.Role.STRIKER -> SupportEffect.KiCharge(35.0, 0.3)
            CustomFighterSpec.Role.SHOOTER -> SupportEffect.VanishRefill(100.0)
            CustomFighterSpec.Role.TANK -> SupportEffect.Shield(0.4, 8.0)
            CustomFighterSpec.Role.SUPPORT -> SupportEffect.TeamHeal(0.15)
        }
        deck += card("g", CardKind.SUPPORT, "Power Up", "气力爆发", 0.0, 0, support = green, cost = 20)
        val ult = card("ult", CardKind.ULTIMATE, "Final Burst", "${s.nameZH}·究极", if (s.rarity == Rarity.SP) 5.0 else 5.4, 10)

        val ability = MainAbility(if (s.rarity == Rarity.SP) 15.0 else if (s.rarity == Rarity.LL) 20.0 else 25.0, drawUltimate = true)
        when (role) {
            CustomFighterSpec.Role.BALANCED -> { ability.heal = 0.2; ability.ki = 30.0 }
            CustomFighterSpec.Role.STRIKER -> { ability.fasterDraw = true; ability.heal = 0.15 }
            CustomFighterSpec.Role.SHOOTER -> { ability.blastHand = true; ability.ki = 40.0 }
            CustomFighterSpec.Role.TANK -> ability.heal = 0.35
            CustomFighterSpec.Role.SUPPORT -> { ability.teamDamageUp = 0.2; ability.teamDamageDuration = 20.0 }
        }
        val gauge = if (s.rarity == Rarity.SP) null else when (role) {
            CustomFighterSpec.Role.STRIKER, CustomFighterSpec.Role.BALANCED -> UniqueGaugeType.ATTACK
            CustomFighterSpec.Role.SHOOTER -> UniqueGaugeType.RELEASE
            CustomFighterSpec.Role.TANK -> UniqueGaugeType.COUNTER
            CustomFighterSpec.Role.SUPPORT -> UniqueGaugeType.AUTO_EVADE
        }
        val cover = if (role == CustomFighterSpec.Role.SHOOTER) CoverTag.BLAST else if (role == CustomFighterSpec.Role.SUPPORT) CoverTag.NONE else CoverTag.STRIKE
        val passives = mutableListOf<Passive>()
        if (role == CustomFighterSpec.Role.TANK) passives += Passive.Tenacity(0.2)
        if (role == CustomFighterSpec.Role.SUPPORT) passives += listOf(Passive.SwitchOutKi(25.0), Passive.CoverDamageCut(0.3))
        val zTag = s.tags.firstOrNull() ?: Tag.STAR_WARRIOR
        val tiers = if (s.rarity == Rarity.SP) listOf(0.14, 0.17, 0.20, 0.22) else listOf(0.18, 0.22, 0.25, 0.28)
        return FighterDef(id, s.nameEN, s.nameZH, s.title.ifEmpty { role.nameZH }, s.rarity, s.element,
            s.tags.ifEmpty { listOf(Tag.STAR_WARRIOR) }, b, 0.85, deck, ult, ability, cover, gauge, ZAbility(zTag, tiers), passives)
    }
}

/** A player-created fighter. Everything the battle needs is generated from these few choices. */
@Serializable
data class CustomFighterSpec(
    var id: String,
    var nameZH: String,
    var nameEN: String = "",
    var title: String = "",
    var element: Element = Element.RED,
    var rarity: Rarity = Rarity.SP,
    var role: Role = Role.BALANCED,
    /** Move style key used by the app (boxer / kicker / brawler / artist / dancer). */
    var moveStyle: String = "boxer",
    /** Built-in look to use when no 3D model is imported for this fighter. */
    var lookTemplate: String = "kai",
    var tags: List<Tag> = listOf(Tag.STAR_WARRIOR),
    /** Victory animation key chosen in the app (null = picked automatically). */
    var victory: String? = null,
) {
    init {
        if (nameEN.isEmpty()) nameEN = nameZH
    }

    @Serializable
    enum class Role(val nameZH: String) {
        @SerialName("balanced") BALANCED("均衡"),
        @SerialName("striker") STRIKER("近战打击"),
        @SerialName("shooter") SHOOTER("远程射击"),
        @SerialName("tank") TANK("坚韧防御"),
        @SerialName("support") SUPPORT("辅助"),
    }

    companion object {
        /** Ids of player-created fighters always start with this prefix. */
        const val PREFIX = "custom."
        fun newID(): String = PREFIX + UUID.randomUUID().toString().take(8).lowercase()
    }
}

/** Thread-safe registry of the generated player-created fighters. */
internal object CustomRegistry {
    @Volatile private var _defs: List<FighterDef> = emptyList()
    val defs: List<FighterDef> get() = _defs
    fun set(d: List<FighterDef>) { _defs = d }
}
