package moon.action.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Local progression save (UserSaveData.json): levels, stars, equipment inventory, materials, team. */
@Serializable
data class UserSaveData(
    var version: Int = 1,
    var fighters: MutableMap<String, FighterProgress> = mutableMapOf(),
    var inventory: MutableList<EquipmentItem> = mutableListOf(),
    var materials: Materials = Materials(),
    /** Leader first, then two members. */
    var team: MutableList<String> = mutableListOf("sera", "kai", "lan"),
    /** Up to three bench / support members. */
    var bench: MutableList<String> = mutableListOf("kross", "sephi", "nova"),
    var difficulty: String = "standard",
    var nextItemID: Int = 1,
    var wins: Int = 0,
    var losses: Int = 0,
    /** Campaign stage (1…). Optional so older saves without it still decode. */
    var stageRaw: Int? = null,
) {
    @Serializable
    data class FighterProgress(var level: Int = 1, var stars: Int = 1, var equipped: MutableList<Int> = mutableListOf())

    @Serializable
    data class Materials(var expBooks: Int = 0, var starSouls: Int = 0, var reforgeStones: Int = 0)

    data class Rewards(val books: Int, val souls: Int, val stones: Int, val item: EquipmentItem?)

    var stage: Int
        get() = max(1, stageRaw ?: 1)
        set(v) { stageRaw = max(1, v) }

    // MARK: Persistence

    fun encoded(): String = json.encodeToString(serializer(), this)

    /** Deep copy (for value-style edits). */
    fun copyDeep(): UserSaveData = decode(encoded())

    // MARK: Progression actions

    fun progress(id: String): FighterProgress = fighters[id] ?: FighterProgress()

    /** Spend experience books to gain levels (clamped at Lv.5000). Returns levels gained. */
    fun levelUp(id: String, by: Int): Int {
        val p = progress(id)
        val gain = max(0, minOf(by, materials.expBooks, Progression.MAX_LEVEL - p.level))
        p.level += gain
        materials.expBooks -= gain
        fighters[id] = p
        return gain
    }

    /** Testing convenience: jump straight to Lv.5000 (no cost). */
    fun maxLevel(id: String) {
        val p = progress(id)
        p.level = Progression.MAX_LEVEL
        fighters[id] = p
    }

    /** Limit break +1★ for star souls. Returns false if maxed or not enough souls. */
    fun starUp(id: String): Boolean {
        val p = progress(id)
        val cost = Progression.starCost(p.stars)
        if (p.stars >= Progression.MAX_STARS || materials.starSouls < cost) return false
        materials.starSouls -= cost
        p.stars += 1
        fighters[id] = p
        return true
    }

    fun grant(templateID: String, rng: SplitMix64): EquipmentItem {
        val item = EquipmentItem.roll(templateID, nextItemID, rng)
        nextItemID += 1
        inventory += item
        return item
    }

    /** Equip an item in a slot if the slot is unlocked, the restriction matches, and nobody else wears it. */
    fun equip(itemID: Int, fighterID: String, slot: Int): Boolean {
        val def = FighterRoster.byID(fighterID) ?: return false
        val item = inventory.firstOrNull { it.id == itemID } ?: return false
        val t = item.template ?: return false
        if (!t.canEquip(def)) return false
        val p = progress(fighterID)
        if (slot < 0 || slot >= Progression.equipmentSlots(p.level)) return false
        // Take it off anyone else first.
        for ((k, other) in fighters) if (k != fighterID) other.equipped.removeAll { it == itemID }
        p.equipped.removeAll { it == itemID }
        while (p.equipped.size <= slot) p.equipped += -1
        p.equipped[slot] = itemID
        fighters[fighterID] = p
        return true
    }

    /** Take an item off a fighter's slot. */
    fun unequip(fighterID: String, slot: Int) {
        val p = fighters[fighterID] ?: return
        if (slot in p.equipped.indices) p.equipped[slot] = -1
    }

    /** Reroll slot 2 / 3 of an item for one reforge stone (secure upgrade costs 3). */
    fun reforge(itemID: Int, slot: Int, secure: Boolean, rng: SplitMix64): Boolean {
        val cost = if (secure) 3 else 1
        val item = inventory.firstOrNull { it.id == itemID } ?: return false
        if (materials.reforgeStones < cost || !(slot == 1 || slot == 2)) return false
        materials.reforgeStones -= cost
        item.reforge(slot, secure, rng)
        return true
    }

    /** Battle loadout for a fighter from this save. */
    fun loadout(id: String): FighterLoadout? {
        val def = FighterRoster.byID(id) ?: return null
        val p = progress(id)
        val items = p.equipped.mapNotNull { eid -> inventory.firstOrNull { it.id == eid } }
        return FighterLoadout(def, p.level, p.stars, items)
    }

    val teamLoadouts: List<FighterLoadout> get() = team.mapNotNull { loadout(it) }

    /** Rewards after a battle. */
    fun reward(won: Boolean, rng: SplitMix64): Rewards {
        val st = stage
        val books = if (won) 250 + st * 50 else 80
        val souls = if (won) 10 + st * 2 else 3
        val stones = if (won) 2 + st / 5 else 0
        materials.expBooks += books
        materials.starSouls += souls
        materials.reforgeStones += stones
        if (won) { wins += 1; stage += 1 } else losses += 1
        var item: EquipmentItem? = null
        if (won && rng.chance(0.5)) {
            val t = EquipmentCatalog.all[rng.int(EquipmentCatalog.all.size)]
            item = grant(t.id, rng)
        }
        return Rewards(books, souls, stones, item)
    }

    companion object {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

        fun decode(s: String): UserSaveData = json.decodeFromString(serializer(), s)

        /** Enemy team for a stage: level and stars rise with the stage; the line-up is fixed per stage. */
        fun stageEnemies(stage: Int): List<FighterLoadout> {
            val s = max(1, stage)
            val level = min(Progression.MAX_LEVEL, (20 * s.toDouble().pow(1.6)).roundedHalfAway().toInt())
            val stars = min(Progression.MAX_STARS, 1 + (s - 1) / 4)
            val rng = SplitMix64((s.toULong() * 0x9E3779B97F4A7C15uL).toLong())
            val pool = FighterRoster.all.toMutableList()
            val team = mutableListOf<FighterLoadout>()
            repeat(3) {
                if (pool.isNotEmpty()) {
                    val d = pool.removeAt(rng.int(pool.size))
                    team += FighterLoadout(d, level, stars)
                }
            }
            return team
        }

        /** Fresh save: every roster fighter at Lv.1 / 1★, starter materials and two starter items. */
        fun newGame(seed: Long = 0xC0FFEE): UserSaveData {
            val s = UserSaveData()
            for (f in FighterRoster.all) s.fighters[f.id] = FighterProgress()
            s.materials = Materials(2000, 120, 20)
            val rng = SplitMix64(seed)
            s.grant("eq.fist", rng)
            s.grant("eq.core", rng)
            return s
        }
    }
}

