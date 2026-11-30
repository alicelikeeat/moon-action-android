package moon.action.core

import kotlin.math.min

/** Advanced combo routes. */
enum class ComboStep { DASH, SIDE, CHARGE }

enum class ComboRoute {
    /** Up-dash → left/right side-step → card within 0.42 s: +8 Ki, +10 % vanish, faster draw. */
    SIDE_STEP,
    /** After a blast: up-dash → hold charge 0.25–0.38 s → card: +15 Ki. */
    CHARGE_STEP,
}

/** Per-side combo bookkeeping: input buffer, route steps since the last card, drop timer. */
class ComboTracker {
    /** When the last card's final hit landed / went out — route timers start here. */
    var lastCardEnd: Double? = null
    var lastCardKind: HitKind? = null
    var steps: MutableList<ComboStep> = mutableListOf()
    var chargeStart: Double? = null
    var chargeHeld = 0.0
    /** Hand slot queued within 0.25 s before the current card's recovery. */
    var buffered: Int? = null

    fun reset() {
        lastCardEnd = null
        lastCardKind = null
        steps = mutableListOf()
        chargeStart = null
        chargeHeld = 0.0
        buffered = null
    }
}

/** Between cards of a live combo: route moves (dash / side-step / charge) are allowed and cancel recovery. */
fun BattleEngine.routeOpen(s: Int): Boolean {
    val end = sides[s].combo.lastCardEnd ?: return false
    if (time < end || sides[1 - s].current.phase != FighterPhase.STUNNED) return false
    val f = sides[s].current
    if (f.phase == FighterPhase.ACTING) return f.action?.chainable(time) ?: false
    return f.canAct
}

internal fun BattleEngine.noteRouteStep(s: Int, step: ComboStep) {
    if (!routeOpen(s)) return
    sides[s].combo.steps += step
}

/** Called when a card is played: resolve a route bonus, then start timing from this card. */
internal fun BattleEngine.resolveRoute(s: Int, card: ArtsCard, action: Action?, events: Events) {
    val c = sides[s].combo
    val start = c.chargeStart
    if (start != null) {
        c.chargeHeld = time - start
        c.chargeStart = null
        if (c.steps.lastOrNull() != ComboStep.CHARGE) c.steps += ComboStep.CHARGE
    }
    val end = c.lastCardEnd
    if (end != null && sides[1 - s].current.phase == FighterPhase.STUNNED) {
        val elapsed = time - end
        if (c.steps.size >= 2 && c.steps[0] == ComboStep.DASH && ComboStep.SIDE in c.steps && elapsed <= Tune.sideStepWindow) {
            sides[s].ki = min(Tune.kiMax, sides[s].ki + Tune.sideStepKi)
            sides[s].current.vanish = min(Tune.vanishMax, sides[s].current.vanish + Tune.sideStepVanish)
            for (i in 0..3) sides[s].refillAt[i]?.let { sides[s].refillAt[i] = it - Tune.sideStepDraw }
            events += BattleEvent.ComboRouteDone(s, ComboRoute.SIDE_STEP)
        } else if (c.lastCardKind == HitKind.BLAST && c.steps.firstOrNull() == ComboStep.DASH && ComboStep.CHARGE in c.steps &&
            c.chargeHeld >= Tune.chargeStepHoldLower && c.chargeHeld <= Tune.chargeStepHoldUpper) {
            sides[s].ki = min(Tune.kiMax, sides[s].ki + Tune.chargeStepKi)
            events += BattleEvent.ComboRouteDone(s, ComboRoute.CHARGE_STEP)
        }
    }
    c.steps = mutableListOf()
    c.chargeHeld = 0.0
    c.buffered = null
    if (action != null && card.kind != CardKind.SUPPORT) {
        c.lastCardEnd = action.lastHitTime + if (action.isProjectile) gap / BattleEngine.shotSpeed else 0.0
        c.lastCardKind = action.kind
    }
}

/** Input buffer: a card pressed within 0.25 s before the current card's last hit is queued. */
internal fun BattleEngine.bufferCard(s: Int, slot: Int, events: Events): Boolean {
    val f = sides[s].current
    if (slot < 0 || slot >= 4) return false
    val hc = sides[s].hand[slot] ?: return false
    val act = f.action ?: return false
    if (f.phase != FighterPhase.ACTING || act.card == null || time >= act.lastHitTime || act.lastHitTime - time > Tune.inputBuffer ||
        sides[s].ki < cost(hc.card, s)) return false
    sides[s].combo.buffered = slot
    events += BattleEvent.InputBuffered(s, slot)
    return true
}

internal fun BattleEngine.stepCombos(events: Events) {
    for (s in 0..1) {
        // Fire a buffered card on the recovery frame.
        val slot = sides[s].combo.buffered
        if (slot != null) {
            if (canPlay(s, slot)) {
                sides[s].combo.buffered = null
                playCard(s, slot, events)
            } else if (sides[s].current.phase != FighterPhase.ACTING) {
                sides[s].combo.buffered = null
            }
        }
        // Drop combo: a dash / charge route that takes longer than 0.45 s frees the defender.
        val c = sides[s].combo
        val d = 1 - s
        val end = c.lastCardEnd
        if (end != null && (c.steps.isNotEmpty() || c.chargeStart != null) && time - end > Tune.dropWindow &&
            sides[d].current.phase == FighterPhase.STUNNED && !sides[d].current.hitstun.isAilment) {
            sides[d].current.phase = FighterPhase.IDLE
            sides[d].current.hitstun = Hitstun.NONE
            sides[d].current.phaseUntil = time
            sides[s].comboCards = 0
            sides[s].comboHits = 0
            sides[d].specialCoverUsed = false
            sides[s].combo.reset()
            events += BattleEvent.ComboDropped(s)
        }
    }
}
