package moon.action.game

import kotlinx.serialization.Serializable
import moon.action.game.math.Color4

/** Serializable form of a [Look] (colours as 0xRRGGBB) for the character creator. */
@Serializable
data class LookSpec(
    val primary: Int, val secondary: Int, val accent: Int, val hair: Int, val skin: Int, val eyes: Int, val aura: Int,
    val hairStyle: Int, val height: Double = 1.0, val bulk: Double = 1.0, val sleeves: Int = 1,
    val coat: Boolean = false, val scarf: Boolean = false, val shoulderPads: Boolean = false, val gloves: Boolean = false,
    val cape: Boolean = false, val headband: Boolean = false,
    val eyeScale: Double = 1.0, val eyeGap: Double = 1.0, val eyeShape: Int = -1, val browTilt: Double = 0.0, val jaw: Double = 1.0,
) {
    fun toLook() = Look(Color4.hex(primary), Color4.hex(secondary), Color4.hex(accent), Color4.hex(hair), Color4.hex(skin), Color4.hex(eyes),
        Color4.hex(aura), hairStyle, height, bulk, sleeves, coat, scarf, shoulderPads, gloves, cape, headband, eyeScale, eyeGap, eyeShape, browTilt, jaw)

    companion object {
        fun hex(c: Color4): Int = ((c.r * 255).toInt().coerceIn(0, 255) shl 16) or ((c.g * 255).toInt().coerceIn(0, 255) shl 8) or (c.b * 255).toInt().coerceIn(0, 255)

        fun of(l: Look) = LookSpec(hex(l.primary), hex(l.secondary), hex(l.accent), hex(l.hair), hex(l.skin), hex(l.eyes), hex(l.aura), l.hairStyle,
            l.height, l.bulk, l.sleeves, l.coat, l.scarf, l.shoulderPads, l.gloves, l.cape, l.headband, l.eyeScale, l.eyeGap, l.eyeShape, l.browTilt, l.jaw)
    }
}

/** Creator colour palettes (same as iOS). */
object Palette {
    val skin = listOf(0xFBE3D0, 0xF6D7C3, 0xF1C7A1, 0xE8B48E, 0xD49A72, 0xB87A55, 0x8E5A3C, 0x6A4029)
    val hair = listOf(0x1C1C24, 0x2B2D3A, 0x5A3A28, 0x9A5B32, 0xC93A2C, 0xE8C26A, 0xF2EEE6, 0xDAD4F5, 0x8FA0B8, 0x3A6FD8, 0x2FA88A, 0xE07AB0)
    val eyes = listOf(0x1E6B8F, 0x2A4FA8, 0x7A4FD6, 0x2E8A5A, 0xC9A23A, 0xC93A2C, 0x5A3A28, 0x1C1C24, 0x3FC0D8, 0xE07AB0)
    val cloth = listOf(0xF2F4F8, 0xB8C0D8, 0x2B2D3A, 0x14161F, 0x2E3A5C, 0x3A2D7A, 0x1F8A8A, 0x2E6B3A, 0x8A2A2A, 0xC93A2C, 0xE07A3A, 0xF2C46D,
        0xD9C27A, 0x6FC3FF, 0xC49BFF, 0xE07AB0)
    val aura = listOf(0xFFB347, 0xF2C46D, 0xFF6B5B, 0xFF4FA0, 0xB18CFF, 0x6FC3FF, 0x7FD8FF, 0x7EE2A8, 0x3FE0B0, 0xF4F1DE)
    const val hairStyles = 12
}
