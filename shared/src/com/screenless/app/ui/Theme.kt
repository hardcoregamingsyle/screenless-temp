package com.screenless.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import kotlin.math.roundToInt

/** Screenless palette. Light, clean, with one confident green and a few bright accents. */
object C {
    val bg = Color(0xFFFFFFFF)
    val bgSoft = Color(0xFFF5F7FA)
    val surface = Color(0xFFFFFFFF)
    val line = Color(0xFFE3E8EE)
    val lineDk = Color(0xFFCBD3DC)

    val ink = Color(0xFF1E2A35)
    val sub = Color(0xFF5E6B78)
    val faint = Color(0xFF9AA6B2)

    val green = Color(0xFF2EC27A)
    val greenDk = Color(0xFF1C9A5C)
    val greenTint = Color(0xFFDDF6EA)
    val blue = Color(0xFF3D9BFF)
    val blueDk = Color(0xFF1F78DB)
    val blueTint = Color(0xFFE1F0FF)
    val gold = Color(0xFFFFC21F)
    val goldDk = Color(0xFFE09B00)
    val goldTint = Color(0xFFFFF3CC)
    val red = Color(0xFFFF5A5F)
    val redDk = Color(0xFFD73B42)
    val redTint = Color(0xFFFFE3E4)
    val purple = Color(0xFF8F6BFF)
    val purpleDk = Color(0xFF6C47DE)
    val purpleTint = Color(0xFFECE6FF)
    val orange = Color(0xFFFF8A1F)
    val orangeTint = Color(0xFFFFEBD6)

    val night = Color(0xFF1B2144)
    val nightSoft = Color(0xFF2A3166)

    val locked = Color(0xFFE5E9EE)
    val lockedDk = Color(0xFFCBD2DA)
}

fun Rarity.tint(): Color = Color(color)
fun Power.main(): Color = Color(c1)
fun Power.deep(): Color = Color(c2)

fun tierColor(tier: Int): Color = when (tier) {
    0 -> C.green
    1 -> C.blue
    2 -> C.purple
    else -> C.gold
}

fun tierDark(tier: Int): Color = when (tier) {
    0 -> C.greenDk
    1 -> C.blueDk
    2 -> C.purpleDk
    else -> C.goldDk
}

fun tierTint(tier: Int): Color = when (tier) {
    0 -> C.greenTint
    1 -> C.blueTint
    2 -> C.purpleTint
    else -> C.goldTint
}

@Composable
fun ScreenlessTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.green,
            onPrimary = Color.White,
            background = C.bg,
            surface = C.surface,
            onSurface = C.ink,
            onBackground = C.ink,
        ),
        content = content,
    )
}

/** Short text helper so screens stay readable. Headings use Black weight and slightly tight tracking. */
@Composable
fun T(
    text: String,
    size: Int = 14,
    color: Color = C.ink,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    spacing: Float = if (weight.weight >= 800) -0.2f else 0f,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align,
        style = TextStyle(
            fontSize = size.sp,
            fontWeight = weight,
            lineHeight = (size * 1.28f).sp,
            letterSpacing = spacing.sp,
        ),
    )
}

fun fmtMin(m: Double): String {
    val t = m.roundToInt().coerceAtLeast(0)
    return if (t >= 60) "${t / 60}h ${(t % 60).toString().padStart(2, '0')}m" else "${t}m"
}

fun fmtHours(h: Int): String = if (h >= 48) "${h / 24}d ${h % 24}h" else "${h}h"

fun levelOf(xp: Double): Int = (xp / 2500.0).toInt() + 1
