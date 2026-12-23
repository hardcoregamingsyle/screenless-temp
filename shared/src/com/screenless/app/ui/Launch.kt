package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val DUST = Random(9).let { r -> List(60) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat() * 1.4f, r.nextFloat() * 6f) } }

/**
 * Moss sets off. He crouches, leaps and turns into a star, the world goes dark, and all that is left is one
 * instruction. The payoff only comes from pressing the power button, so there is nothing here to look at.
 */
@Composable
fun LaunchScreen(hour: Float, line: String, sub: String, hat: String, onArmed: () -> Unit, onCancel: () -> Unit) {
    val fx = remember { Fx(3) }
    val clock = rememberClock()
    val squat = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }
    val dark = remember { Animatable(0f) }
    var out by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    val sky = skyAt(hour)

    LaunchedEffect(Unit) {
        Feel.play("moss", rate = 1.1f)
        squat.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        pause(110)
        Feel.play("launch")
        Feel.buzz(Buzz.LAUNCH)
        fx.shake(2.6f)
        fx.ring(50f, fx.height * 0.72f, 46f, Color.White)
        fx.burst(44, 50f, fx.height * 0.76f, listOf(Color(0xFF7DE08A), Color(0xFFB9F27C), Color.White), Bit.LEAF, speed = 110f, size = 2.1f, up = 10f)
        squat.animateTo(-0.7f, tween(90))
        fly.animateTo(1f, tween(820, easing = FastOutLinearInEasing))
        out = true
        Feel.play("tick", rate = 1.7f)
        fx.burst(26, 66f, fx.height * 0.16f, listOf(Color.White, C.gold), Bit.STAR, speed = 46f, size = 1.4f, life = 0.9f, gravity = 0f)
        fx.ring(66f, fx.height * 0.16f, 18f, C.gold)
        dark.animateTo(1f, tween(650))
        onArmed()
        waiting = true
        pause(14_000)
        waiting = false
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = dark.value
            drawRect(Brush.verticalGradient(listOf(lerp(sky.top, Color(0xFF05060F), d), lerp(sky.low, Color(0xFF090B1C), d))))
            for (s in DUST) {
                val a = d * (0.25f + 0.35f * sin(clock.value * 1.3f + s[3]).coerceAtLeast(0f))
                drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 1f)), s[2] * density * 0.7f, Offset(s[0] * size.width, s[1] * size.height * 0.8f))
            }
            if (out) {
                // Moss, very far away.
                val o = Offset(size.width * 0.66f, size.height * 0.16f)
                val g = 0.7f + 0.3f * sin(clock.value * 3f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE27A).copy(alpha = 0.55f * g), Color(0x00FFE27A)), o, 34f * density), 34f * density, o)
                drawCircle(Color.White, 2.6f * density, o)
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
                        val f = fly.value
                        val q = squat.value
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.9f)
                        val s = 1f - f * 0.94f
                        scaleX = s * (1f + q * 0.14f)
                        scaleY = s * (1f - q * 0.2f)
                        translationX = f * w.toPx() * 0.16f
                        translationY = -f * h.toPx() * 0.55f - sin(f * PI.toFloat()) * h.toPx() * 0.04f
                        rotationZ = f * 540f
                    },
                    hat = hat, wave = false,
                )
            }
            FxLayer(fx)
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 30.dp).graphicsLayer { alpha = dark.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            T(line, 30, Color.White, FontWeight.Black, align = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            T(if (waiting || !out) sub else "He can't start until the screen is off.", 16, Color(0xFFB9C2E8), FontWeight.Bold, align = TextAlign.Center)
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp).graphicsLayer { alpha = dark.value * 0.8f }) {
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
