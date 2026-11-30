package moon.action.core

import kotlin.math.max
import kotlin.math.min

/** What a fighter is doing right now (the per-fighter state machine). */
enum class FighterPhase { IDLE, MOVING, CHARGING, ACTING, STUNNED, VANISHING, KO }

class FighterState(val def: FighterDef, stats: FinalStats? = null) {
    /** Resolved battle stats (level, stars, Z ability, leader, equipment). */
    val stats: FinalStats = stats ?: FinalStats(def.benchmark)
    var hp: Double = this.stats.hp
    var vanish: Double = Tune.vanishMax
    var phase: FighterPhase = FighterPhase.IDLE
    /** Game time at which a timed phase (moving / acting / stunned / vanishing) ends. */
    var phaseUntil = 0.0
    /** Kind of hitstun while `phase == STUNNED`. */
    var hitstun: Hitstun = Hitstun.NONE
    var paralyzedUntil = 0.0
    var nextParalysisCheck = 0.0
    /** Recovery (cannot act) queued after the current movement, e.g. a back dash. */
    var pendingRecovery = 0.0
    /** Unique gauge 0…100 and its states. */
    var gauge = 0.0
    var overload = false
    var counterUses = 0
    var attackBurstUntil = 0.0
    /** After whiffing into a vanish: no cards until then, but taps and vanishes are allowed. */
    var cardLockUntil = 0.0
    var abilityUsed = false
    var tenacityUsed = false
    /** Card / attack in progress. */
    var action: Action? = null
    var invulnUntil = 0.0
    var shieldUntil = 0.0
    var shieldReduction = 0.0
    var counterUntil = 0.0
    var counterStun = 0.0
    var nextStrikeBonus = 0.0
    var guaranteedCrit = false
    var armorUntil = 0.0
    var damageBonus = 0.0
    var statBonus = 0.0

    val maxHP: Double get() = stats.hp
    val isKO: Boolean get() = phase == FighterPhase.KO
    val canAct: Boolean get() = phase == FighterPhase.IDLE || phase == FighterPhase.MOVING || phase == FighterPhase.CHARGING
}

class SideState(team: List<FighterDef>, stats: List<FinalStats>? = null) {
    val team: MutableList<FighterState> = team.mapIndexed { i, d -> FighterState(d, stats?.getOrNull(i)) }.toMutableList()
    var active = 0
    var ki = 50.0
    var switchReadyAt = 0.0
    var damageDealt = 0.0
    /** Up to 4 hand slots; null while a slot is refilling. */
    val hand: Array<HandCard?> = arrayOfNulls(4)
    val refillAt: Array<Double?> = arrayOfNulls(4)
    var deck: MutableList<ArtsCard> = mutableListOf()
    /** Energy orbs collected for the rush (0…7). */
    var orbs = 0
    /** Cards landed in the current combo (for combo compensation). */
    var comboCards = 0
    var comboHits = 0
    var fastDrawUntil = 0.0
    /** Cover nullification: until then the opponent's special covers cannot interrupt this side's combos. */
    var coverNullUntil = 0.0
    var teamDamageUp = 0.0
    var teamDamageUntil = 0.0
    fun teamDamageBonus(at: Double): Double = if (at < teamDamageUntil) teamDamageUp else 0.0

    /** Input buffer / combo routes. */
    var combo = ComboTracker()

    /** A special cover change was used during the opponent's current combo. */
    var specialCoverUsed = false

    var current: FighterState
        get() = team[active]
        set(v) { team[active] = v }
    val allKO: Boolean get() = team.all { it.isKO }
}

sealed class Input {
    /** swipe up */
    data object MoveForward : Input()
    /** swipe down */
    data object MoveBack : Input()
    /** swipe left (-1) / right (+1): vanish inside a warning window */
    data class Sidestep(val dir: Int) : Input()
    /** basic attack */
    data object Tap : Input()
    data object ChargeBegin : Input()
    data object ChargeEnd : Input()
    /** hand slot 0…3 */
    data class Play(val slot: Int) : Input()
    data object ClashTap : Input()
    data object RisingRush : Input()
    data class RushPick(val slot: Int) : Input()
    data class RushGuess(val slot: Int) : Input()
    data object MainAbilityInput : Input()
    data class SwitchTo(val index: Int) : Input()
}

enum class HitKind { BASIC, STRIKE, BLAST, SPECIAL, ULTIMATE }

data class HitInfo(
    val attacker: Int,
    val kind: HitKind,
    val damage: Double,
    val crit: Boolean,
    val matchup: Element.Matchup,
    /** Last hit of a card: knock back / launch. */
    val heavy: Boolean,
    val hitIndex: Int,
    val comboHits: Int,
    /** Hitstun the defender was put in by this hit (NONE under super armor). */
    val stun: Hitstun = Hitstun.COMBO,
)

sealed class BattleEvent {
    data class ZoneChanged(val zone: Zone) : BattleEvent()
    data class Ko(val side: Int, val fighter: Int) : BattleEvent()
    data class Tenacity(val side: Int) : BattleEvent()
    data class Switched(val side: Int, val to: Int) : BattleEvent()
    data class BattleOver(val winner: Int?) : BattleEvent()
    data class CardPlayed(val side: Int, val card: ArtsCard, val comboIndex: Int) : BattleEvent()
    data class Dash(val side: Int, val duration: Double) : BattleEvent()
    data class Swing(val side: Int, val kind: HitKind, val hitIndex: Int, val heavy: Boolean) : BattleEvent()
    data class ShotFired(val side: Int, val travel: Double, val big: Boolean) : BattleEvent()
    data class Hit(val info: HitInfo) : BattleEvent()
    data class ShieldBlocked(val side: Int) : BattleEvent()
    data class ArmorBreak(val side: Int) : BattleEvent()
    data class Countered(val side: Int) : BattleEvent()
    data class Warning(val side: Int, val lead: Double) : BattleEvent()
    data class Vanished(val side: Int) : BattleEvent()
    data class Whiff(val side: Int) : BattleEvent()
    data class Sidestepped(val side: Int, val dir: Int) : BattleEvent()
    data class Support(val side: Int, val effect: SupportEffect) : BattleEvent()
    data class HandChanged(val side: Int) : BattleEvent()
    data class ComboEnded(val side: Int, val hits: Int) : BattleEvent()
    data class Cinematic(val side: Int, val card: ArtsCard) : BattleEvent()
    /** Manual tag switch. `cover`: switched in while being comboed; `special`: matching cover tag knocked the attacker away. */
    data class Tagged(val side: Int, val to: Int, val cover: Boolean, val special: Boolean) : BattleEvent()
    /** Swipe movement: forward dash (0.28 s) or back dash (with a 0.15 s recovery). */
    data class Stepped(val side: Int, val forward: Boolean, val duration: Double) : BattleEvent()
    /** Heavy knockback finished with an air recovery roll; the fighter is free again. */
    data class Recovered(val side: Int) : BattleEvent()
    data class StunApplied(val side: Int, val duration: Double) : BattleEvent()
    data class Paralyzed(val side: Int, val duration: Double) : BattleEvent()
    data class ParalysisJolt(val side: Int) : BattleEvent()
    data class InputBuffered(val side: Int, val slot: Int) : BattleEvent()
    data class ComboRouteDone(val side: Int, val route: ComboRoute) : BattleEvent()
    data class ComboDropped(val side: Int) : BattleEvent()
    data class GaugeTriggered(val side: Int, val type: UniqueGaugeType) : BattleEvent()
    data class AutoEvaded(val side: Int) : BattleEvent()
    data class ClashStarted(val until: Double) : BattleEvent()
    data class ClashLocked(val side: Int, val score: Int) : BattleEvent()
    data class ClashResolved(val winner: Int?, val scores: List<Int>) : BattleEvent()
    data class RushStarted(val side: Int) : BattleEvent()
    data class RushMissed(val side: Int) : BattleEvent()
    data class RushGuessing(val defender: Int, val until: Double) : BattleEvent()
    data class RushParried(val side: Int) : BattleEvent()
    data class RushFinish(val side: Int) : BattleEvent()
    data class MainAbilityUsed(val side: Int) : BattleEvent()
    /** LL / UL ultimate KO'd the opponent's last fighter. */
    data class LegendaryFinish(val side: Int) : BattleEvent()
    /** A card attack was stopped before its first hit landed (e.g. a quick tap beats a strike card's dash). */
    data class Interrupted(val side: Int, val by: HitKind) : BattleEvent()
}

typealias Events = MutableList<BattleEvent>

/** Deterministic fixed-step battle simulation. Side 0 = player, side 1 = enemy. */
class BattleEngine(
    player: List<FighterDef>,
    enemy: List<FighterDef>,
    startZone: Zone = Zone.MID,
    seed: Long = 0x5EED,
    playerStats: List<FinalStats>? = null,
    enemyStats: List<FinalStats>? = null,
) {
    companion object {
        /** Battle from full loadouts: final stats come from level, stars, Z abilities (leader = first), Ultra and equipment. */
        fun fromLoadouts(player: List<FighterLoadout>, enemy: List<FighterLoadout>, startZone: Zone = Zone.MID, seed: Long = 0x5EED) =
            BattleEngine(player.map { it.def }, enemy.map { it.def }, startZone, seed,
                TeamBuild.finalStats(player), TeamBuild.finalStats(enemy))

        const val strikeReach = 2.6
        const val strikeStand = 1.6
        const val shotSpeed = 28.0
        const val critChance = 0.08
        const val orbChance = 0.3
    }

    var time = 0.0; internal set
    var timer = Tune.battleTime; internal set
    val sides: List<SideState> = listOf(SideState(player, playerStats), SideState(enemy, enemyStats))
    var gap: Double = Tune.zoneGap[startZone] ?: 6.2; internal set
    var over = false; internal set
    var winner: Int? = null; internal set
    /** Paused during cinematics, clashes and rush guessing. */
    var timerPaused = false
    /** Seconds of timer pause owed to a running cinematic (special / ultimate startup). */
    internal var cinematicUntil = 0.0
    /** Strike clash in progress (both strike cards collided). */
    var clash: ClashState? = null; internal set
    /** Rising Rush in progress. */
    var rush: RushState? = null; internal set
    var rng = SplitMix64(seed)
    var shots: MutableList<Shot> = mutableListOf(); internal set

    internal var accumulator = 0.0
    internal var gapFrom = 0.0
    internal var gapTo = gap
    internal var gapStart = 0.0
    internal var gapDuration = 0.0
    internal var lastZone = Zone.of(gap)
    internal var nextCardID = 1

    init {
        for (s in 0..1) fillHand(s)
    }

    val zone: Zone get() = Zone.of(gap)
    val inCinematic: Boolean get() = time < cinematicUntil

    // MARK: Loop

    /** Advance by a rendered frame's dt (clamped), in fixed steps. Returns the events that happened. */
    fun advance(dt: Double): MutableList<BattleEvent> {
        val events = mutableListOf<BattleEvent>()
        accumulator += min(max(0.0, dt), Tune.maxFrameDT)
        while (accumulator >= Tune.step - 1e-12) {
            accumulator -= Tune.step
            tick(events)
        }
        return events
    }

    internal fun tick(events: Events) {
        if (over) return
        val dt = Tune.step
        time += dt
        if (!timerPaused && !inCinematic) {
            timer = max(0.0, timer - dt)
            if (timer == 0.0) {
                finishOnTime(events)
                return
            }
        }
        // Distance tween.
        if (gapDuration > 0) {
            val t = min(1.0, (time - gapStart) / gapDuration)
            val e = t * t * (3 - 2 * t)
            gap = gapFrom + (gapTo - gapFrom) * e
            if (t >= 1) gapDuration = 0.0
        }
        val z = zone
        if (z != lastZone) {
            lastZone = z
            events += BattleEvent.ZoneChanged(z)
        }
        checkClash(events)
        stepClash(events)
        stepRush(events)
        stepGauges(dt, events)
        stepActions(events)
        stepCombos(events)
        stepShots(events)
        stepWarnings(events)
        for (s in 0..1) {
            val side = sides[s]
            val f = side.current
            // Timed phases expire back to idle.
            when (f.phase) {
                FighterPhase.MOVING, FighterPhase.ACTING, FighterPhase.STUNNED, FighterPhase.VANISHING -> {
                    if (time >= f.phaseUntil && f.phase == FighterPhase.MOVING && f.pendingRecovery > 0) {
                        f.phase = FighterPhase.ACTING
                        f.phaseUntil = time + f.pendingRecovery
                        f.pendingRecovery = 0.0
                    } else if (time >= f.phaseUntil) {
                        if (f.phase == FighterPhase.STUNNED && f.hitstun == Hitstun.HEAVY) events += BattleEvent.Recovered(s)
                        f.phase = FighterPhase.IDLE
                        f.hitstun = Hitstun.NONE
                        f.action = null
                    }
                }
                else -> {}
            }
            // Ki recovers all the time; holding to charge is much faster.
            when (f.phase) {
                FighterPhase.CHARGING -> side.ki = min(Tune.kiMax, side.ki + Tune.chargeRate * dt)
                FighterPhase.KO -> {}
                else -> side.ki = min(Tune.kiMax, side.ki + Tune.kiRegen * (1 + f.stats.kiRecoveryUp) * dt)
            }
            if (!f.isKO) f.vanish = min(Tune.vanishMax, f.vanish + Tune.vanishRegen * dt)
            stepParalysis(s, events)
            refillHand(s, events)
        }
        // A combo ends once the defender is free again.
        for (s in 0..1) {
            if (sides[s].comboCards <= 0 && sides[s].comboHits <= 0) continue
            val d = sides[1 - s].current
            if (d.phase != FighterPhase.STUNNED && d.phase != FighterPhase.KO) {
                events += BattleEvent.ComboEnded(s, sides[s].comboHits)
                sides[1 - s].specialCoverUsed = false
                sides[s].combo.reset()
                sides[s].comboCards = 0
                sides[s].comboHits = 0
            }
        }
    }

    // MARK: Input

    fun apply(input: Input, side: Int): Boolean = apply(input, side, mutableListOf())

    /** Input with the events it produces (cards played, vanish, …). */
    fun apply(input: Input, side: Int, events: Events): Boolean {
        val s = side
        if (over) return false
        // Clash / rush lock all other input.
        if (clash != null) return if (input == Input.ClashTap) lockClash(s, events) else false
        if (rush != null) {
            return when (input) {
                is Input.RushPick -> rushPick(s, input.slot)
                is Input.RushGuess -> rushGuess(s, input.slot, events)
                else -> false
            }
        }
        val f = sides[s].current
        when (input) {
            Input.ClashTap, is Input.RushPick, is Input.RushGuess -> return false
            Input.RisingRush -> return startRush(s, events)
            Input.MainAbilityInput -> return useAbility(s, events)
            Input.MoveForward, Input.MoveBack -> {
                val route = input == Input.MoveForward && routeOpen(s)
                if (!(f.canAct || route)) return false
                if (route) {
                    noteRouteStep(s, ComboStep.DASH)
                    f.action = null
                }
                val target = if (input == Input.MoveForward) {
                    if (zone == Zone.CLOSE) Tune.dashGap else (Tune.zoneGap[zone.closer] ?: gap)
                } else {
                    Tune.zoneGap[zone.farther] ?: gap
                }
                if (kotlin.math.abs(target - gap) <= 0.01) return false
                val forward = input == Input.MoveForward
                val travel = if (forward) Tune.dashTime else Tune.moveTime
                moveGap(target, travel)
                f.phase = FighterPhase.MOVING
                // Back dash ends in a short recovery; a forward dash can be card-cancelled.
                f.phaseUntil = time + travel
                f.pendingRecovery = if (forward) 0.0 else Tune.backDashRecovery
                events += BattleEvent.Stepped(s, forward, travel)
            }
            Input.ChargeBegin -> {
                val route = routeOpen(s)
                if (!(f.phase == FighterPhase.IDLE || f.phase == FighterPhase.MOVING || route)) return false
                if (route) {
                    sides[s].combo.chargeStart = time
                    f.action = null
                }
                f.phase = FighterPhase.CHARGING
            }
            Input.ChargeEnd -> {
                if (f.phase != FighterPhase.CHARGING) return false
                val start = sides[s].combo.chargeStart
                if (start != null) {
                    sides[s].combo.chargeHeld = time - start
                    sides[s].combo.chargeStart = null
                    sides[s].combo.steps += ComboStep.CHARGE
                }
                f.phase = FighterPhase.IDLE
            }
            is Input.Sidestep -> return sidestep(s, input.dir, events)
            Input.Tap -> return basicAttack(s, events)
            is Input.Play -> return playCard(s, input.slot, events) || bufferCard(s, input.slot, events)
            is Input.SwitchTo -> return switchFighter(s, input.index, events)
        }
        return true
    }

    fun moveGap(target: Double, over: Double) {
        gapFrom = gap
        gapTo = max(0.8, target)
        gapStart = time
        gapDuration = max(Tune.step, over)
    }

    /** Lock a fighter in hitstun until `until` (cannot act, vanish or charge). */
    fun stun(side: Int, until: Double, type: Hitstun = Hitstun.COMBO) {
        val f = sides[side].current
        if (f.isKO) return
        val wasStunned = f.phase == FighterPhase.STUNNED
        val previous = if (wasStunned) f.phaseUntil else 0.0
        f.phase = FighterPhase.STUNNED
        f.action = null
        f.phaseUntil = max(previous, until)
        // An ailment is never downgraded by a hit landing during it.
        if (!(wasStunned && f.hitstun.isAilment && !type.isAilment)) f.hitstun = type
    }

    /** Status stun: no actions, no vanish and no switching for `duration`. */
    fun applyStun(side: Int, duration: Double = Hitstun.STUN.duration, events: Events) {
        if (sides[side].current.isKO) return
        stun(side, time + duration, Hitstun.STUN)
        events += BattleEvent.StunApplied(side, duration)
    }

    /** Paralysis (10 s by default): every second a 25 % chance to interrupt whatever the fighter is doing. */
    fun paralyze(side: Int, duration: Double = 10.0, events: Events) {
        val f = sides[side].current
        if (f.isKO) return
        f.paralyzedUntil = time + duration
        f.nextParalysisCheck = time + 1
        events += BattleEvent.Paralyzed(side, duration)
    }

    internal fun stepParalysis(s: Int, events: Events) {
        val f = sides[s].current
        if (f.isKO || time >= f.paralyzedUntil || time < f.nextParalysisCheck) return
        f.nextParalysisCheck = time + 1
        if (f.phase == FighterPhase.STUNNED || !rng.chance(Tune.paralysisChance)) return
        stun(s, time + Hitstun.JOLT.duration, Hitstun.JOLT)
        events += BattleEvent.ParalysisJolt(s)
    }

    // MARK: Damage / KO

    /** Apply damage to the active fighter of side `s`; handles tenacity, KO, auto-switch and victory. */
    fun damage(amount: Double, to: Int): MutableList<BattleEvent> {
        val s = to
        val events = mutableListOf<BattleEvent>()
        if (over || sides[s].current.isKO) return events
        val f = sides[s].current
        val dealt = min(f.hp, max(0.0, amount))
        f.hp -= dealt
        val heal = f.def.tenacityHeal
        if (f.hp <= 0 && heal != null && !f.tenacityUsed) {
            // Endurance: survive at 1 HP, then recover a fraction of max HP.
            f.tenacityUsed = true
            f.hp = 1 + f.maxHP * heal
            events += BattleEvent.Tenacity(s)
        }
        sides[1 - s].damageDealt += dealt
        if (f.hp <= 0) {
            f.hp = 0.0
            f.phase = FighterPhase.KO
            f.action = null
            events += BattleEvent.Ko(s, sides[s].active)
            // The attacker's pending hits on the KO'd fighter end safely.
            shots.removeAll { it.target == s }
            if (sides[s].allKO) {
                over = true
                winner = 1 - s
                events += BattleEvent.BattleOver(1 - s)
            } else {
                val next = sides[s].team.indexOfFirst { !it.isKO }
                if (next >= 0) {
                    sides[s].active = next
                    sides[s].current.phase = FighterPhase.IDLE
                    sides[s].current.invulnUntil = time + 0.8
                    sides[s].comboCards = 0
                    sides[1 - s].comboCards = 0
                    sides[1 - s].comboHits = 0
                    refreshHand(s)
                    events += BattleEvent.Switched(s, next)
                    events += BattleEvent.HandChanged(s)
                }
            }
        }
        return events
    }

    private fun finishOnTime(events: Events) {
        over = true
        val a = sides[0].damageDealt
        val b = sides[1].damageDealt
        winner = if (a == b) null else if (a > b) 0 else 1
        events += BattleEvent.BattleOver(winner)
    }

    // MARK: Switching

    /** Can side `s` tag in member `i` now? Allowed while free or while being hit (cover change), on cooldown. */
    fun canSwitch(side: Int, to: Int): Boolean {
        val sd = sides[side]
        if (over || clash != null || rush != null || to < 0 || to >= sd.team.size || to == sd.active || sd.team[to].isKO ||
            time < sd.switchReadyAt) return false
        val f = sd.current
        // Cover change is allowed in light / combo / heavy hitstun, never under a status ailment.
        return f.canAct || (f.phase == FighterPhase.STUNNED && !f.hitstun.isAilment)
    }

    /** Seconds until the switch is available again (0 = ready). */
    fun switchCooldown(side: Int): Double = max(0.0, sides[side].switchReadyAt - time)

    internal fun switchFighter(s: Int, i: Int, events: Events): Boolean {
        if (!canSwitch(s, i)) return false
        val o = 1 - s
        val old = sides[s].current
        val cover = old.phase == FighterPhase.STUNNED
        old.phase = FighterPhase.IDLE
        old.action = null
        for (p in old.def.passives) if (p is Passive.SwitchOutKi) sides[s].ki = min(Tune.kiMax, sides[s].ki + p.ki)
        sides[s].active = i
        sides[s].switchReadyAt = time + Tune.switchCooldown
        val n = sides[s].current
        n.phase = FighterPhase.IDLE
        n.action = null
        n.invulnUntil = time + if (cover) 0.6 else 0.3
        shots.removeAll { it.target == s }
        refreshHand(s)
        var special = false
        if (cover) {
            // Cover change: the attacker's card is interrupted and the combo ends.
            val interrupted = sides[o].current.action
            if (sides[o].current.phase == FighterPhase.ACTING) {
                sides[o].current.phase = FighterPhase.IDLE
                sides[o].current.action = null
            }
            shots.removeAll { it.owner == o }
            sides[o].comboCards = 0
            sides[o].comboHits = 0
            // Special cover: matching tag knocks the attacker away to long range (once per combo).
            val card = interrupted?.card
            if (card != null && !sides[s].specialCoverUsed && time >= sides[o].coverNullUntil &&
                ((n.def.cover == CoverTag.STRIKE && card.kind == CardKind.STRIKE) || (n.def.cover == CoverTag.BLAST && card.kind == CardKind.BLAST))) {
                special = true
                sides[s].specialCoverUsed = true
                stun(o, time + 0.6)
                moveGap(Tune.zoneGap[Zone.LONG] ?: 11.0, 0.3)
            }
        }
        events += BattleEvent.Tagged(s, i, cover, special)
        events += BattleEvent.HandChanged(s)
        return true
    }

    // MARK: Main ability / Legendary Finish

    /** Seconds of battle time elapsed (timer counts down from 180). */
    val battleElapsed: Double get() = Tune.battleTime - timer

    fun abilityReady(side: Int): Boolean {
        val f = sides[side].current
        return !over && clash == null && rush == null && !f.abilityUsed && !f.isKO && f.phase != FighterPhase.STUNNED &&
            battleElapsed >= f.def.ability.unlockTime
    }

    /** Seconds until the active fighter's main ability unlocks (0 = ready or used). */
    fun abilityCountdown(side: Int): Double = max(0.0, sides[side].current.def.ability.unlockTime - battleElapsed)

    internal fun useAbility(s: Int, events: Events): Boolean {
        if (!abilityReady(s)) return false
        val f = sides[s].current
        val a = f.def.ability
        val o = 1 - s
        f.abilityUsed = true
        if (a.heal > 0) f.hp = min(f.maxHP, f.hp + f.maxHP * a.heal)
        if (a.transformStats > 0) f.statBonus += a.transformStats
        if (a.fillGauge && f.def.gauge != null) f.gauge = 100.0
        if (a.ki > 0) sides[s].ki = min(Tune.kiMax, sides[s].ki + a.ki)
        if (a.purgeEnemyBuffs) {
            val t = sides[o].current
            t.nextStrikeBonus = 0.0
            t.shieldUntil = 0.0
            t.counterUntil = 0.0
            t.statBonus = 0.0
            t.attackBurstUntil = 0.0
            sides[o].teamDamageUntil = 0.0
            sides[o].coverNullUntil = 0.0
        }
        if (a.enemySwitchDelay > 0) sides[o].switchReadyAt = max(sides[o].switchReadyAt, time) + a.enemySwitchDelay
        if (a.fasterDraw) sides[s].fastDrawUntil = Double.POSITIVE_INFINITY
        if (a.teamDamageUp > 0) {
            sides[s].teamDamageUp = a.teamDamageUp
            sides[s].teamDamageUntil = time + a.teamDamageDuration
        }
        if (a.blastHand) {
            val blast = f.def.deck.firstOrNull { it.kind == CardKind.BLAST }
            if (blast != null) for (i in 0..3) setHand(s, i, blast)
        }
        if (a.drawUltimate) {
            val slot = sides[s].hand.indexOfFirst { it == null }.let { if (it < 0) 0 else it }
            setHand(s, slot, f.def.ultimate)
        }
        events += BattleEvent.MainAbilityUsed(s)
        events += BattleEvent.HandChanged(s)
        return true
    }

    /** Legendary Finish: an LL / UL fighter's ultimate KOs the opponent's last fighter. */
    internal fun checkLegendaryFinish(s: Int, kind: HitKind, events: Events) {
        if (kind != HitKind.ULTIMATE || !over || winner != s || !sides[s].current.def.rarity.hasLegendaryFinish) return
        events += BattleEvent.LegendaryFinish(s)
    }
}
