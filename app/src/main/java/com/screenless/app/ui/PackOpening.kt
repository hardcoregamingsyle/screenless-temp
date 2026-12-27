package com.screenless.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.Rarity
import com.screenless.app.engine.PackResult
import com.screenless.app.engine.Rules
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Full-screen pack ceremony: tear it open with your finger, flip each card, then a summary. */
@Composable
fun PackOpening(result: PackResult, onDone: () -> Unit) {
    var stage by remember { mutableIntStateOf(0) }
    val fx = remember { Fx(21) }
    Box(
        Modifier
            .fillMaxSize()
            .background(C.night900)
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(fx.shaken(Modifier.widthIn(max = 560.dp).fillMaxSize())) {
            when (stage) {
                0 -> TearStage(result.tier, fx) { stage = 1 }
                1 -> RevealStage(result, fx) { stage = 2 }
                else -> SummaryStage(result, fx, onDone)
            }
            FxLayer(fx)
        }
    }
}

/** How far down the pack the tear runs, as a share of its height. */
private const val TEAR_Y = 0.235f

/** How far across the icon the tear has come. The pack itself fills only the middle of it. */
private fun tearX(torn: Float) = 0.1875f + 0.625f * torn

@Composable
private fun TearStage(tier: Int, fx: Fx, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    val clock = rememberClock()
    val color = tierColor(tier)
    // Only an Epic or Mythic pack gets the light and the confetti.
    val grand = tier >= 2
    val torn = remember { Animatable(0f) }
    val off = remember { Animatable(0f) }
    var notch by remember { mutableIntStateOf(0) }
    var going by remember { mutableStateOf(false) }
    // The whole stage and the pack on it, so the sparks fly from where the pack really is.
    val places = remember { arrayOfNulls<LayoutCoordinates>(2) }

    /** A point on the pack, given as shares of its size, in the units of [fx]. */
    fun at(x: Float, y: Float): Offset {
        val stage = places[0]?.takeIf { it.isAttached && it.size.width > 0 }
        val pack = places[1]?.takeIf { it.isAttached }
        if (stage == null || pack == null) return Offset(50f, fx.height * 0.46f)
        return stage.localPositionOf(pack, Offset(pack.size.width * x, pack.size.height * y)) / (stage.size.width / 100f)
    }

    fun open() {
        if (going) return
        going = true
        scope.launch {
            torn.animateTo(1f, tween(((1f - torn.value) * 260f).toInt().coerceAtLeast(1)))
            Feel.play("rip")
            Feel.play("burst", volume = 0.8f)
            Feel.buzz(Buzz.RIP)
            fx.freeze(60)
            fx.shake(2.4f)
            fx.flash(0.45f)
            val y = at(0.5f, 0.5f).y
            fx.ring(50f, y, 60f, color, 0.6f)
            fx.burst(34, 50f, y, listOf(color, C.gold, Color.White), Bit.SPARK, speed = 130f, size = 1.8f)
            if (grand) fx.burst(26, 50f, y, listOf(color, tierDark(tier)), Bit.PAPER, speed = 100f, size = 1.7f, life = 1.2f, up = 25f)
            off.animateTo(1f, tween(420, easing = FastOutLinearInEasing))
            onOpen()
        }
    }

    Column(
        Modifier.fillMaxSize().onGloballyPositioned { places[0] = it }.statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        T("${Rules.TIER_NAMES[tier]} pack", 28, Color.White, FontWeight.ExtraBold, align = TextAlign.Center)
        T("Drag across the top to tear it", 16, C.nightText, align = TextAlign.Center)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(290.dp)
                    .graphicsLayer {
                        val p = torn.value
                        translationY = sin(clock.value * 2.4f) * 7f * density * (1f - p)
                        rotationZ = sin(clock.value * (18f + p * 40f)) * p * 2.2f * (if (Feel.calm) 0f else 1f)
                        val s = 1f + p * 0.07f - off.value * 0.5f
                        scaleX = s; scaleY = s
                        alpha = 1f - off.value
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = { if (torn.value >= 0.7f) open() else if (!going) scope.launch { torn.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 300f)); notch = 0 } },
                            onDragCancel = { if (!going) scope.launch { torn.animateTo(0f, tween(200)); notch = 0 } },
                        ) { change, dx ->
                            change.consume()
                            if (going) return@detectHorizontalDragGestures
                            val next = (torn.value + kotlin.math.abs(dx) / (size.width * 0.82f)).coerceIn(0f, 1f)
                            scope.launch { torn.snapTo(next) }
                            val k = (next * 14).toInt()
                            if (k > notch) {
                                notch = k
                                Feel.play("tick", rate = 0.8f + next * 1.1f)
                                Feel.buzz(Buzz.TICK, 0.35f + next * 0.65f)
                                val tip = at(tearX(next), TEAR_Y)
                                fx.burst(5, tip.x, tip.y, listOf(C.gold, Color.White, color), Bit.DOT, speed = 40f, size = 0.9f, life = 0.5f)
                            }
                            if (next >= 1f) open()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    // Light builds up behind a rare pack as it opens.
                    val p = torn.value
                    val r = size.minDimension / 2f
                    if (grand && p > 0f) {
                        for (i in 0 until 14) {
                            val a = i * 2f * PI.toFloat() / 14f + clock.value * 0.5f
                            drawLine(
                                C.gold.copy(alpha = 0.35f * p), center,
                                Offset(center.x + cos(a) * r * (0.7f + p * 0.7f), center.y + sin(a) * r * (0.7f + p * 0.7f)),
                                strokeWidth = 16f * p, cap = StrokeCap.Round,
                            )
                        }
                    }
                }
                // The body of the pack, below the tear.
                PackIcon(tier, 230.dp, Modifier.drawWithContent { clipRect(top = size.height * TEAR_Y) { this@drawWithContent.drawContent() } })
                // The part of the top still attached.
                PackIcon(tier, 230.dp, Modifier.drawWithContent {
                    clipRect(left = size.width * tearX(torn.value), bottom = size.height * TEAR_Y) { this@drawWithContent.drawContent() }
                })
                // The part already torn, curling away.
                PackIcon(tier, 230.dp, Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(tearX(torn.value), TEAR_Y)
                    rotationZ = -torn.value * 16f - off.value * 60f
                    translationY = -torn.value * 9f * density - off.value * 190f * density
                    translationX = off.value * 90f * density
                }.drawWithContent {
                    clipRect(right = size.width * tearX(torn.value), bottom = size.height * TEAR_Y) { this@drawWithContent.drawContent() }
                })
                Canvas(Modifier.size(230.dp).onGloballyPositioned { places[1] = it }) {
                    val y = size.height * TEAR_Y
                    val x0 = size.width * tearX(0f)
                    val x = size.width * tearX(torn.value)
                    if (torn.value > 0.01f) {
                        drawLine(C.gold.copy(alpha = 0.55f), Offset(x0, y), Offset(x, y), 18f, StrokeCap.Round)
                        drawLine(Color.White, Offset(x0, y), Offset(x, y), 7f, StrokeCap.Round)
                    } else {
                        // A finger-sized hint that slides along the tear.
                        val q = (clock.value * 0.55f) % 1f
                        drawCircle(Color.White.copy(alpha = 0.85f * sin(q * PI.toFloat())), 11f * density, Offset(size.width * tearX(q), y))
                    }
                }
            }
        }
        Quiet("Just open it", { open() }, color = C.nightText)
    }
}

@Composable
private fun FlipCard(
    cardId: String,
    finish: Int,
    serial: Int,
    turn: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    lift: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    trembling: Boolean,
    glow: Color?,
    onTap: () -> Unit,
) {
    val def = Cards.byId.getValue(cardId)
    val lean = rememberTilt()
    val clock = rememberClock()
    val scope = rememberCoroutineScope()
    val push = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val tilt = remember { derivedStateOf { Offset((lean.value.x + push.value.x).coerceIn(-1f, 1f), (lean.value.y + push.value.y).coerceIn(-1f, 1f)) } }
    val shine = remember { Animatable(0f) }
    val face = turn.value > 90f
    LaunchedEffect(face) { if (face) shine.animateTo(1f, tween(900, delayMillis = 160)) }
    Box(
        // The shape is set here and not only on the card inside, so it can shrink on a short screen.
        Modifier
            .widthIn(max = 270.dp)
            .aspectRatio(0.72f)
            .graphicsLayer {
                rotationY = turn.value + push.value.x * 26f
                rotationX = -(lean.value.y - 0.5f) * 9f - push.value.y * 22f
                cameraDistance = 14f * density
                val s = 1f + lift.value * 0.09f
                scaleX = s; scaleY = s
                translationY = -lift.value * 12f * density + sin(clock.value * 1.9f) * 3f * density
                if (trembling && !Feel.calm) {
                    translationX = sin(clock.value * 78f) * 2.4f * density
                    rotationZ = sin(clock.value * 61f) * 0.9f
                }
            }
            // A finger can turn it around in the light.
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { scope.launch { push.animateTo(Offset.Zero, spring(dampingRatio = 0.4f, stiffness = 260f)) } },
                    onDragCancel = { scope.launch { push.animateTo(Offset.Zero, spring(dampingRatio = 0.4f, stiffness = 260f)) } },
                ) { change, by ->
                    change.consume()
                    // Face up it is turned right round, so left and right arrive swapped.
                    val side = if (turn.value > 90f) -1f else 1f
                    val p = push.value + Offset(side * by.x / size.width, by.y / size.height) * 1.6f
                    scope.launch { push.snapTo(Offset(p.x.coerceIn(-1f, 1f), p.y.coerceIn(-1f, 1f))) }
                }
            }
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onTap() },
    ) {
        if (turn.value <= 90f) {
            CardBack(Modifier.fillMaxWidth(), glow = glow)
        } else {
            Box(Modifier.graphicsLayer { rotationY = 180f }) {
                CardFace(def, Modifier.fillMaxWidth(), finish = finish, serial = serial, tilt = tilt)
                Canvas(Modifier.matchParentSize().padding(bottom = 2.dp).clip(RoundedCornerShape(23.dp))) {
                    val p = shine.value
                    if (p > 0f && p < 1f) {
                        val x = size.width * (-0.6f + p * 2.4f)
                        drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), Offset(x, 0f), Offset(x + size.width * 0.4f, size.height * 0.28f)))
                    }
                }
            }
        }
    }
}

/** How bright the room gets for each rarity. */
private val LIGHT = floatArrayOf(0.4f, 0.75f, 1f, 1.35f)

@Composable
private fun RevealStage(result: PackResult, fx: Fx, onFinish: () -> Unit) {
    val scope = rememberCoroutineScope()
    var idx by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var trembling by remember { mutableStateOf(false) }
    var charge by remember { mutableFloatStateOf(0f) }

    val pull = result.pulls[idx]
    val def = Cards.byId.getValue(pull.cardId)
    val r = def.rarity
    val tint = r.tint()
    val big = r.ordinal >= Rarity.EPIC.ordinal
    val turn = remember(idx) { Animatable(0f) }
    val lift = remember(idx) { Animatable(0f) }
    val rise = remember(idx) { Animatable(1f) }
    val dim by animateColorAsState(if (trembling) Color.Black.copy(alpha = 0.6f) else Color.Transparent, tween(500), label = "dim")
    val clock = rememberClock()
    // The light only says how rare a card is once it is face up, or while the build for a truly rare one runs.
    val light by animateColorAsState(if (flipped || trembling) tint else C.nightText, tween(if (flipped) 120 else 500), label = "light")
    val power by animateFloatAsState(if (flipped) LIGHT[r.ordinal] else if (trembling) 0.3f + charge * 0.8f else 0.22f, tween(if (flipped) 160 else 400), label = "power")

    LaunchedEffect(idx) {
        Feel.play("swish", rate = 0.95f + idx * 0.06f, volume = 0.6f)
        rise.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 330f))
    }

    fun land() {
        flipped = true
        rarityFeel(r.ordinal)
        val y = fx.height * 0.45f
        val colors = listOf(tint, Color.White, C.gold)
        when (r) {
            Rarity.COMMON -> {
                fx.ring(50f, y, 40f, tint)
                fx.burst(16, 50f, y, listOf(tint, Color.White), Bit.DOT, speed = 80f, size = 1.2f)
            }
            Rarity.RARE -> {
                fx.ring(50f, y, 46f, tint)
                fx.burst(24, 50f, y, colors, Bit.SPARK, speed = 100f)
            }
            Rarity.EPIC -> {
                fx.freeze(80); fx.shake(1.6f)
                fx.ring(50f, y, 62f, tint, 0.6f)
                fx.burst(50, 50f, y, colors, Bit.STAR, speed = 125f, size = 1.8f, life = 1.1f)
            }
            Rarity.MYTHIC -> {
                fx.freeze(120); fx.shake(3.6f); fx.flash(0.6f)
                fx.ring(50f, y, 60f, C.gold, 0.6f)
                fx.ring(50f, y, 90f, Color.White, 0.9f)
                fx.burst(90, 50f, y, colors, Bit.STAR, speed = 150f, size = 2.2f, life = 1.5f)
                fx.burst(40, 50f, y, listOf(C.gold, C.goldDk), Bit.PAPER, speed = 120f, size = 1.8f, life = 1.9f, up = 40f)
            }
        }
    }

    fun onTap() {
        if (busy) return
        if (flipped) {
            if (idx < result.pulls.lastIndex) {
                flipped = false
                idx += 1
            } else {
                onFinish()
            }
            return
        }
        busy = true
        scope.launch {
            if (big) {
                // The build only ever happens for a card that really is this rare.
                trembling = true
                Feel.play("suspense")
                scope.launch { lift.animateTo(1f, tween(1500, easing = FastOutSlowInEasing)) }
                var gap = 430f
                var spent = 0f
                val total = if (r == Rarity.MYTHIC) 1700f else 1150f
                while (spent < total) {
                    charge = spent / total
                    Feel.buzz(Buzz.HEART, 0.45f + 0.55f * charge)
                    fx.burst(4, 50f, fx.height * 0.45f, listOf(tint, C.gold), Bit.DOT, speed = 90f, size = 0.9f, life = 0.6f, gravity = -20f)
                    pause(gap.toInt())
                    spent += gap
                    gap = (gap * 0.78f).coerceAtLeast(110f)
                }
                trembling = false
                // One beat of nothing. The hit lands harder out of silence.
                pause(200)
            } else {
                lift.animateTo(0.6f, tween(90))
            }
            Feel.play("flip")
            turn.animateTo(180f, tween(if (big) 380 else 250, easing = FastOutSlowInEasing))
            land()
            lift.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 380f))
            busy = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Beams are for the cards that are truly rare, and only once they show themselves.
        if (big && (flipped || trembling)) Rays(light, clock, y = 0.45f) { power }
        Box(Modifier.fillMaxSize().background(dim))
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in result.pulls.indices) {
                    Box(Modifier.size(if (i == idx) 24.dp else 8.dp, 8.dp).background(if (i <= idx) Color.White else C.nightSoft, CircleShape))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                key(idx) {
                    Box(Modifier.graphicsLayer {
                        translationY = rise.value * size.height * 0.7f
                        rotationZ = rise.value * 9f
                        alpha = (1.2f - rise.value).coerceIn(0f, 1f)
                    }) {
                        FlipCard(pull.cardId, pull.finish, pull.serial, turn, lift, trembling, if (big && !flipped) tint else null, ::onTap)
                    }
                }
            }
            Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
                if (flipped) {
                    Row(Modifier.appear(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // The card carries only its picture and name, so how rare it is gets said here.
                        T(if (r.run > 0 && pull.serial > 0) "${r.label} #${pull.serial} of ${r.run}" else r.label, 14, tint, FontWeight.ExtraBold)
                        if (pull.isNew) Pill("New card", C.gold, C.ink)
                        else Pill("Duplicate · +${pull.shards} ${if (pull.shards == 1) "shard" else "shards"}", C.nightSoft, Color.White)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
                if (flipped) T("\"${Cards.byId.getValue(pull.cardId).flavor}\"", 14, C.nightText, modifier = Modifier.appear(1), align = TextAlign.Center, maxLines = 2)
            }
            Spacer(Modifier.height(8.dp))
            Solid(
                if (!flipped) "Flip" else if (idx < result.pulls.lastIndex) "Next card" else "See them all",
                { onTap() },
                Modifier.fillMaxWidth().graphicsLayer { alpha = if (busy) 0f else 1f },
                tone = Tone.LIGHT,
            )
        }
    }
}

@Composable
private fun SummaryStage(result: PackResult, fx: Fx, onDone: () -> Unit) {
    val shards = result.pulls.sumOf { it.shards }
    val newCount = result.pulls.count { it.isNew }
    val best = result.pulls.maxOf { Cards.byId.getValue(it.cardId).rarity.ordinal }
    LaunchedEffect(Unit) {
        for (i in result.pulls.indices) {
            Feel.play("pop", rate = Feel.step(i + 2), volume = 0.8f)
            Feel.buzz(Buzz.TICK)
            pause(80)
        }
        if (best >= Rarity.EPIC.ordinal) {
            fx.rain(40, listOf(C.green, C.gold, C.blue))
        }
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        T("Pack opened", 28, Color.White, FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NightChip("navCards", "$newCount new")
            if (shards > 0) NightChip("star", "+$shards shards")
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
            result.pulls.withIndex().chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    for ((i, pull) in row) {
                        Box(Modifier.weight(1f).appear(i, 80L).padding(4.dp)) {
                            CardFace(Cards.byId.getValue(pull.cardId), Modifier.fillMaxWidth(), finish = pull.finish, serial = pull.serial, isNew = pull.isNew)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f).padding(4.dp)) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Solid("Collect", onDone, Modifier.fillMaxWidth(), tone = Tone.LIGHT)
    }
}

/** A count on a dark screen: its colour picture and the words, on a flat night tile. */
@Composable
private fun NightChip(icon: String, text: String) {
    Row(
        Modifier.background(C.night, RoundedCornerShape(50)).padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, 22.dp)
        T(text, 16, Color.White, FontWeight.ExtraBold)
    }
}
