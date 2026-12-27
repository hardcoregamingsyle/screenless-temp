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
    /** Words in the main colour on a light ground, the edge round a picked thing, and the edge of a danger key. */
    val mainInk: Color, val mainLine: Color, val redLine: Color,
    /** The drawn icons that change colour with the look: icon name, then its drawn colour to the one to use. */
    val recolor: Map<String, Map<String, Color>>,
    /** Common, Rare, Epic, Mythic: the colour that names each, and the two or three of its card frame. */
    val rarity: List<Color>, val frames: List<List<Color>>,
)

/**
 * White paper, one vivid leaf green for the thing to do, and a few clear colours taken as far as the drawings
 * go, each with one job. Whatever can be pressed stands on a solid edge of its own darker shade.
 */
val Forest = Look(
    bg = Color(0xFFFFFFFF), surface = Color(0xFFFFFFFF), bgSoft = Color(0xFFF0F5F9), line = Color(0xFFDCE4EA), lineDk = Color(0xFFC5D1DA),
    ink = Color(0xFF162936), sub = Color(0xFF546673), faint = Color(0xFF7D8E9A), idle = Color(0xFF93A1AB),
    main = Color(0xFF14A362), mainDk = Color(0xFF0D7E4A), onMain = Color(0xFFFFFFFF), mainTint = Color(0xFFDEF8E6),
    green = Color(0xFF14A362), greenDk = Color(0xFF0E663C), greenTint = Color(0xFFDEF8E6),
    blue = Color(0xFF257AF6), blueDk = Color(0xFF0A4FAF), blueTint = Color(0xFFE8F1FF),
    gold = Color(0xFFFBB115), goldDk = Color(0xFF8A5D00), goldTint = Color(0xFFFDEED7),
    red = Color(0xFFF31F50), redDk = Color(0xFFB30F35), redTint = Color(0xFFFFEBEB),
    purple = Color(0xFF9542F2), purpleDk = Color(0xFF6D13BD), purpleTint = Color(0xFFF2EDFF),
    orange = Color(0xFFF7720F), orangeTint = Color(0xFFFFECE2),
    night900 = Color(0xFF121640), night = Color(0xFF1F2456), nightSoft = Color(0xFF2D336C), nightText = Color(0xFFC8CDF5),
    locked = Color(0xFFE2E9EF), lockedDk = Color(0xFFC5D1DA),
    tile = 12.dp, button = 16.dp, card = 16.dp, sheet = 24.dp,
    mainInk = Color(0xFF0E663C), mainLine = Color(0xFFA3E6BC), redLine = Color(0xFFFFC2C4),
    recolor = emptyMap(),
    rarity = listOf(Color(0xFF93A1AB), Color(0xFF257AF6), Color(0xFF9542F2), Color(0xFFFBB115)),
    frames = listOf(
        listOf(Color(0xFFD3DCE3), Color(0xFFAEBBC5)),
        listOf(Color(0xFF7FB2FA), Color(0xFF257AF6)),
        listOf(Color(0xFFC193F8), Color(0xFF9542F2)),
        listOf(Color(0xFFFFE08A), Color(0xFFFBB115), Color(0xFFFFCB45)),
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
    val mainInk get() = look.mainInk
    val mainLine get() = look.mainLine
    val redLine get() = look.redLine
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
