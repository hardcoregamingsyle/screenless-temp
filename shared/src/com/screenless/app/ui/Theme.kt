package com.screenless.app.ui

import androidx.compose.ui.text.style.LineBreak
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import kotlin.math.roundToInt

/**
 * Screenless palette. White screens, one green for the thing to do, and each other colour with one job:
 * gold is something earned, blue is gems, orange is the flame, red is a loss, purple is Epic.
 */
object C {
    val bg = Color(0xFFFFFFFF)
    val bgSoft = Color(0xFFF4F6F8)
    val surface = Color(0xFFFFFFFF)
    val line = Color(0xFFE5E9EE)
    val lineDk = Color(0xFFD3DAE1)

    val ink = Color(0xFF27333F)
    val sub = Color(0xFF5E6B78)
    val faint = Color(0xFF75828F)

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

    /** The dark screens: the room behind a reveal, a panel on it, a tile on that, and quiet text. */
    val night900 = Color(0xFF0E1230)
    val night = Color(0xFF1B2144)
    val nightSoft = Color(0xFF2A3166)
    val nightText = Color(0xFFC2CAF0)

    val locked = Color(0xFFE5E9EE)
    val lockedDk = Color(0xFFCBD2DA)
}

/** The only corner sizes: small things, cards and buttons, big panels. Bars and pills are fully round. */
object Corner {
    val tile = 12.dp
    val card = 16.dp
    val sheet = 24.dp
}

/**
 * The one typeface, Nunito (SIL Open Font License, see licenses/Nunito-OFL.txt). Each app hands it in
 * before it draws anything.
 */
object Face {
    var family: FontFamily = FontFamily.Default
}

/** Text sizes come from one ladder, so screens stay in step however a size is asked for. */
fun onLadder(size: Int): Int = when {
    size <= 12 -> 12
    size <= 14 -> 14
    size <= 16 -> 16
    size <= 19 -> 18
    size <= 23 -> 22
    size <= 31 -> 28
    size <= 39 -> 34
    else -> 44
}

/** Small text never takes the heaviest weights, so that the big things can stand out. */
private fun voice(asked: FontWeight, size: Int): FontWeight = when {
    asked.weight >= 900 -> if (size >= 22) FontWeight.Black else if (size >= 16) FontWeight.ExtraBold else FontWeight.Bold
    asked.weight >= 800 -> if (size >= 16) FontWeight.ExtraBold else FontWeight.Bold
    asked.weight >= 600 -> FontWeight.Bold
    else -> FontWeight.SemiBold
}

/** The text style behind [T], for the few places that draw text another way. */
fun face(size: Int, color: Color, weight: FontWeight, spacing: Float = 0f): TextStyle {
    val s = onLadder(size)
    return TextStyle(
        color = color,
        fontFamily = Face.family,
        fontSize = s.sp,
        fontWeight = voice(weight, s),
        lineHeight = (s * if (s >= 22) 1.18f else 1.32f).sp,
        letterSpacing = spacing.sp,
        // Keeps a single word from being left alone on the last line.
        lineBreak = if (s >= 18) LineBreak.Heading else LineBreak.Paragraph,
    )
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
    ) { ProvideTextStyle(TextStyle(fontFamily = Face.family), content) }
}

/** Every line of text in the app. The size is put on the ladder and the weight on the scale by [face]. */
@Composable
fun T(
    text: String,
    size: Int = 14,
    color: Color = C.ink,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    spacing: Float = 0f,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align,
        style = face(size, color, weight, spacing),
    )
}

fun fmtMin(m: Double): String {
    val t = m.roundToInt().coerceAtLeast(0)
    return if (t >= 60) "${t / 60}h ${(t % 60).toString().padStart(2, '0')}m" else "${t}m"
}

fun fmtHours(h: Int): String = if (h >= 48) "${h / 24}d ${h % 24}h" else "${h}h"

fun levelOf(xp: Double): Int = (xp / 2500.0).toInt() + 1
