package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.offset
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

/** The one solid button: the thing to do on a screen. It presses down into its own edge. */
@Composable
fun Chunky(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = C.green,
    dark: Color = C.greenDk,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    size: Int = 16,
    icon: String? = null,
    padV: Dp = 14.dp,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed && enabled) Feel.tap() }
    val depth = DEPTH
    val dy by animateDpAsState(if (pressed && enabled) depth else 0.dp, spring(dampingRatio = 0.6f, stiffness = 900f), label = "dy")
    val shape = RoundedCornerShape(Corner.card)
    val face = if (enabled) color else C.locked
    val edge = if (enabled) dark else C.lockedDk
    Box(modifier.padding(bottom = depth), propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().offset(y = depth).background(edge, shape))
        Box(
            Modifier
                .offset(y = dy)
                .background(face, shape)
                .clip(shape)
                .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = padV),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(icon, (size + 8).dp)
                T(text.uppercase(), size, if (enabled) textColor else C.faint, FontWeight.ExtraBold, align = TextAlign.Center, spacing = 0.6f)
            }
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
    color: Color = C.green,
    dark: Color = C.greenDk,
    fill: Color = C.gold,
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
    val shape = RoundedCornerShape(Corner.card)
    Box(
        modifier
            .graphicsLayer {
                val s = 1f + p.value * 0.03f
                scaleX = s; scaleY = s - p.value * 0.05f
            }
            .padding(bottom = DEPTH)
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
            },
        propagateMinConstraints = true,
    ) {
        Box(Modifier.matchParentSize().offset(y = DEPTH).background(dark, shape))
        Box(
            Modifier.clip(shape).background(color)
                .drawBehind { drawRect(fill, size = Size(size.width * p.value, size.height)) }
                .padding(horizontal = 18.dp, vertical = 17.dp),
            contentAlignment = Alignment.Center,
        ) {
            T((if (down) holding else text).uppercase(), 18, if (p.value > 0.5f) C.ink else Color.White, FontWeight.ExtraBold, align = TextAlign.Center, spacing = 0.6f)
        }
    }
}

/** How far a thing you can press stands off the page. Nothing else has an edge. */
val DEPTH = 4.dp

/**
 * A bordered box. Give it [onClick] and it stands up off the page and presses down; without one it lies
 * flat, so that nothing looks like a button unless it is one. Tints are laid over white, never see-through.
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    color: Color = C.surface,
    border: Color = C.line,
    edge: Color = C.lineDk,
    pad: Dp = 16.dp,
    radius: Dp = Corner.card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val face = color.compositeOver(Color.White)
    val line = border.compositeOver(face)
    val body = @Composable { m: Modifier ->
        Column(m.fillMaxWidth().background(face, shape).border(BorderStroke(2.dp, line), shape).padding(pad), content = content)
    }
    if (onClick == null) {
        body(modifier)
    } else {
        Box(modifier.bouncy(onClick, pressedScale = 0.98f).fillMaxWidth().padding(bottom = DEPTH)) {
            Box(Modifier.matchParentSize().offset(y = DEPTH).background(edge.compositeOver(Color.White), shape))
            body(Modifier)
        }
    }
}

/** A quiet second choice: words only, with room around them to hit. */
@Composable
fun Quiet(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.sub) {
    Box(modifier.heightIn(min = 48.dp).bouncy(onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        T(text.uppercase(), 14, color, FontWeight.ExtraBold, align = TextAlign.Center, spacing = 0.6f)
    }
}

/** One of a few to pick from. The picked one is green, the same everywhere. */
@Composable
fun Choice(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: String? = null) {
    val shape = RoundedCornerShape(Corner.tile)
    val face = if (on) C.greenTint else C.surface
    val line = if (on) C.green else C.line
    Box(modifier.bouncy(onClick).padding(bottom = DEPTH), propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().offset(y = DEPTH).background(line, shape))
        Row(
            Modifier.background(face, shape).border(BorderStroke(2.dp, line), shape).heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            if (icon != null) Icon(icon, 20.dp)
            T(text, 14, if (on) C.greenDk else C.sub, FontWeight.ExtraBold, maxLines = 1)
        }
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
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, 32.dp)
        Column(Modifier.weight(1f)) {
            T(title, 16, C.ink, FontWeight.ExtraBold)
            if (note != null) T(note, 14, C.sub)
        }
        trailing()
    }
}

/** The hairline between list lines. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(2.dp).background(C.line))
}

/** A small "?" that opens the rules, so that screens do not have to carry them. */
@Composable
fun InfoDot(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.faint) {
    Box(modifier.size(44.dp).bouncy(onClick).semantics { contentDescription = "How this works" }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(26.dp).border(BorderStroke(2.dp, color), CircleShape), contentAlignment = Alignment.Center) {
            T("?", 14, color, FontWeight.ExtraBold)
        }
    }
}

/** A progress bar with a soft highlight, like a filled tube. */
@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 16.dp, track: Color = C.line) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (p > 0.001f) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(p.coerceAtLeast(height.value / 400f + 0.02f)).clip(CircleShape).background(color),
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = height / 5, start = height / 2.2f, end = height / 2.2f)
                        .fillMaxWidth()
                        .height(height / 4)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.3f)),
                )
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
