package com.screenless.app.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screenless.app.data.CardDef
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity

/** A card's frame: one flat colour that says how rare it is. */
private fun frameColor(r: Rarity): Color = C.look.frames[r.ordinal][1]

/** How far a card stands off the page, like every other thing that can be pressed. */
private val CARD_EDGE = 2.dp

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

/** A collectible card: the picture and the name. Foil and Holo pictures shimmer with the phone's tilt. */
@Composable
fun CardFace(
    def: CardDef,
    modifier: Modifier = Modifier,
    finish: Int = 0,
    @Suppress("UNUSED_PARAMETER") serial: Int = 0,
    tilt: State<Offset>? = null,
    isNew: Boolean = false,
) {
    val pc = def.power.main()
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val w = maxWidth.value
        val corner = (w * 0.085f).dp
        val inset = (w * 0.032f).dp
        // A small card keeps two lines for its name, so that none is cut off and a row of cards stays level.
        val lines = if (w < 170f) 2 else 1
        val letters = onLadder((w * 0.08f).toInt())
        val plate = with(LocalDensity.current) { (letters * 1.32f * lines).sp.toDp() } + 8.dp
        val frame = frameColor(def.rarity)
        Box(Modifier.fillMaxSize().padding(bottom = CARD_EDGE).ledge(frame.darken(0.24f), CARD_EDGE, corner).clip(RoundedCornerShape(corner)).background(frame)) {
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
                        .background(pc.lighten(0.74f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CreatureArt(def.id, Modifier.fillMaxWidth().aspectRatio(1f).padding((w * 0.04f).dp))
                    if (finish > 0) Shimmer(finish, tilt, Modifier.matchParentSize())
                    Box(
                        Modifier.align(Alignment.TopStart).padding((w * 0.05f).dp).size((w * 0.2f).dp).background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { PowerEmblem(def.power, (w * 0.14f).dp, tint = def.power.deep()) }
                    if (isNew) {
                        Box(
                            Modifier.align(if (w < 130f) Alignment.BottomEnd else Alignment.TopEnd).padding((w * 0.04f).dp)
                                .background(C.gold, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
                        ) { T("New", 12, C.ink, FontWeight.ExtraBold) }
                    }
                }
                // name plate, kept clear of the shimmer so the name stays easy to read
                Box(Modifier.fillMaxWidth().height(plate).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    T(def.name, letters, C.ink, FontWeight.ExtraBold, align = TextAlign.Center, maxLines = lines)
                }
            }
        }
    }
}

/** The light that runs over Foil and Holo pictures. */
@Composable
private fun Shimmer(finish: Int, tilt: State<Offset>?, modifier: Modifier) {
    val t = tilt?.value ?: Offset.Zero
    Canvas(modifier) {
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

/** The back of a card: Moss's leaf in a frame, which [glow] colours when something good is underneath. */
@Composable
fun CardBack(modifier: Modifier = Modifier, glow: Color? = null) {
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val w = maxWidth.value
        val corner = (w * 0.085f).dp
        Box(
            Modifier.fillMaxSize().padding(bottom = CARD_EDGE).ledge(C.night, CARD_EDGE, corner).clip(RoundedCornerShape(corner)).background(C.nightSoft),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    glow ?: C.nightText.copy(alpha = 0.35f),
                    Offset(size.width * 0.05f, size.width * 0.05f),
                    Size(size.width * 0.9f, size.height - size.width * 0.1f),
                    CornerRadius(size.width * 0.06f), style = Stroke(size.width * 0.02f),
                )
            }
            PowerEmblem(Power.FLORA, (w * 0.42f).dp, tint = C.green)
        }
    }
}

/**
 * A card you don't own yet: its silhouette, so you know what you're hunting. Under it, how rare it is, or
 * that you can craft it; [label] leaves that off where it is already said.
 */
@Composable
fun CardLocked(def: CardDef, modifier: Modifier = Modifier, craftable: Boolean = false, label: Boolean = true) {
    val ls = remember(def.id) { Art.creature(def.id) }
    val tintFilter = remember { ColorFilter.tint(C.lockedDk, BlendMode.SrcIn) }
    val res: (String) -> Color = { if (it.startsWith("#")) Art.hex(it) else Color.Gray }
    BoxWithConstraints(modifier.aspectRatio(0.72f)) {
        val w = maxWidth.value
        val corner = (w * 0.085f).dp
        // Flat grey until it is found. It can still be tapped, so it stands on the same edge as the others.
        Box(
            Modifier.fillMaxSize().padding(bottom = CARD_EDGE).ledge(C.line, CARD_EDGE, corner).clip(RoundedCornerShape(corner)).background(C.bgSoft),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f).padding((w * 0.1f).dp)) {
                scale(size.width / 200f, Offset.Zero) { drawLayers(ls, res, 0.9f, tintFilter) }
            }
            if (label) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)) {
                    T(if (craftable) "Craft" else def.rarity.label, 12, if (craftable) C.greenDk else C.faint, FontWeight.ExtraBold)
                }
            }
        }
    }
}
