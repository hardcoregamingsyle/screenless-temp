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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import kotlin.math.roundToInt

/**
 * Everything that makes one look differ from another. The app draws with [C] and [Corner], which read from
 * the look in use, so a new look is one more value of this and no change to any screen.
 */
class Look(
    val bg: Color, val surface: Color, val bgSoft: Color, val line: Color, val lineDk: Color,
    val ink: Color, val sub: Color, val faint: Color, val idle: Color,
    val main: Color, val mainDk: Color, val onMain: Color, val mainTint: Color,
    val green: Color, val greenDk: Color, val greenTint: Color,
    val blue: Color, val blueDk: Color, val blueTint: Color,
    val gold: Color, val goldDk: Color, val goldTint: Color,
    val red: Color, val redDk: Color, val redTint: Color,
    val purple: Color, val purpleDk: Color, val purpleTint: Color,
    val orange: Color, val orangeTint: Color,
    val night900: Color, val night: Color, val nightSoft: Color, val nightText: Color,
    val locked: Color, val lockedDk: Color,
    val tile: Dp, val button: Dp, val card: Dp, val sheet: Dp,
    /** The drawn icons that change colour with the look: icon name, then its drawn colour to the one to use. */
    val recolor: Map<String, Map<String, Color>>,
    /** Common, Rare, Epic, Mythic: the colour that names each, and the two or three of its card frame. */
    val rarity: List<Color>, val frames: List<List<Color>>,
)

private fun swap(vararg to: Pair<String, Long>): Map<String, Color> = to.associate { it.first to Color(it.second) }

/** Warm paper, one deep green for the thing to do, amber for what is earned. */
val Forest = Look(
    bg = Color(0xFFFAF6EE), surface = Color(0xFFFFFCF6), bgSoft = Color(0xFFF0E9DA), line = Color(0xFFE8E0CD), lineDk = Color(0xFFDAD0B9),
    ink = Color(0xFF22281F), sub = Color(0xFF5F6153), faint = Color(0xFF777565), idle = Color(0xFF8E8B7A),
    main = Color(0xFF1F5B43), mainDk = Color(0xFF17452F), onMain = Color(0xFFFBF6EA), mainTint = Color(0xFFE2EADC),
    green = Color(0xFF2F7D55), greenDk = Color(0xFF1F5B43), greenTint = Color(0xFFE2EADC),
    blue = Color(0xFF2F7470), blueDk = Color(0xFF225957), blueTint = Color(0xFFDFEBE6),
    gold = Color(0xFFD99A33), goldDk = Color(0xFF8F6212), goldTint = Color(0xFFF6EACB),
    red = Color(0xFFB4472E), redDk = Color(0xFF963823), redTint = Color(0xFFF5E2D9),
    purple = Color(0xFF76579A), purpleDk = Color(0xFF5B4180), purpleTint = Color(0xFFECE4EE),
    orange = Color(0xFFC8642B), orangeTint = Color(0xFFF6E3D2),
    night900 = Color(0xFF0F1D16), night = Color(0xFF183024), nightSoft = Color(0xFF27452F), nightText = Color(0xFFC3D1BF),
    locked = Color(0xFFEAE4D5), lockedDk = Color(0xFFD6CDB8),
    tile = 14.dp, button = 18.dp, card = 18.dp, sheet = 28.dp,
    recolor = mapOf(
        "gem" to swap(
            "#2AA9EB" to 0xFF2F8A63, "#8BE3FF" to 0xFF9AD1B3, "#5CCBFA" to 0xFF5BB08A,
            "#B8F0FF" to 0xFFC9E9D8, "#1F8FD8" to 0xFF256F51, "#1878C4" to 0xFF1C5A42,
        ),
        "shield" to swap("#25A85A" to 0xFF1F5B43, "#3DD27A" to 0xFF3C8C63),
        "snow" to swap("#6AD0FF" to 0xFF3E8C86),
        "chest" to swap("#8E5BF0" to 0xFF6A4D8E, "#A57BFF" to 0xFF8566A8, "#BC9BFF" to 0xFF9E82BD, "#FFC800" to 0xFFD99A33, "#FFD84D" to 0xFFEDBE6A),
        "star" to swap("#FFC800" to 0xFFD99A33, "#FFE066" to 0xFFEDBE6A, "#F5A000" to 0xFFB97F1E),
        "trophy" to swap("#FFC800" to 0xFFD99A33, "#FFE066" to 0xFFEDBE6A, "#E8A200" to 0xFFB97F1E),
        "flame" to swap("#FF7A18" to 0xFFC8642B, "#FFB52E" to 0xFFE09038, "#FFE98A" to 0xFFF3D083),
    ),
    rarity = listOf(Color(0xFF9DB59F), Color(0xFF79B5AC), Color(0xFFB69AD0), Color(0xFFE9B85A)),
    frames = listOf(
        listOf(Color(0xFFD9D4C3), Color(0xFFA7A18D)),
        listOf(Color(0xFF9CC9C0), Color(0xFF2F7470)),
        listOf(Color(0xFFC3ACDA), Color(0xFF76579A)),
        listOf(Color(0xFFF6DB95), Color(0xFFD99A33), Color(0xFFEDC166)),
    ),
)

/**
 * The colours, by job. [main] is the thing to press and the thing picked; green means it went well, gold is
 * something earned, blue is gems, orange is the flame, red is a loss, purple is Epic.
 */
object C {
    /** The look in use. Set once, before anything is drawn. */
    var look: Look = Forest

    val bg get() = look.bg
    val surface get() = look.surface
    val bgSoft get() = look.bgSoft
    val line get() = look.line
    val lineDk get() = look.lineDk
    val ink get() = look.ink
    val sub get() = look.sub
    val faint get() = look.faint
    val idle get() = look.idle
    val main get() = look.main
    val mainDk get() = look.mainDk
    val onMain get() = look.onMain
    val mainTint get() = look.mainTint
    val green get() = look.green
    val greenDk get() = look.greenDk
    val greenTint get() = look.greenTint
    val blue get() = look.blue
    val blueDk get() = look.blueDk
    val blueTint get() = look.blueTint
    val gold get() = look.gold
    val goldDk get() = look.goldDk
    val goldTint get() = look.goldTint
    val red get() = look.red
    val redDk get() = look.redDk
    val redTint get() = look.redTint
    val purple get() = look.purple
    val purpleDk get() = look.purpleDk
    val purpleTint get() = look.purpleTint
    val orange get() = look.orange
    val orangeTint get() = look.orangeTint

    /** The dark screens: the room behind a reveal, a panel on it, a tile on that, and quiet text. */
    val night900 get() = look.night900
    val night get() = look.night
    val nightSoft get() = look.nightSoft
    val nightText get() = look.nightText

    val locked get() = look.locked
    val lockedDk get() = look.lockedDk
}

/** The only corner sizes: small things, buttons, cards, big panels. Bars and pills are fully round. */
object Corner {
    val tile get() = C.look.tile
    val button get() = C.look.button
    val card get() = C.look.card
    val sheet get() = C.look.sheet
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

fun Rarity.tint(): Color = C.look.rarity[ordinal]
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
            primary = C.main,
            onPrimary = C.onMain,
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
        // Centred lines are evened out, so that one word is never left under a long line.
        style = face(size, color, weight, spacing).let { if (align == TextAlign.Center) it.copy(lineBreak = LineBreak.Heading) else it },
    )
}

fun fmtMin(m: Double): String {
    val t = m.roundToInt().coerceAtLeast(0)
    return if (t >= 60) "${t / 60}h ${(t % 60).toString().padStart(2, '0')}m" else "${t}m"
}

fun fmtHours(h: Int): String = if (h >= 48) "${h / 24}d ${h % 24}h" else "${h}h"

fun levelOf(xp: Double): Int = (xp / 2500.0).toInt() + 1
