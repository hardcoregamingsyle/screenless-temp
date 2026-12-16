package com.screenless.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.engine.Rules
import com.screenless.app.data.GameState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Mood { HAPPY, HYPE, WORRIED, SAD, SLEEPY }

/** Tuft, the little grass spirit. Drawn from shapes, so there are no image files. */
@Composable
fun Tuft(mood: Mood, boxSize: Dp, modifier: Modifier = Modifier, hat: String = "none") {
    val tr = rememberInfiniteTransition(label = "tuft")
    val t by tr.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "sway",
    )
    val blink by tr.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "blink",
    )
    Box(modifier.size(boxSize), contentAlignment = Alignment.TopEnd) {
        Canvas(Modifier.size(boxSize)) {
            drawTuft(mood, hat, t, blink)
        }
        if (mood == Mood.SLEEPY) {
            T("z Z", (boxSize.value * 0.16f).toInt().coerceAtLeast(10), C.blue, FontWeight.ExtraBold, Modifier.offset(x = (-4).dp, y = 2.dp))
        }
    }
}

private fun DrawScope.drawTuft(mood: Mood, hat: String, t: Float, blink: Float) {
    val w = size.width
    val h = size.height
    val sway = sin(t * 2f * PI.toFloat())
    val bob = sway * h * (if (mood == Mood.SLEEPY) 0.012f else 0.02f)
    val droop = mood == Mood.SAD || mood == Mood.WORRIED
    val ink = Color(0xFF0B2A05)

    // ground shadow
    drawOval(Color(0x33000000), Offset(w * 0.2f, h * 0.9f), Size(w * 0.6f, h * 0.07f))

    // blades behind the body
    val cx = w * 0.5f
    val baseY = h * 0.5f + bob
    val angles = floatArrayOf(-58f, -30f, 0f, 30f, 58f)
    val lens = floatArrayOf(0.30f, 0.38f, 0.46f, 0.38f, 0.30f)
    val cols = listOf(Color(0xFF3AB52B), Color(0xFF4CD137), Color(0xFF7CF05F), Color(0xFF4CD137), Color(0xFF3AB52B))
    for (i in 0 until 5) {
        val spread = if (droop) 1.55f else 1f
        val shorten = if (droop) 0.72f else if (mood == Mood.HYPE) 1.12f else 1f
        val a = (angles[i] * spread + sway * 4f * (if (i % 2 == 0) 1 else -1)) * (PI.toFloat() / 180f)
        val len = h * lens[i] * shorten
        val bx = cx + (i - 2) * w * 0.07f
        val tipX = bx + sin(a) * len
        val tipY = baseY - cos(a) * len
        val path = Path().apply {
            moveTo(bx - w * 0.05f, baseY)
            quadraticBezierTo((bx + tipX) / 2f - w * 0.05f, (baseY + tipY) / 2f, tipX, tipY)
            quadraticBezierTo((bx + tipX) / 2f + w * 0.05f, (baseY + tipY) / 2f, bx + w * 0.05f, baseY)
            close()
        }
        drawPath(path, cols[i])
    }

    // body
    drawOval(
        brush = Brush.verticalGradient(listOf(Color(0xFF8CF56E), Color(0xFF3AB52B)), startY = h * 0.38f, endY = h * 0.9f),
        topLeft = Offset(w * 0.16f, h * 0.38f + bob),
        size = Size(w * 0.68f, h * 0.52f),
    )
    // cheeks
    drawCircle(Color(0x55FF7A90), w * 0.045f, Offset(w * 0.27f, h * 0.68f + bob))
    drawCircle(Color(0x55FF7A90), w * 0.045f, Offset(w * 0.73f, h * 0.68f + bob))

    // eyes
    val eyeY = h * 0.6f + bob
    val closed = mood == Mood.SLEEPY || blink > 0.965f
    for (side in intArrayOf(-1, 1)) {
        val ex = cx + side * w * 0.14f
        if (closed) {
            drawArc(ink, 0f, 180f, false, Offset(ex - w * 0.055f, eyeY - w * 0.03f), Size(w * 0.11f, w * 0.07f), style = Stroke(w * 0.016f, cap = StrokeCap.Round))
        } else {
            val er = if (mood == Mood.HYPE) w * 0.085f else w * 0.07f
            drawCircle(Color.White, er, Offset(ex, eyeY))
            val look = if (mood == Mood.WORRIED) 0.25f * -side else 0f
            drawCircle(ink, er * 0.55f, Offset(ex + look * er, eyeY + er * 0.12f))
            drawCircle(Color.White, er * 0.18f, Offset(ex + er * 0.1f, eyeY - er * 0.1f))
        }
        if (mood == Mood.WORRIED || mood == Mood.SAD) {
            val y1 = eyeY - w * 0.13f
            drawLine(ink, Offset(ex - side * w * 0.07f, y1 + w * 0.03f), Offset(ex + side * w * 0.07f, y1 - w * 0.01f), w * 0.014f, StrokeCap.Round)
        }
    }

    // mouth
    val my = h * 0.7f + bob
    when (mood) {
        Mood.HAPPY -> drawArc(ink, 20f, 140f, false, Offset(cx - w * 0.07f, my - w * 0.05f), Size(w * 0.14f, w * 0.1f), style = Stroke(w * 0.016f, cap = StrokeCap.Round))
        Mood.HYPE -> drawArc(ink, 0f, 180f, true, Offset(cx - w * 0.08f, my - w * 0.05f), Size(w * 0.16f, w * 0.13f))
        Mood.WORRIED -> drawArc(ink, 200f, 140f, false, Offset(cx - w * 0.06f, my), Size(w * 0.12f, w * 0.08f), style = Stroke(w * 0.016f, cap = StrokeCap.Round))
        Mood.SAD -> {
            drawArc(ink, 200f, 140f, false, Offset(cx - w * 0.07f, my + w * 0.01f), Size(w * 0.14f, w * 0.1f), style = Stroke(w * 0.016f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF4CC9F0), w * 0.022f, Offset(cx + w * 0.17f, eyeY + w * 0.1f + (t * w * 0.1f)))
        }
        Mood.SLEEPY -> drawCircle(ink, w * 0.018f, Offset(cx, my))
    }

    // hats
    when (hat) {
        "flower" -> {
            val fx = cx + w * 0.2f
            val fy = h * 0.2f + bob
            for (k in 0 until 5) {
                val a = k * 2f * PI.toFloat() / 5f
                drawCircle(Color(0xFFFF8FB1), w * 0.05f, Offset(fx + cos(a) * w * 0.06f, fy + sin(a) * w * 0.06f))
            }
            drawCircle(Color(0xFFFFE066), w * 0.04f, Offset(fx, fy))
        }
        "shades" -> {
            drawRoundRect(Color(0xFF111111), Offset(cx - w * 0.27f, eyeY - w * 0.06f), Size(w * 0.54f, w * 0.12f), CornerRadius(w * 0.04f))
            drawRect(Color(0xFF111111), Offset(cx - w * 0.03f, eyeY - w * 0.02f), Size(w * 0.06f, w * 0.02f))
        }
        "crown" -> {
            val top = h * 0.12f + bob
            val p = Path().apply {
                moveTo(cx - w * 0.2f, top + h * 0.12f)
                lineTo(cx - w * 0.2f, top)
                lineTo(cx - w * 0.1f, top + h * 0.06f)
                lineTo(cx, top - h * 0.03f)
                lineTo(cx + w * 0.1f, top + h * 0.06f)
                lineTo(cx + w * 0.2f, top)
                lineTo(cx + w * 0.2f, top + h * 0.12f)
                close()
            }
            drawPath(p, Color(0xFFFFC93C))
            drawCircle(Color(0xFFFF5A5F), w * 0.018f, Offset(cx, top + h * 0.07f))
        }
    }
}

/** Picks Tuft's mood and what he says, from the game state. */
object Voice {
    fun mood(s: GameState, now: Long): Mood {
        val c = s.forge.charge
        return when {
            s.track.shield -> Mood.SLEEPY
            now - s.forge.lastSlipAt < 30 * 60_000L && s.forge.lastSlipAt > 0 -> Mood.SAD
            c < 0 -> Mood.WORRIED
            Rules.tierOf(c) >= 2 -> Mood.HYPE
            else -> Mood.HAPPY
        }
    }

    fun line(s: GameState, now: Long): String {
        val c = s.forge.charge
        val t = Rules.tierOf(c)
        val h = Rules.streakHours(s.meta.cleanSince, now)
        return when {
            !s.track.permitted -> "I can't see your screen time yet. Turn on Usage Access and I'll start charging!"
            s.track.shield -> "Shhh. It's sleep time. Anything you do on your phone now costs charge. Put it down."
            now - s.forge.lastSlipAt < 30 * 60_000L && s.forge.lastSlipAt > 0 ->
                "I saw that. Charge got wiped. It's okay, we go again. Lock the phone."
            c < 0 -> "We're in debt. Lock your phone and I'll help you climb back to zero."
            t == 3 -> "MYTHIC pack! That's the best it gets. Rip it before anything goes wrong!"
            t >= 0 -> "Your ${Rules.TIER_NAMES[t]} pack is ready. Rip now, or hold on for an upgrade... risky, right? 😏"
            h >= 6 -> "$h hours clean. You're unstoppable. Keep that phone locked!"
            else -> "Phone down means packs up. Go touch some grass! 🌱"
        }
    }
}
