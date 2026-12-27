package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.Rules
import kotlin.math.PI
import kotlin.math.sin

enum class Mood { HAPPY, HYPE, WORRIED, SAD, SLEEPY }

/**
 * Moss, the sloth. The app's mascot. Drawn from the vector set in [ArtData], so there are no image files,
 * and animated: breathing, blinking, a swaying sprout, a wave when he is excited.
 *
 * The sprout on his head grows with your charge and wilts when you are in debt.
 */
@Composable
fun Moss(
    mood: Mood,
    size: Dp,
    modifier: Modifier = Modifier,
    palette: String = "brown",
    hat: String = "none",
    leaf: String = "s1",
    animated: Boolean = true,
    wave: Boolean = false,
) {
    val pal = ArtData.PALETTES[palette] ?: ArtData.PALETTES.getValue("brown")
    val res: (String) -> Color = remember(palette) {
        { c -> if (c.startsWith("#")) Art.hex(c) else (pal[c]?.let { Art.hex(it) } ?: Color.Magenta) }
    }
    val shadow = remember { Art.mascot("shadow") }
    val body = remember { Art.mascot("body") }
    val feet = remember { Art.mascot("feet") }
    val armL = remember { Art.mascot("armL") }
    val armR = remember { Art.mascot("armR") }
    val head = remember { Art.mascot("head") }
    val eyesKey = when (mood) { Mood.HYPE -> "squint"; Mood.SLEEPY -> "closed"; else -> "open" }
    val eyeL = remember(eyesKey) { Art.mascot("eyes.$eyesKey.L") }
    val eyeR = remember(eyesKey) { Art.mascot("eyes.$eyesKey.R") }
    val mk = mood.name.lowercase()
    val mouth = remember(mk) { Art.mascot("mouth.$mk") }
    val brows = remember(mk) { Art.mascot("brows.$mk") }
    val extraKey = when (mood) { Mood.HYPE -> "sparkle"; Mood.WORRIED -> "sweat"; Mood.SAD -> "tear"; Mood.SLEEPY -> "zzz"; else -> "" }
    val extra = remember(extraKey) { if (extraKey.isEmpty()) emptyList() else Art.mascot("extra.$extraKey") }
    val leafL = remember(leaf) { Art.mascot("leaf.$leaf") }
    val hatL = remember(hat) { if (hat == "none") emptyList() else Art.mascot("hat.$hat") }

    // The big still parts are stamped. Eyes, brows and mouth are a few shapes each and stay drawn.
    val keys = remember(palette, leaf, hat) {
        listOf("shadow", "body", "feet", "armL", "armR", "head", "leaf.$leaf", "hat.$hat").map { "m.$it.$palette" }
    }

    val inf = rememberInfiniteTransition(label = "moss")
    val breathe = inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe",
    )
    val blink = inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart), label = "blink",
    )
    val sway = inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "sway",
    )
    val pop = remember { Animatable(1f) }
    LaunchedEffect(mood) {
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 260f))
    }

    Canvas(modifier.size(size, size * (292f / 240f))) {
        val k = this.size.width / 240f
        val b = if (animated) breathe.value else 0f
        val sw = if (animated) sin(sway.value * 2f * PI.toFloat()) else 0f
        val bl = if (animated) blink.value else 0f
        val blinkY = if (mood != Mood.SLEEPY && bl > 0.94f) {
            1f - 0.92f * sin((bl - 0.94f) / 0.06f * PI.toFloat())
        } else 1f
        val waving = wave || mood == Mood.HYPE
        val angR = if (waving) -142f + sin(sway.value * 4f * PI.toFloat()) * 14f else if (mood == Mood.WORRIED) 8f else 0f
        val angL = when (mood) { Mood.HYPE -> 14f; Mood.WORRIED -> -8f; else -> 0f }
        val tilt = when (mood) { Mood.WORRIED -> -3f; Mood.SAD -> 4f; Mood.HYPE -> sw * 2.5f; else -> sw * 0.8f }
        val py = pop.value

        scale(k, Offset.Zero) {
            translate(0f, 30f) {
                stamp(keys[0], shadow, res, k)
                scale(1f, py * (1f + b * 0.012f), Offset(120f, 252f)) {
                    stamp(keys[1], body, res, k)
                    stamp(keys[2], feet, res, k)
                    rotate(angL, Offset(66f, 146f)) { stamp(keys[3], armL, res, k) }
                    rotate(angR, Offset(174f, 146f)) { stamp(keys[4], armR, res, k) }
                    translate(0f, -b * 2.5f) {
                        rotate(tilt, Offset(120f, 170f)) {
                            stamp(keys[5], head, res, k)
                            scale(1f, blinkY, Offset(88f, 106f)) { drawLayers(eyeL, res) }
                            scale(1f, blinkY, Offset(152f, 106f)) { drawLayers(eyeR, res) }
                            drawLayers(brows, res)
                            drawLayers(mouth, res)
                            translate(0f, if (mood == Mood.SLEEPY) -b * 8f else 0f) { drawLayers(extra, res) }
                            if (hat != "crown") {
                                rotate(sw * 4f, Offset(120f, 34f)) { stamp(keys[6], leafL, res, k) }
                            }
                            stamp(keys[7], hatL, res, k)
                        }
                    }
                }
            }
        }
    }
}

/** Just Moss's head and sprout, for a small round spot such as a tab. */
@Composable
fun MossHead(size: Dp, modifier: Modifier = Modifier) {
    val pal = ArtData.PALETTES.getValue("brown")
    val res: (String) -> Color = remember { { c -> if (c.startsWith("#")) Art.hex(c) else (pal[c]?.let { Art.hex(it) } ?: Color.Magenta) } }
    val parts = remember { listOf("head", "eyes.open.L", "eyes.open.R", "mouth.happy", "leaf.s1").map { Art.mascot(it) } }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 210f, Offset.Zero) {
            translate(-15f, 18f) { for (part in parts) drawLayers(part, res) }
        }
    }
}

/** Which sprout Moss is wearing for a given charge. */
fun leafFor(charge: Double): String = when {
    charge < 0 -> "wilt"
    charge < 20 -> "s0"
    charge < 45 -> "s1"
    charge < 75 -> "s2"
    charge < 105 -> "s3"
    else -> "s4"
}

/** Picks Moss's mood and what he says, from the game state. */
object Voice {
    fun mood(s: GameState, now: Long): Mood {
        val c = s.forge.charge
        return when {
            s.track.shield -> Mood.SLEEPY
            now - s.forge.lastSlipAt < 30 * 60_000L && s.forge.lastSlipAt > 0 -> Mood.WORRIED
            c < 0 -> Mood.WORRIED
            Rules.tierOf(c) >= 2 -> Mood.HYPE
            else -> Mood.HAPPY
        }
    }

    /** What Moss says on Home. Every line has to fit two short lines of a speech bubble. */
    fun line(s: GameState, now: Long): String {
        val c = s.forge.charge
        val t = Rules.tierOf(c)
        val h = Rules.streakHours(s.meta.cleanSince, now)
        return when {
            !s.track.permitted -> "I can't see your screen time yet."
            Rules.dreamPossible(s) -> "Shhh. Leave the phone till morning for a dream."
            s.track.shield -> "Shhh. No dream tonight. Sleep still wins."
            now - s.forge.lastSlipAt < 30 * 60_000L && s.forge.lastSlipAt > 0 ->
                if (s.adv.comeback != null) "Happens to everyone. Let's win some back."
                else "Happens to everyone. Lock it and we go again."
            c < 0 -> "We're in debt. Lock the phone and we climb."
            t == 3 -> "Mythic pack! Open it before anything goes wrong."
            t >= 0 -> "Your ${Rules.TIER_NAMES[t]} pack is ready. Wait, if you dare."
            h >= 6 -> "$h hours clean. You're unstoppable."
            s.adv.flame > 0 && s.adv.flameDay != s.day.id -> "Our flame wants a ${s.adv.goalMin}-minute lock today."
            else -> "Lock the phone and I'll go exploring."
        }
    }
}
