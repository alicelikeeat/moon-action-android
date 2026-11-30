package moon.action.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardActionTests {
    private val strike = strikeCard(3)
    private val armored = strikeCard(3, armor = true)
    private val blast = blastCard(3)
    private val special = ArtsCard("t.sp", "SP", "SP", CardKind.SPECIAL, power = 2.5, hits = 6)

    private fun engine(p: FighterDef = R.kai, e: FighterDef = R.lan, ki: Double = 100.0) =
        engine(listOf(p, R.sera, R.lan), listOf(e, R.sephi, R.kross), ki = ki, seed = 99)

    @Test fun playingCostsKiAndSlotRefillsAfterDrawSpeed() {
        val b = engine(ki = 50.0)
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        assertClose(30.0, b.sides[0].ki, 0.001)
        assertNull(b.sides[0].hand[0])
        b.run(R.kai.drawSpeed + 0.05)
        assertNotNull(b.sides[0].hand[0])
    }

    @Test fun notEnoughKiIsRejected() {
        val b = engine(ki = 10.0)
        b.setHand(0, 0, strike)
        assertFalse(b.canPlay(0, 0))
        assertFalse(b.apply(Input.Play(0), 0))
        assertEquals(10.0, b.sides[0].ki)
    }

    @Test fun cardCosts() {
        val b = engine(R.nova)
        assertEquals(30.0, b.cost(blast, 0))
        assertEquals(20.0, b.cost(strike, 1))
    }

    @Test fun orbCardsFillTheRushGauge() {
        val b = engine()
        b.setHand(0, 0, strike, orb = true)
        b.apply(Input.Play(0), 0)
        assertEquals(1, b.sides[0].orbs)
    }

    @Test fun strikeDashesInLandsEveryHitAndLocksTheDefender() {
        val b = engine()
        b.setHand(0, 0, strike)
        var ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(0), 0, ev))
        assertTrue(ev.any { it is BattleEvent.Dash })
        ev = b.run(0.75)
        assertTrue(BattleEvent.ZoneChanged(Zone.CLOSE) in ev, "dashed in to close range")
        assertEquals(3, hits(ev, 0).size)
        assertEquals(FighterPhase.STUNNED, b.sides[1].current.phase)
        b.sides[1].current.vanish = 100.0
        b.setHand(1, 0, strike)
        assertFalse(b.apply(Input.Sidestep(1), 1))
        assertFalse(b.apply(Input.Play(0), 1))
        assertFalse(b.apply(Input.MoveBack, 1))
        assertTrue(b.sides[1].current.hp < R.lan.maxHP)
    }

    @Test fun chainOnlyAfterLastHitAndComboCompensation() {
        val b = engine()
        for (i in 0..3) b.setHand(0, i, strike)
        b.apply(Input.Play(0), 0)
        b.run(0.12)
        assertFalse(b.canPlay(0, 1), "not before the last hit")
        for (slot in 1..3) {
            b.run(0.6)
            assertTrue(b.canPlay(0, slot) || b.sides[1].current.phase != FighterPhase.STUNNED)
            assertTrue(b.apply(Input.Play(slot), 0), "chain card ${slot + 1}")
        }
        b.run(0.6)
        assertEquals(4, b.sides[0].comboCards)
        assertEquals(FighterPhase.STUNNED, b.sides[1].current.phase, "locked through the whole chain")
    }

    @Test fun comboEndsWhenDefenderRecovers() {
        val b = engine()
        b.setHand(0, 0, strike)
        b.apply(Input.Play(0), 0)
        b.run(0.5)
        assertTrue(b.sides[0].comboHits > 0)
        val ev = b.run(1.5)
        assertTrue(ev.any { it is BattleEvent.ComboEnded && it.side == 0 })
        assertEquals(0, b.sides[0].comboHits)
        assertTrue(b.sides[1].current.phase != FighterPhase.STUNNED)
    }

    @Test fun warningComesWithinWindowBeforeImpact() {
        val b = engine()
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        var lead: Double? = null
        for (i in 0 until 60) {
            for (e in b.advance(FRAME)) if (e is BattleEvent.Warning && e.side == 0) lead = e.lead
            if (lead != null) break
        }
        assertNotNull(lead)
        assertTrue(lead <= Tune.warningWindowUpper + 1e-9)
    }

    @Test fun vanishInWindowCostsFullGaugeAndAttackerWhiffs() {
        val b = engine()
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        while ((b.incomingThreat(0) ?: 1.0) > 0.3) b.advance(FRAME)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Sidestep(1), 0, ev))
        assertTrue(BattleEvent.Vanished(0) in ev)
        assertTrue(BattleEvent.Whiff(1) in ev)
        assertClose(0.0, b.sides[0].current.vanish, 0.001)
        b.setHand(1, 1, strike)
        assertFalse(b.canPlay(1, 1), "cards locked right after the whiff")
        assertTrue(b.sides[1].current.canAct, "can still tap or vanish back")
        assertTrue(hits(b.run(0.8), 1).isEmpty())
        assertEquals(R.kai.maxHP, b.sides[0].current.hp)
    }

    @Test fun sidestepWithoutThreatOrGaugeIsNotAVanish() {
        val b = engine()
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Sidestep(-1), 0, ev))
        assertEquals(listOf<BattleEvent>(BattleEvent.Sidestepped(0, -1)), ev)
        assertEquals(Tune.vanishMax, b.sides[0].current.vanish)
        b.run(0.3)
        b.sides[0].current.vanish = 50.0
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        while ((b.incomingThreat(0) ?: 1.0) > 0.3) b.advance(FRAME)
        ev.clear()
        b.apply(Input.Sidestep(1), 0, ev)
        assertFalse(BattleEvent.Vanished(0) in ev)
        assertFalse(hits(b.run(0.8), 1).isEmpty())
    }

    @Test fun vanishDodgesBlastShotsInFlight() {
        val b = engine()
        b.setHand(1, 0, blast)
        b.apply(Input.Play(0), 1)
        while ((b.incomingThreat(0) ?: 1.0) > 0.3) b.advance(FRAME)
        assertTrue(b.apply(Input.Sidestep(1), 0))
        assertTrue(b.shots.none { it.target == 0 })
    }

    @Test fun blastHitsLandAtRange() {
        val b = engine()
        b.setHand(0, 0, blast)
        b.apply(Input.Play(0), 0)
        assertEquals(3, hits(b.run(1.2), 0).size)
    }

    @Test fun armoredStrikeBreaksThroughBlast() {
        val b = engine()
        b.moveGap(11.0, 0.01)
        b.run(0.05)
        b.setHand(1, 0, blast)
        b.setHand(0, 0, armored)
        b.apply(Input.Play(0), 1)
        b.run(0.25)
        b.apply(Input.Play(0), 0)
        val ev = b.run(0.6)
        assertTrue(BattleEvent.ArmorBreak(0) in ev || hits(ev, 1).isEmpty())
        assertFalse(hits(ev, 0).isEmpty(), "the armored strike still connects")
    }

    @Test fun specialPausesTimerDuringCinematic() {
        val b = engine()
        b.setHand(0, 0, special)
        val timer = b.timer
        b.apply(Input.Play(0), 0)
        b.run(0.4)
        assertClose(timer, b.timer, 1e-9)
        b.run(1.0)
        assertTrue(b.timer < timer)
    }

    @Test fun supportKiChargeShieldAndCounter() {
        val b = engine(ki = 20.0)
        b.setHand(0, 0, R.kai.deck.first { it.kind == CardKind.SUPPORT })
        assertTrue(b.apply(Input.Play(0), 0))
        assertClose(20.0 - 15 + 35, b.sides[0].ki, 0.01)
        assertEquals(0.3, b.sides[0].current.nextStrikeBonus)

        val c = engine()
        c.setHand(0, 0, R.nova.deck.first { it.kind == CardKind.SUPPORT })
        c.apply(Input.Play(0), 0)
        c.run(0.4)
        c.setHand(1, 0, strike)
        c.apply(Input.Play(0), 1)
        val ev = c.run(0.8)
        assertTrue(BattleEvent.Countered(0) in ev)
        assertEquals(R.kai.maxHP, c.sides[0].current.hp)
        assertEquals(FighterPhase.STUNNED, c.sides[1].current.phase)
    }

    @Test fun koMidComboSwitchesSafelyAndTheStringStopsHittingTheEntrant() {
        val b = engine()
        b.sides[1].current.hp = 1.0
        b.setHand(0, 0, strike)
        b.apply(Input.Play(0), 0)
        val ev = b.run(1.0)
        assertTrue(BattleEvent.Ko(1, 0) in ev)
        assertTrue(BattleEvent.Switched(1, 1) in ev)
        assertEquals(R.sephi.maxHP, b.sides[1].current.hp, "entrant protected")
        assertFalse(b.over)
    }

    @Test fun aiVsAiPlaysWholeBattleWithoutStalling() {
        val b = engine(R.kai, R.nova, ki = 50.0)
        val p = AIController(0, Difficulty.CHALLENGE)
        val e = AIController(1, Difficulty.STANDARD)
        var played = 0
        var landed = 0
        var steps = 0
        while (!b.over && steps < 60 * 200) {
            val ev = b.advance(FRAME)
            p.update(b, ev)
            e.update(b, ev)
            played += ev.count { it is BattleEvent.CardPlayed }
            landed += ev.count { it is BattleEvent.Hit }
            steps++
        }
        assertTrue(b.over, "battle resolves by KO or time-up")
        assertTrue(played > 10)
        assertTrue(landed > 20)
    }
}

/** Reads after a vanish / at close range (rock-paper-scissors). */
class InterruptTests {
    private val strike = strikeCard(6)
    private val blast = blastCard(6)

    private fun close(): BattleEngine {
        val b = BattleEngine(listOf(R.sera), listOf(R.lan), seed = 6)
        b.sides[0].ki = 100.0
        b.sides[1].ki = 100.0
        b.timerPaused = true
        b.moveGap(1.6, 0.01)
        b.advance(0.05)
        return b
    }

    @Test fun tapInterruptsStrikeCardStartup() {
        val b = close()
        b.setHand(1, 0, strike)
        assertTrue(b.apply(Input.Play(0), 1))
        assertTrue(b.apply(Input.Tap, 0), "quick tap at close range")
        val ev = b.run(0.5)
        assertTrue(BattleEvent.Interrupted(1, HitKind.BASIC) in ev, "the tap beats the strike card's startup")
        assertEquals(b.sides[0].current.maxHP, b.sides[0].current.hp, "the strike never connected")
    }

    @Test fun strikeInterruptsBlastStartup() {
        val b = close()
        b.setHand(1, 0, blast)
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 1))
        assertTrue(b.apply(Input.Play(0), 0))
        assertTrue(BattleEvent.Interrupted(1, HitKind.STRIKE) in b.run(0.4), "a strike card in close beats a blast startup")
    }

    @Test fun blastArmorOnlyStopsBlastsNotTaps() {
        val b = close()
        b.setHand(1, 0, strikeCard(6, armor = true))
        assertTrue(b.apply(Input.Play(0), 1))
        assertTrue(b.apply(Input.Tap, 0))
        assertTrue(BattleEvent.Interrupted(1, HitKind.BASIC) in b.run(0.5))
    }
}
