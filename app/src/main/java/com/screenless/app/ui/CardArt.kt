package com.screenless.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screenless.app.data.CardDef
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Phone tilt, -1..1 on each axis, smoothed. Makes foil and holo cards shimmer as you move. */
@Composable
fun rememberTilt(enabled: Boolean = true): State<Offset> {
    val ctx = LocalContext.current
    val st = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = (-e.values[0] / 9.8f).coerceIn(-1f, 1f)
                val y = (e.values[1] / 9.8f).coerceIn(-1f, 1f)
                val cur = st.value
                st.value = Offset(cur.x + (x - cur.x) * 0.12f, cur.y + (y - cur.y) * 0.12f)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sm != null && sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(l) }
    }
    return st
}

private fun Color.dark(f: Float) = Color(red * f, green * f, blue * f, alpha)

private fun DrawScope.pattern(p: Power, t: Float, tilt: Offset) {
    val w = size.width
    val h = size.height
    val ox = tilt.x * w * 0.05f
    val oy = tilt.y * h * 0.04f
    val faint = Color(0x24FFFFFF)
    when (p) {
        Power.SOLAR -> {
            val c = Offset(w * 0.5f + ox, h * 0.42f + oy)
            for (i in 0 until 16) {
                val a = (i / 16f + t * 0.06f) * 2f * PI.toFloat()
                drawLine(faint, c, Offset(c.x + cos(a) * w * 1.3f, c.y + sin(a) * w * 1.3f), strokeWidth = w * 0.045f)
            }
        }
        Power.WIND -> {
            for (i in 0 until 7) {
                val y = h * (0.1f + i * 0.13f) + oy
                val path = Path().apply {
                    moveTo(-w * 0.1f, y)
                    cubicTo(w * 0.25f, y - h * 0.07f, w * 0.6f + ox, y + h * 0.07f, w * 1.1f, y - h * 0.02f)
                }
                drawPath(path, faint, style = Stroke(w * 0.012f, cap = StrokeCap.Round))
            }
        }
        Power.HYDRO -> {
            for (i in 1..6) {
                drawCircle(faint, w * 0.12f * i + t * w * 0.12f, Offset(w * 0.5f + ox, h * 0.45f + oy), style = Stroke(w * 0.009f))
            }
        }
        Power.TERRA -> {
            for (k in 0 until 3) {
                val base = h * (0.62f + k * 0.12f)
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, base)
                    quadraticBezierTo(w * (0.25f + k * 0.1f) + ox, base - h * 0.16f, w * 0.55f, base - h * 0.02f)
                    quadraticBezierTo(w * 0.8f, base + h * 0.06f, w, base - h * 0.08f)
                    lineTo(w, h)
                    close()
                }
                drawPath(path, Color(0x1F000000))
            }
        }
        Power.FLORA -> {
            for (i in 0 until 14) {
                val rx = ((i * 37) % 100) / 100f
                val ry = ((i * 53) % 100) / 100f
                drawCircle(faint, w * (0.02f + (i % 4) * 0.012f), Offset(w * rx + ox * (1 + i % 3), h * ry + oy))
            }
        }
        Power.VOLT -> {
            for (k in 0 until 3) {
                val x0 = w * (0.2f + k * 0.3f) + ox
                val path = Path().apply {
                    moveTo(x0, -h * 0.05f)
                    lineTo(x0 - w * 0.08f, h * 0.22f)
                    lineTo(x0 + w * 0.06f, h * 0.3f)
                    lineTo(x0 - w * 0.1f, h * 0.58f)
                    lineTo(x0 + w * 0.04f, h * 0.66f)
                    lineTo(x0 - w * 0.06f, h * 1.05f)
                }
                drawPath(path, Color(0x30FFFFFF), style = Stroke(w * 0.014f, cap = StrokeCap.Round))
            }
        }
        Power.LUNAR -> {
            drawCircle(Color(0x22FFFFFF), w * 0.3f, Offset(w * 0.64f + ox, h * 0.3f + oy))
            drawCircle(Color(0x33000000), w * 0.26f, Offset(w * 0.72f + ox, h * 0.27f + oy))
            for (i in 0 until 18) {
                val rx = ((i * 41) % 100) / 100f
                val ry = ((i * 29) % 100) / 100f
                val tw = 0.5f + 0.5f * sin((t + i * 0.13f) * 2f * PI.toFloat())
                drawCircle(Color.White.copy(alpha = 0.15f + 0.3f * tw), w * 0.007f * (1 + i % 3), Offset(w * rx, h * ry))
            }
        }
    }
}

private fun DrawScope.sheen(t: Float, tilt: Offset, holo: Boolean) {
    val w = size.width
    val h = size.height
    val x = (t * 2.4f - 0.7f) * w + tilt.x * w * 0.5f
    val colors = if (holo) {
        listOf(Color(0x00FFFFFF), Color(0x77FF6AD5), Color(0x774CC9F0), Color(0x77FFE94D), Color(0x00FFFFFF))
    } else {
        listOf(Color(0x00FFFFFF), Color(0x55FFFFFF), Color(0x00FFFFFF))
    }
    drawRect(Brush.linearGradient(colors, Offset(x, 0f), Offset(x + w * 0.6f, h * 0.6f)), blendMode = BlendMode.Screen)
    if (holo) {
        drawRect(
            Brush.linearGradient(
                listOf(Color(0x22FF6AD5), Color(0x224CC9F0), Color(0x22FFE94D)),
                Offset(0f, h * (0.3f + tilt.y * 0.3f)), Offset(w, h),
            ),
            blendMode = BlendMode.Screen,
        )
    }
}

fun finishName(finish: Int): String = when (finish) {
    1 -> "FOIL"
    2 -> "HOLO"
    else -> ""
}

fun serialText(def: CardDef, serial: Int): String = when {
    def.rarity.run == 0 -> ""
    serial > 0 -> "No. ${serial.toString().padStart(3, '0')}/${def.rarity.run}"
    else -> "Crafted"
}

/**
 * The card. Common is matte, Rare has a metal rim, Epic pulses, Mythic has an animated rainbow edge.
 * Foil and Holo add a moving shine that also follows how you tilt the phone.
 */
@Composable
fun CardFace(
    def: CardDef,
    finish: Int,
    serial: Int,
    modifier: Modifier = Modifier,
    tilt: Offset = Offset.Zero,
    compact: Boolean = false,
) {
    val rarity = def.rarity
    val p = def.power
    val c1 = Color(p.c1)
    val c2 = Color(p.c2)
    val rc = Color(rarity.color)
    val tr = rememberInfiniteTransition(label = "card")
    val shine by tr.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "shine",
    )
    val pulse by tr.animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "pulse",
    )

    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val s = maxWidth.value / 200f
        val shape = RoundedCornerShape((16 * s).dp)
        val borderBrush: Brush = when (rarity) {
            Rarity.COMMON -> SolidColor(rc.copy(alpha = 0.7f))
            Rarity.RARE -> Brush.linearGradient(listOf(rc, Color.White, rc))
            Rarity.EPIC -> SolidColor(rc.copy(alpha = pulse))
            Rarity.MYTHIC -> Brush.linearGradient(
                listOf(Color(0xFFFFC93C), Color(0xFFFF6AD5), Color(0xFF4CC9F0), Color(0xFFFFC93C)),
                Offset(shine * 400f, 0f), Offset(shine * 400f + 300f, 400f),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(c1.dark(0.6f), c2)))
                .border((3.5f * s).dp, borderBrush, shape),
        ) {
            Canvas(Modifier.fillMaxSize()) { pattern(p, shine, tilt) }

            if (compact) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            Brush.radialGradient(listOf(rc.copy(alpha = 0.5f), Color.Transparent)),
                            radius = size.minDimension * 0.5f,
                        )
                    }
                    Text(def.emoji, fontSize = (74 * s).sp, modifier = Modifier.offset((tilt.x * 8 * s).dp, (tilt.y * 6 * s).dp))
                }
                Text(p.emoji, fontSize = (16 * s).sp, modifier = Modifier.padding((8 * s).dp))
            } else {
                Column(Modifier.fillMaxSize().padding((9 * s).dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0x66000000), RoundedCornerShape((9 * s).dp))
                            .padding(horizontal = (7 * s).dp, vertical = (4 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            def.name, color = Color.White, fontSize = (12.5f * s).sp, fontWeight = FontWeight.ExtraBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Text(p.emoji, fontSize = (13 * s).sp)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                Brush.radialGradient(listOf(rc.copy(alpha = 0.55f), Color.Transparent)),
                                radius = size.minDimension * 0.55f,
                            )
                        }
                        Text(def.emoji, fontSize = (68 * s).sp, modifier = Modifier.offset((tilt.x * 9 * s).dp, (tilt.y * 7 * s).dp))
                    }
                    val tag = finishName(finish)
                    Text(
                        text = rarity.label.uppercase() + " · " + p.label.uppercase() + if (tag.isEmpty()) "" else " · $tag",
                        color = rc, fontSize = (9.5f * s).sp, fontWeight = FontWeight.ExtraBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.padding(top = (3 * s).dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0x66000000), RoundedCornerShape((9 * s).dp))
                            .padding(horizontal = (7 * s).dp, vertical = (4 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("⚔ ${def.might}", color = Color.White, fontSize = (11 * s).sp, fontWeight = FontWeight.ExtraBold)
                        Text("  🛡 ${def.calm}", color = Color.White, fontSize = (11 * s).sp, fontWeight = FontWeight.ExtraBold)
                        Box(Modifier.weight(1f))
                        Text(
                            serialText(def, serial), color = Color.White.copy(alpha = 0.85f),
                            fontSize = (9.5f * s).sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        )
                    }
                }
            }

            if (finish > 0 || rarity == Rarity.MYTHIC) {
                Canvas(Modifier.fillMaxSize()) { sheen(shine, tilt, finish == 2 || rarity == Rarity.MYTHIC) }
            }
        }
    }
}

/** The back of a pack card. [glow] lights the edge in the rarity colour while a big card is about to flip. */
@Composable
fun CardBack(modifier: Modifier = Modifier, glow: Color? = null) {
    val tr = rememberInfiniteTransition(label = "back")
    val pulse by tr.animateFloat(
        initialValue = 0.4f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "backpulse",
    )
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val s = maxWidth.value / 200f
        val shape = RoundedCornerShape((16 * s).dp)
        val edge = if (glow != null) glow.copy(alpha = pulse) else C.green.copy(alpha = 0.8f)
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(C.surface2, C.bg)))
                .border((if (glow != null) 5f * s else 3f * s).dp, edge, shape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌱", fontSize = (58 * s).sp)
                Text("SCREENLESS", color = C.green, fontSize = (12 * s).sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** A card you don't own yet. */
@Composable
fun CardLocked(def: CardDef, modifier: Modifier = Modifier, craftable: Boolean = false) {
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val s = maxWidth.value / 200f
        val shape = RoundedCornerShape((16 * s).dp)
        val edge = if (craftable) C.gold else Color(def.rarity.color).copy(alpha = 0.35f)
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(C.surface)
                .border((3 * s).dp, edge, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(def.emoji, fontSize = (60 * s).sp, color = Color.Black.copy(alpha = 0.9f), modifier = Modifier.background(Color.Transparent))
            Box(Modifier.fillMaxSize().background(C.surface.copy(alpha = 0.72f)))
            Text("?", fontSize = (36 * s).sp, color = C.dim, fontWeight = FontWeight.ExtraBold)
        }
    }
}
