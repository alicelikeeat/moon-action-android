package moon.action.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Strike clash: both strike cards collided. */
class ClashState(val start: Double, val end: Double) {
    val scores: Array<Int?> = arrayOf(null, null)

    /** Bar position 0…999 at a time (fast back-and-forth, one sweep every 0.6 s). */
    fun bar(at: Double): Int {
        val u = ((at - start) / 0.6) % 2.0
        val tri = if (u < 1) u else 2 - u
        return (tri * 999).roundedHalfAway().toInt()
    }
}

/** Rising Rush in progress. */
class RushState(val attacker: Int, val impact: Double, var pick: Int) {
    var guessUntil = 0.0
    var guess: Int? = null
    var landed = false
}

// MARK: Unique gauges

internal fun BattleEngine.gaugeType(s: Int): UniqueGaugeType? = sides[s].current.def.gauge

/** Extra damage-up from gauges (attack burst / overload). */
fun BattleEngine.gaugeDamageBonus(s: Int): Double {
    val f = sides[s].current
    return (if (time < f.attackBurstUntil) Tune.attackBurstDamage else 0.0) + (if (f.overload) Tune.overloadDamage else 0.0)
}

internal fun BattleEngine.addGauge(s: Int, amount: Double, events: Events) {
    val type = gaugeType(s) ?: return
    val f = sides[s].current
    if (f.isKO) return
    if (type == UniqueGaugeType.RELEASE && f.overload) return
    if (type == UniqueGaugeType.COUNTER && f.counterUses >= Tune.counterMaxUses) return
    f.gauge = min(100.0, f.gauge + amount)
    if (f.gauge < 100) return
    when (type) {
        UniqueGaugeType.ATTACK -> {
            // Burst: +40 Ki, draw a special, 10 s cover nullification and +25 % damage.
            f.gauge = 0.0
            sides[s].ki = min(Tune.kiMax, sides[s].ki + Tune.attackBurstKi)
            sides[s].coverNullUntil = max(sides[s].coverNullUntil, time + Tune.attackBurstDuration)
            f.attackBurstUntil = time + Tune.attackBurstDuration
            grantSpecial(s, events)
            events += BattleEvent.GaugeTriggered(s, UniqueGaugeType.ATTACK)
        }
        UniqueGaugeType.RELEASE -> {
            // Permanent overload form.
            f.overload = true
            sides[s].fastDrawUntil = Double.POSITIVE_INFINITY
            events += BattleEvent.GaugeTriggered(s, UniqueGaugeType.RELEASE)
        }
        else -> {}
    }
}

internal fun BattleEngine.grantSpecial(s: Int, events: Events) {
    val sp = sides[s].current.def.deck.firstOrNull { it.kind == CardKind.SPECIAL } ?: return
    val slot = sides[s].hand.indexOfFirst { it == null }.let { if (it < 0) 3 else it }
    setHand(s, slot, sp)
    events += BattleEvent.HandChanged(s)
}

/** Per-step passive gauge charge. */
internal fun BattleEngine.stepGauges(dt: Double, events: Events) {
    for (s in 0..1) {
        val f = sides[s].current
        val g = f.def.gauge ?: continue
        if (f.isKO) continue
        when (g) {
            UniqueGaugeType.AUTO_EVADE -> {
                val rate = Tune.autoEvadeRegen * if (f.phase == FighterPhase.MOVING) 2 else 1
                f.gauge = min(100.0, f.gauge + rate * dt)
            }
            UniqueGaugeType.COUNTER -> if (f.counterUses < Tune.counterMaxUses) f.gauge = min(100.0, f.gauge + Tune.counterRegen * dt)
            UniqueGaugeType.RELEASE -> if (f.phase == FighterPhase.CHARGING && !f.overload) addGauge(s, Tune.releaseChargeRate * dt, events)
            UniqueGaugeType.ATTACK -> {}
        }
    }
}

internal fun BattleEngine.gaugeOnCardPlayed(s: Int, card: ArtsCard, events: Events) {
    when (gaugeType(s)) {
        UniqueGaugeType.ATTACK -> if (card.kind == CardKind.STRIKE || card.kind == CardKind.BLAST) addGauge(s, Tune.attackGaugePerCard, events)
        UniqueGaugeType.RELEASE -> addGauge(s, Tune.releasePerCard, events)
        else -> {}
    }
}

/** Defensive gauges, checked when a card hit is about to land. Returns true if the hit is negated. */
internal fun BattleEngine.gaugeDefends(d: Int, kind: HitKind, events: Events): Boolean {
    if (kind != HitKind.STRIKE && kind != HitKind.BLAST) return false
    val t = sides[d].current
    val free = t.phase == FighterPhase.IDLE || t.phase == FighterPhase.MOVING || t.phase == FighterPhase.CHARGING
    if (t.def.gauge == UniqueGaugeType.AUTO_EVADE && t.gauge >= Tune.autoEvadeCost && free) {
        t.gauge -= Tune.autoEvadeCost
        t.phase = FighterPhase.VANISHING
        t.phaseUntil = time + 0.35
        t.invulnUntil = time + 0.5
        t.action = null
        shots.removeAll { it.target == d && it.fromCard }
        events += BattleEvent.AutoEvaded(d)
        return true
    }
    if (t.def.gauge == UniqueGaugeType.COUNTER && t.gauge >= 100 && t.counterUses < Tune.counterMaxUses) {
        val a = 1 - d
        t.gauge = 0.0
        t.counterUses += 1
        t.phase = FighterPhase.IDLE
        t.hitstun = Hitstun.NONE
        t.invulnUntil = time + 0.4
        stun(a, time + Hitstun.HEAVY.duration, Hitstun.HEAVY)
        shots.removeAll { it.owner == a }
        sides[a].comboCards = 0
        sides[a].comboHits = 0
        sides[a].combo.reset()
        moveGap(Tune.gapOf(Zone.MID) - 1.5, 0.3)
        grantSpecial(d, events)
        events += BattleEvent.GaugeTriggered(d, UniqueGaugeType.COUNTER)
        return true
    }
    return false
}

internal fun BattleEngine.gaugeOnHitTaken(d: Int, events: Events) {
    if (gaugeType(d) == UniqueGaugeType.COUNTER) addGauge(d, Tune.counterPerHit, events)
}

// MARK: Clash (both strike cards collide)

internal fun BattleEngine.checkClash(events: Events) {
    if (clash != null || rush != null) return
    val a = sides[0].current.action ?: return
    val b = sides[1].current.action ?: return
    if (sides[0].current.phase != FighterPhase.ACTING || sides[1].current.phase != FighterPhase.ACTING) return
    if (a.kind != HitKind.STRIKE || b.kind != HitKind.STRIKE || a.card == null || b.card == null) return
    if (a.done != 0 || b.done != 0 || abs(a.start - b.start) > Tune.clashWindow) return
    val c = ClashState(time, time + Tune.clashDuration)
    clash = c
    cinematicUntil = max(cinematicUntil, c.end)
    for (s in 0..1) {
        sides[s].current.action = null
        sides[s].current.phase = FighterPhase.ACTING
        sides[s].current.phaseUntil = c.end
    }
    moveGap(1.2, 0.15)
    shots.clear()
    events += BattleEvent.ClashStarted(c.end)
}

internal fun BattleEngine.lockClash(s: Int, events: Events): Boolean {
    val c = clash ?: return false
    if (c.scores[s] != null) return false
    val v = c.bar(time)
    c.scores[s] = v
    events += BattleEvent.ClashLocked(s, v)
    if (c.scores.all { it != null }) resolveClash(events)
    return true
}

internal fun BattleEngine.stepClash(events: Events) {
    val c = clash ?: return
    if (time >= c.end) resolveClash(events)
}

internal fun BattleEngine.resolveClash(events: Events) {
    val c = clash ?: return
    clash = null
    cinematicUntil = time
    val p = c.scores[0] ?: 0
    val e = c.scores[1] ?: 0
    val w: Int? = if (p == e) null else if (p > e) 0 else 1
    for (s in 0..1) {
        sides[s].current.phase = FighterPhase.IDLE
        sides[s].current.phaseUntil = time
    }
    events += BattleEvent.ClashResolved(w, listOf(p, e))
    if (w == null) {
        moveGap(Tune.gapOf(Zone.MID), 0.3)
        return
    }
    // Winner's free follow-up: a guaranteed heavy blow, loser left in combo stun.
    landHit(w, HitKind.SPECIAL, 1.2, true, 0, 1, 0.0, 1.2, events)
}

// MARK: Rising Rush (7 orbs)

fun BattleEngine.canRush(side: Int): Boolean =
    !over && clash == null && rush == null && sides[side].orbs >= Tune.rushOrbs && (sides[side].current.canAct || routeOpen(side))

internal fun BattleEngine.startRush(s: Int, events: Events): Boolean {
    if (!canRush(s)) return false
    sides[s].orbs = 0
    val r = RushState(s, time + Tune.rushStartup, rng.int(4))
    rush = r
    cinematicUntil = max(cinematicUntil, r.impact)
    sides[s].current.action = null
    sides[s].current.phase = FighterPhase.ACTING
    sides[s].current.phaseUntil = r.impact + 0.1
    events += BattleEvent.RushStarted(s)
    return true
}

/** Attacker chooses the card the defender has to guess (optional; defaults to random). */
internal fun BattleEngine.rushPick(s: Int, slot: Int): Boolean {
    val r = rush ?: return false
    if (r.attacker != s || slot !in 0..3 || r.guess != null) return false
    r.pick = slot
    return true
}

internal fun BattleEngine.rushGuess(s: Int, slot: Int, events: Events): Boolean {
    val r = rush ?: return false
    if (!r.landed || r.attacker != 1 - s || r.guess != null || slot !in 0..3) return false
    r.guess = slot
    resolveRush(events)
    return true
}

internal fun BattleEngine.stepRush(events: Events) {
    val r = rush ?: return
    val a = r.attacker
    val d = 1 - a
    if (!r.landed && time >= r.impact) {
        val t = sides[d].current
        if (t.isKO || time < t.invulnUntil || t.phase == FighterPhase.VANISHING) {
            rush = null
            events += BattleEvent.RushMissed(a)
            return
        }
        r.landed = true
        r.guessUntil = time + Tune.rushGuessTime
        cinematicUntil = max(cinematicUntil, r.guessUntil)
        for (s in 0..1) {
            val f = sides[s].current
            f.action = null
            f.phase = if (s == a) FighterPhase.ACTING else FighterPhase.STUNNED
            f.hitstun = if (s == a) Hitstun.NONE else Hitstun.STUN
            f.phaseUntil = r.guessUntil
        }
        events += BattleEvent.RushGuessing(d, r.guessUntil)
    } else if (r.landed && time >= r.guessUntil) {
        resolveRush(events)
    }
}

internal fun BattleEngine.resolveRush(events: Events) {
    val r = rush ?: return
    rush = null
    cinematicUntil = time
    val a = r.attacker
    val d = 1 - a
    for (s in 0..1) {
        val f = sides[s].current
        f.phase = FighterPhase.IDLE
        f.hitstun = Hitstun.NONE
        f.phaseUntil = time
    }
    if (r.guess == r.pick) {
        // Read correctly: the rush is parried and the attacker is left open.
        stun(a, time + Hitstun.HEAVY.duration, Hitstun.HEAVY)
        events += BattleEvent.RushParried(d)
    } else {
        events += BattleEvent.RushFinish(a)
        // The rush finish counts as the next card of the attacker's combo (combo compensation applies).
        landHit(a, HitKind.ULTIMATE, Tune.rushPower, true, 0, sides[a].comboCards + 1, 0.0, Tune.rushPower, events)
    }
}
