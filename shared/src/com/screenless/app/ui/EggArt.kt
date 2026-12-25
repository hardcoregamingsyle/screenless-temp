package com.screenless.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import com.screenless.app.data.Cards
import com.screenless.app.data.Power
import com.screenless.app.engine.Nest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- the egg, on a 100 x 120 grid ----

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private val SHELL = path("M50 12C74 12 90 50 90 72C90 96 72 110 50 110C28 110 10 96 10 72C10 50 26 12 50 12Z")

/** Where the shell breaks. Both halves are cut along the same line. */
private val TOP_HALF = path("M-20 -20H120V58H92L80 66L69 56L57 67L45 55L33 66L22 54L10 62H-20Z")
private val LOW_HALF = path("M-20 140H120V58H92L80 66L69 56L57 67L45 55L33 66L22 54L10 62H-20Z")
private val CRACKS = listOf(
    path("M45 55L57 67L52 80M57 67L69 56"),
    path("M22 54L33 66L45 55L40 42M33 66L30 78"),
    path("M10 62L22 54M69 56L80 66L92 58M80 66L84 78"),
)
private val SPOTS = listOf(
    floatArrayOf(31f, 42f, 7f), floatArrayOf(61f, 30f, 5f), floatArrayOf(71f, 56f, 9f), floatArrayOf(25f, 74f, 8f),
    floatArrayOf(50f, 90f, 10f), floatArrayOf(79f, 84f, 6f), floatArrayOf(49f, 60f, 4.5f),
)

private fun DrawScope.shell(p: Power) {
    clipPath(SHELL) {
        drawRect(Brush.radialGradient(listOf(p.main().lighten(0.75f), p.main().lighten(0.25f), p.deep().lighten(0.2f)), Offset(38f, 38f), 92f), Offset(0f, 0f), Size(100f, 120f))
        for (s in SPOTS) drawCircle(p.deep().copy(alpha = 0.32f), s[2], Offset(s[0], s[1]))
        rotate(18f, Offset(32f, 36f)) { drawOval(Color.White.copy(alpha = 0.5f), Offset(25f, 22f), Size(13f, 28f)) }
    }
    drawPath(SHELL, p.deep().darken(0.2f), style = Stroke(2.6f))
}

/** [crack] 0..3 lines of light. [split] 0..1 throws the top half off; [lower] false leaves out what stays behind. */
internal fun DrawScope.egg(p: Power, crack: Int = 0, light: Color = Color.White, split: Float = 0f, lower: Boolean = true) {
    if (split > 0f || !lower) {
        if (lower) clipPath(LOW_HALF) { shell(p) }
        translate(split * 78f, -split * 150f + split * split * 60f) {
            rotate(split * 130f, Offset(70f, 50f)) { clipPath(TOP_HALF) { shell(p) } }
        }
        return
    }
    shell(p)
    if (crack > 0) clipPath(SHELL) {
        for (i in 0 until crack.coerceAtMost(3)) {
            drawPath(CRACKS[i], light, 0.6f, Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(CRACKS[i], Color.White, 1f, Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private val BOWL = path("M-12 100Q50 122 112 100Q106 130 50 132Q-6 130 -12 100Z")
private val TWIGS = path("M-14 104Q30 118 70 116M20 126Q70 130 114 104M-6 112Q50 134 104 114M4 122L-16 110M96 122L118 112")

internal fun DrawScope.nestBack() {
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(-18f, 118f), Size(136f, 20f))
    drawOval(Color(0xFF5E3B1C), Offset(-12f, 88f), Size(124f, 26f))
}

internal fun DrawScope.nestFront() {
    drawPath(BOWL, Color(0xFF8E5E2F))
    drawPath(TWIGS, Color(0xFF6B4320), style = Stroke(4f, cap = StrokeCap.Round))
}

/** How far the egg leans at [t]. The warmer it is, the more often and the harder it kicks. */
internal fun eggWobble(t: Float, warm: Float): Float {
    val every = 4.6f - 3.4f * warm
    val q = (t % every) / 0.62f
    return if (q < 1f) sin(q * PI.toFloat() * 5f) * (1f - q) * (4f + 9f * warm) else 0f
}

@Composable
fun EggArt(power: Power, clock: State<Float>, modifier: Modifier = Modifier, warm: Float = 0f, crack: Int = 0, light: Color = Color.White, lower: Boolean = true, split: () -> Float = { 0f }) {
    Canvas(modifier.aspectRatio(100f / 120f)) {
        scale(size.width / 100f, Offset.Zero) {
            rotate(eggWobble(clock.value, warm), Offset(50f, 108f)) { egg(power, crack, light, split(), lower) }
        }
    }
}

// ---- pets, on the 200 x 200 grid the cards use, standing on y = 188 ----

private val CUP = path("M42 156L56 146L70 160L85 147L100 161L115 147L130 160L144 146L158 156C160 182 134 199 100 199C66 199 40 182 42 156Z")
private val CUP_SPOTS = listOf(floatArrayOf(66f, 172f, 8f), floatArrayOf(104f, 182f, 10f), floatArrayOf(138f, 164f, 7f))

/** Turns every colour into a shade of gold: dark becomes brown, white becomes pale gold. [white] 0..1 washes it out. */
private fun gilt(white: Float): ColorFilter {
    val k = 1f - white
    fun row(m: Float, b: Float) = floatArrayOf(0.30f * m * k, 0.59f * m * k, 0.11f * m * k, 0f, b * k + 255f * white)
    return ColorFilter.colorMatrix(ColorMatrix(row(1.18f, 60f) + row(0.84f, 28f) + row(0.95f, -120f) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

private val GILT = gilt(0f)

private val SHADES = HashMap<String, List<Layer>>()
private val BODIES = HashMap<String, List<Layer>>()

/** How tall a stage stands next to a grown one. */
internal fun petScale(stage: Int): Float = if (stage == 0) 0.74f else 1f

/**
 * A pet standing on (100, 188). Babies sit in half their egg, golden ones are gold all over and glow.
 * [px] pixels per unit. [squash] 1 = pressed flat, below 0 stretched. [ghost] 1 = only a white shape.
 * [rise] below 1 = still ducking down in its shell.
 */
internal fun DrawScope.pet(id: String, stage: Int, px: Float, t: Float, squash: Float = 0f, ghost: Float = 0f, rise: Float = 1f) {
    val card = Cards.byId[id] ?: return
    val k = petScale(stage)
    val foot = Offset(100f, 188f)
    if (stage == 2) {
        val c = Offset(100f, 116f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE27A).copy(alpha = 0.6f), Color(0x00FFE27A)), c, 112f), 112f, c)
        for (i in 0 until 5) {
            val a = t * 0.8f + i * 2f * PI.toFloat() / 5f
            val s = 3.2f + 2.2f * sin(t * 4f + i * 1.7f)
            drawCircle(Color(0xFFFFF3B8), s.coerceAtLeast(0.6f), c + Offset(cos(a) * 88f, sin(a) * 70f))
        }
    }
    val breathe = sin(t * 2.5f) * 0.014f
    scale(k * (1f + squash * 0.2f - breathe * 0.6f), k * (1f - squash * 0.22f + breathe), foot) {
        // A tint too faint to see is no tint at all to the graphics library, and it crashes on being handed one.
        val pale = ghost.coerceIn(0f, 1f).let { if (it < 0.01f) 0f else it }
        val white = when {
            stage == 2 -> if (pale > 0f) gilt(pale) else GILT
            pale > 0f -> ColorFilter.tint(Color.White.copy(alpha = pale), BlendMode.SrcAtop)
            else -> null
        }
        // The mushroom's face sits low under its cap, where the shell would cover it.
        translate(0f, if (stage == 0 && id == "flo2") -14f else 0f) {
            if (white == null) {
                scale(rise, rise, foot) { stamp("c.$id", Art.creature(id), CREATURE_COLORS, px * k) }
            } else {
                // The first layer is the shadow on the ground. It stays a shadow, whatever colour the pet is.
                stamp("c.$id.shade", SHADES.getOrPut(id) { Art.creature(id).take(1) }, CREATURE_COLORS, px * k)
                scale(rise, rise, foot) { stamp("c.$id.body", BODIES.getOrPut(id) { Art.creature(id).drop(1) }, CREATURE_COLORS, px * k, 1f, white) }
            }
        }
        if (stage == 0) {
            val p = card.power
            clipPath(CUP) {
                drawRect(Brush.verticalGradient(listOf(p.main().lighten(0.7f), p.main().lighten(0.2f)), 136f, 200f), Offset(36f, 130f), Size(128f, 72f))
                for (s in CUP_SPOTS) drawCircle(p.deep().copy(alpha = 0.32f), s[2], Offset(s[0], s[1]))
                if (pale > 0f) drawRect(Color.White.copy(alpha = pale), Offset(36f, 130f), Size(128f, 72f))
            }
            drawPath(CUP, p.deep().darken(0.1f).copy(alpha = 1f - pale * 0.8f), style = Stroke(4f, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun PetArt(id: String, stage: Int, size: Dp, clock: State<Float>, modifier: Modifier = Modifier, squash: () -> Float = { 0f }, ghost: () -> Float = { 0f }, rise: () -> Float = { 1f }) {
    Canvas(modifier.size(size)) {
        val px = this.size.width / 200f
        scale(px, Offset.Zero) { pet(id, stage, px, clock.value, squash(), ghost(), rise()) }
    }
}

/** What to call a stage out loud. */
fun stageLine(stage: Int): String = when (stage) {
    0 -> "Grows up after ${Nest.GROWN_MIN / 60} more hours of locked phone"
    1 -> "All grown up"
    else -> "As golden as they get"
}
