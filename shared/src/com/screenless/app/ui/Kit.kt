package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext

/** Springy press feedback with a light tap you can feel. Used by every tappable thing. */
fun Modifier.bouncy(
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Boolean = true,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(
        if (pressed && enabled) pressedScale else 1f,
        spring(dampingRatio = 0.42f, stiffness = 800f),
        label = "press",
    )
    LaunchedEffect(pressed) { if (pressed && haptic && enabled) Feel.tap() }
    this
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

/** Slides and fades a block in, one after another. */
fun Modifier.appear(index: Int = 0, step: Long = 55L): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pause((index * step).toInt())
        a.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 260f))
    }
    this.graphicsLayer {
        alpha = a.value.coerceIn(0f, 1f)
        translationY = (1f - a.value) * 44f
    }
}

/** What a button is for. Each tone has one look everywhere. */
enum class Tone {
    /** The thing to do on this screen. One to a screen. */
    MAIN,

    /** A real second choice. */
    SOFT,

    /** Takes something away. */
    DANGER,

    /** The thing to do on one of the dark screens. */
    LIGHT,
}

private fun toneFace(t: Tone): Color = when (t) { Tone.MAIN -> C.main; Tone.SOFT -> C.bgSoft; Tone.DANGER -> C.redTint; Tone.LIGHT -> C.onMain }
private fun toneInk(t: Tone): Color = when (t) { Tone.MAIN -> C.onMain; Tone.SOFT -> C.main; Tone.DANGER -> C.redDk; Tone.LIGHT -> C.main }

/** The soft shadow under the main button, in its own colour, so it sits on the page and not on a grey smear. */
private fun Modifier.lift(height: Dp, shape: Shape, color: Color): Modifier =
    shadow(height, shape, clip = false, ambientColor = color.copy(alpha = 0.6f), spotColor = color)

/**
 * A full button: flat, rounded, words as they are written. It gives a little under the finger.
 * [glyph] is a one-colour picture drawn before the words.
 */
@Composable
fun Solid(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.MAIN,
    enabled: Boolean = true,
    size: Int = 18,
    glyph: String? = null,
    padV: Dp = 16.dp,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed && enabled) Feel.tap() }
    val down = pressed && enabled
    val scale by animateFloatAsState(if (down) 0.97f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "give")
    val rise by animateDpAsState(if (!enabled || tone != Tone.MAIN) 0.dp else if (down) 2.dp else 8.dp, label = "rise")
    val shape = RoundedCornerShape(Corner.button)
    val face = if (enabled) toneFace(tone) else C.locked
    val ink = if (enabled) toneInk(tone) else C.faint
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .lift(rise, shape, C.main)
            .background(face, shape)
            .clip(shape)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = padV),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (glyph != null) Glyph(glyph, (size + 2).dp, ink, fill = true)
            T(text, size, ink, FontWeight.ExtraBold, align = TextAlign.Center)
        }
    }
}

/**
 * Hold it down and it fills, hums higher and ticks faster, then goes off. Let go early and nothing happens.
 */
@Composable
fun HoldButton(
    text: String,
    holding: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    ms: Int = 950,
    onProgress: (Float) -> Unit = {},
) {
    val p = remember { Animatable(0f) }
    var down by remember { mutableStateOf(false) }
    var fired by remember { mutableStateOf(false) }
    val done by rememberUpdatedState(onDone)
    val progress by rememberUpdatedState(onProgress)
    LaunchedEffect(down) {
        if (down) {
            fired = false
            val hum = Feel.play("charge", volume = 0.8f)
            try {
                withContext(RealTime) {
                    p.animateTo(1f, tween(((1f - p.value) * ms).toInt().coerceAtLeast(1), easing = LinearEasing)) { progress(value) }
                }
                fired = true
                done()
            } finally {
                if (!fired) Feel.stop(hum)
            }
            p.snapTo(0f)
            progress(0f)
        } else {
            p.animateTo(0f, tween(180)) { progress(value) }
        }
    }
    LaunchedEffect(down) {
        while (down && !fired) {
            Feel.buzz(Buzz.TICK, 0.25f + p.value * 0.75f)
            pause((150 - 95 * p.value).toInt())
        }
    }
    val shape = RoundedCornerShape(Corner.button)
    val fill = C.gold
    val onFill = C.ink
    Box(
        modifier
            .graphicsLayer {
                val s = 1f + p.value * 0.03f
                scaleX = s; scaleY = s - p.value * 0.05f
            }
            .lift(if (down) 2.dp else 8.dp, shape, C.main)
            .clip(shape)
            .background(C.main)
            .drawBehind { drawRect(fill, size = Size(size.width * p.value, size.height)) }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                // Screen readers cannot hold, so a normal activation counts.
                onClick { done(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    fired = false
                    down = true
                    tryAwaitRelease()
                    down = false
                })
            }
            .padding(horizontal = 18.dp, vertical = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        T(if (down) holding else text, 18, if (p.value > 0.5f) onFill else C.onMain, FontWeight.ExtraBold, align = TextAlign.Center)
    }
}

/**
 * A panel: a hairline round a warm white. Give it [onClick] and it is lifted a little off the page, so that
 * nothing looks pressable unless it is. Tints are laid over the paper, never see-through.
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    color: Color = C.surface,
    border: Color = C.line,
    pad: Dp = 16.dp,
    radius: Dp = Corner.card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val face = color.compositeOver(C.bg)
    val line = border.compositeOver(face)
    val press = if (onClick == null) modifier else modifier.bouncy(onClick, pressedScale = 0.98f).lift(3.dp, shape, C.lineDk)
    Column(press.fillMaxWidth().background(face, shape).border(BorderStroke(1.5.dp, line), shape).padding(pad), content = content)
}

/** A quiet second choice: words only, with room around them to hit. */
@Composable
fun Quiet(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.sub) {
    Box(modifier.heightIn(min = 48.dp).bouncy(onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        T(text, 14, color, FontWeight.ExtraBold, align = TextAlign.Center)
    }
}

/**
 * One of a few to pick from. The picked one is filled with the main colour, the same everywhere. With
 * [toggle] it is one of many switches that can all be on, so "on" is a tint and a tick, not a solid block.
 */
@Composable
fun Choice(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: String? = null, toggle: Boolean = false) {
    val shape = RoundedCornerShape(Corner.tile)
    val face by animateColorAsState(if (!on) C.bgSoft else if (toggle) C.mainTint else C.main, label = "face")
    val ink by animateColorAsState(if (!on) C.sub else if (toggle) C.main else C.onMain, label = "ink")
    Row(
        modifier.bouncy(onClick).background(face, shape).heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, 20.dp)
        if (toggle && on) Glyph("check", 16.dp, ink, width = 3f)
        T(text, 14, ink, FontWeight.ExtraBold, maxLines = 1)
    }
}

/** One line of a list: picture, name, a short note under it, and whatever goes at the end. No box. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    icon: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val m = if (onClick != null) modifier.bouncy(onClick, pressedScale = 0.98f) else modifier
    Row(
        m.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Badge(icon)
        Column(Modifier.weight(1f)) {
            T(title, 16, C.ink, FontWeight.ExtraBold)
            if (note != null) T(note, 14, C.sub)
        }
        trailing()
    }
}

/** The line drawing that stands for each small picture in the app's own furniture. */
private val MONO = mapOf(
    "star" to "starMono", "chest" to "chestMono", "trophy" to "tabLeague", "lock" to "lock", "shield" to "tabApps",
    "flame" to "flameMono", "moon" to "moonMono", "shieldWarn" to "warnMono", "gem" to "gemMono", "bolt" to "boltMono",
    "pack" to "tabCards", "navCards" to "tabCards", "map" to "mapMono",
)

/** A small picture in a soft round. Pictures with no line drawing are shown as they are. */
@Composable
fun Badge(icon: String, size: Dp = 40.dp, faded: Boolean = false) {
    val mono = MONO[icon]
    Box(Modifier.size(size).background(C.bgSoft, CircleShape), contentAlignment = Alignment.Center) {
        if (mono != null) Glyph(mono, size * 0.55f, if (faded) C.idle else C.main, width = 1.9f)
        else Icon(icon, size * 0.7f, grey = faded)
    }
}

/** The hairline between list lines. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(C.line))
}

/** A small "?" that opens the rules, so that screens do not have to carry them. */
@Composable
fun InfoDot(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.faint) {
    Box(modifier.size(44.dp).bouncy(onClick).semantics { contentDescription = "How this works" }, contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.size(24.dp).border(BorderStroke(1.5.dp, color), CircleShape), contentAlignment = Alignment.Center) {
            T("?", 14, color, FontWeight.ExtraBold)
        }
    }
}

/** A progress bar: a flat fill in a flat track. */
@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp, track: Color = C.line) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (p > 0.001f) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceAtLeast(height.value / 400f + 0.02f)).clip(CircleShape).background(color))
        }
    }
}

@Composable
fun Pill(text: String, color: Color, textColor: Color = Color.White, modifier: Modifier = Modifier, size: Int = 12) {
    Box(
        modifier.background(color, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        T(text, size, textColor, FontWeight.ExtraBold)
    }
}

/** A number that rolls up to its new value, with a soft tick for each step you can see. */
@Composable
fun CountText(value: Int, size: Int, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Black, suffix: String = "", ms: Int = 800) {
    val v by animateIntAsState(value, tween(ms, easing = FastOutSlowInEasing), label = "count")
    T("$v$suffix", size, color, weight, modifier)
}
