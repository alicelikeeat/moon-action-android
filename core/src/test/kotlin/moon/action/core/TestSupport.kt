package moon.action.core

import kotlin.math.abs
import kotlin.test.assertTrue

const val FRAME = 1.0 / 60

fun BattleEngine.run(seconds: Double, frame: Double = FRAME): MutableList<BattleEvent> {
    val out = mutableListOf<BattleEvent>()
    var t = 0.0
    while (t < seconds - 1e-9) {
        out += advance(frame)
        t += frame
    }
    return out
}

fun hits(ev: List<BattleEvent>, by: Int): List<HitInfo> =
    ev.filterIsInstance<BattleEvent.Hit>().map { it.info }.filter { it.attacker == by }

fun assertClose(expected: Double, actual: Double, accuracy: Double, message: String = "") =
    assertTrue(abs(expected - actual) <= accuracy, "$message expected $expected ± $accuracy, got $actual")

fun engine(player: List<FighterDef>, enemy: List<FighterDef>, ki: Double? = 100.0, seed: Long? = null, paused: Boolean = false,
           engineSeed: Long = 0x5EED): BattleEngine {
    val b = BattleEngine(player, enemy, seed = engineSeed)
    if (ki != null) {
        b.sides[0].ki = ki
        b.sides[1].ki = ki
    }
    if (seed != null) b.rng = SplitMix64(seed)
    b.timerPaused = paused
    return b
}

val R = FighterRoster

fun strikeCard(hits: Int = 3, armor: Boolean = false) =
    ArtsCard(if (armor) "t.sa" else "t.s", if (armor) "SA" else "S", if (armor) "SA" else "S", CardKind.STRIKE, power = 1.0, hits = hits, superArmor = armor)

fun blastCard(hits: Int = 3) = ArtsCard("t.b", "B", "B", CardKind.BLAST, power = 1.0, hits = hits)
