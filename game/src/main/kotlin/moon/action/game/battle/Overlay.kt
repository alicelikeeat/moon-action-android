package moon.action.game.battle

import moon.action.core.BattleEngine
import moon.action.core.CardKind
import moon.action.core.Element
import moon.action.core.FighterState
import moon.action.core.Hitstun
import moon.action.core.UniqueGaugeType
import moon.action.core.Zone
import moon.action.core.canPlay
import moon.action.core.canRush
import moon.action.core.cost
import moon.action.game.Lang
import moon.action.game.math.Color4
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Battle UI palette (same as the iOS Theme). */
object Theme {
    val accent = Color4.hex(0xF2C46D)
    val energy = Color4.hex(0x7FE8FF)
    val special = Color4.hex(0x6FC3FF)
    val effect = Color4.hex(0x7EE2A8)
    val ultimate = Color4.hex(0xC49BFF)
    val hpEnemy = Color4.hex(0xFF5A6A)
    val text2 = Color4.hex(0xB8BCD0)
    val text3 = Color4.hex(0x80859C)
}

/** Transient 2D overlay items spawned by the battle (drawn by the UI layer). */
class Overlay {
    /** Damage numbers / status popups, already projected to screen fractions (0…1). */
    data class Popup(val id: Long, val text: String, val x: Double, val y: Double, val color: Color4, val size: Double, val born: Double)
    data class Banner(val id: Long, val text: String, val size: Double, val color: Color4, val born: Double)
    data class Callout(val id: Long, val text: String, val color: Color4, val icon: String?, val born: Double)

    val popups = ArrayList<Popup>()
    val banners = ArrayList<Banner>()
    val callouts = ArrayList<Callout>()
    var flash = 0.0
    var speedLinesUntil = 0.0
    var letterbox = false
    private var nextId = 1L
    fun id() = nextId++

    /** Drop finished items (popups 0.8 s, banners 1.3 s, callouts 1.9 s). */
    fun prune(now: Double) {
        popups.removeAll { now - it.born > 0.8 }
        banners.removeAll { now - it.born > 1.3 }
        callouts.removeAll { now - it.born > 1.9 }
        while (callouts.size > 4) callouts.removeAt(0)
    }
}

/** Incoming-attack warning ("!" over the player, red edges, what-to-do hint). */
data class Warning(val visible: Boolean, val x: Double = 0.0, val y: Double = 0.0, val hint: String = "")

/** Big right-edge combo counter. */
data class ComboLabel(val hits: Int, val scale: Int, val mine: Boolean, val grewAt: Double, val visible: Boolean)

/** Discrete HUD values (only changes trigger UI updates). */
data class HudState(
    val timer: Int = 180,
    val player: FighterVM = FighterVM(),
    val enemy: FighterVM = FighterVM(),
    val bench: List<BenchVM> = emptyList(),
    val enemyBench: List<BenchVM> = emptyList(),
    val ki: Int = 0,
    val vanish: Int = 100,
    val cards: List<CardVM?> = listOf(null, null, null, null),
    val combo: Int = 0,
    val zone: Zone = Zone.MID,
    val orbs: Int = 0,
    val locked: Boolean = false,
    val gaugeType: UniqueGaugeType? = null,
    val gauge: Int = 0,
    val overload: Boolean = false,
    val canRush: Boolean = false,
    val clashBar: Int? = null,
    val clashLocked: Int? = null,
    val rushMode: RushMode = RushMode.NONE,
    val rushTimeLeft: Double = 0.0,
    val abilityIn: Int = 0,
    val abilityReady: Boolean = false,
    val switchCooldown: Int = 0,
) {
    enum class RushMode { NONE, PICK, GUESS, WAIT }

    data class FighterVM(val name: String = "", val element: Element = Element.LGT, val hp: Int = 0, val maxHP: Int = 1, val id: String = "")
    data class BenchVM(val index: Int, val name: String, val element: Element, val hp: Double, val ko: Boolean, val id: String)
    data class CardVM(val id: Int, val slot: Int, val name: String, val kind: CardKind, val cost: Int, val orb: Boolean, val playable: Boolean)

    companion object {
        private fun vm(f: FighterState) = FighterVM(Lang.name(f.def), f.def.element, ceil(f.hp).toInt(), f.maxHP.toInt(), f.def.id)

        fun of(e: BattleEngine): HudState {
            val p = e.sides[0]; val q = e.sides[1]
            fun bench(s: moon.action.core.SideState) = s.team.indices.filter { it != s.active }.map { i ->
                val f = s.team[i]
                BenchVM(i, Lang.name(f.def), f.def.element, max(0.0, f.hp) / f.maxHP, f.isKO, f.def.id)
            }
            val c = e.clash
            val r = e.rush
            return HudState(
                timer = ceil(e.timer).toInt(),
                player = vm(p.current), enemy = vm(q.current), bench = bench(p), enemyBench = bench(q),
                ki = p.ki.toInt(), vanish = p.current.vanish.toInt(),
                cards = (0..3).map { i ->
                    val h = p.hand[i] ?: return@map null
                    CardVM(h.id, i, Lang.card(h.card), h.card.kind, e.cost(h.card, 0).toInt(), h.orb, e.canPlay(0, i))
                },
                combo = p.comboHits, zone = e.zone, orbs = p.orbs, locked = p.current.phase == moon.action.core.FighterPhase.STUNNED,
                gaugeType = p.current.def.gauge, gauge = p.current.gauge.toInt(), overload = p.current.overload, canRush = e.canRush(0),
                clashBar = c?.let { it.scores[0] ?: it.bar(e.time) }, clashLocked = c?.scores?.get(0),
                rushMode = if (r == null) RushMode.NONE else if (r.attacker == 0) (if (r.landed) RushMode.WAIT else RushMode.PICK)
                else if (r.landed && r.guess == null) RushMode.GUESS else RushMode.WAIT,
                rushTimeLeft = if (r != null && r.landed) max(0.0, ((r.guessUntil - e.time) * 10).roundToInt() / 10.0) else 0.0,
                abilityIn = if (p.current.abilityUsed) -1 else ceil(e.abilityCountdown(0)).toInt(), abilityReady = e.abilityReady(0),
                switchCooldown = ceil(e.switchCooldown(0)).toInt(),
            )
        }
    }
}
