package moon.action.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moon.action.core.Element
import moon.action.core.Rarity
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.math.Color4

/** Palette (same values as the iOS Theme). */
object UI {
    val accent = Color(0xFFF2C46D)
    val energy = Color(0xFF7FE8FF)
    val hpEnemy = Color(0xFFFF5A6A)
    val text2 = Color(0xFFB8BCD0)
    val text3 = Color(0xFF80859C)
    val glass = Color(0x99121426)
    val glassStrong = Color(0xCC0E1020)
    val stroke = Color(0x33FFFFFF)
}

fun Color4.compose(): Color = Color(r.toFloat().coerceIn(0f, 1f), g.toFloat().coerceIn(0f, 1f), b.toFloat().coerceIn(0f, 1f), a.toFloat().coerceIn(0f, 1f))
fun elementColor(e: Element) = CoreVisuals.color(e).compose()

fun rarityColor(r: Rarity) = when (r) {
    Rarity.UL -> Color(0xFFF27BFF)
    Rarity.LL -> Color(0xFFF2C46D)
    Rarity.SP -> Color(0xFF7FB8FF)
}

/** Dark frosted glass panel (Android stand-in for iOS Liquid Glass). */
fun Modifier.glass(radius: Dp = 18.dp, tint: Color? = null, strong: Boolean = false): Modifier =
    this.clip(RoundedCornerShape(radius))
        .background(Brush.verticalGradient(listOf((tint ?: Color.White).copy(alpha = if (tint != null) 0.28f else 0.10f), Color.Transparent)))
        .background(if (strong) UI.glassStrong else UI.glass)
        .border(BorderStroke(1.dp, Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x14FFFFFF)))), RoundedCornerShape(radius))

val outlineShadow = Shadow(Color.Black, androidx.compose.ui.geometry.Offset(1.5f, 1.5f), 3f)

@Composable
fun OutlinedText(text: String, size: TextUnit, color: Color = Color.White, weight: FontWeight = FontWeight.Black, italic: Boolean = true,
                 modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(text, modifier = modifier, color = color, fontSize = size, fontWeight = weight, fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        style = TextStyle(shadow = outlineShadow), textAlign = align)
}

@Composable
fun GlassButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, primary: Boolean = false, subtitle: String? = null,
                size: TextUnit = 15.sp, enabled: Boolean = true, tint: Color? = null, onClick: () -> Unit) {
    val m = if (primary) modifier.clip(RoundedCornerShape(22.dp)).background(Brush.horizontalGradient(listOf(UI.accent, Color(0xFFE0A64A))))
    else modifier.glass(22.dp, tint)
    Row(m.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        val fg = if (primary) Color.Black else Color.White
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Box(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = fg.copy(alpha = if (enabled) 1f else 0.4f), fontSize = size, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (subtitle != null) Text(subtitle, color = fg.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}

@Composable
fun IconChip(icon: ImageVector, onClick: () -> Unit, active: Boolean = true) {
    Box(Modifier.size(38.dp).glass(19.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (active) Color.White else UI.text3, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) UI.accent else Color(0x33FFFFFF)).clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp)) {
        Text(text, color = if (selected) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ElementBadge(e: Element) {
    Box(Modifier.clip(CircleShape).background(elementColor(e).copy(alpha = 0.85f)).padding(horizontal = 5.dp, vertical = 1.dp)) {
        Text(Lang.element(e), color = Color.Black.copy(alpha = 0.8f), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
fun RarityBadge(r: Rarity) {
    Box(Modifier.clip(RoundedCornerShape(5.dp)).background(rarityColor(r)).padding(horizontal = 5.dp, vertical = 1.dp)) {
        Text(r.label, color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
}

/** Round portrait: element ring, initial on an aura gradient (offscreen 3D portraits are not needed for the HUD). */
@Composable
fun Portrait(name: String, element: Element, size: Dp, hp: Double? = null, ko: Boolean = false, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size).clip(CircleShape)
            .background(Brush.radialGradient(listOf(elementColor(element).copy(alpha = 0.85f), Color(0xFF14162A))))
            .border(2.dp, elementColor(element), CircleShape), contentAlignment = Alignment.Center) {
            Text(name.take(1), color = Color.White, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Black, style = TextStyle(shadow = outlineShadow))
            if (ko) Box(Modifier.matchParentSize().background(Color(0xA6000000)), contentAlignment = Alignment.Center) {
                Text("✕", color = Color.White.copy(alpha = 0.7f), fontSize = (size.value * 0.35f).sp)
            }
        }
        if (hp != null) {
            Box(Modifier.width(size).height(4.dp).padding(top = 1.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x66000000))) {
                Box(Modifier.fillMaxWidth((if (ko) 0.0 else hp).toFloat().coerceIn(0f, 1f)).height(4.dp).background(hpColor(hp)))
            }
        }
    }
}

fun hpColor(f: Double) = if (f > 0.5) Color(0xFF5CED5C) else if (f > 0.2) Color(0xFFFFD640) else Color(0xFFFF5247)

@Composable
fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
}

@Composable
fun Line(content: @Composable RowScope.() -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
fun Label(text: String, color: Color = Color.White, size: TextUnit = 13.sp, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) =
    Text(text, color = color, fontSize = size, fontWeight = weight, modifier = modifier, maxLines = 2, overflow = TextOverflow.Ellipsis)
