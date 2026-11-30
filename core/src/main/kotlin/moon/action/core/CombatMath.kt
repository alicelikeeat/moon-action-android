package moon.action.core

import kotlin.math.max
import kotlin.math.pow

/** Tuning constants (seconds / Ki / gauge points). One Timer Count = 1 second. */
object Tune {
    const val step = 1.0 / 60.0
    const val maxFrameDT = 1.0 / 30.0
    const val battleTime = 180.0
    const val kiMax = 100.0
    const val kiRegen = 8.0
    const val chargeRate = 32.0
    const val vanishMax = 100.0
    const val vanishRegen = 6.0
    const val vanishCost = 100.0
    const val warningWindowLower = 0.35
    const val warningWindowUpper = 0.5
    const val switchCooldown = 10.0
    const val moveTime = 0.3
    /** Forward dash travel (swipe up), cancellable by a card. */
    const val dashTime = 0.28
    /** Recovery at the end of a back dash. */
    const val backDashRecovery = 0.15
    const val paralysisChance = 0.25
    /** After whiffing into a vanish: cards locked this long (taps / vanishes still allowed). */
    const val whiffCardLock = 0.45
    /** Gap (metres) used for each zone when moving into it. */
    val zoneGap: Map<Zone, Double> = mapOf(Zone.CLOSE to 2.2, Zone.MID to 6.5, Zone.LONG to 12.0)
    const val dashGap = 1.6
    const val closeMax = 4.0
    const val midMax = 9.5

    // Combo routes
    const val inputBuffer = 0.25
    const val sideStepWindow = 0.42
    const val dropWindow = 0.45
    const val sideStepKi = 8.0
    const val sideStepVanish = 10.0
    const val sideStepDraw = 0.3
    const val chargeStepKi = 15.0
    const val chargeStepHoldLower = 0.25
    const val chargeStepHoldUpper = 0.38

    // Gauges, clash, rush
    const val attackGaugePerCard = 25.0
    const val attackBurstKi = 40.0
    const val attackBurstDuration = 10.0
    const val attackBurstDamage = 0.25
    const val autoEvadeRegen = 6.0
    const val autoEvadeCost = 35.0
    const val counterPerHit = 15.0
    const val counterRegen = 3.0
    const val counterMaxUses = 3
    const val releasePerCard = 12.0
    const val releaseChargeRate = 10.0
    const val overloadDamage = 0.3
    const val clashDuration = 3.0
    const val clashWindow = 0.3
    const val rushOrbs = 7
    const val rushStartup = 0.6
    const val rushGuessTime = 3.0
    const val rushPower = 9.0

    fun gapOf(z: Zone): Double = zoneGap.getValue(z)
}

enum class Zone {
    CLOSE, MID, LONG;

    val closer: Zone get() = entries[max(0, ordinal - 1)]
    val farther: Zone get() = entries[minOf(2, ordinal + 1)]

    companion object {
        fun of(gap: Double): Zone = if (gap < Tune.closeMax) CLOSE else if (gap < Tune.midMax) MID else LONG
    }
}

object CombatMath {
    /** Combo compensation by card order within one combo (1-based): 100 → 95 → 85 → 75 → 65 → 50 %. */
    val comboTable = listOf(1.0, 0.95, 0.85, 0.75, 0.65, 0.5)

    fun comboScale(cardIndex: Int): Double = comboTable[minOf(comboTable.size - 1, max(0, cardIndex - 1))]

    /** Hit-count compensation: full damage for the first 10 hits, then −2.5 % per hit (compounded), floor 3 %. */
    const val freeHits = 10
    const val perHitDecay = 0.975
    const val minHitScale = 0.03

    fun hitScale(comboHit: Int): Double {
        val extra = max(0, comboHit - freeHits)
        return max(minHitScale, perHitDecay.pow(extra.toDouble()))
    }

    fun comboTotal(cardIndex: Int, comboHit: Int): Double = comboScale(cardIndex) * hitScale(comboHit)

    const val critFactor = 1.25
    const val varianceLower = 0.97
    const val varianceUpper = 1.03

    /**
     * Layered damage:
     * Raw = max(1, ATK × CardMultiplier − DEF × 0.55)
     * Buff = (1 + DamageUp) × max(0.2, 1 − max(0, DamageCut − CutPenetration))
     * Final = Int(Raw × Buff × Element × Combo × Crit × Variance)
     */
    fun damage(
        attack: Double, cardMultiplier: Double, defense: Double,
        damageUp: Double = 0.0, damageCut: Double = 0.0, cutPenetration: Double = 0.0,
        attacker: Element, defender: Element, cardIndex: Int = 1, comboHit: Int = 1,
        crit: Boolean = false, variance: Double = 1.0,
    ): Double {
        val raw = max(1.0, attack * cardMultiplier - defense * 0.55)
        val buff = (1 + damageUp) * max(0.2, 1 - max(0.0, damageCut - cutPenetration))
        val element = Element.damageMultiplier(attacker, defender)
        val v = raw * buff * element * comboTotal(cardIndex, comboHit) * (if (crit) critFactor else 1.0) * variance
        return v.toLong().toDouble()
    }
}
