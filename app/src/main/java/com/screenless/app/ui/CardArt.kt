package com.screenless.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.CardDef
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity

fun Rarity.tint(): Color = Color(color)
fun Power.main(): Color = Color(c1)
fun Power.deep(): Color = Color(c2)

private fun frameBrush(r: Rarity): Brush = when (r) {
    Rarity.COMMON -> Brush.linearGradient(listOf(Color(0xFFD3DBE3), Color(0xFF9DAAB8)))
    Rarity.RARE -> Brush.linearGradient(listOf(Color(0xFF8CCBFF), Color(0xFF2F7FE0)))
    Rarity.EPIC -> Brush.linearGradient(listOf(Color(0xFFC4AEFF), Color(0xFF6A44E0)))
    Rarity.MYTHIC -> Brush.linearGradient(listOf(Color(0xFFFFEA8A), Color(0xFFE59A00), Color(0xFFFFD04D)))
}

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

/** A collectible card. Foil and Holo finishes shimmer with the phone's tilt. */
@Composable
fun CardFace(
    def: CardDef,
    modifier: Modifier = Modifier,
    finish: Int = 0,
    serial: Int = 0,
    tilt: State<Offset>? = null,
    isNew: Boolean = false,
) {
    val pc = def.power.main()
    val deep = def.power.deep()
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val w = maxWidth.value
        val corner = (w * 0.085f).dp
        val inset = (w * 0.032f).dp
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(corner)).background(frameBrush(def.rarity))) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(inset)
                    .clip(RoundedCornerShape(corner - inset / 2))
                    .background(Color.White),
            ) {
                // art
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Brush.verticalGradient(listOf(pc.lighten(0.6f), pc.lighten(0.15f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    PowerEmblem(def.power, (w * 0.62f).dp, tint = Color.White, alpha = 0.32f)
                    CreatureArt(def.id, Modifier.fillMaxWidth().aspectRatio(1f).padding((w * 0.04f).dp))
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding((w * 0.04f).dp)
                            .size((w * 0.17f).dp)
                            .background(Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { PowerEmblem(def.power, (w * 0.11f).dp, tint = deep) }
                    if (isNew) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding((w * 0.04f).dp)
                                .background(C.red, RoundedCornerShape(50)).padding(horizontal = (w * 0.04f).dp, vertical = (w * 0.012f).dp),
                        ) { T("NEW", (w * 0.062f).toInt().coerceAtLeast(8), Color.White, FontWeight.Black) }
                    }
                }
                // name plate
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = (w * 0.05f).dp, vertical = (w * 0.035f).dp),
                    verticalArrangement = Arrangement.spacedBy((w * 0.012f).dp),
                ) {
                    T(def.name, (w * 0.088f).toInt().coerceAtLeast(9), C.ink, FontWeight.Black, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((w * 0.02f).dp)) {
                        T(def.rarity.label.uppercase(), (w * 0.055f).toInt().coerceAtLeast(7), def.rarity.tint().darken(0.15f), FontWeight.Black, spacing = 0.6f)
                        Box(Modifier.size((w * 0.014f).dp).background(C.faint, CircleShape))
                        T(def.power.label, (w * 0.055f).toInt().coerceAtLeast(7), C.sub, FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if (def.rarity.run > 0 && serial > 0) {
                            T("#$serial/${def.rarity.run}", (w * 0.052f).toInt().coerceAtLeast(7), C.sub, FontWeight.Bold)
                        }
                    }
                }
            }
            if (finish > 0) {
                val t = tilt?.value ?: Offset.Zero
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width * (0.5f + t.x * 0.7f)
                    val cy = size.height * (0.5f + t.y * 0.5f)
                    val span = size.width * 0.55f
                    if (finish == 2) {
                        drawRect(
                            Brush.linearGradient(
                                listOf(
                                    Color(0x33FF6EC7), Color(0x33FFE66E), Color(0x336EFFB5), Color(0x336EC8FF), Color(0x33B66EFF),
                                ),
                                start = Offset(cx - span, cy - span), end = Offset(cx + span, cy + span),
                            ),
                        )
                    }
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = if (finish == 2) 0.5f else 0.4f), Color.Transparent),
                            start = Offset(cx - span * 0.5f, cy - span * 0.5f), end = Offset(cx + span * 0.5f, cy + span * 0.5f),
                        ),
                    )
                }
            }
        }
    }
}

/** The back of a card. */
@Composable
fun CardBack(modifier: Modifier = Modifier, glow: Color? = null) {
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val w = maxWidth.value
        val corner = (w * 0.085f).dp
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
                .background(Brush.linearGradient(listOf(Color(0xFF3B4A8F), Color(0xFF1B2144)))),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val step = size.width * 0.16f
                var x = -size.height
                while (x < size.width) {
                    drawLine(Color.White.copy(alpha = 0.06f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = size.width * 0.04f)
                    x += step
                }
                drawRoundRect(
                    glow ?: Color.White.copy(alpha = 0.25f),
                    Offset(size.width * 0.05f, size.width * 0.05f),
                    Size(size.width * 0.9f, size.height - size.width * 0.1f),
                    CornerRadius(size.width * 0.06f), style = Stroke(size.width * 0.015f),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon("gem", (w * 0.36f).dp)
                Spacer(Modifier.height((w * 0.04f).dp))
                T("SCREENLESS", (w * 0.075f).toInt().coerceAtLeast(8), Color.White.copy(alpha = 0.9f), FontWeight.Black, spacing = 1.5f)
            }
        }
    }
}

/** A card you don't own yet: its silhouette, so you know what you're hunting. */
@Composable
fun CardLocked(def: CardDef, modifier: Modifier = Modifier, craftable: Boolean = false) {
    val ls = remember(def.id) { Art.creature(def.id) }
    val tintFilter = remember { ColorFilter.tint(Color(0xFFC9D1DA), BlendMode.SrcIn) }
    val res: (String) -> Color = { if (it.startsWith("#")) Art.hex(it) else Color.Gray }
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val w = maxWidth.value
        val corner = (w * 0.085f).dp
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
                .background(if (craftable) C.greenTint else C.bgSoft),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f).padding((w * 0.1f).dp)) {
                scale(size.width / 200f, Offset.Zero) { drawLayers(ls, res, 0.9f, tintFilter) }
            }
            Box(
                Modifier.align(Alignment.TopStart).padding((w * 0.06f).dp).size((w * 0.16f).dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) { PowerEmblem(def.power, (w * 0.1f).dp, tint = C.faint) }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (w * 0.05f).dp)) {
                if (craftable) Pill("Craft", C.green, size = (w * 0.07f).toInt().coerceAtLeast(9))
                else T(def.rarity.label, (w * 0.065f).toInt().coerceAtLeast(8), C.faint, FontWeight.Bold, align = TextAlign.Center)
            }
        }
    }
}
