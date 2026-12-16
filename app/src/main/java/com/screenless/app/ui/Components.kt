package com.screenless.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Duolingo-style chunky 3D button. */
@Composable
fun Chunky(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = C.green,
    dark: Color = C.greenDk,
    textColor: Color = C.onGreen,
    enabled: Boolean = true,
    size: Int = 16,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val depth = 5.dp
    val shape = RoundedCornerShape(16.dp)
    val face = if (enabled) color else C.locked
    val edge = if (enabled) dark else C.lockedDk
    Box(modifier.padding(bottom = depth), propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().offset(y = depth).background(edge, shape))
        Box(
            Modifier
                .offset(y = if (pressed && enabled) depth else 0.dp)
                .background(face, shape)
                .clip(shape)
                .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            T(text, size, if (enabled) textColor else C.dim, FontWeight.ExtraBold, align = TextAlign.Center)
        }
    }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = C.surface,
    border: Color = C.outline,
    pad: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .background(color, shape)
            .border(BorderStroke(2.dp, border), shape)
            .padding(pad),
        content = content,
    )
}

@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 14.dp, track: Color = C.bg) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0.001f, 1f))
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
fun Pill(text: String, color: Color, textColor: Color = C.onGreen, modifier: Modifier = Modifier) {
    Box(
        modifier.background(color, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        T(text, 12, textColor, FontWeight.ExtraBold)
    }
}

@Composable
fun StatTile(emoji: String, value: String, label: String, modifier: Modifier = Modifier, accent: Color = C.text) {
    Column(
        modifier
            .background(C.surface, RoundedCornerShape(16.dp))
            .border(BorderStroke(2.dp, C.outline), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        T(emoji, 20)
        T(value, 18, accent, FontWeight.ExtraBold)
        T(label, 11, C.dim, align = TextAlign.Center)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    T(text, 18, C.text, FontWeight.ExtraBold, modifier.padding(top = 6.dp, bottom = 2.dp))
}

/** Slides in a short message from Tuft, then dismisses itself. */
@Composable
fun ToastBanner(message: String?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    if (message == null) return
    LaunchedEffect(message) {
        delay(3_200L)
        onDone()
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .background(C.surface2, RoundedCornerShape(16.dp))
            .border(BorderStroke(2.dp, C.green), RoundedCornerShape(16.dp))
            .clickable { onDone() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(message, 14, C.text, FontWeight.Bold)
    }
}
