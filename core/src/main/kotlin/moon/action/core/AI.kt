package moon.action.core

import kotlin.math.max
import kotlin.math.min

enum class Difficulty(
    /** Chance to vanish an incoming card attack. */
    val vanishChance: Double,
    /** Clash bar value the AI aims to lock at (0…999). */
    val clashTarget: Int,
    /** Reaction delay before acting on a warning. */
    val reaction: Double,
    /** Pause between decisions while neutral. */
    val thinkLower: Double,
    val thinkUpper: Double,
    /** Chance to chain another card when a card connects. */
    val chainChance: Double,
    val nameZH: String,
    val raw: String,
) {
    NOVICE(0.25, 550, 0.32, 0.9, 1.6, 0.3, "新手", "novice"),
    STANDARD(0.55, 780, 0.20, 0.55, 1.1, 0.6, "标准", "standard"),
    CHALLENGE(0.8, 920, 0.12, 0.3, 0.7, 0.85, "挑战", "challenge");

    companion object {
        fun of(raw: String): Difficulty = entries.firstOrNull { it.raw == raw } ?: STANDARD
    }
}

/** Utility-scored decision maker driving one side through the same inputs as a player. */
class AIController(val side: Int, var difficulty: Difficulty) {
    private var nextThink = 1.2
    private var vanishAt: Double? = null
    private var decidedThreat = false
    private var chargeUntilKi: Double? = null
    private var lastChainCheck = -1.0
    private var routeStart: Double? = null
    private var routeStage = 0

    /** Call once per rendered frame after `engine.advance`. */
    fun update(e: BattleEngine, events: Events) {
        if (e.over) return
        // Clash: lock the bar near the top (better AI waits for a higher value).
        val c = e.clash
        if (c != null) {
            if (c.scores[side] == null) {
                val v = c.bar(e.time)
                if ((v >= difficulty.clashTarget && e.rng.chance(0.35)) || e.time > c.end - 0.3) e.apply(Input.ClashTap, side, events)
            }
            return
        }
        // Rising Rush: defender guesses after a short "thinking" delay; attacker's pick is random.
        val r = e.rush
        if (r != null) {
            if (r.landed && r.attacker != side && r.guess == null && e.time > r.guessUntil - Tune.rushGuessTime + 1.2) {
                e.apply(Input.RushGuess(e.rng.int(4)), side, events)
            }
            return
        }
        val me = e.sides[side].current
        if (e.abilityReady(side) && me.canAct && e.rng.chance(0.02)) {
            e.apply(Input.MainAbilityInput, side, events)
            return
        }
        // Unleash the Rising Rush on an opening.
        if (e.canRush(side) && (e.sides[1 - side].current.phase == FighterPhase.STUNNED || e.rng.chance(0.002))) {
            e.apply(Input.RisingRush, side, events)
            return
        }
        // Defense: decide once per threat whether to vanish, then react after a human-like delay.
        val lead = e.incomingThreat(side)
        if (lead != null && lead <= Tune.warningWindowUpper) {
            if (!decidedThreat) {
                decidedThreat = true
                if (me.vanish >= Tune.vanishCost && e.rng.chance(difficulty.vanishChance)) {
                    vanishAt = e.time + min(difficulty.reaction, max(0.0, lead - 0.05))
                }
            }
        } else {
            decidedThreat = false
        }
        // Tag out when low on HP (or, on Challenge, at an element disadvantage).
        val disadvantaged = difficulty == Difficulty.CHALLENGE &&
            Element.matchup(me.def.element, e.sides[1 - side].current.def.element) == Element.Matchup.DISADVANTAGE
        if (me.hp < me.maxHP * 0.35 || disadvantaged) {
            val mate = bestTeammate(e)
            if (mate != null) {
                val comboed = me.phase == FighterPhase.STUNNED
                if ((comboed && e.rng.chance(if (difficulty == Difficulty.CHALLENGE) 0.04 else 0.015)) ||
                    (me.canAct && e.time >= nextThink && e.rng.chance(0.5))) {
                    if (e.apply(Input.SwitchTo(mate), side, events)) {
                        nextThink = e.time + 0.6
                        return
                    }
                }
            }
        }
        val at = vanishAt
        if (at != null && e.time >= at) {
            vanishAt = null
            e.apply(Input.Sidestep(if (e.rng.chance(0.5)) 1 else -1), side, events)
            return
        }
        // Charging until the Ki target, unless threatened.
        if (me.phase == FighterPhase.CHARGING) {
            val target = chargeUntilKi
            if (target != null && e.sides[side].ki < target && e.incomingThreat(side) == null) return
            chargeUntilKi = null
            e.apply(Input.ChargeEnd, side, events)
        }
        // Challenge AI: side-step combo route (dash → side-step → card within 0.42 s).
        val t0 = routeStart
        if (t0 != null) {
            val dt = e.time - t0
            if (routeStage == 1 && dt >= 0.07) {
                routeStage = 2
                e.apply(Input.Sidestep(if (e.rng.chance(0.5)) 1 else -1), side, events)
            } else if (routeStage == 2 && dt >= 0.2) {
                routeStart = null
                routeStage = 0
                bestSlot(e, chaining = true)?.let { e.apply(Input.Play(it), side, events) }
            } else if (dt > 0.4) {
                routeStart = null
                routeStage = 0
            }
            return
        }
        // Rising Rush on a stunned opponent.
        if (e.canRush(side) && e.sides[1 - side].current.phase == FighterPhase.STUNNED && e.routeOpen(side)) {
            e.apply(Input.RisingRush, side, events)
            return
        }
        if (difficulty == Difficulty.CHALLENGE && e.routeOpen(side) && e.time > lastChainCheck && e.rng.chance(0.5) &&
            e.sides[side].ki >= 25 && e.apply(Input.MoveForward, side, events)) {
            routeStart = e.time
            routeStage = 1
            lastChainCheck = e.time + 1
            return
        }
        // Offense: chain off a connecting card.
        val act = me.action
        if (me.phase == FighterPhase.ACTING && act != null && act.chainable(e.time) && e.time > lastChainCheck) {
            lastChainCheck = act.lastHitTime + 1
            if (e.sides[1 - side].current.phase == FighterPhase.STUNNED && e.rng.chance(difficulty.chainChance)) {
                bestSlot(e, chaining = true)?.let { e.apply(Input.Play(it), side, events) }
            }
            return
        }
        if (!me.canAct || e.time < nextThink) return
        nextThink = e.time + difficulty.thinkLower + e.rng.unit() * (difficulty.thinkUpper - difficulty.thinkLower)
        val slot = bestSlot(e, chaining = false)
        if (slot != null) {
            e.apply(Input.Play(slot), side, events)
        } else if (e.sides[side].ki < 40 && e.zone != Zone.CLOSE) {
            chargeUntilKi = 60 + e.rng.unit() * 30
            e.apply(Input.ChargeBegin, side, events)
        } else if (e.zone == Zone.LONG || (e.zone == Zone.MID && e.rng.chance(0.4))) {
            e.apply(Input.MoveForward, side, events)
        } else {
            e.apply(Input.Tap, side, events)
        }
    }

    /** Healthiest teammate that can be tagged in right now (prefers element advantage). */
    fun bestTeammate(e: BattleEngine): Int? {
        val foe = e.sides[1 - side].current.def.element
        var best: Pair<Int, Double>? = null
        for (i in e.sides[side].team.indices) {
            if (!e.canSwitch(side, i)) continue
            val f = e.sides[side].team[i]
            var score = f.hp / f.maxHP
            if (Element.matchup(f.def.element, foe) == Element.Matchup.ADVANTAGE) score += 0.3
            if (best == null || score > best.second) best = i to score
        }
        return best?.first
    }

    /** Utility score of each playable card for the current situation. */
    fun bestSlot(e: BattleEngine, chaining: Boolean): Int? {
        var best: Pair<Int, Double>? = null
        for (slot in 0..3) {
            if (!e.canPlay(side, slot)) continue
            val c = e.sides[side].hand[slot]?.card ?: continue
            var score = when (c.kind) {
                CardKind.STRIKE -> if (e.zone == Zone.LONG) 1.2 else 2.0
                CardKind.BLAST -> if (e.zone == Zone.CLOSE) 1.0 else 1.8
                CardKind.SPECIAL -> if (e.sides[side].ki >= 70) 2.4 else 0.6
                CardKind.ULTIMATE -> 3.0
                CardKind.SUPPORT -> {
                    val me = e.sides[side].current
                    if (c.support is SupportEffect.TeamHeal) (if (me.hp < me.maxHP * 0.6) 2.2 else 0.3) else (if (chaining) 0.1 else 1.0)
                }
            }
            if (chaining && c.kind == CardKind.SUPPORT) score *= 0.1
            score += e.rng.unit() * 0.4
            if (best == null || score > best.second) best = slot to score
        }
        return best?.first
    }
}
