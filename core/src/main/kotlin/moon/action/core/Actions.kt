package moon.action.core

import kotlin.math.max
import kotlin.math.min

/** A card (or basic attack) in progress. */
class Action(
    val card: ArtsCard?,
    val kind: HitKind,
    val start: Double,
    /** Strike / special: impact times. Blast: shot release times. */
    val times: List<Double>,
    val end: Double,
    val dashUntil: Double,
    val comboIndex: Int,
    val perHit: Double,
    val armor: Boolean,
    val bonus: Double,
) {
    var done = 0
    var counted = false
    var warned = false

    val lastHitTime: Double get() = times.lastOrNull() ?: start
    val isProjectile: Boolean get() = kind == HitKind.BLAST || (kind == HitKind.BASIC && card?.kind == CardKind.BLAST)
    /** The next card can be chained once the last hit has gone out (recovery is cancelable). */
    fun chainable(at: Double): Boolean = card != null && at >= lastHitTime
}

/** An energy shot in flight. */
class Shot(
    val owner: Int,
    val target: Int,
    val arrive: Double,
    val power: Double,
    val kind: HitKind,
    val heavy: Boolean,
    val comboIndex: Int,
    val index: Int,
    val fromCard: Boolean,
    /** The whole card's multiplier (for the per-card defense subtraction). */
    val cardTotal: Double,
) {
    var warned = false
}

// MARK: Hand

internal fun BattleEngine.drawCard(s: Int): HandCard {
    val side = sides[s]
    if (side.deck.isEmpty()) {
        val d = (side.current.def.deck + side.current.def.deck).toMutableList()
        for (i in d.size - 1 downTo 1) {
            val j = rng.int(i + 1)
            val tmp = d[i]; d[i] = d[j]; d[j] = tmp
        }
        side.deck = d
    }
    val c = side.deck.removeAt(side.deck.size - 1)
    val hc = HandCard(nextCardID, c, rng.chance(BattleEngine.orbChance))
    nextCardID += 1
    return hc
}

internal fun BattleEngine.fillHand(s: Int) {
    for (i in 0..3) if (sides[s].hand[i] == null) {
        sides[s].hand[i] = drawCard(s)
        sides[s].refillAt[i] = null
    }
}

/** New fighter in: fresh deck and hand. */
internal fun BattleEngine.refreshHand(s: Int) {
    sides[s].deck = mutableListOf()
    for (i in 0..3) sides[s].hand[i] = null
    fillHand(s)
}

internal fun BattleEngine.refillHand(s: Int, events: Events) {
    var changed = false
    for (i in 0..3) {
        val at = sides[s].refillAt[i]
        if (at != null && time >= at) {
            sides[s].hand[i] = drawCard(s)
            sides[s].refillAt[i] = null
            changed = true
        }
    }
    if (changed) events += BattleEvent.HandChanged(s)
}

internal fun BattleEngine.drawDelay(s: Int): Double =
    sides[s].current.def.drawSpeed * if (time < sides[s].fastDrawUntil) 0.5 else 1.0

/** Ki the card costs this side right now. */
fun BattleEngine.cost(card: ArtsCard, side: Int): Double =
    max(0, card.cost - if (card.kind == CardKind.BLAST) sides[side].current.def.blastDiscount else 0).toDouble()

/** Can the card in `slot` be played right now (Ki, state, chain window)? */
fun BattleEngine.canPlay(side: Int, slot: Int): Boolean {
    if (over || slot < 0 || slot >= 4) return false
    val hc = sides[side].hand[slot] ?: return false
    val f = sides[side].current
    val chaining = f.phase == FighterPhase.ACTING && (f.action?.chainable(time) ?: false)
    return (f.canAct || chaining) && time >= f.cardLockUntil && sides[side].ki >= cost(hc.card, side)
}

/** Test / ability hook: put a specific card in a hand slot. */
fun BattleEngine.setHand(side: Int, slot: Int, card: ArtsCard, orb: Boolean = false) {
    sides[side].hand[slot] = HandCard(nextCardID, card, orb)
    sides[side].refillAt[slot] = null
    nextCardID += 1
}

// MARK: Playing cards

internal fun BattleEngine.playCard(s: Int, slot: Int, events: Events): Boolean {
    if (!canPlay(s, slot)) return false
    val hc = sides[s].hand[slot] ?: return false
    val card = hc.card
    sides[s].ki -= cost(card, s)
    sides[s].hand[slot] = null
    sides[s].refillAt[slot] = time + drawDelay(s)
    if (hc.orb) sides[s].orbs = min(7, sides[s].orbs + 1)
    val d = 1 - s
    val comboIndex = if (sides[d].current.phase == FighterPhase.STUNNED) sides[s].comboCards + 1 else 1
    events += BattleEvent.CardPlayed(s, card, comboIndex)
    gaugeOnCardPlayed(s, card, events)
    events += BattleEvent.HandChanged(s)
    val f = sides[s].current
    f.action = null
    val hits = max(1, card.hits)
    when (card.kind) {
        CardKind.STRIKE -> {
            val bonus = f.nextStrikeBonus
            f.nextStrikeBonus = 0.0
            val dash = if (gap > 1.9) min(0.45, max(0.08, (gap - BattleEngine.strikeStand) / 30)) else 0.0
            if (dash > 0) {
                moveGap(BattleEngine.strikeStand, dash)
                events += BattleEvent.Dash(s, dash)
            }
            // Strike rush: quick hits ~0.1 s apart (6–8 per card).
            val times = List(hits) { time + dash + 0.1 + it * 0.1 }
            f.action = Action(card, HitKind.STRIKE, time, times, times.last() + 0.3, time + dash, comboIndex,
                card.power / hits, card.superArmor, bonus)
        }
        CardKind.BLAST -> {
            val times = List(hits) { time + 0.15 + it * 0.13 }
            f.action = Action(card, HitKind.BLAST, time, times, times.last() + 0.3, 0.0, comboIndex, card.power / hits, false, 0.0)
        }
        CardKind.SPECIAL, CardKind.ULTIMATE -> {
            val startup = if (card.kind == CardKind.ULTIMATE) 0.8 else 0.55
            cinematicUntil = time + startup
            events += BattleEvent.Cinematic(s, card)
            val times = List(hits) { time + startup + it * 0.07 }
            f.action = Action(card, if (card.kind == CardKind.ULTIMATE) HitKind.ULTIMATE else HitKind.SPECIAL, time, times,
                times.last() + 0.45, 0.0, comboIndex, card.power / hits, true, 0.0)
        }
        CardKind.SUPPORT -> {
            applySupport(s, card.support, events)
            val g = sides[s].current
            g.phase = FighterPhase.ACTING
            g.phaseUntil = time + 0.35
            return true
        }
    }
    f.phase = FighterPhase.ACTING
    f.phaseUntil = f.action?.end ?: time
    resolveRoute(s, card, f.action, events)
    // Chaining keeps the defender locked through the new card's startup.
    val first = f.action?.times?.firstOrNull()
    if (sides[d].current.phase == FighterPhase.STUNNED && first != null) {
        val impact = if (card.kind == CardKind.BLAST) first + gap / BattleEngine.shotSpeed else first
        sides[d].current.phaseUntil = max(sides[d].current.phaseUntil, impact + 0.05)
    }
    return true
}

internal fun BattleEngine.applySupport(s: Int, effect: SupportEffect?, events: Events) {
    if (effect == null) return
    val f = sides[s].current
    when (effect) {
        is SupportEffect.KiCharge -> {
            sides[s].ki = min(Tune.kiMax, sides[s].ki + effect.ki)
            f.nextStrikeBonus = effect.nextStrikeBonus
        }
        is SupportEffect.Shield -> {
            f.shieldUntil = time + effect.duration
            f.shieldReduction = effect.reduction
            if (gap < Tune.closeMax) moveGap(Tune.zoneGap[Zone.MID] ?: 6.2, 0.25)
        }
        is SupportEffect.VanishRefill -> f.vanish = min(Tune.vanishMax, f.vanish + Tune.vanishMax * effect.fraction)
        is SupportEffect.TeamHeal -> for (m in sides[s].team) if (!m.isKO) m.hp = min(m.maxHP, m.hp + m.maxHP * effect.fraction)
        is SupportEffect.FreezeCounter -> {
            f.counterUntil = time + effect.window
            f.counterStun = effect.stun
        }
        is SupportEffect.KiCoverNull -> {
            sides[s].ki = min(Tune.kiMax, sides[s].ki + effect.ki)
            sides[s].coverNullUntil = time + effect.duration
        }
        is SupportEffect.GravityBind -> {
            moveGap(Tune.zoneGap[Zone.CLOSE] ?: 2.2, 0.25)
            applyStun(1 - s, effect.duration, events)
        }
        is SupportEffect.KiBurst -> {
            sides[s].ki = min(Tune.kiMax, sides[s].ki + effect.ki)
            val o = sides[1 - s].current
            o.nextStrikeBonus = 0.0
            o.shieldUntil = 0.0
            o.damageBonus = 0.0
            o.armorUntil = 0.0
        }
    }
    events += BattleEvent.Support(s, effect)
}

// MARK: Basic attack (tap)

internal fun BattleEngine.basicAttack(s: Int, events: Events): Boolean {
    val f = sides[s].current
    if (!f.canAct) return false
    val act = if (zone == Zone.CLOSE) {
        val times = List(3) { time + 0.08 + it * 0.14 }
        Action(null, HitKind.BASIC, time, times, times.last() + 0.2, 0.0, 1, 0.55 / 3, false, 0.0)
    } else {
        val pseudo = ArtsCard("basic.shot", "Ki Shot", "试探气弹", CardKind.BLAST, cost = 0, power = 0.5, hits = 1)
        Action(pseudo, HitKind.BASIC, time, listOf(time + 0.1), time + 0.35, 0.0, 1, 0.5, false, 0.0)
    }
    f.action = act
    f.phase = FighterPhase.ACTING
    f.phaseUntil = act.end
    return true
}

// MARK: Vanish / sidestep

/** Soonest incoming card impact on side `s` (seconds from now), if any. */
fun BattleEngine.incomingThreat(on: Int): Double? {
    var best: Double? = null
    val a = sides[1 - on].current
    val act = a.action
    if (act != null && act.card != null && !act.isProjectile && act.done < act.times.size) best = act.times[act.done] - time
    for (sh in shots) if (sh.target == on && sh.fromCard) {
        val lead = sh.arrive - time
        if (best == null || lead < best) best = lead
    }
    return best?.let { max(0.0, it) }
}

internal fun BattleEngine.sidestep(s: Int, dir: Int, events: Events): Boolean {
    val f = sides[s].current
    if (routeOpen(s)) {
        // Side-step combo route: arc around the stunned opponent (no vanish needed).
        noteRouteStep(s, ComboStep.SIDE)
        f.action = null
        f.phase = FighterPhase.MOVING
        f.pendingRecovery = 0.0
        f.phaseUntil = time + 0.12
        events += BattleEvent.Sidestepped(s, dir)
        return true
    }
    if (!f.canAct) return false
    val lead = incomingThreat(s)
    if (lead != null && lead <= Tune.warningWindowUpper && f.vanish >= Tune.vanishCost) {
        // Vanishing step: blink behind the attack, the attacker whiffs and is left open.
        f.vanish -= Tune.vanishCost
        f.phase = FighterPhase.VANISHING
        f.phaseUntil = time + 0.35
        f.invulnUntil = time + 0.4
        f.action = null
        if (f.def.has(Passive.VanishCrit)) f.guaranteedCrit = true
        val a = 1 - s
        val act = sides[a].current.action
        if (act != null && !act.isProjectile && act.card != null) {
            // Whiff: the attacker can't play cards for a moment but can still tap or vanish back.
            val at = sides[a].current
            at.action = null
            at.phase = FighterPhase.IDLE
            at.cardLockUntil = time + Tune.whiffCardLock
            events += BattleEvent.Whiff(a)
        }
        shots.removeAll { it.target == s && it.fromCard }
        events += BattleEvent.Vanished(s)
        return true
    }
    f.phase = FighterPhase.MOVING
    f.pendingRecovery = 0.0
    f.phaseUntil = time + 0.25
    events += BattleEvent.Sidestepped(s, dir)
    return true
}

// MARK: Simulation of attacks

internal fun BattleEngine.stepActions(events: Events) {
    for (s in 0..1) {
        var act = sides[s].current.action ?: continue
        if (sides[s].current.phase != FighterPhase.ACTING) continue
        while (act.done < act.times.size && time >= act.times[act.done]) {
            val i = act.done
            act.done += 1
            val last = act.done == act.times.size
            if (act.isProjectile) {
                val travel = max(0.05, gap / BattleEngine.shotSpeed)
                val big = act.card?.hits == 1 && act.kind == HitKind.BLAST
                shots += Shot(s, 1 - s, time + travel, act.perHit, act.kind, last && act.kind == HitKind.BLAST, act.comboIndex,
                    i, act.kind == HitKind.BLAST, act.card?.power ?: act.perHit)
                events += BattleEvent.ShotFired(s, travel, big)
            } else {
                events += BattleEvent.Swing(s, act.kind, i, last && act.kind != HitKind.BASIC)
                strikeLands(s, act, i, last, events)
            }
            act = sides[s].current.action ?: break   // interrupted (countered / KO)
        }
    }
}

internal fun BattleEngine.strikeLands(s: Int, act: Action, i: Int, last: Boolean, events: Events) {
    val d = 1 - s
    val t = sides[d].current
    if (t.isKO || time < t.invulnUntil || t.phase == FighterPhase.VANISHING) return
    // Attack tracking: committed melee hits home in instead of whiffing.
    if ((act.kind == HitKind.STRIKE || act.kind == HitKind.BASIC) && gap > BattleEngine.strikeReach) {
        if (gap > BattleEngine.strikeReach + 3) return
        moveGap(BattleEngine.strikeStand, 0.04)
        gap = BattleEngine.strikeStand
    }
    val heavy = last && act.kind != HitKind.BASIC
    landHit(s, act.kind, act.perHit * if (heavy) 1.3 else 1.0, heavy, i, act.comboIndex, act.bonus,
        act.card?.power ?: (act.perHit * act.times.size), events)
}

internal fun BattleEngine.stepShots(events: Events) {
    if (shots.isEmpty()) return
    val remaining = mutableListOf<Shot>()
    for (sh in shots.toList()) {
        if (time < sh.arrive) { remaining += sh; continue }
        val t = sides[sh.target].current
        if (t.isKO || time < t.invulnUntil || t.phase == FighterPhase.VANISHING) continue
        val act = t.action
        if (act != null && t.phase == FighterPhase.ACTING) {
            // Super-armored strikes plow through blasts; any card attack shrugs off basic shots.
            if (act.kind == HitKind.STRIKE && act.armor && act.done == 0) {
                events += BattleEvent.ArmorBreak(sh.target)
                continue
            }
            if (sh.kind == HitKind.BASIC && act.card != null && act.kind != HitKind.BASIC) continue
        }
        landHit(sh.owner, sh.kind, sh.power, sh.heavy, sh.index, sh.comboIndex, 0.0, sh.cardTotal, events)
    }
    shots = remaining
}

/** Warn the defender 0.35–0.5 s before a card attack lands ("!"). */
internal fun BattleEngine.stepWarnings(events: Events) {
    val lead = Tune.warningWindowUpper
    for (s in 0..1) {
        val d = 1 - s
        val act = sides[s].current.action ?: continue
        if (act.card != null && act.kind != HitKind.BASIC && !act.isProjectile && !act.warned && act.done < act.times.size &&
            act.times[act.done] - time <= lead) {
            act.warned = true
            events += BattleEvent.Warning(d, act.times[act.done] - time)
        }
    }
    val warnedTargets = mutableSetOf<Int>()
    for (sh in shots) {
        if (!sh.fromCard || sh.warned || sh.arrive - time > lead) continue
        for (o in shots) if (o.owner == sh.owner) o.warned = true
        if (warnedTargets.add(sh.target)) events += BattleEvent.Warning(sh.target, sh.arrive - time)
    }
}

// MARK: Hits

internal fun BattleEngine.landHit(s: Int, kind: HitKind, power: Double, heavy: Boolean, index: Int, comboIndex: Int,
                                  bonus: Double, cardTotal: Double = 0.0, events: Events) {
    val d = 1 - s
    val t = sides[d].current
    val a = sides[s].current
    // Counter stance (green card): negate the hit and freeze the attacker.
    if (time < t.counterUntil && kind != HitKind.BASIC) {
        t.counterUntil = 0.0
        stun(s, time + t.counterStun, Hitstun.STUN)
        shots.removeAll { it.owner == s }
        events += BattleEvent.Countered(d)
        return
    }
    val crit = a.guaranteedCrit || rng.chance(BattleEngine.critChance)
    a.guaranteedCrit = false
    if (gaugeDefends(d, kind, events)) return
    val reduction = if (time < t.shieldUntil) t.shieldReduction else 0.0
    // Interrupt: a card attack caught before its first hit is cancelled (unless super-armored).
    val interruptedCard = t.action?.let { it.card != null && it.done == 0 && it.kind != HitKind.BASIC } ?: false
    // Light hitstun for an opening basic jab, combo stun inside a string, heavy knockback on the final hit.
    val stunType = if (time < t.armorUntil) Hitstun.NONE
    else if (heavy) Hitstun.HEAVY
    else if (kind == HitKind.BASIC && sides[s].comboHits == 0) Hitstun.LIGHT else Hitstun.COMBO
    val melee = kind == HitKind.STRIKE || kind == HitKind.BASIC
    // Strikes / basic melee use strike attack, blasts blast attack, specials and ultimates the higher one.
    val base = if (kind == HitKind.BLAST) a.stats.blastAtk else if (melee) a.stats.strikeAtk else max(a.stats.strikeAtk, a.stats.blastAtk)
    val atk = base * (1 + a.statBonus)
    var up = a.stats.damageUp + a.damageBonus + bonus + sides[s].teamDamageBonus(time) + gaugeDamageBonus(s)
    if (kind == HitKind.SPECIAL) up += a.stats.specialDamageUp + if (a.overload) 0.2 else 0.0
    if (kind == HitKind.ULTIMATE) up += a.stats.ultimateDamageUp
    // Per-hit share of the whole card's layered damage (defense is subtracted once per card).
    val cardMultiplier = max(power, cardTotal)
    val whole = CombatMath.damage(atk, cardMultiplier, t.stats.defense * (1 + t.statBonus), up, t.stats.damageCut + reduction,
        attacker = a.def.element, defender = t.def.element, cardIndex = comboIndex, comboHit = sides[s].comboHits + 1,
        crit = crit, variance = CombatMath.varianceLower + rng.unit() * 0.06)
    val dmg = max(1.0, (whole * power / cardMultiplier).roundedHalfAway())
    val act = sides[s].current.action
    if (kind != HitKind.BASIC && act != null && !act.counted) {
        act.counted = true
        sides[s].comboCards += 1
    }
    sides[s].comboHits += 1
    events += BattleEvent.Hit(HitInfo(s, kind, dmg, crit, Element.matchup(a.def.element, t.def.element), heavy, index,
        sides[s].comboHits, stunType))
    if (reduction > 0) events += BattleEvent.ShieldBlocked(d)
    // Hit-lock: the defender cannot act or vanish until the combo ends.
    if (stunType != Hitstun.NONE) {
        if (interruptedCard) events += BattleEvent.Interrupted(d, kind)
        stun(d, time + stunType.duration, stunType)
        shots.removeAll { it.owner == d }
        if (heavy) {
            // Finisher knockback: strike / blast rush ends at mid range; specials / ultimates blow to long range.
            val far = kind == HitKind.SPECIAL || kind == HitKind.ULTIMATE
            moveGap(if (far) Tune.gapOf(Zone.LONG) else Tune.gapOf(Zone.MID), 0.35)
        }
    }
    gaugeOnHitTaken(d, events)
    events += damage(dmg, d)
    checkLegendaryFinish(s, kind, events)
}
