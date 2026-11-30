package moon.action.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ProgressionTests {
    @Test fun levelAndStarFactors() {
        assertEquals(1.0, Progression.levelFactor(1))
        assertClose(10.0, Progression.levelFactor(5000), 1e-9)
        assertClose(1 + 2499.0 / 4999 * 9, Progression.levelFactor(2500), 1e-9)
        assertEquals(1.0, Progression.starFactor(1))
        assertClose(1.39, Progression.starFactor(14), 1e-9)
    }

    @Test fun benchmarkIsLv5000SevenStars() {
        for (f in R.all) {
            val s = Progression.baseStats(f, 5000, 7)
            assertClose(f.benchmark.hp, s.hp, 0.5)
            assertClose(f.benchmark.strikeAtk, s.strikeAtk, 0.5)
            assertTrue(Progression.baseStats(f, 1, 1).hp < f.benchmark.hp / 11)
        }
    }

    @Test fun zTiersAndLeaderRule() {
        assertEquals(0, ZAbility.tier(1))
        assertEquals(1, ZAbility.tier(3))
        assertEquals(2, ZAbility.tier(6))
        assertEquals(3, ZAbility.tier(14))
        val team = listOf(FighterLoadout(R.nova, stars = 14), FighterLoadout(R.lan, stars = 14), FighterLoadout(R.sera, stars = 14))
        assertClose(0.28 + 0.22 + 0.22, TeamBuild.zBonus(0, team), 1e-9)
        assertClose(0.28 + 0.22 + 0.22, TeamBuild.zBonus(1, team), 1e-9)
        assertClose(0.28 + 0.22, TeamBuild.zBonus(2, team), 1e-9)
    }

    @Test fun ultraAbility() {
        val ulLead = listOf(FighterLoadout(R.kross), FighterLoadout(R.lan), FighterLoadout(R.nova))
        assertEquals(0.3, TeamBuild.ultraBonus(ulLead))
        assertTrue(TeamBuild.finalStats(ulLead).all { it.damageUp == 0.3 && it.kiRecoveryUp >= 0.3 })
        val ulBench = listOf(FighterLoadout(R.nova), FighterLoadout(R.kross), FighterLoadout(R.lan))
        assertClose(0.1, TeamBuild.ultraBonus(ulBench), 1e-9)
        assertEquals(0.0, TeamBuild.ultraBonus(listOf(FighterLoadout(R.lan))))
    }

    @Test fun finalAttackFormulaWithEquipment() {
        val item = EquipmentItem(1, "eq.fist", listOf(1.0, 1.0, 1.0))
        val f = TeamBuild.finalStats(listOf(FighterLoadout(R.sera, 5000, 7, listOf(item))))[0]
        val z = R.sera.zAbility.value(7)
        assertClose(R.sera.benchmark.strikeAtk * (1 + z + 0.26), f.strikeAtk, 1.0)
        assertClose(R.sera.benchmark.defense * (1 + z + 0.08), f.defense, 1.0)
        val low = TeamBuild.finalStats(listOf(FighterLoadout(R.sera, 10, 1, listOf(item, EquipmentItem(2, "eq.armor", listOf(1.0, 1.0, 1.0))))))[0]
        assertEquals(0.0, low.damageCut)
    }

    @Test fun equipmentBeadsGradesRestrictionsAndReforge() {
        assertEquals(10, EquipmentCatalog.all.size)
        assertEquals(Bead.GREEN, EquipmentItem.bead(0.5))
        assertEquals(Bead.GOLD, EquipmentItem.bead(0.8))
        assertEquals(Bead.RED, EquipmentItem.bead(0.95))
        assertEquals(EquipGrade.GODLY, EquipmentItem(1, "eq.fist", listOf(0.95, 0.96, 0.99)).grade)
        assertEquals(EquipGrade.Z, EquipmentItem(1, "eq.fist", listOf(1.0, 1.0, 0.5)).grade)
        assertEquals(EquipGrade.B, EquipmentItem(1, "eq.fist", listOf(0.1, 0.2, 0.3)).grade)
        assertFalse(EquipmentCatalog.byID("eq.crown")!!.canEquip(R.lan))
        assertTrue(EquipmentCatalog.byID("eq.crown")!!.canEquip(R.kai))
        assertTrue(EquipmentCatalog.byID("eq.flame")!!.canEquip(R.kross))
        assertFalse(EquipmentCatalog.byID("eq.flame")!!.canEquip(R.sephi))
        val rng = SplitMix64(42)
        val item = EquipmentItem(9, "eq.core", listOf(0.5, 0.6, 0.7))
        repeat(50) {
            val before = item.rolls[2]
            item.reforge(2, true, rng)
            assertTrue(item.rolls[2] >= before, "secure upgrade never rolls lower")
        }
        item.reforge(0, false, rng)
        assertEquals(0.5, item.rolls[0], "slot 1 cannot be reforged")
    }

    @Test fun saveRoundTripAndProgressionActions() {
        val s = UserSaveData.newGame()
        assertEquals(6, s.fighters.size)
        assertEquals(999, s.levelUp("kai", 999))
        assertEquals(1000, s.progress("kai").level)
        assertTrue(s.starUp("kai"))
        assertEquals(2, s.progress("kai").stars)
        s.maxLevel("sera")
        assertEquals(5000, s.progress("sera").level)
        assertEquals(0, s.levelUp("sera", 10), "clamped at Lv.5000")
        val fist = s.inventory[0].id
        assertTrue(s.equip(fist, "kai", 1), "slot 2 unlocked at Lv.1000")
        assertFalse(s.equip(fist, "kai", 2), "slot 3 needs Lv.3000")
        assertTrue(s.equip(fist, "sera", 0))
        assertFalse(fist in s.progress("kai").equipped, "moved, not duplicated")
        assertTrue(s.reforge(fist, 2, false, SplitMix64(3)))
        assertEquals(s, UserSaveData.decode(s.encoded()))
        assertEquals(3, s.teamLoadouts.size)
    }

    @Test fun loadoutBattleUsesFinalStats() {
        val b = BattleEngine.fromLoadouts(listOf(FighterLoadout(R.kross), FighterLoadout(R.lan)), listOf(FighterLoadout(R.nova, 1, 1)))
        assertTrue(b.sides[0].current.maxHP > R.kross.benchmark.hp, "Z + leader bonuses apply")
        assertTrue(b.sides[1].current.maxHP < R.nova.benchmark.hp / 8, "Lv.1 / 1★")
    }
}

class StageTests {
    @Test fun stagesGetHarderAndWinsAdvance() {
        assertEquals(3, UserSaveData.stageEnemies(1).size)
        assertTrue(UserSaveData.stageEnemies(1)[0].level < UserSaveData.stageEnemies(10)[0].level)
        assertEquals(5000, UserSaveData.stageEnemies(200)[0].level, "capped at Lv.5000")
        assertEquals(UserSaveData.stageEnemies(7).map { it.def.id }, UserSaveData.stageEnemies(7).map { it.def.id })
        val s = UserSaveData.newGame()
        assertEquals(1, s.stage)
        val rng = SplitMix64(1)
        s.reward(false, rng)
        assertEquals(1, s.stage, "a loss stays on the stage")
        s.reward(true, rng)
        assertEquals(2, s.stage)
    }

    @Test fun oldSaveWithoutStageStillLoads() {
        val obj = UserSaveData.json.parseToJsonElement(UserSaveData.newGame().encoded()).jsonObject
        val stripped = JsonObject(obj.filterKeys { it != "stageRaw" })
        assertEquals(1, UserSaveData.decode(stripped.toString()).stage)
    }
}

/** Full AI-vs-AI battles as edge-case / soak tests. */
class AIBattleTests {
    private fun simulate(d0: Difficulty, d1: Difficulty, seed: Long): Pair<BattleEngine, List<BattleEvent>> {
        val p = listOf(FighterLoadout(R.kross), FighterLoadout(R.kai), FighterLoadout(R.lan))
        val e = listOf(FighterLoadout(R.sephi), FighterLoadout(R.nova), FighterLoadout(R.sera))
        val b = BattleEngine.fromLoadouts(p, e, seed = seed)
        val a0 = AIController(0, d0)
        val a1 = AIController(1, d1)
        val all = mutableListOf<BattleEvent>()
        var frames = 0
        while (!b.over && frames < 60 * 400) {
            val ev = b.advance(FRAME)
            a0.update(b, ev)
            a1.update(b, ev)
            all += ev
            frames++
            for (s in 0..1) {
                assertTrue(b.sides[s].ki >= 0 && b.sides[s].ki <= Tune.kiMax + 1e-9)
                assertTrue(b.sides[s].orbs in 0..7)
                for (f in b.sides[s].team) assertTrue(f.hp >= 0 && f.hp <= f.maxHP + 1e-6)
                if (!b.over) assertFalse(b.sides[s].current.isKO, "active fighter is never KO'd while the battle runs")
            }
        }
        return b to all
    }

    @Test fun battlesFinishForEveryDifficulty() {
        Difficulty.entries.forEachIndexed { i, d ->
            val (b, ev) = simulate(d, Difficulty.STANDARD, 100L + i)
            assertTrue(b.over, "$d battle ended")
            assertTrue(ev.any { it is BattleEvent.BattleOver })
            assertTrue(ev.any { it is BattleEvent.Hit })
        }
    }

    @Test fun challengeAIUsesAdvancedSystems() {
        val seen = mutableSetOf<String>()
        for (seed in 1L..4L) {
            for (e in simulate(Difficulty.CHALLENGE, Difficulty.CHALLENGE, seed).second) when (e) {
                is BattleEvent.ComboRouteDone -> seen += "route"
                is BattleEvent.Vanished -> seen += "vanish"
                is BattleEvent.Tagged -> seen += "switch"
                is BattleEvent.MainAbilityUsed -> seen += "ability"
                is BattleEvent.GaugeTriggered, is BattleEvent.AutoEvaded -> seen += "gauge"
                else -> {}
            }
        }
        for (k in listOf("route", "vanish", "ability", "gauge")) assertTrue(k in seen, "challenge AI used $k")
    }
}

class CustomFighterTests {
    @AfterTest fun tearDown() = FighterRoster.registerCustom(emptyList())

    @Test fun everyRoleAndRarityGeneratesAValidFighter() {
        for (rarity in Rarity.entries) for (role in CustomFighterSpec.Role.entries) {
            val d = FighterRoster.make(CustomFighterSpec(CustomFighterSpec.newID(), "测试", element = Element.GRN, rarity = rarity, role = role))
            assertTrue(FighterRoster.isCustom(d.id))
            assertEquals(rarity, d.rarity)
            assertEquals(5, d.deck.size)
            for (c in d.deck) when (c.kind) {
                CardKind.STRIKE -> { assertEquals(20, c.cost); assertTrue(c.hits in 6..8) }
                CardKind.BLAST -> { assertEquals(30, c.cost); assertEquals(6, c.hits) }
                CardKind.SPECIAL -> assertEquals(50, c.cost)
                CardKind.SUPPORT -> assertNotNull(c.support)
                CardKind.ULTIMATE -> error("ultimates are not in decks")
            }
            assertEquals(CardKind.ULTIMATE, d.ultimate.kind)
            assertEquals(rarity == Rarity.SP, d.gauge == null, "only LL / UL get a unique gauge")
            assertTrue(d.benchmark.hp > 2_000_000)
        }
    }

    @Test fun registeredCustomFightersAreFoundAndCanBattle() {
        FighterRoster.registerCustom(listOf(CustomFighterSpec("custom.test1", "自建", element = Element.PUR, rarity = Rarity.UL,
            role = CustomFighterSpec.Role.STRIKER)))
        assertEquals("自建", FighterRoster.byID("custom.test1")?.nameZH)
        assertEquals(FighterRoster.all.size + 1, FighterRoster.everyone.size)
        assertEquals(6, FighterRoster.all.size, "built-in roster unchanged")
        val b = BattleEngine.fromLoadouts(listOf(FighterLoadout(FighterRoster.byID("custom.test1")!!), FighterLoadout(R.lan)),
            listOf(FighterLoadout(R.nova)), seed = 8)
        val a0 = AIController(0, Difficulty.CHALLENGE)
        val a1 = AIController(1, Difficulty.STANDARD)
        var frames = 0
        while (!b.over && frames < 60 * 300) {
            val ev = b.advance(FRAME)
            a0.update(b, ev)
            a1.update(b, ev)
            frames++
        }
        assertTrue(b.over)
    }

    @Test fun specRoundTripsAsJSON() {
        val spec = CustomFighterSpec("custom.x", "月", "Moon", "测试", Element.BLU, Rarity.LL, CustomFighterSpec.Role.SUPPORT, "dancer", "aria",
            listOf(Tag.PSYCHIC))
        val json = UserSaveData.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(CustomFighterSpec.serializer()), listOf(spec))
        assertEquals(listOf(spec), UserSaveData.json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(CustomFighterSpec.serializer()), json))
    }
}
