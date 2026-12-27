package com.screenless.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A counter as a white pill with its own colour picture, so it reads on the sky as well as on the page. */
@Composable
fun TopStat(icon: String, text: String, color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val m = if (onClick != null) modifier.bouncy(onClick) else modifier
    val shape = RoundedCornerShape(50)
    Row(
        m.padding(bottom = 2.dp).ledge(C.line, 2.dp, 24.dp).background(C.surface, shape).border(BorderStroke(2.dp, C.line), shape)
            .padding(start = 10.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, 24.dp)
        T(text, 17, color, FontWeight.Black)
    }
}

@Composable
fun StatTile(icon: String, value: String, label: String, modifier: Modifier = Modifier, accent: Color = C.ink) {
    Card(modifier, pad = 12.dp) {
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
    T(text, 22, C.ink, FontWeight.ExtraBold, modifier.padding(top = 8.dp, bottom = 2.dp))
}

/** A small white key holding one line glyph (back, close, show the password). */
@Composable
fun RoundGlyphButton(glyph: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = C.sub) {
    val shape = RoundedCornerShape(Corner.tile)
    Box(
        modifier.size(40.dp).bouncy(onClick).padding(bottom = 2.dp).ledge(C.line, 2.dp, Corner.tile)
            .background(C.surface, shape).border(BorderStroke(2.dp, C.line), shape),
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
    LaunchedEffect(message) {
        Feel.play("pop")
        Feel.buzz(Buzz.CLICK)
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .appear()
            .background(C.ink, RoundedCornerShape(Corner.card))
            .clickable { onDone() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(34.dp).background(C.gold, CircleShape), contentAlignment = Alignment.Center) {
            Glyph("check", 20.dp, Color.White, width = 3f)
        }
        T(message, 14, Color.White, FontWeight.Bold, Modifier.weight(1f))
    }
}

/** The open sheet's way out, so that the tabs beside the screen can dim with it. */
private object OpenSheet {
    var close by mutableStateOf<(() -> Unit)?>(null)
}

/** Lies over the tabs while a sheet is open, so the sheet sits on the whole app. A tap on it closes the sheet. */
@Composable
fun SheetShade(modifier: Modifier = Modifier) {
    AnimatedVisibility(OpenSheet.close != null, modifier, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
        Box(
            Modifier.fillMaxSize()
                // Runs on under the tabs, over the strip by the bottom edge of the phone.
                .drawBehind { drawRect(Color(0x99101820), size = Size(size.width, size.height + 120.dp.toPx())) }
                .pointerInput(Unit) { detectTapGestures { OpenSheet.close?.invoke() } },
        )
    }
}

/** A bottom sheet over a dimmed screen. */
@Composable
fun BottomSheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    if (visible) DisposableEffect(Unit) {
        val mine = { dismiss() }
        OpenSheet.close = mine
        onDispose { if (OpenSheet.close === mine) OpenSheet.close = null }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tallest = maxHeight * 0.9f
        AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
            val top = WindowInsets.statusBars.getTop(LocalDensity.current)
            Box(
                Modifier.fillMaxSize()
                    // Reaches up over the status bar, which would otherwise stay a bright band.
                    .drawBehind { drawRect(Color(0x99101820), Offset(0f, -top.toFloat()), Size(size.width, size.height + top)) }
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
                    .heightIn(max = tallest)
                    .background(C.bg, RoundedCornerShape(topStart = Corner.sheet, topEnd = Corner.sheet))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.width(96.dp).height(29.dp).pointerInput(Unit) { detectTapGestures { onDismiss() } }, contentAlignment = Alignment.Center) {
                    Box(Modifier.width(44.dp).height(5.dp).clip(CircleShape).background(C.line))
                }
                content()
            }
        }
    }
}

/** A burst of confetti. Change [trigger] to fire it again. */
@Composable
fun Confetti(trigger: Int, modifier: Modifier = Modifier, colors: List<Color> = listOf(C.green, C.gold, C.blue)) {
    if (trigger <= 0) return
    val prog = remember(trigger) { Animatable(0f) }
    val parts = remember(trigger) {
        val r = Random(trigger * 7919L)
        List(40) {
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
