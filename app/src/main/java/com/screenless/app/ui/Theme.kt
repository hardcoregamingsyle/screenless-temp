package com.screenless.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** The Screenless palette: deep forest at night, bright grass for rewards. */
object C {
    val bg = Color(0xFF0E1A13)
    val surface = Color(0xFF16271D)
    val surface2 = Color(0xFF1F3727)
    val outline = Color(0xFF2C4A36)

    val green = Color(0xFF5BE23B)
    val greenDk = Color(0xFF38A624)
    val gold = Color(0xFFFFC93C)
    val goldDk = Color(0xFFD99A00)
    val blue = Color(0xFF4CC9F0)
    val blueDk = Color(0xFF2A8FB5)
    val red = Color(0xFFFF5A5F)
    val redDk = Color(0xFFC73A40)
    val purple = Color(0xFFB96BFF)
    val purpleDk = Color(0xFF8A3FD6)

    val text = Color(0xFFF2FBF4)
    val dim = Color(0xFF9BB8A5)
    val onGreen = Color(0xFF0B2A05)
    val locked = Color(0xFF2A3A30)
    val lockedDk = Color(0xFF1B271F)
}

@Composable
fun ScreenlessTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.green,
            onPrimary = C.onGreen,
            background = C.bg,
            surface = C.surface,
            onSurface = C.text,
            onBackground = C.text,
        ),
        content = content,
    )
}

/** Short text helper so screens stay readable. */
@Composable
fun T(
    text: String,
    size: Int = 14,
    color: Color = C.text,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        textAlign = align,
        maxLines = maxLines,
        lineHeight = (size * 1.25f).sp,
    )
}

fun fmtMin(m: Double): String {
    val t = m.roundToInt().coerceAtLeast(0)
    return if (t >= 60) "${t / 60}h ${(t % 60).toString().padStart(2, '0')}m" else "${t}m"
}

fun fmtHours(h: Int): String = if (h >= 48) "${h / 24}d ${h % 24}h" else "${h}h"

@Composable
fun SpaceRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, content = content)
}
