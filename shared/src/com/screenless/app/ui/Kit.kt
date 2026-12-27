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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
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

private fun toneFace(t: Tone): Color = when (t) { Tone.MAIN -> C.main; Tone.SOFT -> C.surface; Tone.DANGER -> C.redTint; Tone.LIGHT -> Color.White }
private fun toneInk(t: Tone): Color = when (t) { Tone.MAIN -> C.onMain; Tone.SOFT -> C.mainInk; Tone.DANGER -> C.redDk; Tone.LIGHT -> C.mainInk }
private fun toneEdge(t: Tone): Color = when (t) { Tone.MAIN -> C.mainDk; Tone.SOFT -> C.line; Tone.DANGER -> C.redLine; Tone.LIGHT -> C.nightText }
private fun toneDepth(t: Tone): Dp = if (t == Tone.SOFT) 2.dp else 4.dp

/**
 * The solid edge under something that can be pressed: its own darker shade, no blur. Put it after a bottom
 * padding of [depth], so that the edge has room, and before the face's background.
 */
fun Modifier.ledge(color: Color, depth: Dp, radius: Dp): Modifier = drawBehind {
    drawRoundRect(color, Offset(0f, depth.toPx()), size, CornerRadius(radius.toPx()))
}

/**
 * A full button: a flat face on a solid edge, words as they are written. Pressed, the face goes down onto
 * the edge. [glyph] is a one-colour picture drawn before the words.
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
    icon: String? = null,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed && enabled) Feel.tap() }
    val depth = toneDepth(tone)
    val sinking by animateDpAsState(if (pressed && enabled) depth else 0.dp, tween(70), label = "sink")
    val sink = sinking.coerceIn(0.dp, depth)
    val shape = RoundedCornerShape(Corner.button)
    val face = if (enabled) toneFace(tone) else C.locked
    val ink = if (enabled) toneInk(tone) else C.faint
    val edge = if (enabled) toneEdge(tone) else C.lockedDk
    Box(
        modifier
            .padding(top = sink, bottom = depth - sink)
            .ledge(edge, depth - sink, Corner.button)
            .background(face, shape)
            .then(if (tone == Tone.SOFT && enabled) Modifier.border(BorderStroke(2.dp, edge), shape) else Modifier)
            .clip(shape)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = padV),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (glyph != null) Glyph(glyph, (size + 2).dp, ink, fill = true)
            if (icon != null) Icon(icon, (size + 6).dp, grey = !enabled)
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
    padV: Dp = 17.dp,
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
                val s = 1f + p.value * 0.02f
                scaleX = s; scaleY = s - p.value * 0.03f
            }
            .padding(top = if (down) 4.dp else 0.dp, bottom = if (down) 0.dp else 4.dp)
            .ledge(C.mainDk, if (down) 0.dp else 4.dp, Corner.button)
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
            .padding(horizontal = 18.dp, vertical = padV),
        contentAlignment = Alignment.Center,
    ) {
        T(if (down) holding else text, 18, if (p.value > 0.5f) onFill else C.onMain, FontWeight.ExtraBold, align = TextAlign.Center)
    }
}

/**
 * A panel with a clear 2dp line round it. Give it [onClick] and it stands on an edge like every other thing
 * you can press, so that nothing looks pressable unless it is. Tints are laid over the paper, never see-through.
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
    val press = if (onClick == null) modifier else modifier.bouncy(onClick, pressedScale = 0.98f)
    val edged = if (onClick == null) Modifier else Modifier.padding(bottom = 2.dp).ledge(line, 2.dp, radius)
    Column(press.fillMaxWidth().then(edged).background(face, shape).border(BorderStroke(2.dp, line), shape).padding(pad), content = content)
}

/** A quiet second choice: words only, with room around them to hit. */
@Composable
fun Quiet(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.sub) {
    Box(modifier.heightIn(min = 48.dp).bouncy(onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        T(text, 14, color, FontWeight.ExtraBold, align = TextAlign.Center)
    }
}

/**
 * One of a few to pick from, the same everywhere: a white key on an edge, and the picked one tinted and ringed
 * in the main colour, never a dark block. With [toggle] it is one of many switches that can all be on, and
 * each that is on carries a tick.
 */
@Composable
fun Choice(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: String? = null, toggle: Boolean = false) {
    val shape = RoundedCornerShape(Corner.button)
    val face by animateColorAsState(if (on) C.mainTint else C.surface, label = "face")
    val line by animateColorAsState(if (on) C.main else C.line, label = "line")
    val ink by animateColorAsState(if (on) C.mainInk else C.sub, label = "ink")
    Row(
        modifier.bouncy(onClick).padding(bottom = 2.dp).ledge(line, 2.dp, Corner.button).background(face, shape)
            .border(BorderStroke(2.dp, line), shape).heightIn(min = 46.dp).padding(horizontal = 12.dp, vertical = 10.dp),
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

/** A small colour picture in a soft rounded square. */
@Composable
fun Badge(icon: String, size: Dp = 40.dp, faded: Boolean = false) {
    Box(Modifier.size(size).background(C.bgSoft, RoundedCornerShape(Corner.tile)), contentAlignment = Alignment.Center) {
        if (Art.icon(icon).isNotEmpty()) Icon(icon, size * 0.68f, grey = faded, alpha = if (faded) 0.6f else 1f)
        else Glyph("mapMono", size * 0.55f, if (faded) C.idle else C.main, width = 2.2f)
    }
}

/** The line between list lines. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(2.dp).background(C.bgSoft))
}

/** A small "?" key that opens the rules, so that screens do not have to carry them. */
@Composable
fun InfoDot(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.faint) {
    val shape = RoundedCornerShape(Corner.tile)
    val paper = color == C.faint
    Box(modifier.size(44.dp).bouncy(onClick).semantics { contentDescription = "How this works" }, contentAlignment = Alignment.CenterEnd) {
        val key = if (paper) {
            Modifier.padding(bottom = 2.dp).ledge(C.line, 2.dp, Corner.tile).background(C.surface, shape).border(BorderStroke(2.dp, C.line), shape)
        } else {
            Modifier.border(BorderStroke(2.dp, color), shape)
        }
        Box(key.size(30.dp), contentAlignment = Alignment.Center) {
            T("?", 15, color, FontWeight.Black)
        }
    }
}

/** A progress bar: a thick round fill with a stripe of light along it. */
@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 14.dp, track: Color = C.locked) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (p > 0.001f) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceAtLeast(height.value / 400f + 0.02f)).clip(CircleShape).background(color)) {
                if (height >= 10.dp) {
                    Box(
                        Modifier.padding(start = height / 2, end = height / 2, top = height * 0.2f).fillMaxWidth().height(height * 0.22f)
                            .background(Color.White.copy(alpha = 0.38f), CircleShape),
                    )
                }
            }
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
