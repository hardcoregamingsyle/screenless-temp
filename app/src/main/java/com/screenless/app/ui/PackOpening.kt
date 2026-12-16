package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.screenless.app.data.Cards
import com.screenless.app.data.Rarity
import com.screenless.app.engine.PackResult
import com.screenless.app.engine.Rules
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

fun tierColor(tier: Int): Color = when (tier) {
    0 -> C.green
    1 -> C.blue
    2 -> C.purple
    else -> C.gold
}

private fun Color.shade(f: Float) = Color(red * f, green * f, blue * f, alpha)

/** Full-screen pack ceremony: hold to rip, burst, flip each card, then a summary. */
@Composable
fun PackOpening(result: PackResult, onDone: () -> Unit) {
    val color = tierColor(result.tier)
    var stage by remember { mutableIntStateOf(0) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(color.copy(alpha = 0.3f), C.bg), radius = 1500f))
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        when (stage) {
            0 -> RipStage(result.tier, color) { stage = 1 }
            1 -> BurstStage(color) { stage = 2 }
            2 -> RevealStage(result) { stage = 3 }
            else -> SummaryStage(result, onDone)
        }
    }
}

@Composable
private fun PackArt(tier: Int, color: Color, progress: Float, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                Brush.verticalGradient(listOf(color, color.shade(0.55f))),
                Offset.Zero, Size(w, h), CornerRadius(w * 0.09f),
            )
            // diagonal foil stripes
            for (i in 0 until 5) {
                val x = w * (i * 0.28f - 0.2f)
                drawLine(Color(0x22FFFFFF), Offset(x, h), Offset(x + w * 0.5f, 0f), strokeWidth = w * 0.07f)
            }
            // crimped edges
            val teeth = 16
            val tw = w / teeth
            for (i in 0 until teeth) {
                val top = Path().apply {
                    moveTo(i * tw, 0f); lineTo((i + 0.5f) * tw, h * 0.03f); lineTo((i + 1) * tw, 0f); close()
                }
                val bot = Path().apply {
                    moveTo(i * tw, h); lineTo((i + 0.5f) * tw, h * 0.97f); lineTo((i + 1) * tw, h); close()
                }
                drawPath(top, Color(0x66000000))
                drawPath(bot, Color(0x66000000))
            }
            // charge-up glow
            if (progress > 0f) {
                drawRoundRect(
                    Color.White.copy(alpha = 0.55f * progress),
                    Offset.Zero, Size(w, h), CornerRadius(w * 0.09f),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🌱", fontSize = 76.sp)
            Text("SCREENLESS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(Rules.TIER_NAMES[tier].uppercase() + " PACK", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("★".repeat(tier + 1), color = Color(0xFFFFF3B0), fontSize = 20.sp)
        }
    }
}

@Composable
private fun RipStage(tier: Int, color: Color, onRip: () -> Unit) {
    val ctx = LocalContext.current
    val prog = remember { Animatable(0f) }
    var pressed by remember { mutableStateOf(false) }
    val tr = rememberInfiniteTransition(label = "wob")
    val wob by tr.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(70, easing = LinearEasing), RepeatMode.Restart),
        label = "wobble",
    )
    LaunchedEffect(pressed) {
        if (pressed) {
            prog.animateTo(1f, tween(((1f - prog.value) * 1500f).toInt().coerceAtLeast(1), easing = LinearEasing))
            if (prog.value >= 0.999f) onRip()
        } else {
            prog.animateTo(0f, tween(250))
        }
    }
    LaunchedEffect(pressed) {
        while (pressed) {
            Haptics.tick(ctx, (40 + prog.value * 215).toInt())
            delay((140 - prog.value * 90).toLong())
        }
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        T("Your ${Rules.TIER_NAMES[tier]} Pack", 26, color, FontWeight.ExtraBold, align = TextAlign.Center)
        T("Press and hold to rip it open", 14, C.dim, align = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        PackArt(
            tier, color, prog.value,
            Modifier
                .size(230.dp, 340.dp)
                .graphicsLayer {
                    val p = prog.value
                    rotationZ = sin(wob * 2f * PI.toFloat()) * p * 4f
                    scaleX = 1f + p * 0.12f
                    scaleY = 1f + p * 0.12f
                }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    })
                },
        )
        Spacer(Modifier.height(28.dp))
        T(
            "or tap here to open instantly", 13, C.dim,
            modifier = Modifier.clickable { onRip() }.padding(10.dp),
        )
    }
}

@Composable
private fun BurstStage(color: Color, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Haptics.rip(ctx)
        p.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val c = center
        val maxR = size.maxDimension
        val v = p.value
        for (i in 0 until 36) {
            val a = i * (2f * PI.toFloat() / 36f)
            val r0 = maxR * 0.05f + v * maxR * 0.2f
            val r1 = r0 + v * maxR * 0.6f
            drawLine(
                color.copy(alpha = (1f - v).coerceIn(0f, 1f)),
                Offset(c.x + cos(a) * r0, c.y + sin(a) * r0),
                Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
                strokeWidth = 6f + 14f * (1f - v),
                cap = StrokeCap.Round,
            )
        }
        drawRect(Color.White.copy(alpha = (1f - v * 1.6f).coerceIn(0f, 1f)))
    }
}

@Composable
private fun Sparks(trigger: Int, color: Color, count: Int, modifier: Modifier = Modifier) {
    val p = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            p.snapTo(0f)
            p.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier) {
        val v = p.value
        if (v < 1f) {
            val rnd = Random(trigger)
            repeat(count) {
                val a = rnd.nextFloat() * 2f * PI.toFloat()
                val sp = 0.3f + rnd.nextFloat() * 0.7f
                val r = size.minDimension * 0.85f * sp * v
                drawCircle(
                    color.copy(alpha = (1f - v).coerceIn(0f, 1f)),
                    4f + rnd.nextFloat() * 9f,
                    Offset(center.x + cos(a) * r, center.y + sin(a) * r),
                )
            }
        }
    }
}

@Composable
private fun FlipCard(
    cardId: String,
    finish: Int,
    serial: Int,
    flipped: Boolean,
    building: Boolean,
    big: Boolean,
    glow: Color,
    onTap: () -> Unit,
) {
    val def = Cards.byId.getValue(cardId)
    val tilt by rememberTilt()
    val angle by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(if (big) 700 else 380, easing = FastOutSlowInEasing),
        label = "flip",
    )
    val density = LocalDensity.current.density
    val tr = rememberInfiniteTransition(label = "shake")
    val shake by tr.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60, easing = LinearEasing), RepeatMode.Reverse),
        label = "shk",
    )
    Box(
        Modifier
            .width(268.dp)
            .graphicsLayer {
                rotationY = angle
                cameraDistance = 16f * density
                if (building) {
                    translationX = shake * 5f * density
                    rotationZ = shake * 1.5f
                }
            }
            .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { onTap() },
    ) {
        if (angle <= 90f) {
            CardBack(Modifier.fillMaxWidth(), glow = if (building || (big && !flipped)) glow else null)
        } else {
            Box(Modifier.graphicsLayer { rotationY = 180f }) {
                CardFace(def, finish, serial, Modifier.fillMaxWidth(), tilt = tilt)
            }
        }
    }
}

@Composable
private fun RevealStage(result: PackResult, onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var idx by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var building by remember { mutableStateOf(false) }
    var burstKey by remember { mutableIntStateOf(0) }
    val flash = remember { Animatable(0f) }

    val pull = result.pulls[idx]
    val def = Cards.byId.getValue(pull.cardId)
    val rc = Color(def.rarity.color)
    val big = def.rarity.ordinal >= Rarity.EPIC.ordinal

    fun reveal() {
        flipped = true
        building = false
        Haptics.reveal(ctx, def.rarity)
        burstKey += 1
        if (big) scope.launch {
            flash.snapTo(if (def.rarity == Rarity.MYTHIC) 0.8f else 0.45f)
            flash.animateTo(0f, tween(700))
        }
    }

    fun onTap() {
        if (building) return
        if (!flipped) {
            if (big) {
                building = true
                Haptics.buildup(ctx, def.rarity)
                scope.launch {
                    delay(if (def.rarity == Rarity.MYTHIC) 1800L else 1050L)
                    reveal()
                }
            } else {
                reveal()
            }
        } else if (idx < result.pulls.lastIndex) {
            idx += 1
            flipped = false
        } else {
            onFinish()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            T("Card ${idx + 1} of ${result.pulls.size}", 14, C.dim)
            Spacer(Modifier.height(14.dp))
            key(idx) {
                FlipCard(pull.cardId, pull.finish, pull.serial, flipped, building, big, rc, ::onTap)
            }
            Spacer(Modifier.height(18.dp))
            if (flipped) {
                if (pull.isNew) Pill("NEW!", C.green) else Pill("Duplicate  +${pull.shards} shards", C.surface2, C.text)
                Spacer(Modifier.height(6.dp))
                T(def.name, 18, C.text, FontWeight.ExtraBold, align = TextAlign.Center)
                T(def.flavor, 13, C.dim, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
            } else {
                T(if (building) "..." else "Tap to flip", 15, C.dim)
            }
            Spacer(Modifier.height(10.dp))
            if (flipped) {
                T(if (idx < result.pulls.lastIndex) "Tap for the next card" else "Tap to see them all", 12, C.dim)
            }
        }
        Sparks(
            burstKey, rc,
            when (def.rarity) {
                Rarity.COMMON -> 0
                Rarity.RARE -> 16
                Rarity.EPIC -> 40
                Rarity.MYTHIC -> 80
            },
            Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))
    }
}

@Composable
private fun SummaryStage(result: PackResult, onDone: () -> Unit) {
    val shards = result.pulls.sumOf { it.shards }
    val newCount = result.pulls.count { it.isNew }
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        T("Pack opened!", 26, C.gold, FontWeight.ExtraBold)
        T("$newCount new" + if (shards > 0) "  ·  +$shards shards" else "", 14, C.dim)
        Spacer(Modifier.height(14.dp))
        for (row in result.pulls.chunked(3)) {
            Row(Modifier.fillMaxWidth()) {
                for (pull in row) {
                    Column(Modifier.weight(1f).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CardFace(Cards.byId.getValue(pull.cardId), pull.finish, pull.serial, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        if (pull.isNew) Pill("NEW", C.green) else T("+${pull.shards} shards", 11, C.dim)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f).padding(4.dp)) }
            }
        }
        Spacer(Modifier.weight(1f))
        Chunky("COLLECT", onDone, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
    }
}
