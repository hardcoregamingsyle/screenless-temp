package com.screenless.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A boss health bar: thick red on a pale track. The paler red is what is going: what the last hits took off,
 * which lags behind so you can see it, and [waiting], the hits that are still on their way.
 */
@Composable
fun HpBar(hp: Int, hurt: Float, modifier: Modifier = Modifier, height: Dp = 14.dp, waiting: Float = 0f) {
    val left = (1f - hurt / hp).coerceIn(0f, 1f)
    val front by animateFloatAsState(left, tween(110), label = "hp")
    val trail by animateFloatAsState(left, tween(620, delayMillis = 260, easing = FastOutSlowInEasing), label = "trail")
    val coming by animateFloatAsState((waiting / hp).coerceIn(0f, 1f), tween(300), label = "coming")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2f)
        fun seg(share: Float, c: Color) {
            if (share > 0.001f) drawRoundRect(c, Offset.Zero, Size((size.width * share).coerceAtLeast(size.height), size.height), r)
        }
        drawRoundRect(C.locked, Offset.Zero, size, r)
        seg(maxOf(trail, front), lerp(C.red, Color.White, 0.55f))
        val solid = (front - coming).coerceAtLeast(0f)
        seg(solid, C.red)
        // The stripe of light every bar has.
        val stripe = size.width * solid - size.height
        if (stripe > 0f) {
            drawRoundRect(
                Color.White.copy(alpha = 0.38f), Offset(size.height / 2f, size.height * 0.2f),
                Size(stripe, size.height * 0.22f), CornerRadius(size.height * 0.11f),
            )
        }
    }
}

/** Who Moss is up against, on a white card that reads on any sky: the name, the hit points and the bar. */
@Composable
fun BossCard(name: String, hp: Int, hurt: Float, modifier: Modifier = Modifier, waiting: Float = 0f, compact: Boolean = false) {
    Column(
        modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(Corner.card))
            .padding(start = 14.dp, end = 14.dp, top = if (compact) 7.dp else 11.dp, bottom = if (compact) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T(name, 18, C.ink, FontWeight.Black, Modifier.weight(1f), maxLines = 1)
            T("${(hp - hurt).toInt().coerceAtLeast(0)} / $hp", 14, C.sub, FontWeight.ExtraBold)
        }
        HpBar(hp, hurt, waiting = waiting)
    }
}
