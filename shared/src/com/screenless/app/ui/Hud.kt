package com.screenless.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A boss health bar. The white part lags behind, so you can see what the last hits took off. */
@Composable
fun HpBar(hp: Int, hurt: Float, modifier: Modifier = Modifier, height: Dp = 18.dp, waiting: Float = 0f) {
    val left = (1f - hurt / hp).coerceIn(0f, 1f)
    val front by animateFloatAsState(left, tween(110), label = "hp")
    val trail by animateFloatAsState(left, tween(620, delayMillis = 260, easing = FastOutSlowInEasing), label = "trail")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(Color(0xFF2A1136), Offset.Zero, size, r)
        val pad = size.height * 0.16f
        val full = size.width - pad * 2
        val h = size.height - pad * 2
        val rr = CornerRadius(h / 2f)
        fun seg(from: Float, to: Float, c: Brush) {
            if (to > from) drawRoundRect(c, Offset(pad + full * from, pad), Size((full * (to - from)).coerceAtLeast(h * 0.5f), h), rr)
        }
        seg(0f, trail.coerceAtLeast(front), Brush.verticalGradient(listOf(Color.White, Color(0xFFFFE3E4))))
        seg(0f, front, Brush.verticalGradient(listOf(Color(0xFFFF7A86), Color(0xFFE0314A))))
        // Hits earned but not shown yet, as a paler end to the bar.
        val w = (waiting / hp).coerceIn(0f, front)
        if (w > 0f) seg(front - w, front, Brush.verticalGradient(listOf(Color(0xFFFFD27A), Color(0xFFFFA23D))))
        for (i in 1 until 10) {
            val x = pad + full * i / 10f
            drawLine(Color(0x552A1136), Offset(x, pad), Offset(x, pad + h), size.height * 0.07f)
        }
        drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(pad * 2.4f, pad * 1.5f), Size((full * front - pad * 3f).coerceAtLeast(0f), h * 0.22f), CornerRadius(h * 0.11f))
    }
}

@Composable
fun BossHud(name: String, hp: Int, hurt: Float, modifier: Modifier = Modifier, light: Boolean = true, waiting: Float = 0f) {
    val c = if (light) Color.White else C.ink
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            T(name, 19, c, FontWeight.Black, Modifier.weight(1f), maxLines = 1)
            T("${(hp - hurt).toInt().coerceAtLeast(0)} / $hp", 13, c.copy(alpha = 0.85f), FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(5.dp))
        HpBar(hp, hurt, waiting = waiting)
    }
}
