package moon.action.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

/** Element wheel: RED > YEL > PUR > GRN > BLU > RED; LGT is neutral. */
@Serializable
enum class Element(val nameZH: String, val nameEN: String) {
    @SerialName("red") RED("炽焰", "Blaze"),
    @SerialName("yel") YEL("雷霆", "Thunder"),
    @SerialName("pur") PUR("暗影", "Shadow"),
    @SerialName("grn") GRN("疾风", "Gale"),
    @SerialName("blu") BLU("寒冰", "Frost"),
    @SerialName("lgt") LGT("圣光", "Light");

    /** The element this one has the advantage over (null for neutral LGT). */
    val beats: Element?
        get() = when (this) {
            RED -> YEL
            YEL -> PUR
            PUR -> GRN
            GRN -> BLU
            BLU -> RED
            LGT -> null
        }

    enum class Matchup { ADVANTAGE, NEUTRAL, DISADVANTAGE }

    companion object {
        const val ADVANTAGE_DEALT = 1.5
        const val DISADVANTAGE_DEALT = 0.7

        fun damageMultiplier(attacker: Element, defender: Element): Double = when {
            attacker.beats == defender -> ADVANTAGE_DEALT
            defender.beats == attacker -> DISADVANTAGE_DEALT
            else -> 1.0
        }

        fun matchup(attacker: Element, defender: Element): Matchup = when {
            attacker.beats == defender -> Matchup.ADVANTAGE
            defender.beats == attacker -> Matchup.DISADVANTAGE
            else -> Matchup.NEUTRAL
        }
    }
}

/** SP (Sparking) / LL (Legends Limited, has a Legendary Finish) / UL (Ultra). Declaration order = rank. */
@Serializable
enum class Rarity(val label: String) {
    @SerialName("sp") SP("SP"),
    @SerialName("ll") LL("LL"),
    @SerialName("ul") UL("UL");

    /** LL and UL fighters get a Legendary Finish on their ultimate. */
    val hasLegendaryFinish: Boolean get() = this != SP
}

/** Character tags used by Z abilities, equipment restrictions and Ultra abilities. */
@Serializable
enum class Tag(val nameZH: String) {
    @SerialName("starWarrior") STAR_WARRIOR("星际战士"),
    @SerialName("ultimateForm") ULTIMATE_FORM("究极体"),
    @SerialName("melee") MELEE("近战"),
    @SerialName("psychic") PSYCHIC("灵能者"),
    @SerialName("ranged") RANGED("远程"),
    @SerialName("flame") FLAME("烈焰系"),
    @SerialName("burst") BURST("爆发"),
    @SerialName("mechWarrior") MECH_WARRIOR("机甲武者"),
    @SerialName("thunder") THUNDER("雷霆系"),
    @SerialName("suppression") SUPPRESSION("压制"),
    @SerialName("support") SUPPORT("支援系"),
    @SerialName("protagonist") PROTAGONIST("主角系"),
}

/** Base combat stats (HP, strike / blast attack, defense used against both). */
data class StatBlock(val hp: Double, val strikeAtk: Double, val blastAtk: Double, val defense: Double) {
    fun scaled(k: Double) = StatBlock(hp * k, strikeAtk * k, blastAtk * k, defense * k)
}

/** Fully resolved stats a fighter enters battle with (after level, stars, Z ability, leader, equipment). */
data class FinalStats(
    var hp: Double,
    var strikeAtk: Double,
    var blastAtk: Double,
    var defense: Double,
    /** Additive damage-dealt bonus (InflictedDamageUp), e.g. 0.3 = +30 %. */
    var damageUp: Double = 0.0,
    var damageCut: Double = 0.0,
    var specialDamageUp: Double = 0.0,
    var ultimateDamageUp: Double = 0.0,
    /** Ki recovery multiplier bonus, 0.3 = +30 %. */
    var kiRecoveryUp: Double = 0.0,
) {
    constructor(s: StatBlock) : this(s.hp, s.strikeAtk, s.blastAtk, s.defense)
}

/** Hitstun / control types (60 FPS frame counts from the brief). */
enum class Hitstun(val duration: Double) {
    NONE(0.0),
    /** 18 f (0.30 s): head / upper body snaps back. Only a cover change is possible. */
    LIGHT(18.0 / 60),
    /** 28 f (0.47 s): rocking side to side inside a combo. */
    COMBO(28.0 / 60),
    /** 30 f (0.5 s): end-of-card knockback = the chain window for the next card. */
    HEAVY(30.0 / 60),
    /** Status stun: no actions and no switching. */
    STUN(2.5),
    /** Paralysis jolt: a short action interruption. */
    JOLT(0.4);

    /** Ailments lock out switching as well. */
    val isAilment: Boolean get() = this == STUN || this == JOLT
}

/** High-tier fighters' dynamic gauge (under the HP bar). */
@Serializable
enum class UniqueGaugeType(val nameZH: String) {
    @SerialName("attack") ATTACK("攻击爆发"),
    @SerialName("autoEvade") AUTO_EVADE("自动闪避"),
    @SerialName("counter") COUNTER("受击反制"),
    @SerialName("release") RELEASE("形态充能"),
}

// MARK: - Equipment

enum class EquipStat(val nameZH: String) {
    STRIKE_ATK("打击攻击"), BLAST_ATK("射击攻击"), HP("最大体力"), DEFENSE("防御"),
    SPECIAL_DAMAGE("必杀伤害"), ULTIMATE_DAMAGE("究极伤害"), KI_RECOVERY("气力回复"), DAMAGE_CUT("伤害减免"),
    /** +x pure damage per teammate sharing the equipment's tag. */
    PURE_DAMAGE("同标签纯伤害"),
}

sealed class EquipRestriction {
    data object None : EquipRestriction()
    data class OfElement(val element: Element) : EquipRestriction()
    data class OfRarity(val rarities: List<Rarity>) : EquipRestriction()
    data class OfTag(val tag: Tag) : EquipRestriction()
}

data class EquipSlotSpec(val stat: EquipStat, val lower: Double, val upper: Double)

data class EquipmentTemplate(
    val id: String,
    val nameZH: String,
    val nameEN: String,
    val restriction: EquipRestriction = EquipRestriction.None,
    /** Tag counted by a pure-damage slot. */
    val pureTag: Tag = Tag.STAR_WARRIOR,
    val slots: List<EquipSlotSpec>,
) {
    fun canEquip(def: FighterDef): Boolean = when (val r = restriction) {
        EquipRestriction.None -> true
        is EquipRestriction.OfElement -> def.element == r.element
        is EquipRestriction.OfRarity -> def.rarity in r.rarities
        is EquipRestriction.OfTag -> r.tag in def.tags
    }
}

/** Roll quality bead per slot: green < 75 %, gold 75–92 %, red ≥ 93 % of the slot's range. */
enum class Bead { GREEN, GOLD, RED }

enum class EquipGrade(val label: String) { B("B"), A("A"), S("S"), Z("Z"), Z_PLUS("Z+"), GODLY("神") }

/** An owned piece of equipment: rolled slots stored as fractions (0…1) of each slot's range. */
@Serializable
class EquipmentItem(val id: Int, val templateID: String, @SerialName("rolls") private var _rolls: List<Double>) {
    init {
        _rolls = _rolls.map { it.coerceIn(0.0, 1.0) }
    }

    val rolls: List<Double> get() = _rolls

    val template: EquipmentTemplate? get() = EquipmentCatalog.byID(templateID)

    fun value(slot: Int): Double {
        val t = template ?: return 0.0
        if (slot !in t.slots.indices || slot !in rolls.indices) return 0.0
        val s = t.slots[slot]
        return s.lower + rolls[slot] * (s.upper - s.lower)
    }

    fun bead(slot: Int): Bead = bead(rolls.getOrElse(slot) { 0.0 })

    /** Godly needs all three slots red; otherwise by the average roll. */
    val grade: EquipGrade
        get() {
            if (rolls.size == 3 && rolls.all { it >= 0.93 }) return EquipGrade.GODLY
            val avg = rolls.sum() / max(1, rolls.size)
            return when {
                avg < 0.55 -> EquipGrade.B
                avg < 0.7 -> EquipGrade.A
                avg < 0.82 -> EquipGrade.S
                avg < 0.9 -> EquipGrade.Z
                else -> EquipGrade.Z_PLUS
            }
        }

    /** Slot remover: reroll slot 2 or 3 (index 1 / 2). Secure upgrade never rolls lower than before. */
    fun reforge(slot: Int, secure: Boolean, rng: SplitMix64) {
        if (!(slot == 1 || slot == 2) || slot !in rolls.indices) return
        val old = rolls[slot]
        val r = rolls.toMutableList()
        r[slot] = if (secure) old + rng.unit() * (1 - old) else rng.unit()
        _rolls = r
    }

    fun copy(): EquipmentItem = EquipmentItem(id, templateID, rolls)
    override fun equals(other: Any?) = other is EquipmentItem && other.id == id && other.templateID == templateID && other.rolls == rolls
    override fun hashCode() = id * 31 + templateID.hashCode()

    companion object {
        fun bead(fraction: Double): Bead = if (fraction >= 0.93) Bead.RED else if (fraction >= 0.75) Bead.GOLD else Bead.GREEN

        fun roll(templateID: String, id: Int, rng: SplitMix64): EquipmentItem {
            val n = EquipmentCatalog.byID(templateID)?.slots?.size ?: 3
            return EquipmentItem(id, templateID, List(n) { rng.unit() })
        }
    }
}

/** Sum of equipment effects on one wearer. */
internal class EquipmentTotals {
    var strikeAtk = 0.0; var blastAtk = 0.0; var hp = 0.0; var defense = 0.0
    var specialDamage = 0.0; var ultimateDamage = 0.0; var kiRecovery = 0.0; var damageCut = 0.0; var pure = 0.0

    fun add(item: EquipmentItem, wearer: FighterDef, team: List<FighterDef>) {
        val t = item.template ?: return
        if (!t.canEquip(wearer)) return
        t.slots.forEachIndexed { i, slot ->
            val v = item.value(i)
            when (slot.stat) {
                EquipStat.STRIKE_ATK -> strikeAtk += v
                EquipStat.BLAST_ATK -> blastAtk += v
                EquipStat.HP -> hp += v
                EquipStat.DEFENSE -> defense += v
                EquipStat.SPECIAL_DAMAGE -> specialDamage += v
                EquipStat.ULTIMATE_DAMAGE -> ultimateDamage += v
                EquipStat.KI_RECOVERY -> kiRecovery += v
                EquipStat.DAMAGE_CUT -> damageCut += v
                EquipStat.PURE_DAMAGE -> {
                    val mates = team.count { it.id != wearer.id && t.pureTag in it.tags }
                    pure += v * mates
                }
            }
        }
    }
}

/** The 10 first-release equipment templates. */
object EquipmentCatalog {
    private fun s(stat: EquipStat, lo: Double, hi: Double) = EquipSlotSpec(stat, lo, hi)

    val all: List<EquipmentTemplate> = listOf(
        EquipmentTemplate("eq.fist", "斗魂拳套", "Fighting Spirit Gauntlets",
            slots = listOf(s(EquipStat.STRIKE_ATK, 0.08, 0.16), s(EquipStat.STRIKE_ATK, 0.04, 0.10), s(EquipStat.DEFENSE, 0.03, 0.08))),
        EquipmentTemplate("eq.core", "星核气珠", "Star Core Orb",
            slots = listOf(s(EquipStat.BLAST_ATK, 0.08, 0.16), s(EquipStat.BLAST_ATK, 0.04, 0.10), s(EquipStat.KI_RECOVERY, 0.03, 0.08))),
        EquipmentTemplate("eq.armor", "陨铁战甲", "Meteor-Iron Armor",
            slots = listOf(s(EquipStat.HP, 0.06, 0.14), s(EquipStat.DEFENSE, 0.05, 0.12), s(EquipStat.DAMAGE_CUT, 0.02, 0.06))),
        EquipmentTemplate("eq.halo", "必杀光环", "Special Art Halo",
            slots = listOf(s(EquipStat.SPECIAL_DAMAGE, 0.10, 0.25), s(EquipStat.STRIKE_ATK, 0.03, 0.08), s(EquipStat.BLAST_ATK, 0.03, 0.08))),
        EquipmentTemplate("eq.crown", "究极王冠", "Ultimate Crown", EquipRestriction.OfRarity(listOf(Rarity.LL, Rarity.UL)),
            slots = listOf(s(EquipStat.ULTIMATE_DAMAGE, 0.15, 0.35), s(EquipStat.SPECIAL_DAMAGE, 0.05, 0.15), s(EquipStat.HP, 0.04, 0.10))),
        EquipmentTemplate("eq.flame", "赤焰纹章", "Crimson Crest", EquipRestriction.OfElement(Element.RED),
            slots = listOf(s(EquipStat.STRIKE_ATK, 0.10, 0.20), s(EquipStat.BLAST_ATK, 0.06, 0.12), s(EquipStat.KI_RECOVERY, 0.03, 0.08))),
        EquipmentTemplate("eq.frost", "霜极纹章", "Frost Crest", EquipRestriction.OfElement(Element.BLU),
            slots = listOf(s(EquipStat.BLAST_ATK, 0.10, 0.20), s(EquipStat.DEFENSE, 0.06, 0.12), s(EquipStat.DAMAGE_CUT, 0.02, 0.05))),
        EquipmentTemplate("eq.pure", "星际战士徽记", "Star Warrior Insignia", EquipRestriction.OfTag(Tag.STAR_WARRIOR), Tag.STAR_WARRIOR,
            slots = listOf(s(EquipStat.PURE_DAMAGE, 0.03, 0.05), s(EquipStat.STRIKE_ATK, 0.04, 0.10), s(EquipStat.BLAST_ATK, 0.04, 0.10))),
        EquipmentTemplate("eq.wind", "疾风护符", "Gale Charm",
            slots = listOf(s(EquipStat.KI_RECOVERY, 0.06, 0.15), s(EquipStat.HP, 0.03, 0.08), s(EquipStat.DEFENSE, 0.03, 0.08))),
        EquipmentTemplate("eq.relic", "传说圣遗物", "Legendary Relic", EquipRestriction.OfRarity(listOf(Rarity.UL)),
            slots = listOf(s(EquipStat.STRIKE_ATK, 0.08, 0.18), s(EquipStat.BLAST_ATK, 0.08, 0.18), s(EquipStat.ULTIMATE_DAMAGE, 0.10, 0.25))),
    )

    fun byID(id: String): EquipmentTemplate? = all.firstOrNull { it.id == id }
}

// MARK: - Progression

/** Z ability: a tag-scoped bonus to strike / blast attack and defense; tier I–IV unlocks with stars. */
data class ZAbility(val tag: Tag, val tiers: List<Double>) {
    fun value(stars: Int): Double = tiers[min(tiers.size - 1, tier(stars))]

    companion object {
        /** Tier index unlocked at a star count: I from 1★, II at 3★, III at 6★, IV at 14★. */
        fun tier(stars: Int): Int = if (stars >= 14) 3 else if (stars >= 6) 2 else if (stars >= 3) 1 else 0
    }
}

object Progression {
    const val MAX_LEVEL = 5000
    const val MAX_STARS = 14

    /** CurrentStat = BaseStat_Lv1 × (1 + (Level − 1) / 4999 × 9) */
    fun levelFactor(level: Int): Double {
        val l = level.coerceIn(1, MAX_LEVEL).toDouble()
        return 1 + (l - 1) / (MAX_LEVEL - 1) * 9
    }

    /** Each star above 1★ adds +3 % (14★ = +39 %). */
    fun starFactor(stars: Int): Double = 1 + 0.03 * (stars.coerceIn(1, MAX_STARS) - 1)

    fun baseStats(def: FighterDef, level: Int, stars: Int): StatBlock = def.baseLv1.scaled(levelFactor(level) * starFactor(stars))

    /** Equipment slots unlocked: 1, a 2nd at Lv.1000, a 3rd at Lv.3000. */
    fun equipmentSlots(level: Int): Int = if (level >= 3000) 3 else if (level >= 1000) 2 else 1

    /** Star-up cost in star souls for going from `stars` to `stars + 1`. */
    fun starCost(from: Int): Int = 10 + from * 10
}

/** One fighter as brought into battle. */
data class FighterLoadout(
    val def: FighterDef,
    var level: Int = Progression.MAX_LEVEL,
    var stars: Int = 7,
    var equipment: List<EquipmentItem> = emptyList(),
)

/** Resolves a team's final battle stats: Z abilities with the leader rule, Ultra ability, equipment. */
object TeamBuild {
    /** Leader (index 0) gets every teammate's Z regardless of tags; the leader's Z covers the whole team. */
    fun zBonus(member: Int, team: List<FighterLoadout>): Double {
        if (member !in team.indices) return 0.0
        var total = 0.0
        team.forEachIndexed { i, provider ->
            val z = provider.def.zAbility
            if (i == 0 || member == 0 || z.tag in team[member].def.tags) total += z.value(provider.stars)
        }
        return total
    }

    /** UL leader: +30 % damage & Ki recovery for the team; UL elsewhere: +10 % per other teammate sharing a tag. */
    fun ultraBonus(team: List<FighterLoadout>): Double {
        var best = 0.0
        team.forEachIndexed { i, m ->
            if (m.def.rarity != Rarity.UL) return@forEachIndexed
            if (i == 0) best = max(best, 0.3)
            else {
                val sharing = team.indices.count { j -> j != i && team[j].def.tags.any { it in m.def.tags } }
                best = max(best, 0.1 * sharing)
            }
        }
        return best
    }

    fun finalStats(team: List<FighterLoadout>): List<FinalStats> {
        val ultra = ultraBonus(team)
        return team.indices.map { i ->
            val m = team[i]
            val base = Progression.baseStats(m.def, m.level, m.stars)
            val z = zBonus(i, team)
            val eq = EquipmentTotals()
            for (item in m.equipment.take(Progression.equipmentSlots(m.level))) eq.add(item, m.def, team.map { it.def })
            // FinalATK = Base × (1 + Z% + BaseEquip%) × (1 + PureEquip%)
            FinalStats(
                hp = base.hp * (1 + z + eq.hp),
                strikeAtk = base.strikeAtk * (1 + z + eq.strikeAtk) * (1 + eq.pure),
                blastAtk = base.blastAtk * (1 + z + eq.blastAtk) * (1 + eq.pure),
                defense = base.defense * (1 + z + eq.defense),
                damageUp = ultra,
                kiRecoveryUp = ultra + eq.kiRecovery,
                damageCut = eq.damageCut,
                specialDamageUp = eq.specialDamage,
                ultimateDamageUp = eq.ultimateDamage,
            )
        }
    }
}

/** Small deterministic RNG (SplitMix64) so battles and tests are reproducible. */
class SplitMix64(seed: Long) {
    var state: ULong = seed.toULong()

    fun next(): ULong {
        state += 0x9E3779B97F4A7C15uL
        var z = state
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
        return z xor (z shr 31)
    }

    /** Uniform in [0, 1). */
    fun unit(): Double = (next() shr 11).toDouble() / (1L shl 53).toDouble()
    fun chance(p: Double): Boolean = unit() < p
    fun int(n: Int): Int = if (n <= 1) 0 else (next() % n.toULong()).toInt()
}

/** Swift's `.rounded()` (half away from zero). */
internal fun Double.roundedHalfAway(): Double = if (this >= 0) kotlin.math.floor(this + 0.5) else -kotlin.math.floor(-this + 0.5)
