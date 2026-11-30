package moon.action.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComboTrackerTests {
    private val strike = strikeCard(3)
    private val blast = blastCard(3)
    private fun engine() = engine(listOf(R.kai, R.sera, R.lan), listOf(R.lan, R.sephi, R.kross), seed = 11, paused = true)

    private fun runToCardEnd(e: BattleEngine): List<BattleEvent> {
        val out = mutableListOf<BattleEvent>()
        var guard = 0
        while (true) {
            val end = e.sides[0].combo.lastCardEnd ?: break
            if (e.time >= end + FRAME || guard >= 300) break
            out += e.advance(FRAME)
            guard++
        }
        return out
    }

    private fun played(ev: List<BattleEvent>) = ev.filterIsInstance<BattleEvent.CardPlayed>().filter { it.side == 0 }.map { it.comboIndex }

    @Test fun inputBufferChainsSeamlessly() {
        val b = engine()
        b.setHand(0, 0, strike)
        b.setHand(0, 1, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        val last = b.sides[0].current.action!!.lastHitTime
        while (b.time < last - 0.2) b.advance(FRAME)
        var ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(1), 0, ev), "pressed 0.2 s early: buffered")
        assertEquals(listOf<BattleEvent>(BattleEvent.InputBuffered(0, 1)), ev)
        ev = b.run(0.3)
        assertEquals(listOf(2), played(ev), "fires on the recovery frame as the 2nd combo card")
        assertEquals(FighterPhase.STUNNED, b.sides[1].current.phase)
    }

    @Test fun tooEarlyIsNotBuffered() {
        val b = engine()
        b.setHand(0, 0, strike)
        b.setHand(0, 1, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        assertFalse(b.apply(Input.Play(1), 0))
    }

    @Test fun sideStepComboGivesKiVanishAndDraw() {
        val b = engine()
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        runToCardEnd(b)
        b.sides[0].current.vanish = 50.0
        b.setHand(0, 1, strike)
        val refill = b.sides[0].refillAt[0]!!
        assertTrue(b.apply(Input.MoveForward, 0))
        b.run(0.1)
        assertTrue(b.apply(Input.Sidestep(1), 0))
        b.run(0.1)
        val ki = b.sides[0].ki
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(1), 0, ev))
        assertTrue(BattleEvent.ComboRouteDone(0, ComboRoute.SIDE_STEP) in ev)
        assertEquals(listOf(2), played(ev), "combo continues")
        assertClose(ki - 20 + Tune.sideStepKi, b.sides[0].ki, 0.01)
        assertClose(60.0, b.sides[0].current.vanish, 1.5)
        assertClose(refill - Tune.sideStepDraw, b.sides[0].refillAt[0]!!, 1e-9)
    }

    @Test fun chargeStepAfterBlast() {
        val b = engine()
        b.setHand(0, 0, blast)
        assertTrue(b.apply(Input.Play(0), 0))
        runToCardEnd(b)
        assertEquals(FighterPhase.STUNNED, b.sides[1].current.phase)
        b.setHand(0, 1, strike)
        assertTrue(b.apply(Input.MoveForward, 0))
        assertTrue(b.apply(Input.ChargeBegin, 0))
        b.run(0.3)
        val ki = b.sides[0].ki
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(1), 0, ev))
        assertTrue(BattleEvent.ComboRouteDone(0, ComboRoute.CHARGE_STEP) in ev)
        assertClose(ki - 20 + Tune.chargeStepKi, b.sides[0].ki, 0.01)
    }

    @Test fun dropComboFreesDefenderAndResetsCount() {
        val b = engine()
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        runToCardEnd(b)
        assertTrue(b.apply(Input.MoveForward, 0))
        assertTrue(b.apply(Input.ChargeBegin, 0))
        val ev = b.run(0.5)
        assertTrue(BattleEvent.ComboDropped(0) in ev)
        assertEquals(FighterPhase.IDLE, b.sides[1].current.phase)
        assertEquals(0, b.sides[0].comboCards)
        val sw = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.SwitchTo(1), 1, sw))
        assertTrue(BattleEvent.Tagged(1, 1, false, false) in sw)
    }
}

/** A card ends with the fighters knocked apart; the next card within 0.5 s dashes back in and continues the combo. */
class ChainWindowTests {
    private val strike = strikeCard(6)

    private fun engine(): BattleEngine {
        val b = BattleEngine(listOf(R.sera), listOf(R.lan), seed = 2)
        b.sides[0].ki = 100.0
        b.timerPaused = true
        return b
    }

    private fun toLastHit(b: BattleEngine) {
        val last = b.sides[0].current.action!!.lastHitTime
        while (b.time < last + FRAME) b.advance(FRAME)
    }

    private fun wait(b: BattleEngine, s: Double) {
        var t = 0.0
        while (t < s) { b.advance(FRAME); t += FRAME }
    }

    @Test fun cardEndsWithFightersApart() {
        val b = engine()
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        toLastHit(b)
        wait(b, 0.4)
        assertEquals(Zone.MID, b.zone, "knocked apart to mid range after the last hit")
    }

    @Test fun nextCardWithinHalfSecondContinuesCombo() {
        val b = engine()
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        toLastHit(b)
        wait(b, 0.4)
        b.setHand(0, 1, strike)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(1), 0, ev))
        assertTrue(BattleEvent.CardPlayed(0, strike, 2) in ev, "2nd card of the same combo")
        assertTrue(ev.any { it is BattleEvent.Dash }, "dashes back in")
    }

    @Test fun nextCardAfterWindowStartsNewCombo() {
        val b = engine()
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        toLastHit(b)
        wait(b, 0.6)
        b.setHand(0, 1, strike)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(1), 0, ev))
        assertTrue(BattleEvent.CardPlayed(0, strike, 1) in ev, "combo broke: starts over")
    }
}

class UniqueGaugeTests {
    private val strike = strikeCard(3)
    private fun engine(p: FighterDef, e: FighterDef) = engine(listOf(p, R.sera, R.lan), listOf(e, R.lan, R.sera), seed = 5, paused = true)

    @Test fun attackGaugeBurstsAfterFourAttackCards() {
        val b = engine(R.kai, R.lan)
        val ev = mutableListOf<BattleEvent>()
        repeat(4) {
            b.sides[0].ki = 100.0
            b.setHand(0, 0, strike)
            assertTrue(b.apply(Input.Play(0), 0, ev))
            ev += b.run(1.4)
        }
        assertTrue(BattleEvent.GaugeTriggered(0, UniqueGaugeType.ATTACK) in ev)
        assertEquals(0.0, b.sides[0].current.gauge)
        assertTrue(b.sides[0].coverNullUntil > b.time + 5, "10 s cover nullification")
        assertTrue(b.sides[0].hand.any { it?.card?.kind == CardKind.SPECIAL }, "drew a special")
        assertEquals(Tune.attackBurstDamage, b.gaugeDamageBonus(0))
    }

    @Test fun autoEvadeNegatesCardAndCosts35() {
        val b = engine(R.kai, R.sephi)
        b.sides[1].current.gauge = 100.0
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        val ev = b.run(0.8)
        assertTrue(BattleEvent.AutoEvaded(1) in ev)
        assertEquals(b.sides[1].current.maxHP, b.sides[1].current.hp)
        assertClose(65.0, b.sides[1].current.gauge, 6.0, "35 % spent (plus a little regen)")
        assertEquals(Tune.vanishMax, b.sides[1].current.vanish, "vanish gauge untouched")
    }

    @Test fun autoEvadeRegenerates() {
        val b = engine(R.kai, R.sephi)
        b.run(1.0)
        assertClose(Tune.autoEvadeRegen, b.sides[1].current.gauge, 0.2)
    }

    @Test fun counterGaugeKnocksAttackerAwayAtMostThreeTimes() {
        val b = engine(R.kai, R.kross)
        b.sides[1].current.gauge = 100.0
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        val ev = b.run(0.6)
        assertTrue(BattleEvent.GaugeTriggered(1, UniqueGaugeType.COUNTER) in ev)
        assertEquals(b.sides[1].current.maxHP, b.sides[1].current.hp)
        assertEquals(1, b.sides[1].current.counterUses)
        assertTrue(b.sides[1].hand.any { it?.card?.kind == CardKind.SPECIAL })
        b.run(1.5)
        b.sides[1].current.counterUses = Tune.counterMaxUses
        b.sides[1].current.gauge = 100.0
        b.sides[0].ki = 100.0
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        val ev2 = b.run(0.8)
        assertFalse(BattleEvent.GaugeTriggered(1, UniqueGaugeType.COUNTER) in ev2)
        assertTrue(b.sides[1].current.hp < b.sides[1].current.maxHP)
    }

    @Test fun counterGaugeChargesPerHitTaken() {
        val b = engine(R.kai, R.kross)
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        b.run(0.8)
        assertTrue(b.sides[1].current.gauge >= 3 * Tune.counterPerHit)
    }

    @Test fun releaseGaugeEntersPermanentOverload() {
        val b = engine(R.nova, R.lan)
        b.sides[0].current.gauge = 95.0
        b.setHand(0, 0, strike)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(0), 0, ev))
        assertTrue(BattleEvent.GaugeTriggered(0, UniqueGaugeType.RELEASE) in ev)
        assertTrue(b.sides[0].current.overload)
        assertEquals(Tune.overloadDamage, b.gaugeDamageBonus(0))
        b.run(30.0)
        assertTrue(b.sides[0].current.overload, "permanent")
    }

    @Test fun fightersWithoutGaugeNeverCharge() {
        val b = engine(R.lan, R.sera)
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        b.run(1.0)
        assertEquals(0.0, b.sides[0].current.gauge)
        assertEquals(0.0, b.sides[1].current.gauge)
    }
}

class SwitchTests {
    private val strike = strikeCard(4)

    private fun engine(team: List<FighterDef> = listOf(R.lan, R.kai, R.kross)): BattleEngine {
        val b = BattleEngine(team, listOf(R.nova, R.sephi, R.sera), seed = 5)
        b.sides[0].ki = 50.0
        b.sides[1].ki = 100.0
        return b
    }

    @Test fun switchStartsCooldownAndRefreshesHand() {
        val b = engine()
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.SwitchTo(1), 0, ev))
        assertEquals(1, b.sides[0].active)
        assertTrue(BattleEvent.Tagged(0, 1, false, false) in ev)
        assertTrue(b.sides[0].hand.all { it != null })
        assertTrue(b.sides[0].hand.mapNotNull { it?.card?.id }.all { it.startsWith("kai.") })
        assertClose(Tune.switchCooldown, b.switchCooldown(0), 0.01)
        assertFalse(b.apply(Input.SwitchTo(2), 0), "cooldown")
        b.run(Tune.switchCooldown + 0.05)
        assertTrue(b.canSwitch(0, 2))
    }

    @Test fun cannotSwitchToKOOrSelf() {
        val b = engine()
        b.sides[0].team[1].hp = 0.0
        b.sides[0].team[1].phase = FighterPhase.KO
        assertFalse(b.canSwitch(0, 1))
        assertFalse(b.canSwitch(0, 0))
        assertTrue(b.canSwitch(0, 2))
    }

    @Test fun switchOutKiPassive() {
        val b = engine()
        assertTrue(b.apply(Input.SwitchTo(1), 0))
        assertClose(80.0, b.sides[0].ki, 0.01)
    }

    @Test fun coverChangeInterruptsTheCombo() {
        val b = engine(listOf(R.lan, R.nova, R.sephi))
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        b.run(0.35)
        assertEquals(FighterPhase.STUNNED, b.sides[0].current.phase)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.SwitchTo(1), 0, ev))
        assertTrue(BattleEvent.Tagged(0, 1, true, false) in ev)
        assertNull(b.sides[1].current.action, "attacker's card interrupted")
        assertEquals(0, b.sides[1].comboHits)
        val hp = b.sides[0].current.hp
        b.run(0.5)
        assertEquals(hp, b.sides[0].current.hp, "entrant not hit by the rest of the string")
    }

    @Test fun specialCoverKnocksAttackerAwayOncePerCombo() {
        val b = engine(listOf(R.lan, R.kai, R.kross))
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        b.run(0.35)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.SwitchTo(1), 0, ev))
        assertTrue(BattleEvent.Tagged(0, 1, true, true) in ev)
        assertEquals(FighterPhase.STUNNED, b.sides[1].current.phase)
        b.run(0.4)
        assertEquals(Zone.LONG, b.zone)
    }

    @Test fun coverNullificationBlocksSpecialCover() {
        val b = engine(listOf(R.lan, R.kai, R.kross))
        b.setHand(1, 1, R.kross.deck.first { it.kind == CardKind.SUPPORT })
        assertTrue(b.apply(Input.Play(1), 1))
        b.run(0.4)
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        b.run(0.35)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.SwitchTo(1), 0, ev))
        assertTrue(BattleEvent.Tagged(0, 1, true, false) in ev, "cover null: plain cover only")
    }

    @Test fun stunnedCanCoverButActingCannotSwitch() {
        val b = engine()
        b.setHand(0, 0, strike)
        b.apply(Input.Play(0), 0)
        assertFalse(b.canSwitch(0, 1), "not in the middle of our own card")
        b.stun(0, b.time + 1)
        assertTrue(b.canSwitch(0, 1))
    }
}

class MainAbilityTests {
    private fun engine(p: FighterDef, e: FighterDef = R.lan): BattleEngine {
        val b = BattleEngine(listOf(p, R.sera, R.lan), listOf(e, R.sera, R.lan))
        b.rng = SplitMix64(3)
        return b
    }

    @Test fun unlocksAfterTimeAndOnlyOnce() {
        val b = engine(R.kai)
        assertFalse(b.apply(Input.MainAbilityInput, 0), "locked before 20 s")
        b.run(20.1)
        b.sides[0].current.hp = b.sides[0].current.maxHP * 0.5
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.MainAbilityInput, 0, ev))
        assertTrue(BattleEvent.MainAbilityUsed(0) in ev)
        assertTrue(b.sides[0].hand.any { it?.card == R.kai.ultimate }, "draws the ultimate")
        assertClose(b.sides[0].current.maxHP * 0.75, b.sides[0].current.hp, 1.0)
        assertEquals(Double.POSITIVE_INFINITY, b.sides[0].fastDrawUntil)
        assertFalse(b.apply(Input.MainAbilityInput, 0), "once per fighter")
    }

    @Test fun sephiFillsGaugeAndDelaysEnemySwitch() {
        val b = engine(R.sephi)
        b.run(25.1)
        val before = b.sides[1].switchReadyAt
        assertTrue(b.apply(Input.MainAbilityInput, 0))
        assertEquals(100.0, b.sides[0].current.gauge)
        assertTrue(b.sides[1].switchReadyAt >= maxOf(before, b.time) + 3 - 1e-9)
    }

    @Test fun novaTurnsHandIntoBlastsAndKrossPurges() {
        val b = engine(R.nova)
        b.run(20.1)
        assertTrue(b.apply(Input.MainAbilityInput, 0))
        assertEquals(3, b.sides[0].hand.filterNotNull().count { it.card.kind == CardKind.BLAST })
        assertTrue(b.sides[0].hand.any { it?.card?.kind == CardKind.ULTIMATE })

        val k = engine(R.kross, R.lan)
        k.run(25.1)
        k.sides[1].current.statBonus = 0.2
        assertTrue(k.apply(Input.MainAbilityInput, 0))
        assertEquals(0.0, k.sides[1].current.statBonus)
    }

    @Test fun lanTeamDamageAndSeraTransform() {
        val b = engine(R.lan)
        b.run(15.1)
        assertTrue(b.apply(Input.MainAbilityInput, 0))
        assertEquals(0.25, b.sides[0].teamDamageBonus(b.time + 19))
        assertEquals(0.0, b.sides[0].teamDamageBonus(b.time + 21))

        val s = engine(R.sera)
        s.run(15.1)
        assertTrue(s.apply(Input.MainAbilityInput, 0))
        assertClose(0.2, s.sides[0].current.statBonus, 1e-9)
    }

    private fun finishWithUltimate(p: FighterDef): List<BattleEvent> {
        val b = BattleEngine(listOf(p), listOf(R.lan))
        b.rng = SplitMix64(9)
        b.sides[0].ki = 100.0
        b.sides[1].current.hp = 1000.0
        b.setHand(0, 0, p.ultimate)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(0), 0, ev))
        var t = 0.0
        while (t < 3 && !b.over) { ev += b.advance(FRAME); t += FRAME }
        assertEquals(0, b.winner)
        return ev
    }

    @Test fun legendaryFinishOnlyForLLAndUL() {
        assertTrue(BattleEvent.LegendaryFinish(0) in finishWithUltimate(R.kai))
        assertTrue(BattleEvent.LegendaryFinish(0) in finishWithUltimate(R.kross))
        assertFalse(BattleEvent.LegendaryFinish(0) in finishWithUltimate(R.sera))
    }
}
