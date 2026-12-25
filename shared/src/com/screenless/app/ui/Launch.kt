package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val DUST = Random(9).let { r -> List(60) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat() * 1.4f, r.nextFloat() * 6f) } }

/** Where today's trips hang in the sky, as shares of the screen. Joined up they make a sprout, like Moss's. */
private val SPROUT = listOf(
    Offset(0.50f, 0.31f), Offset(0.49f, 0.22f), Offset(0.34f, 0.19f), Offset(0.22f, 0.10f),
    Offset(0.62f, 0.16f), Offset(0.77f, 0.14f), Offset(0.68f, 0.24f),
)

/** Which star each one is joined to. */
private val JOINED = intArrayOf(0, 0, 1, 2, 1, 4, 1)

private val STREAKS = Random(4).let { r -> List(22) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 0.9f) } }

private fun ease(p: Float): Float = p.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/**
 * Moss sets off. He gathers himself, tears up through the clouds and out of the sky, and becomes a star next to
 * the ones from earlier today. Then it is dark and all that is left is one instruction. The payoff only comes
 * from pressing the power button, so there is nothing here to look at.
 *
 * [inset] keeps the way back clear of the system's own bars.
 * [stars] is how many trips there have already been today. With less motion he fades into his star instead.
 */
@Composable
fun LaunchScreen(hour: Float, line: String, sub: String, hat: String, onArmed: () -> Unit, onCancel: () -> Unit, stars: Int = 0, inset: Modifier = Modifier) {
    val fx = remember { Fx(3) }
    val clock = rememberClock()
    val squat = remember { Animatable(0f) }
    val climb = remember { Animatable(0f) }
    val dark = remember { Animatable(0f) }
    var out by remember { mutableStateOf(false) }
    var late by remember { mutableStateOf(false) }
    val sky = skyAt(hour)
    val mine = stars.coerceIn(0, SPROUT.lastIndex)
    val goal = SPROUT[mine]

    LaunchedEffect(Unit) {
        Feel.play("moss", rate = 1.1f)
        fx.gather(40, 50f, fx.height * 0.7f, 46f, listOf(Color(0xFF7DE08A), Color(0xFFB9F27C), C.gold, Color.White), Bit.LEAF, 0.42f, 1.8f)
        squat.animateTo(1f, tween(330, easing = FastOutSlowInEasing))
        pause(120)
        Feel.play("launch")
        Feel.play("whoosh", volume = 0.9f)
        Feel.buzz(Buzz.LAUNCH)
        fx.shake(3.4f)
        fx.ring(50f, fx.height * 0.76f, 60f, Color.White, 0.6f)
        fx.burst(50, 50f, fx.height * 0.78f, listOf(Color(0xFF7DE08A), Color(0xFFB9F27C), Color.White), Bit.LEAF, speed = 120f, size = 2.2f, up = 10f)
        launch(RealTime) { squat.animateTo(-0.7f, tween(110)) }
        val up = launch(RealTime) { climb.animateTo(1f, tween(if (Feel.calm) 1000 else 1650, easing = LinearEasing)) }
        while (up.isActive && climb.value < 0.76f) {
            fx.burst(2, 50f, fx.height * 0.56f, listOf(Color(0xFF7DE08A), Color(0xFFB9F27C), C.gold), Bit.LEAF, speed = 24f, size = 1.5f, life = 0.7f, up = -60f, gravity = 150f)
            pause(45)
        }
        up.join()
        out = true
        Feel.play("gem", rate = Feel.step(mine + 2))
        Feel.buzz(Buzz.CLICK)
        fx.burst(30, goal.x * 100f, fx.height * goal.y, listOf(Color.White, C.gold), Bit.STAR, speed = 50f, size = 1.5f, life = 0.9f, gravity = 0f)
        fx.ring(goal.x * 100f, fx.height * goal.y, 20f, C.gold)
        dark.animateTo(1f, tween(520))
        onArmed()
        pause(14_000)
        late = true
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = dark.value
            val c = climb.value
            val t = clock.value
            val high = ease((c - 0.15f) / 0.6f)
            val w = size.width
            val h = size.height
            fun up(low: Color, space: Color, night: Color) = lerp(lerp(low, space, high), night, d)
            drawRect(Brush.verticalGradient(listOf(up(sky.top, Color(0xFF0C1036), Color(0xFF05060F)), up(sky.low, Color(0xFF2B2F80), Color(0xFF090B1C)))))
            for (s in DUST) {
                val a = maxOf(high * 0.9f, sky.dark * 0.5f) * (0.35f + 0.45f * sin(t * 1.3f + s[3]).coerceAtLeast(0f)) * (1f - d * 0.35f)
                // The far stars drift down a little, so the climb still reads up here.
                val y = (s[1] + c * 0.25f) % 1f
                drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 1f)), s[2] * density * 0.8f, Offset(s[0] * w, y * h * 0.85f))
            }
            val still = Feel.calm
            if (c < 0.6f || (still && c < 1f)) {
                // The ground drops away.
                val drop = if (still) 0f else ease(c / 0.45f) * h * 1.1f
                val seen = if (still) 1f - c else 1f
                val dim = if (still) sky.dark * 0.55f + (1f - sky.dark * 0.55f) * c else sky.dark * 0.55f
                drawOval(lerp(Color(0xFF8ED6A0), Color(0xFF1A2456), dim), Offset(-w * 0.5f, h * 0.68f + drop * 0.7f), Size(w * 1.5f, h * 0.6f), seen)
                drawOval(lerp(Color(0xFF6CC384), Color(0xFF1A2456), dim), Offset(w * 0.15f, h * 0.71f + drop * 0.85f), Size(w * 1.4f, h * 0.6f), seen)
                drawOval(lerp(Color(0xFF4FAE6B), Color(0xFF1A2456), dim), Offset(-w * 0.3f, h * 0.75f + drop), Size(w * 1.6f, h * 0.7f), seen)
            }
            if (!still && c > 0f && c < 0.8f) {
                for (i in 0 until 9) {
                    val y = (-0.12f - i * 0.17f + ease(c / 0.85f) * 2.6f) * h
                    if (y < -0.15f * h || y > 1.15f * h) continue
                    val x = (0.12f + (i * 0.37f) % 0.86f) * w
                    val s = w * (0.13f + (i % 3) * 0.05f)
                    val white = Color.White.copy(alpha = (0.85f - sky.dark * 0.5f) * (1f - high * 0.6f))
                    drawOval(white, Offset(x - s, y - s * 0.22f), Size(s * 2f, s * 0.55f))
                    drawCircle(white, s * 0.42f, Offset(x - s * 0.25f, y - s * 0.2f))
                    drawCircle(white, s * 0.32f, Offset(x + s * 0.35f, y - s * 0.12f))
                }
            }
            val rush = if (still) 0f else sin((c / 0.92f).coerceIn(0f, 1f) * PI.toFloat())
            if (rush > 0.02f) for (s in STREAKS) {
                val y = ((s[1] + t * 2.6f * s[2]) % 1.2f - 0.1f) * h
                drawLine(Color.White.copy(alpha = 0.34f * rush), Offset(s[0] * w, y), Offset(s[0] * w, y + h * 0.13f * s[2] * rush), 2.2f * density, StrokeCap.Round)
            }
            // Today's stars, joined up once Moss has taken his place.
            val lit = if (out) mine else mine - 1
            val seen = maxOf(high, d)
            for (i in 0..lit) {
                val o = Offset(SPROUT[i].x * w, SPROUT[i].y * h)
                val from = SPROUT[JOINED[i]]
                val line = if (i == mine) d else seen
                if (i > 0) drawLine(Color(0xFFB9F27C).copy(alpha = 0.45f * line), Offset(from.x * w, from.y * h), o, 1.6f * density, StrokeCap.Round)
                val g = 0.7f + 0.3f * sin(t * 3f + i)
                val r = (if (i == mine) 34f else 20f) * density
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE27A).copy(alpha = 0.55f * g * seen), Color(0x00FFE27A)), o, r), r, o)
                drawCircle(Color.White.copy(alpha = seen), (if (i == mine) 3f else 2.2f) * density, o)
            }
        }
        BoxWithConstraints(fx.shaken(Modifier.fillMaxSize())) {
            val w = maxWidth
            val h = maxHeight
            val m = if (w < h) w * 0.5f else h * 0.4f
            if (!out) {
                Moss(
                    Mood.HYPE, m,
                    Modifier.offset(x = (w - m) / 2, y = h * 0.72f - m * 1.1f).graphicsLayer {
                        val c = climb.value
                        val q = squat.value
                        val rise = 1f - (1f - (c / 0.2f).coerceIn(0f, 1f)).let { it * it * it }
                        val away = ((c - 0.76f) / 0.24f).coerceIn(0f, 1f).let { it * it }
                        transformOrigin = TransformOrigin(0.5f, 0.9f)
                        if (Feel.calm) {
                            alpha = 1f - c
                            return@graphicsLayer
                        }
                        val s = 1f - away * 0.95f
                        scaleX = s * (1f + q * 0.14f)
                        scaleY = s * (1f - q * 0.2f)
                        // First to the middle, where he hangs while the world rushes past, then off to his star.
                        translationX = away * w.toPx() * (goal.x - 0.5f)
                        translationY = -(rise * 0.17f * (1f - away) + away * (0.70f - goal.y)) * h.toPx() + sin(clock.value * 9f) * rise * (1f - away) * 4f * density
                    }.graphicsLayer {
                        // He spins around his middle. Around his feet, like the squash, he would swing wide of his star.
                        if (Feel.calm) return@graphicsLayer
                        val c = climb.value
                        val away = ((c - 0.76f) / 0.24f).coerceIn(0f, 1f).let { it * it }
                        rotationZ = away * 720f + sin(clock.value * 13f) * (c / 0.2f).coerceIn(0f, 1f) * (1f - away) * 4f
                    },
                    hat = hat, wave = false,
                )
            }
            FxLayer(fx)
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 30.dp).padding(top = 40.dp).graphicsLayer { alpha = dark.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            T(line, 30, Color.White, FontWeight.Black, align = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            T(if (!late) sub else "He can't start until the screen is off.", 16, Color(0xFFB9C2E8), FontWeight.Bold, align = TextAlign.Center)
            if (stars in 1 until SPROUT.size) {
                Spacer(Modifier.height(10.dp))
                T("Star ${stars + 1} of ${SPROUT.size} in today's sprout", 14, Color(0xFFFFE27A), FontWeight.ExtraBold, align = TextAlign.Center)
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).then(inset).padding(bottom = 24.dp).graphicsLayer { alpha = dark.value * 0.8f }) {
            T("Call him back", 14, Color(0xFF7E88B8), FontWeight.ExtraBold, Modifier.bouncy(onCancel).padding(14.dp))
        }
    }
}

/** A quick springy jump, for when Moss is poked. */
suspend fun hop(a: Animatable<Float, AnimationVector1D>) {
    a.snapTo(0f)
    a.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
    a.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 420f))
}
