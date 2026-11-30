package moon.action.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattleEngineTests {
    private val strike = strikeCard(3)
    private fun engine() = engine(listOf(R.sera, R.kai, R.lan), listOf(R.lan, R.sera, R.kai), seed = 21)

    private fun startClash(b: BattleEngine): List<BattleEvent> {
        b.setHand(0, 0, strike)
        b.setHand(1, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        assertTrue(b.apply(Input.Play(0), 1))
        return b.run(FRAME)
    }

    @Test fun simultaneousStrikesClashAndPauseTheTimer() {
        val b = engine()
        val ev = startClash(b)
        assertTrue(ev.any { it is BattleEvent.ClashStarted })
        assertNotNull(b.clash)
        val timer = b.timer
        assertFalse(b.apply(Input.Play(1), 0), "inputs locked during the clash")
        assertFalse(b.canSwitch(0, 1))
        b.run(0.5)
        assertEquals(timer, b.timer, "timer paused")
    }

    @Test fun clashBarSweepsZeroTo999() {
        val c = ClashState(0.0, 3.0)
        assertEquals(0, c.bar(0.0))
        assertEquals(999, c.bar(0.6))
        assertEquals(0, c.bar(1.2))
        assertClose(500.0, c.bar(0.3).toDouble(), 1.0)
    }

    @Test fun higherClashScoreWinsAFreeHit() {
        val b = engine()
        startClash(b)
        val start = b.clash!!.start
        while (b.time < start + 0.58) b.advance(FRAME)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.ClashTap, 0, ev))
        assertFalse(b.apply(Input.ClashTap, 0), "locks once")
        while (b.time < start + 1.2) b.advance(FRAME)
        assertTrue(b.apply(Input.ClashTap, 1, ev))
        assertNull(b.clash)
        val r = ev.filterIsInstance<BattleEvent.ClashResolved>().first()
        assertEquals(0, r.winner)
        assertTrue(r.scores[0] > r.scores[1])
        assertTrue(b.sides[1].current.hp < b.sides[1].current.maxHP, "winner's free follow-up")
        assertEquals(FighterPhase.STUNNED, b.sides[1].current.phase)
    }

    @Test fun clashWithoutTapsEndsInADraw() {
        val b = engine()
        startClash(b)
        val ev = b.run(Tune.clashDuration + 0.1)
        assertTrue(BattleEvent.ClashResolved(null, listOf(0, 0)) in ev)
        assertEquals(b.sides[0].current.maxHP, b.sides[0].current.hp)
    }

    @Test fun staggeredStrikesDoNotClash() {
        val b = engine()
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        b.run(0.4)
        b.setHand(1, 0, strike)
        b.apply(Input.Play(0), 1)
        b.run(0.1)
        assertNull(b.clash)
    }

    @Test fun risingRushNeedsSevenOrbs() {
        val b = engine()
        b.sides[0].orbs = 6
        assertFalse(b.apply(Input.RisingRush, 0))
        b.sides[0].orbs = 7
        assertTrue(b.apply(Input.RisingRush, 0))
        assertEquals(0, b.sides[0].orbs)
    }

    private fun landRush(b: BattleEngine, pick: Int): List<BattleEvent> {
        b.sides[0].orbs = 7
        assertTrue(b.apply(Input.RisingRush, 0))
        assertTrue(b.apply(Input.RushPick(pick), 0))
        return b.run(Tune.rushStartup + 0.05)
    }

    @Test fun rushWrongGuessFinishes() {
        val b = engine()
        val ev = landRush(b, 2)
        assertTrue(ev.any { it is BattleEvent.RushGuessing && it.defender == 1 })
        assertFalse(b.canSwitch(1, 1))
        val out = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.RushGuess(0), 1, out))
        assertTrue(BattleEvent.RushFinish(0) in out)
        assertTrue(b.sides[1].current.hp < b.sides[1].current.maxHP * 0.8, "massive damage")
    }

    @Test fun rushRightGuessParries() {
        val b = engine()
        landRush(b, 3)
        val out = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.RushGuess(3), 1, out))
        assertTrue(BattleEvent.RushParried(1) in out)
        assertEquals(b.sides[1].current.maxHP, b.sides[1].current.hp)
        assertEquals(FighterPhase.STUNNED, b.sides[0].current.phase)
    }

    @Test fun rushTimesOutIntoFinish() {
        val b = engine()
        landRush(b, 1)
        assertTrue(BattleEvent.RushFinish(0) in b.run(Tune.rushGuessTime + 0.1))
    }

    @Test fun vanishedRushMisses() {
        val b = engine()
        b.sides[0].orbs = 7
        assertTrue(b.apply(Input.RisingRush, 0))
        b.sides[1].current.invulnUntil = b.time + 2
        val ev = b.run(Tune.rushStartup + 0.05)
        assertTrue(BattleEvent.RushMissed(0) in ev)
        assertNull(b.rush)
    }
}

class CombatMathTests {
    @Test fun elementWheelIsOneCycleAndLightIsNeutral() {
        val wheel = listOf(Element.RED, Element.YEL, Element.PUR, Element.GRN, Element.BLU)
        wheel.forEachIndexed { i, e -> assertEquals(wheel[(i + 1) % wheel.size], e.beats) }
        assertNull(Element.LGT.beats)
        for (e in Element.entries) if (e != Element.LGT) {
            assertEquals(1.0, Element.damageMultiplier(Element.LGT, e))
            assertEquals(1.0, Element.damageMultiplier(e, Element.LGT))
        }
        assertEquals(1.5, Element.damageMultiplier(Element.RED, Element.YEL))
        assertEquals(0.7, Element.damageMultiplier(Element.YEL, Element.RED))
    }

    @Test fun comboCompensationTable() {
        listOf(1.0, 0.95, 0.85, 0.75, 0.65, 0.5, 0.5, 0.5).forEachIndexed { i, v ->
            assertClose(v, CombatMath.comboScale(i + 1), 1e-12, "card ${i + 1}")
        }
    }

    @Test fun layeredFormulaExactly() {
        val L = Element.LGT
        assertEquals(185_000.0, CombatMath.damage(200_000.0, 1.2, 100_000.0, attacker = L, defender = L))
        val buffed = CombatMath.damage(200_000.0, 1.2, 100_000.0, damageUp = 0.3, damageCut = 0.4, cutPenetration = 0.1, attacker = L, defender = L)
        assertClose(185_000 * 1.3 * 0.7, buffed, 1.0)
        val floored = CombatMath.damage(200_000.0, 1.2, 100_000.0, damageCut = 2.0, attacker = L, defender = L)
        assertEquals((185_000 * 0.2).toLong().toDouble(), floored)
        val all = CombatMath.damage(200_000.0, 1.2, 100_000.0, attacker = Element.RED, defender = Element.YEL, cardIndex = 3, crit = true, variance = 1.03)
        assertEquals((185_000 * 1.5 * 0.85 * 1.25 * 1.03).toLong().toDouble(), all)
        assertEquals(1.0, CombatMath.damage(10.0, 1.0, 1_000_000.0, attacker = L, defender = L))
    }

    @Test fun zones() {
        assertEquals(Zone.CLOSE, Zone.of(2.2))
        assertEquals(Zone.MID, Zone.of(6.5))
        assertEquals(Zone.LONG, Zone.of(12.0))
        assertEquals(Zone.CLOSE, Zone.MID.closer)
        assertEquals(Zone.LONG, Zone.LONG.farther)
    }

    @Test fun rosterTwoULTwoLLTwoSPEveryElementAndCardCosts() {
        val r = R.all
        assertEquals(6, r.size)
        assertEquals(listOf("kross", "sephi"), r.filter { it.rarity == Rarity.UL }.map { it.id })
        assertEquals(listOf("kai", "nova"), r.filter { it.rarity == Rarity.LL }.map { it.id })
        assertEquals(listOf("lan", "sera"), r.filter { it.rarity == Rarity.SP }.map { it.id })
        assertEquals(Element.entries.toSet(), r.map { it.element }.toSet())
        for (f in r) {
            for (c in f.deck) when (c.kind) {
                CardKind.STRIKE -> { assertEquals(20, c.cost); assertTrue(c.hits in 6..8, "strike rush: 6–8 hits per card") }
                CardKind.BLAST -> { assertEquals(30, c.cost); assertEquals(6, c.hits) }
                CardKind.SPECIAL -> assertEquals(50, c.cost)
                CardKind.SUPPORT -> { assertTrue(c.cost in 15..20); assertNotNull(c.support) }
                CardKind.ULTIMATE -> error("ultimates are not in decks")
            }
            assertEquals(20, f.ultimate.cost)
        }
        assertEquals(UniqueGaugeType.COUNTER, R.kross.gauge)
        assertEquals(UniqueGaugeType.AUTO_EVADE, R.sephi.gauge)
        assertEquals(UniqueGaugeType.ATTACK, R.kai.gauge)
        assertEquals(UniqueGaugeType.RELEASE, R.nova.gauge)
        assertNull(R.lan.gauge)
        assertTrue(R.kai.deck.any { it.superArmor })
    }

    @Test fun hitCountCompensation() {
        assertEquals(1.0, CombatMath.hitScale(1))
        assertEquals(1.0, CombatMath.hitScale(10), "first 10 hits at full damage")
        assertClose(0.975, CombatMath.hitScale(11), 1e-9)
        assertEquals(CombatMath.minHitScale, CombatMath.hitScale(999), "floor 3 %")
        val at99 = CombatMath.comboTotal(17, 99)
        assertTrue(at99 in 0.03..0.08, "99-hit combo deals only a few percent, got $at99")
        for (h in 2..200) assertTrue(CombatMath.hitScale(h) <= CombatMath.hitScale(h - 1), "monotonic")
    }

    @Test fun longComboDamageFallsOff() {
        val L = Element.LGT
        val first = CombatMath.damage(200_000.0, 1.0, 100_000.0, attacker = L, defender = L, cardIndex = 1, comboHit = 1)
        val late = CombatMath.damage(200_000.0, 1.0, 100_000.0, attacker = L, defender = L, cardIndex = 17, comboHit = 99)
        assertTrue(late / first < 0.08)
    }

    private fun specialDamage(comboCards: Int, comboHits: Int): Double {
        val special = ArtsCard("t.sp", "SP", "SP", CardKind.SPECIAL, power = 3.0, hits = 6)
        val b = BattleEngine(listOf(R.sera), listOf(R.lan), seed = 4)
        b.sides[0].ki = 100.0
        if (comboCards > 0) {
            b.stun(1, b.time + 3)
            b.sides[0].comboCards = comboCards
            b.sides[0].comboHits = comboHits
        }
        b.setHand(0, 0, special)
        val ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.Play(0), 0, ev))
        var t = 0.0
        while (t < 2.5) { ev += b.advance(FRAME); t += FRAME }
        return hits(ev, 0).filter { it.kind == HitKind.SPECIAL }.sumOf { it.damage }
    }

    @Test fun specialsTakeComboCompensation() {
        val fresh = specialDamage(0, 0)
        val late = specialDamage(6, 60)
        assertTrue(fresh > 0)
        assertTrue(late / fresh < 0.2, "late-combo special scaled down (got ${late / fresh})")
        assertClose(0.95, specialDamage(1, 6) / fresh, 0.05, "special as the 2nd card ≈ 95 %")
    }
}

class HitstunTests {
    private val strike = strikeCard(3)
    private fun engine() = engine(listOf(R.kai, R.sera, R.lan), listOf(R.lan, R.sephi, R.kross), seed = 7)

    @Test fun frameDurations() {
        assertClose(0.30, Hitstun.LIGHT.duration, 1e-9)
        assertClose(28.0 / 60, Hitstun.COMBO.duration, 1e-9)
        assertClose(0.5, Hitstun.HEAVY.duration, 1e-9)
        assertTrue(Hitstun.STUN.isAilment)
        assertFalse(Hitstun.HEAVY.isAilment)
    }

    @Test fun openingJabIsLightThenComboThenHeavyWithRecovery() {
        val b = engine()
        b.moveGap(2.2, 0.01)
        b.run(0.05)
        assertTrue(b.apply(Input.Tap, 0))
        var ev = b.run(0.3)
        assertEquals(Hitstun.LIGHT, ev.filterIsInstance<BattleEvent.Hit>().first().info.stun)
        b.run(0.6)
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0))
        ev = b.run(0.8)
        val hs = hits(ev, 0)
        assertEquals(3, hs.size)
        assertEquals(Hitstun.HEAVY, hs.last().stun)
        assertTrue(hs.dropLast(1).all { it.stun == Hitstun.COMBO || it.stun == Hitstun.LIGHT })
        ev += b.run(0.8)
        assertTrue(BattleEvent.Recovered(1) in ev, "air recovery after heavy knockback")
        assertEquals(FighterPhase.IDLE, b.sides[1].current.phase)
    }

    @Test fun statusStunBlocksSwitchingButHitstunAllowsCover() {
        val b = engine()
        val ev = mutableListOf<BattleEvent>()
        b.stun(1, b.time + 0.4, Hitstun.COMBO)
        assertTrue(b.canSwitch(1, 1), "cover change allowed in hitstun")
        b.applyStun(1, 2.5, ev)
        assertTrue(BattleEvent.StunApplied(1, 2.5) in ev)
        assertFalse(b.canSwitch(1, 1), "no switching while stunned")
        b.stun(1, b.time + 0.3, Hitstun.COMBO)
        assertEquals(Hitstun.STUN, b.sides[1].current.hitstun)
        b.run(2.6)
        assertEquals(FighterPhase.IDLE, b.sides[1].current.phase)
        assertTrue(b.canSwitch(1, 1))
    }

    @Test fun paralysisJoltsAboutAQuarterOfSeconds() {
        val b = engine()
        val ev = mutableListOf<BattleEvent>()
        b.paralyze(1, 200.0, ev)
        assertTrue(BattleEvent.Paralyzed(1, 200.0) in ev)
        b.timerPaused = true
        val jolts = b.run(160.0).count { it == BattleEvent.ParalysisJolt(1) }
        assertTrue(jolts in 20..60, "≈25 % of 160 checks, got $jolts")
    }

    @Test fun forwardDashIsQuickAndBackDashHasRecovery() {
        val b = engine()
        var ev = mutableListOf<BattleEvent>()
        assertTrue(b.apply(Input.MoveForward, 0, ev))
        assertTrue(BattleEvent.Stepped(0, true, 0.28) in ev)
        b.run(0.3)
        assertTrue(b.sides[0].current.canAct)
        b.run(0.5)
        ev = mutableListOf()
        assertTrue(b.apply(Input.MoveBack, 0, ev))
        assertTrue(BattleEvent.Stepped(0, false, Tune.moveTime) in ev)
        b.run(Tune.moveTime + 0.05)
        assertFalse(b.sides[0].current.canAct, "0.15 s recovery after a back dash")
        assertFalse(b.apply(Input.Tap, 0))
        b.run(0.15)
        assertTrue(b.sides[0].current.canAct)
    }

    @Test fun dashCancelIntoCard() {
        val b = engine()
        assertTrue(b.apply(Input.MoveForward, 0))
        b.run(0.1)
        b.setHand(0, 0, strike)
        assertTrue(b.apply(Input.Play(0), 0), "a forward dash can be cancelled by a card")
    }
}

class EngineStateTests {
    private fun engine() = BattleEngine(listOf(R.kai, R.lan, R.sera), listOf(R.nova, R.sephi, R.kross))

    @Test fun startsAtMidRange() {
        val e = engine()
        assertEquals(Zone.MID, e.zone)
        assertEquals(180.0, e.timer)
    }

    @Test fun fixedStepIsFrameRateIndependent() {
        val a = engine()
        val b = engine()
        a.run(2.0, 1.0 / 60)
        b.run(2.0, 1.0 / 120)
        assertClose(a.time, b.time, 1.0 / 60 + 1e-9)
        assertClose(a.sides[0].ki, b.sides[0].ki, 0.2)
    }

    @Test fun largeFrameIsClamped() {
        val e = engine()
        e.advance(5.0)
        assertTrue(e.time <= Tune.maxFrameDT + 1e-9)
    }

    @Test fun kiRegeneratesAndChargingIsFaster() {
        val idle = engine()
        val charging = engine()
        val start = idle.sides[0].ki
        assertTrue(charging.apply(Input.ChargeBegin, 0))
        idle.run(1.0)
        charging.run(1.0)
        assertClose(Tune.kiRegen, idle.sides[0].ki - start, 0.2)
        assertClose(Tune.chargeRate, charging.sides[0].ki - start, 0.6)
        assertTrue(charging.apply(Input.ChargeEnd, 0))
        assertEquals(FighterPhase.IDLE, charging.sides[0].current.phase)
    }

    @Test fun kiCapsAtMax() {
        val e = engine()
        e.apply(Input.ChargeBegin, 0)
        e.run(5.0)
        assertEquals(Tune.kiMax, e.sides[0].ki)
    }

    @Test fun swipeUpAndDownChangeZones() {
        val e = engine()
        assertTrue(e.apply(Input.MoveForward, 0))
        assertEquals(FighterPhase.MOVING, e.sides[0].current.phase)
        val ev = e.run(0.4)
        assertEquals(Zone.CLOSE, e.zone)
        assertTrue(BattleEvent.ZoneChanged(Zone.CLOSE) in ev)
        assertEquals(FighterPhase.IDLE, e.sides[0].current.phase)
        assertTrue(e.apply(Input.MoveForward, 0))
        e.run(0.4)
        assertClose(Tune.dashGap, e.gap, 0.01)
        assertTrue(e.apply(Input.MoveBack, 0))
        e.run(0.5)
        assertEquals(Zone.MID, e.zone)
        assertTrue(e.apply(Input.MoveBack, 0))
        e.run(0.5)
        assertEquals(Zone.LONG, e.zone)
        assertFalse(e.apply(Input.MoveBack, 0), "already at the farthest zone")
    }

    @Test fun stunnedFighterCannotMoveOrCharge() {
        val e = engine()
        e.stun(0, e.time + 0.5)
        assertFalse(e.apply(Input.MoveForward, 0))
        assertFalse(e.apply(Input.ChargeBegin, 0))
        val ki = e.sides[0].ki
        e.run(0.3)
        assertClose(ki + Tune.kiRegen * 0.3, e.sides[0].ki, 0.2, "Ki keeps recovering while stunned")
        e.run(0.3)
        assertEquals(FighterPhase.IDLE, e.sides[0].current.phase)
        assertTrue(e.apply(Input.ChargeBegin, 0))
    }

    @Test fun koSwitchesToNextLivingTeammateAndEndsBattle() {
        val e = engine()
        var ev = e.damage(1e9, 1)
        assertTrue(BattleEvent.Ko(1, 0) in ev)
        assertTrue(BattleEvent.Switched(1, 1) in ev)
        assertEquals(1, e.sides[1].active)
        assertEquals(FighterPhase.IDLE, e.sides[1].current.phase)
        e.damage(1e9, 1)
        ev = e.damage(1e9, 1)
        assertTrue(BattleEvent.BattleOver(0) in ev)
        assertTrue(e.over)
        assertEquals(0, e.winner)
        assertFalse(e.apply(Input.ChargeBegin, 0), "no input after the battle ends")
    }

    @Test fun tenacityKeepsOneHPOnce() {
        val e = BattleEngine(listOf(R.sera), listOf(R.kai))
        assertEquals(listOf<BattleEvent>(BattleEvent.Tenacity(0)), e.damage(1e9, 0))
        assertClose(1 + R.sera.maxHP * 0.25, e.sides[0].current.hp, 1.0, "Endurance: 1 HP + 25 %")
        e.damage(1e9, 0)
        assertTrue(e.sides[0].current.isKO)
    }

    @Test fun timerPausesAndTimeUpPicksHigherDamage() {
        val e = engine()
        e.timerPaused = true
        e.run(1.0)
        assertEquals(180.0, e.timer)
        e.timerPaused = false
        e.damage(500.0, 1)
        var steps = 0
        while (!e.over && steps < 20000) { e.advance(Tune.maxFrameDT); steps++ }
        assertTrue(e.over)
        assertEquals(0, e.winner)
    }
}
