package com.screenless.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class CrateLook(val name: String, val body: Color, val dark: Color, val band: Color, val glow: Color)

/** What Moss drags home, by how far he got. */
val CRATES = listOf(
    CrateLook("Wooden crate", Color(0xFFC98A4B), Color(0xFF8A5A2B), Color(0xFF6E4520), Color(0xFFFFD9A0)),
    CrateLook("Silver crate", Color(0xFFC3D0E0), Color(0xFF7F92AB), Color(0xFF5C708C), Color(0xFFE8F4FF)),
    CrateLook("Golden crate", Color(0xFFFFCB3D), Color(0xFFD79A0C), Color(0xFFA86E00), Color(0xFFFFF0A0)),
    CrateLook("Crystal crate", Color(0xFF9A7BFF), Color(0xFF5B3FD0), Color(0xFF3FE0E8), Color(0xFFD8C8FF)),
)

/** [crack] 0..1 shows how close it is to bursting. [open] 0..1 throws the lid off. */
@Composable
fun CrateArt(tier: Int, crack: Float, clock: State<Float>, modifier: Modifier = Modifier, open: Float = 0f) {
    Canvas(modifier.aspectRatio(1f)) {
        scale(size.width / 200f, Offset.Zero) { crate(CRATES[tier.coerceIn(0, 3)], tier, crack, clock.value, open) }
    }
}

@Suppress("DEPRECATION")
private fun DrawScope.crate(c: CrateLook, tier: Int, crack: Float, t: Float, open: Float) {
    val mid = Offset(100f, 112f)
    val g = (0.15f + tier * 0.11f + crack * 0.35f + open * 0.4f).coerceAtMost(0.9f)
    drawCircle(Brush.radialGradient(listOf(c.glow.copy(alpha = g), c.glow.copy(alpha = 0f)), mid, 100f), 100f, mid)
    if (tier >= 2 || open > 0f) {
        for (i in 0 until 12) {
            val a = i * PI.toFloat() / 6f + t * 0.35f
            drawLine(c.glow.copy(alpha = 0.22f + open * 0.4f), mid, mid + Offset(cos(a), sin(a)) * (84f + open * 60f), 7f, StrokeCap.Round)
        }
    }
    drawOval(Color.Black.copy(alpha = 0.18f), Offset(34f, 164f), Size(132f, 18f))
    // box
    drawRoundRect(c.dark, Offset(38f, 96f), Size(124f, 78f), CornerRadius(12f))
    drawRoundRect(c.body, Offset(38f, 92f), Size(124f, 74f), CornerRadius(12f))
    drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(46f, 98f), Size(108f, 9f), CornerRadius(5f))
    if (tier == 0) for (y in listOf(118f, 140f)) drawLine(c.dark, Offset(42f, y), Offset(158f, y), 3f)
    for (x in listOf(56f, 134f)) drawRect(c.band, Offset(x, 92f), Size(11f, 75f))
    if (open > 0f) drawRoundRect(Brush.verticalGradient(listOf(Color.White, c.glow.copy(alpha = 0f)), 40f, 104f), Offset(48f, 40f), Size(104f, 60f), CornerRadius(20f), alpha = open)
    // lid
    translate(open * 46f, -open * 120f) {
        rotate(open * 38f, Offset(150f, 90f)) {
            drawRoundRect(c.dark, Offset(32f, 66f), Size(136f, 34f), CornerRadius(14f))
            drawRoundRect(c.body, Offset(32f, 60f), Size(136f, 34f), CornerRadius(14f))
            drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(42f, 65f), Size(116f, 8f), CornerRadius(4f))
            for (x in listOf(56f, 134f)) drawRect(c.band, Offset(x, 60f), Size(11f, 36f))
            // clasp: Moss's sprout
            drawCircle(c.band, 15f, Offset(100f, 95f))
            drawCircle(c.glow, 10.5f, Offset(100f, 95f))
            val leaf = Path().apply { moveTo(100f, 101f); quadraticBezierTo(90f, 96f, 92f, 87f); quadraticBezierTo(102f, 88f, 100f, 101f); quadraticBezierTo(108f, 98f, 109f, 90f); quadraticBezierTo(101f, 91f, 100f, 101f) }
            drawPath(leaf, Color(0xFF3FAE5A))
        }
    }
    if (crack > 0f && open == 0f) {
        // Breaks run in from the edges of the box, more of them as it gets closer to bursting.
        val p = Path().apply {
            moveTo(38f, 122f); lineTo(54f, 128f); lineTo(64f, 118f); lineTo(80f, 134f)
            if (crack > 0.34f) { moveTo(162f, 130f); lineTo(146f, 124f); lineTo(136f, 142f); lineTo(120f, 138f) }
            if (crack > 0.67f) { moveTo(94f, 166f); lineTo(104f, 150f); lineTo(94f, 140f); lineTo(104f, 128f); moveTo(120f, 61f); lineTo(112f, 72f); lineTo(124f, 79f) }
        }
        drawPath(p, c.glow, style = Stroke(5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round), alpha = 0.6f)
        drawPath(p, Color(0xFF2E2218), style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round), alpha = 0.8f)
    }
}
