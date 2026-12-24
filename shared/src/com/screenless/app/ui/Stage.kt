package com.screenless.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The dark room the big reveals happen in. Colour only reads as light when what is around it is dark. */
val STAGE_TOP = Color(0xFF0B0D26)
val STAGE_LOW = Color(0xFF1E1B4B)

/** Beams of light turning slowly behind something special. [y] is how far down the middle sits; [power] 0..1 its strength. */
@Composable
fun Rays(
    color: Color,
    clock: State<Float>,
    modifier: Modifier = Modifier.fillMaxSize(),
    beams: Int = 12,
    y: Float = 0.5f,
    power: () -> Float = { 1f },
) {
    val fan = remember { Path() }
    Canvas(modifier) {
        val k = power().coerceIn(0f, 1.4f)
        if (k <= 0.01f || size.minDimension <= 0f) return@Canvas
        val t = clock.value
        val o = Offset(size.width / 2f, size.height * y)
        val r = size.maxDimension * 0.72f
        val glow = size.minDimension * 0.62f
        fan.reset()
        for (i in 0 until beams) {
            val a = t * 0.2f + i * 2f * PI.toFloat() / beams
            val w = PI.toFloat() / beams * (0.42f + 0.18f * sin(i * 2.4f + t * 0.9f))
            fan.moveTo(o.x, o.y)
            fan.lineTo(o.x + cos(a - w) * r, o.y + sin(a - w) * r)
            fan.lineTo(o.x + cos(a + w) * r, o.y + sin(a + w) * r)
            fan.close()
        }
        drawPath(fan, Brush.radialGradient(listOf(color.copy(alpha = (0.42f * k).coerceAtMost(0.7f)), color.copy(alpha = 0f)), o, r))
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = (0.55f * k).coerceAtMost(0.8f)), color.copy(alpha = 0f)), o, glow), glow, o)
    }
}

/** Streaks racing in from the edges toward [at] (shares of the size), for the moment before a big hit. */
@Composable
fun SpeedLines(at: Offset, clock: State<Float>, color: Color = Color.White, modifier: Modifier = Modifier.fillMaxSize(), strength: () -> Float) {
    val streaks = remember { Path() }
    Canvas(modifier) {
        val k = strength().coerceIn(0f, 1f)
        if (k <= 0.01f) return@Canvas
        val o = Offset(size.width * at.x, size.height * at.y)
        val far = hypot(size.width, size.height)
        // Each streak slides in and out where it is. New places every few frames would flicker.
        val t = if (Feel.calm) 0f else clock.value
        streaks.reset()
        for (i in 0 until 30) {
            val rnd = abs(sin(i * 12.9898f) * 437.58f) % 1f
            val a = (i + rnd * 0.8f) * 2f * PI.toFloat() / 30f
            val near = size.minDimension * (0.46f + rnd * 0.26f + 0.09f * sin(t * (5f + rnd * 4f) + i * 1.9f))
            val w = 0.006f + rnd * 0.014f
            streaks.moveTo(o.x + cos(a) * near, o.y + sin(a) * near)
            streaks.lineTo(o.x + cos(a - w) * far, o.y + sin(a - w) * far)
            streaks.lineTo(o.x + cos(a + w) * far, o.y + sin(a + w) * far)
            streaks.close()
        }
        drawPath(streaks, color.copy(alpha = 0.3f * k))
    }
}
