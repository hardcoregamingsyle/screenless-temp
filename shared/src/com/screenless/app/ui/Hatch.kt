package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Nest
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.sin

/** How far down the ground is that the egg and the pet stand on. */
private const val GROUND = 0.6f

private val LOVE = listOf(Color(0xFFFF7EA8), Color(0xFFFFB3CC), Color(0xFFFF5C8A))

/** A pet says hello: a squeak in its own voice and a few hearts. */
internal fun greet(id: String, fx: Fx, x: Float, y: Float, times: Int) {
    val voice = 0.8f + (id.hashCode() and 7) * 0.06f
    Feel.play("chirp", rate = voice + (times % 3) * 0.08f)
    Feel.buzz(Buzz.CLICK, 0.7f)
    fx.burst(6, x, y, LOVE, Bit.HEART, speed = 26f, size = 1.7f, life = 0.9f, up = 26f, gravity = -8f)
}

/** The dark room with something in the middle that the reveals share. */
@Composable
private fun Room(tint: Color, fx: Fx, glow: () -> Float, onTap: () -> Unit, inset: Modifier, content: @Composable BoxScope.(w: Dp, h: Dp) -> Unit) {
    val clock = rememberClock()
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(STAGE_TOP, lerp(STAGE_LOW, tint, 0.22f))))
            .pointerInput(Unit) { detectTapGestures(onPress = { onTap() }) },
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(fx.shaken(inset.widthIn(max = 560.dp).fillMaxSize())) {
            Rays(tint, clock, y = GROUND - 0.12f, power = glow)
            content(maxWidth, maxHeight)
            FxLayer(fx)
        }
    }
}

/**
 * The egg opens. Every tap cracks it further, and left alone it gets there by itself. What comes out was
 * settled long before, so the build-up never promises more than is inside.
 */
@Composable
fun HatchScreen(hatched: Nest.Hatched, inset: Modifier = Modifier, onDone: () -> Unit) {
    val card = remember { Cards.byId.getValue(hatched.id) }
    val main = card.power.main()
    val tint = card.rarity.tint()
    val clock = rememberClock()
    val fx = remember { Fx(61) }
    val taps = remember { Channel<Unit>(3, BufferOverflow.DROP_OLDEST) }
    var crack by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val glow = remember { Animatable(0.25f) }
    val squash = remember { Animatable(0f) }
    val shiver = remember { Animatable(0f) }
    val split = remember { Animatable(0f) }
    val grow = remember { Animatable(0f) }
    val ghost = remember { Animatable(1f) }
    val jump = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Asked every time: the height is not known until the first frame is drawn.
        fun y() = fx.height * (GROUND - 0.12f)
        for (c in 1..3) {
            beat(if (c == 1) 2600 else 1500, taps)
            crack = c
            Feel.play("crack", rate = 0.85f + c * 0.16f)
            Feel.buzz(if (c == 3) Buzz.HEAVY else Buzz.HIT, 0.5f + c * 0.16f)
            fx.shake(0.8f + c * 0.7f)
            fx.burst(8 + c * 7, 50f, y(), listOf(main.lighten(0.5f), Color.White, card.power.deep()), Bit.PAPER, speed = 60f + c * 16f, size = 1.4f)
            launch(RealTime) { glow.animateTo(0.25f + c * 0.22f, tween(260)) }
            launch(RealTime) {
                squash.snapTo(1f)
                squash.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 420f))
            }
            pause(180)
        }
        // One held breath.
        Feel.play("charge", rate = 1.2f, volume = 0.8f)
        fx.gather(46, 50f, y(), 52f, listOf(main.lighten(0.6f), Color.White, C.gold), Bit.SPARK, 0.7f, 1.5f)
        launch(RealTime) { glow.animateTo(1.2f, tween(760)) }
        launch(RealTime) { shiver.animateTo(1f, tween(700)) }
        for (k in 0 until 4) {
            Feel.buzz(Buzz.HEART, 0.4f + k * 0.2f)
            pause(190)
        }
        open = true
        Feel.play("hatch")
        Feel.buzz(Buzz.LAUNCH)
        fx.freeze(90)
        fx.flash(0.55f)
        fx.shake(4f)
        fx.ring(50f, y(), 58f, Color.White, 0.6f)
        fx.ring(50f, y(), 88f, main, 0.9f)
        fx.burst(46, 50f, y(), listOf(main.lighten(0.5f), main, card.power.deep()), Bit.PAPER, speed = 130f, size = 2.2f, life = 1.2f, up = 30f)
        fx.burst(40, 50f, y(), listOf(Color.White, C.gold), Bit.STAR, speed = 120f, size = 1.7f, life = 1f)
        launch(RealTime) { split.animateTo(1f, tween(720, easing = LinearOutSlowInEasing)) }
        grow.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 170f, visibilityThreshold = 0.02f))
        rarityFeel(card.rarity.ordinal)
        fx.burst(14 + card.rarity.ordinal * 22, 50f, y(), listOf(tint, Color.White, C.gold), Bit.STAR, speed = 110f, size = 1.7f, life = 1.1f)
        if (card.rarity.ordinal >= Rarity.RARE.ordinal) fx.rain(40 + card.rarity.ordinal * 25, listOf(tint, C.gold, main, Color.White))
        launch(RealTime) { glow.animateTo(0.8f, tween(900)) }
        ghost.animateTo(0f, tween(460))
        shown = true
        drain(taps)
        var n = 0
        while (true) {
            taps.receive()
            greet(hatched.id, fx, 50f, y() - 8f, n++)
            launch(RealTime) { hop(jump) }
        }
    }

    Room(if (open) lerp(main, tint, 0.5f) else main, fx, { glow.value }, { taps.trySend(Unit) }, inset) { w, h ->
        val egg = minOf(w * 0.54f, h * 0.31f)
        // A baby fills only part of its square, so the square can be big.
        val pet = minOf(w * 0.92f, h * 0.43f)
        Box(
            Modifier.offset(x = w * 0.27f, y = h * GROUND - w * 0.04f).size(w * 0.46f, w * 0.09f)
                .drawBehind { drawOval(Color.Black.copy(alpha = 0.32f)) },
        )
        if (open) {
            // Its half of the shell starts as wide as the egg was, so the bottom of the egg seems to stay put.
            val shell = 1.9f * (egg / pet)
            PetArt(
                hatched.id, 0, pet, clock,
                Modifier.offset(x = (w - pet) / 2, y = h * GROUND - pet * 0.94f).graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.94f)
                    val g = shell + (1f - shell) * grow.value.coerceAtMost(1f)
                    scaleX = g
                    scaleY = g
                    // The shell reaches a little below the feet, and it starts level with the egg.
                    val lift = (1f - grow.value.coerceAtMost(1f)) * 0.0407f * shell
                    translationY = -(jump.value.coerceAtLeast(0f) * 0.22f + lift) * size.height
                },
                squash = { -jump.value * 0.6f }, ghost = { ghost.value }, rise = { 0.4f + 0.6f * grow.value },
            )
        }
        if (split.value < 1f) {
            EggArt(
                card.power, clock,
                Modifier.offset(x = (w - egg) / 2, y = h * GROUND - egg * 1.1f).width(egg).graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.92f)
                    scaleX = 1f + squash.value * 0.13f
                    scaleY = 1f - squash.value * 0.13f
                    if (!Feel.calm) translationX = sin(clock.value * 70f) * shiver.value * size.width * 0.03f
                    // It stays solid while it flies and fades at the end. Drawn piece by piece, or it would be cut off at its own edges.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = 1f - split.value * split.value * split.value
                },
                warm = 0.75f + crack * 0.08f, crack = crack, light = main.lighten(0.6f), lower = !open, split = { split.value },
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = h * 0.05f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!shown) {
                T(if (crack == 0) "It's hatching!" else if (crack < 3) "Keep going!" else " ", 32, Color.White, FontWeight.Black, align = TextAlign.Center)
                if (crack == 0) T("You kept it warm by leaving your phone alone.", 15, Color(0xFFCBD3FF), FontWeight.Bold, align = TextAlign.Center)
            } else {
                Pill(card.rarity.label.uppercase(), tint, modifier = Modifier.appear())
                Spacer(Modifier.height(6.dp))
                T(card.name, 32, Color.White, FontWeight.Black, Modifier.appear(1), TextAlign.Center)
                T(card.flavor, 14, Color(0xFFCBD3FF), FontWeight.Bold, Modifier.appear(2), TextAlign.Center)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (shown) {
                if (hatched.isNew) {
                    T("It lives in your valley now", 18, Color.White, FontWeight.Black, Modifier.appear(3), TextAlign.Center)
                    T("${stageLine(0)}.", 14, Color(0xFFCBD3FF), FontWeight.Bold, Modifier.appear(4), TextAlign.Center)
                } else {
                    Row(Modifier.appear(3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        T("+${hatched.gems}", 26, Color.White, FontWeight.Black)
                        Icon("gem", 28.dp)
                    }
                    T("Every pet is already home, so this one left you gems.", 14, Color(0xFFCBD3FF), FontWeight.Bold, Modifier.appear(4), TextAlign.Center)
                }
                Spacer(Modifier.height(14.dp))
                Chunky(if (hatched.isNew) "WELCOME HOME" else "THANK YOU", onDone, Modifier.fillMaxWidth().appear(5))
            } else if (crack < 3) {
                T("Tap the egg", 20, C.gold, FontWeight.Black, Modifier.padding(bottom = 40.dp).graphicsLayer {
                    val s = 1f + 0.07f * sin(clock.value * 8f)
                    scaleX = s
                    scaleY = s
                })
            }
        }
    }
}

/** A pet turns white, swells, and comes out bigger. */
@Composable
fun GrowScreen(grew: Nest.Grew, inset: Modifier = Modifier, onDone: () -> Unit) {
    val card = remember { Cards.byId.getValue(grew.id) }
    val gold = grew.stage >= 2
    val tint = if (gold) C.gold else card.power.main()
    val clock = rememberClock()
    val fx = remember { Fx(71) }
    val taps = remember { Channel<Unit>(3, BufferOverflow.DROP_OLDEST) }
    var stage by remember { mutableIntStateOf(grew.stage - 1) }
    var shown by remember { mutableStateOf(false) }
    val glow = remember { Animatable(0.2f) }
    val ghost = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    val jump = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Asked every time: the height is not known until the first frame is drawn.
        fun y() = fx.height * (GROUND - 0.14f)
        beat(1100, taps)
        Feel.play("evolve")
        launch(RealTime) { ghost.animateTo(1f, tween(480)) }
        launch(RealTime) { glow.animateTo(1.25f, tween(2000)) }
        // The two shapes trade places, faster and faster, but never fast enough to flicker.
        var step = 360f
        var spent = 0f
        while (spent < 1900f) {
            pause(step.toInt())
            spent += step
            stage = if (stage == grew.stage) grew.stage - 1 else grew.stage
            Feel.buzz(Buzz.HEART, 0.3f + 0.6f * (spent / 1900f).coerceAtMost(1f))
            fx.gather(9, 50f, y(), 46f, listOf(tint, Color.White), Bit.SPARK, 0.4f, 1.3f)
            step = (step * 0.86f).coerceAtLeast(175f)
        }
        stage = grew.stage
        Feel.play("perfect")
        Feel.buzz(if (gold) Buzz.MYTHIC else Buzz.EPIC)
        fx.freeze(90)
        fx.flash(0.55f)
        fx.shake(3.4f)
        fx.ring(50f, y(), 60f, Color.White, 0.6f)
        fx.ring(50f, y(), 92f, tint, 0.9f)
        fx.burst(80, 50f, y(), listOf(tint, C.gold, Color.White), Bit.STAR, speed = 145f, size = 2f, life = 1.3f)
        fx.rain(70, listOf(tint, C.gold, Color.White, card.power.deep().lighten(0.3f)))
        launch(RealTime) {
            pop.snapTo(1f)
            pop.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 200f))
        }
        launch(RealTime) { glow.animateTo(0.8f, tween(900)) }
        ghost.animateTo(0f, tween(520))
        shown = true
        drain(taps)
        var n = 0
        while (true) {
            taps.receive()
            greet(grew.id, fx, 50f, y() - 8f, n++)
            launch(RealTime) { hop(jump) }
        }
    }

    Room(tint, fx, { glow.value }, { taps.trySend(Unit) }, inset) { w, h ->
        val pet = minOf(w * 0.72f, h * 0.44f)
        Box(
            Modifier.offset(x = w * 0.27f, y = h * GROUND - w * 0.04f).size(w * 0.46f, w * 0.09f)
                .drawBehind { drawOval(Color.Black.copy(alpha = 0.32f)) },
        )
        PetArt(
            grew.id, stage, pet, clock,
            Modifier.offset(x = (w - pet) / 2, y = h * GROUND - pet * 0.94f).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.94f)
                val s = 1f + pop.value * 0.3f
                scaleX = s
                scaleY = s
                translationY = -jump.value.coerceAtLeast(0f) * size.height * 0.22f
            },
            squash = { -jump.value * 0.6f }, ghost = { ghost.value },
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = h * 0.05f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!shown) {
                T("Something is happening to ${card.name}...", 26, Color.White, FontWeight.Black, align = TextAlign.Center)
            } else {
                Pill(Nest.STAGES[grew.stage].uppercase(), tint, C.ink, Modifier.appear())
                Spacer(Modifier.height(6.dp))
                T(if (gold) "${card.name} turned golden!" else "${card.name} grew up!", 30, Color.White, FontWeight.Black, Modifier.appear(1), TextAlign.Center)
            }
        }
        if (shown) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val min = if (gold) Nest.GOLD_MIN else Nest.GROWN_MIN
                T(
                    "${min / 60} hours of locked phone since it hatched. " + if (gold) "This is as golden as it gets." else "At ${Nest.GOLD_MIN / 60} hours it turns golden.",
                    14, Color(0xFFCBD3FF), FontWeight.Bold, Modifier.appear(3), TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Chunky("LOOK AT YOU GO", onDone, Modifier.fillMaxWidth().appear(4))
            }
        }
    }
}

/**
 * The egg in the nest and how far along it is, for dark cards. [extra] is what a lock that was picked but not
 * done yet would add; it shows as a paler stretch.
 */
@Composable
fun EggRow(s: GameState, modifier: Modifier = Modifier, extra: Int = 0, onOpen: (() -> Unit)? = null) {
    val clock = rememberClock()
    val power = Nest.power(s)
    val left = Nest.left(s.nest)
    val share = Nest.share(s.nest)
    val more = ((s.nest.warm + extra) / Nest.need(s.nest.no)).toFloat().coerceIn(share, 1f)
    val tint = power.main()
    Row(
        modifier.fillMaxWidth().then(if (onOpen != null) Modifier.bouncy(onOpen, pressedScale = 0.98f) else Modifier)
            .background(Color(0xFF283169), RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EggArt(power, clock, Modifier.width(32.dp), warm = share)
        Column(Modifier.weight(1f)) {
            T(
                when {
                    left == 0 -> "It is about to hatch!"
                    extra >= left -> "This lock hatches the egg!"
                    else -> "Hatches in $left locked ${if (left == 1) "minute" else "minutes"}"
                },
                13, if (left == 0 || extra >= left) C.gold else Color.White, FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(Color(0xFF141A44))) {
                if (more > share) Box(Modifier.fillMaxHeight().fillMaxWidth(more).clip(CircleShape).background(tint.copy(alpha = 0.4f)))
                if (share > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceAtLeast(0.03f)).clip(CircleShape).background(Brush.horizontalGradient(listOf(tint, tint.lighten(0.45f)))))
            }
        }
        if (onOpen != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                T("${s.nest.pets.size}", 16, Color.White, FontWeight.Black)
                T(if (s.nest.pets.size == 1) "pet" else "pets", 11, Color(0xFFAEB8F0), FontWeight.ExtraBold)
            }
        }
    }
}
