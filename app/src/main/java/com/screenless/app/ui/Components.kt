package com.screenless.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Springy press feedback and a light haptic on touch-down. Used by every tappable thing. */
fun Modifier.bouncy(
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Boolean = true,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val view = LocalView.current
    val sc by animateFloatAsState(
        if (pressed && enabled) pressedScale else 1f,
        spring(dampingRatio = 0.5f, stiffness = 800f),
        label = "press",
    )
    LaunchedEffect(pressed) { if (pressed && haptic && enabled) Haptics.tap(view) }
    this
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

/** Slides and fades a block in, one after another. */
fun Modifier.appear(index: Int = 0, step: Long = 55L): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * step)
        a.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
    }
    this.graphicsLayer {
        alpha = a.value.coerceIn(0f, 1f)
        translationY = (1f - a.value) * 36f
    }
}

/** The chunky 3D button. Presses down into its own shadow. */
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
    padV: Dp = 15.dp,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val view = LocalView.current
    LaunchedEffect(pressed) { if (pressed && enabled) Haptics.tap(view) }
    val depth = 5.dp
    val dy by animateDpAsState(if (pressed && enabled) depth else 0.dp, spring(dampingRatio = 0.6f, stiffness = 900f), label = "dy")
    val shape = RoundedCornerShape(16.dp)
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
                T(text, size, if (enabled) textColor else C.faint, FontWeight.Black, align = TextAlign.Center, spacing = 0.4f)
            }
        }
    }
}

/** A white card with a hairline border and a thicker bottom edge. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    color: Color = C.surface,
    border: Color = C.line,
    edge: Color = C.lineDk,
    pad: Dp = 16.dp,
    radius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val m = if (onClick != null) modifier.bouncy(onClick, pressedScale = 0.98f) else modifier
    Box(m.fillMaxWidth().padding(bottom = 3.dp)) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(edge, shape))
        Column(
            Modifier.fillMaxWidth().background(color, shape).border(BorderStroke(2.dp, border), shape).padding(pad),
            content = content,
        )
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

/** Icon plus number, like the counters in a game's top bar. */
@Composable
fun TopStat(icon: String, text: String, color: Color, modifier: Modifier = Modifier, grey: Boolean = false, onClick: (() -> Unit)? = null) {
    val m = if (onClick != null) modifier.bouncy(onClick) else modifier
    Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, 28.dp, grey = grey)
        T(text, 17, if (grey) C.faint else color, FontWeight.Black)
    }
}

@Composable
fun StatTile(icon: String, value: String, label: String, modifier: Modifier = Modifier, accent: Color = C.ink) {
    Card(modifier, pad = 12.dp, radius = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, 30.dp)
            Column {
                T(value, 18, accent, FontWeight.Black)
                T(label, 12, C.sub)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    T(text, 20, C.ink, FontWeight.Black, modifier.padding(top = 8.dp, bottom = 2.dp))
}

/** A little round icon button (back, close, settings). */
@Composable
fun RoundGlyphButton(glyph: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = C.sub) {
    Box(
        modifier.size(40.dp).clip(CircleShape).background(C.bgSoft).bouncy(onClick),
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, 22.dp, tint) }
}

/** Slides in a short message, then dismisses itself. */
@Composable
fun ToastBanner(message: String?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    if (message == null) return
    LaunchedEffect(message) {
        delay(3_400L)
        onDone()
    }
    val view = LocalView.current
    LaunchedEffect(message) { Haptics.confirm(view) }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .appear()
            .background(C.ink, RoundedCornerShape(18.dp))
            .clickable { onDone() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(34.dp).background(C.green, CircleShape), contentAlignment = Alignment.Center) {
            Glyph("sparkle", 20.dp, Color.White, width = 2f)
        }
        T(message, 14, Color.White, FontWeight.Bold, Modifier.weight(1f))
    }
}

/** A bottom sheet over a dimmed screen. */
@Composable
fun BottomSheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
            Box(
                Modifier.fillMaxSize().background(Color(0x99101820))
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
        }
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it } + fadeIn(),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(C.bg, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.width(44.dp).height(5.dp).clip(CircleShape).background(C.line))
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}

/** A burst of confetti. Change [trigger] to fire it again. */
@Composable
fun Confetti(trigger: Int, modifier: Modifier = Modifier, colors: List<Color> = listOf(C.green, C.gold, C.blue, C.purple, C.red, C.orange)) {
    if (trigger <= 0) return
    val prog = remember(trigger) { Animatable(0f) }
    val parts = remember(trigger) {
        val r = Random(trigger * 7919L)
        List(90) {
            val a = r.nextFloat() * 2f * PI.toFloat()
            val sp = 0.35f + r.nextFloat() * 0.9f
            floatArrayOf(cos(a) * sp, sin(a) * sp - 0.55f, r.nextFloat() * 360f, (r.nextFloat() - 0.5f) * 720f, r.nextInt(colors.size).toFloat(), 6f + r.nextFloat() * 8f)
        }
    }
    LaunchedEffect(trigger) { prog.animateTo(1f, tween(1900, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val t = prog.value
        if (t >= 1f) return@Canvas
        val ox = size.width / 2f
        val oy = size.height * 0.42f
        for (p in parts) {
            val x = ox + p[0] * t * size.width * 0.9f
            val y = oy + (p[1] * t + 1.4f * t * t) * size.height * 0.75f
            val al = (1f - t * t).coerceIn(0f, 1f)
            val rot = p[2] + p[3] * t
            val col = colors[p[4].toInt()].copy(alpha = al)
            val s = p[5] * density / 2.4f
            rotate(rot, Offset(x, y)) {
                drawRoundRect(col, Offset(x - s, y - s * 0.55f), Size(s * 2f, s * 1.1f), CornerRadius(s * 0.25f))
            }
        }
    }
}

/** A number that counts up to its new value. */
@Composable
fun CountText(value: Int, size: Int, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Black, suffix: String = "") {
    val v by animateIntAsState(value, tween(800, easing = FastOutSlowInEasing), label = "count")
    T("$v$suffix", size, color, weight, modifier)
}
