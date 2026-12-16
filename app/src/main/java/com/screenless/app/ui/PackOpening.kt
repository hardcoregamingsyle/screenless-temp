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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

/** Full-screen pack ceremony: hold to rip, burst, flip each card, then a summary. */
@Composable
fun PackOpening(result: PackResult, onDone: () -> Unit) {
    val color = tierColor(result.tier)
    var stage by remember { mutableIntStateOf(0) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(tierTint(result.tier), Color.White), radius = 1400f))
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
    val bob by tr.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "bob",
    )
    LaunchedEffect(pressed) {
        if (pressed) {
            prog.animateTo(1f, tween(((1f - prog.value) * 1400f).toInt().coerceAtLeast(1), easing = LinearEasing))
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
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        T("${Rules.TIER_NAMES[tier]} pack", 30, tierDark(tier), FontWeight.Black, align = TextAlign.Center)
        T("Hold the pack to rip it open", 15, C.sub, FontWeight.Bold, align = TextAlign.Center)
        Spacer(Modifier.height(30.dp))
        Box(
            Modifier
                .size(260.dp)
                .graphicsLayer {
                    val p = prog.value
                    rotationZ = sin(wob * 2f * PI.toFloat()) * p * 5f
                    val s = 1f + p * 0.16f
                    scaleX = s; scaleY = s
                    translationY = -bob * 10f * density * (1f - p)
                }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(color.copy(alpha = 0.14f), r)
                drawArc(
                    color, -90f, 360f * prog.value, false,
                    topLeft = Offset(size.width * 0.02f, size.height * 0.02f),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.96f, size.height * 0.96f),
                    style = Stroke(width = 14f, cap = StrokeCap.Round),
                )
            }
            PackIcon(tier, 190.dp)
            if (prog.value > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.45f * prog.value), androidx.compose.foundation.shape.CircleShape))
        }
        Spacer(Modifier.height(30.dp))
        T(
            "Skip the ripping", 14, C.faint, FontWeight.Bold,
            modifier = Modifier.clickable { onRip() }.padding(12.dp),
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
    isNew: Boolean,
    flipped: Boolean,
    building: Boolean,
    big: Boolean,
    glow: Color,
    onTap: () -> Unit,
) {
    val def = Cards.byId.getValue(cardId)
    val tilt = rememberTilt()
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
            .width(270.dp)
            .graphicsLayer {
                rotationY = angle
                cameraDistance = 16f * density
                if (building) {
                    translationX = shake * 5f * density
                    rotationZ = shake * 1.5f
                }
            }
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onTap() },
    ) {
        if (angle <= 90f) {
            CardBack(Modifier.fillMaxWidth(), glow = if (building || (big && !flipped)) glow else null)
        } else {
            Box(Modifier.graphicsLayer { rotationY = 180f }) {
                CardFace(def, Modifier.fillMaxWidth(), finish = finish, serial = serial, tilt = tilt, isNew = isNew)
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
    val rc = def.rarity.tint()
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
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in result.pulls.indices) {
                    Box(Modifier.size(if (i == idx) 22.dp else 8.dp, 8.dp).background(if (i <= idx) C.green else C.line, androidx.compose.foundation.shape.CircleShape))
                }
            }
            Spacer(Modifier.height(16.dp))
            key(idx) {
                FlipCard(pull.cardId, pull.finish, pull.serial, pull.isNew, flipped, building, big, rc, ::onTap)
            }
            Spacer(Modifier.height(18.dp))
            if (flipped) {
                if (pull.isNew) Pill("NEW CARD", C.green) else Pill("Duplicate  +${pull.shards} ${if (pull.shards == 1) "shard" else "shards"}", C.bgSoft, C.sub)
                Spacer(Modifier.height(6.dp))
                T(def.name, 22, C.ink, FontWeight.Black, align = TextAlign.Center)
                T(def.flavor, 13, C.sub, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
                Spacer(Modifier.height(10.dp))
                T(if (idx < result.pulls.lastIndex) "Tap for the next card" else "Tap to see them all", 13, C.faint, FontWeight.Bold)
            } else {
                T(if (building) "Something's happening…" else "Tap to flip", 16, C.sub, FontWeight.Bold)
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
    val best = result.pulls.maxOf { Cards.byId.getValue(it.cardId).rarity.ordinal }
    var burst by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { burst = 1 }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            T("Pack opened", 30, C.ink, FontWeight.Black)
            T("$newCount new" + if (shards > 0) "  ·  +$shards shards" else "", 15, C.sub, FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                for (row in result.pulls.chunked(3)) {
                    Row(Modifier.fillMaxWidth()) {
                        for (pull in row) {
                            Column(Modifier.weight(1f).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                CardFace(Cards.byId.getValue(pull.cardId), Modifier.fillMaxWidth(), finish = pull.finish, serial = pull.serial, isNew = pull.isNew)
                                Spacer(Modifier.height(4.dp))
                                if (!pull.isNew) T("+${pull.shards} ${if (pull.shards == 1) "shard" else "shards"}", 11, C.sub, FontWeight.Bold)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f).padding(4.dp)) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Chunky("COLLECT", onDone, Modifier.fillMaxWidth())
        }
        if (best >= Rarity.RARE.ordinal) Confetti(burst, Modifier.fillMaxSize())
    }
}
