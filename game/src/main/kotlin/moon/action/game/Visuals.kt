package moon.action.game

import moon.action.core.CardKind
import moon.action.core.Element
import moon.action.core.FighterDef
import moon.action.core.FighterRoster
import moon.action.game.math.Color4

/** Teleport speed class (visual roster): drives the eye shape default and the automatic fighting style. */
enum class SpeedClass { FAST, MEDIUM, SLOW }

enum class SpecialStyle { BEAM, RUSH, VOLLEY }
enum class UltimateStyle { BEAM, METEOR }

/** Parameters for the procedural 3D model (see FighterMesh / MeshKit). */
data class Look(
    val primary: Color4,
    val secondary: Color4,
    val accent: Color4,
    val hair: Color4,
    val skin: Color4,
    val eyes: Color4,
    val aura: Color4,
    val hairStyle: Int,
    val height: Double = 1.0,
    val bulk: Double = 1.0,
    /** 0 none, 1 short, 2 long */
    val sleeves: Int = 1,
    val coat: Boolean = false,
    val scarf: Boolean = false,
    val shoulderPads: Boolean = false,
    val gloves: Boolean = false,
    val cape: Boolean = false,
    val headband: Boolean = false,
    val eyeScale: Double = 1.0,
    val eyeGap: Double = 1.0,
    /** -1 auto (by speed class), 0 round, 1 sharp */
    val eyeShape: Int = -1,
    /** -1 soft … 1 fierce */
    val browTilt: Double = 0.0,
    /** V-line strength */
    val jaw: Double = 1.0,
)

/** Visual roster entry: 3D look, names and special / ultimate presentation. */
data class VisualDef(
    val id: String,
    val nameEN: String,
    val nameZH: String,
    val titleEN: String,
    val titleZH: String,
    val rarity: Int,
    val speed: SpeedClass,
    val look: Look,
    val specialEN: String,
    val specialZH: String,
    val specialStyle: SpecialStyle,
    val ultimateEN: String,
    val ultimateZH: String,
    val ultimateStyle: UltimateStyle,
)

/** Visual side of the BattleCore fighters: which model / look each one uses, element colours. */
object CoreVisuals {
    /** Visual roster entry for each built-in BattleCore fighter. */
    val modelID = mapOf("kross" to "drake", "sephi" to "mira", "kai" to "kai", "nova" to "nova", "lan" to "luna", "sera" to "aria")

    /** Look template for player-created fighters (set by the custom fighter store). */
    var aliases: Map<String, String> = emptyMap()

    /** Fully customised looks of player-created fighters (character creator), by fighter id. */
    var lookOverrides: Map<String, Look> = emptyMap()

    fun color(e: Element): Color4 = when (e) {
        Element.RED -> Color4.hex(0xFF5A4A)
        Element.YEL -> Color4.hex(0xF2C46D)
        Element.PUR -> Color4.hex(0xB18CFF)
        Element.GRN -> Color4.hex(0x7EE2A8)
        Element.BLU -> Color4.hex(0x6FC3FF)
        Element.LGT -> Color4.hex(0xF4F1DE)
    }

    fun kindColor(k: CardKind): Color4 = when (k) {
        CardKind.STRIKE -> Color4.hex(0xFF5A4A)
        CardKind.BLAST -> Color4.hex(0xF2C46D)
        CardKind.SPECIAL -> Color4.hex(0x6FC3FF)
        CardKind.SUPPORT -> Color4.hex(0x7EE2A8)
        CardKind.ULTIMATE -> Color4.hex(0xC49BFF)
    }

    /** Visual for a core fighter: keeps the core id for custom fighters (their imported model / move set). */
    fun visual(d: FighterDef): VisualDef {
        val custom = FighterRoster.isCustom(d.id)
        val base = VisualRoster.byID(if (custom) aliases[d.id] ?: "kai" else modelID[d.id] ?: "kai")
        val look = (if (custom) lookOverrides[d.id] else null) ?: base.look.copy(aura = color(d.element))
        return base.copy(id = if (custom) d.id else base.id, nameEN = d.nameEN, nameZH = d.nameZH, titleEN = d.roleZH, titleZH = d.roleZH, look = look)
    }

    /** Model id a core fighter is drawn with (imported models are keyed by it). */
    fun modelKey(d: FighterDef): String = if (FighterRoster.isCustom(d.id)) d.id else modelID[d.id] ?: d.id
}
