package com.screenless.app.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.engine.Nest
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/** A pet out in the valley. */
@Immutable
data class Critter(val id: String, val stage: Int)

/** The egg in the nest, how warm it is (0..1), and the pets that are out. */
@Immutable
data class Family(val egg: Power, val warm: Float, val pets: List<Critter>)

fun familyOf(s: GameState): Family = Family(
    Nest.power(s), Nest.share(s.nest),
    s.nest.pets.filter { it.out }.take(Nest.MAX_OUT).map { Critter(it.id, it.shown) },
)

/** Ground a pet keeps to, in the valley's 400x300 grid: from x0 to x1, feet at y. */
private class Patch(val x0: Float, val x1: Float, val y: Float, val size: Float)

private val PATCHES = listOf(
    Patch(330f, 360f, 290f, 0.36f), Patch(172f, 200f, 228f, 0.27f),
    Patch(192f, 206f, 293f, 0.33f), Patch(358f, 372f, 227f, 0.25f),
)

/** The slot number that means the egg. */
internal const val EGG = Nest.MAX_OUT
private const val EGG_SIZE = 0.4f
private val EGG_AT = Offset(154f, 288f)

/** Far things first. */
private val ORDER = intArrayOf(1, 3, EGG, 0, 2)

private fun roll(k: Int, n: Int): Float = abs(sin((k + 1) * 78.233f + n * 37.719f) * 437.585f) % 1f

internal fun asleepAt(hour: Float): Boolean = hour >= 21.6f || hour < 6f

/** Where everyone is right now. It remembers pokes, so a jump can finish. */
internal class Herd {
    private val poked = FloatArray(Nest.MAX_OUT + 1) { -9f }
    var x = 0f
        private set
    var lift = 0f
        private set
    var squash = 0f
        private set

    fun poke(slot: Int, t: Float) { poked[slot] = t }

    /** Puts pet [k] where it is at [t] into [x], [lift] and [squash]. */
    fun find(k: Int, t: Float, asleep: Boolean) {
        val p = PATCHES[k]
        val u = t / (5.2f + k * 1.1f) + k * 0.37f
        val n = if (asleep) 0 else floor(u).toInt()
        val q = if (asleep) 0f else u - n
        val a = p.x0 + (p.x1 - p.x0) * roll(k, n)
        lift = 0f
        squash = 0f
        x = a
        if (q > 0.62f) {
            val b = p.x0 + (p.x1 - p.x0) * roll(k, n + 1)
            val w = (q - 0.62f) / 0.38f
            x = a + (b - a) * w
            jump((w * (2 + (abs(b - a) / 14f).toInt())) % 1f, 9f)
        }
        val since = jiggle(k, t)
        if (since < 0.9f) jump((since / 0.45f) % 1f, if (since < 0.45f) 26f else 9f)
    }

    /** Seconds since [slot] was poked. */
    fun jiggle(slot: Int, t: Float): Float = (t - poked[slot]).let { if (it < 0f) 9f else it }

    private fun jump(h: Float, top: Float) {
        lift = 4f * h * (1f - h) * top
        squash = if (h < 0.12f || h > 0.88f) 0.6f else -0.3f
    }

    /** The slot at a point of the grid, or -1. */
    fun at(f: Family, px: Float, py: Float, t: Float, asleep: Boolean): Int {
        for (i in ORDER.indices.reversed()) {
            val k = ORDER[i]
            if (k == EGG) {
                if (abs(px - EGG_AT.x) < 26f && py in EGG_AT.y - 56f..EGG_AT.y + 8f) return k
            } else if (k < f.pets.size) {
                find(k, t, asleep)
                val p = PATCHES[k]
                if (abs(px - x) < 84f * p.size && py in p.y - lift - 160f * p.size..p.y + 8f) return k
            }
        }
        return -1
    }

    /** Where to show something that comes from [slot], in the same grid. */
    fun head(slot: Int): Offset = if (slot == EGG) EGG_AT - Offset(0f, 52f) else PATCHES[slot].let { Offset(x, it.y - 130f * it.size) }
}

internal fun DrawScope.family(f: Family, herd: Herd, px: Float, t: Float, asleep: Boolean) {
    for (k in ORDER) {
        if (k == EGG) {
            translate(EGG_AT.x - 50f * EGG_SIZE, EGG_AT.y - 132f * EGG_SIZE) {
                scale(EGG_SIZE, Offset.Zero) {
                    nestBack()
                    if (f.warm > 0.02f) {
                        val c = Offset(50f, 66f)
                        val r = 74f + 6f * sin(t * 2.2f)
                        drawCircle(Brush.radialGradient(listOf(f.egg.main().lighten(0.4f).copy(alpha = 0.65f * f.warm), f.egg.main().copy(alpha = 0f)), c, r), r, c)
                    }
                    val since = herd.jiggle(k, t)
                    val kick = if (since < 0.7f) sin(since * 32f) * 14f * (1f - since / 0.7f) else 0f
                    rotate(eggWobble(t, f.warm) + kick, Offset(50f, 108f)) { egg(f.egg) }
                    nestFront()
                }
            }
        } else if (k < f.pets.size) {
            herd.find(k, t, asleep)
            val p = PATCHES[k]
            val c = f.pets[k]
            val s = p.size
            translate(herd.x - 100f * s, p.y - herd.lift - 188f * s) {
                scale(s, Offset.Zero) { pet(c.id, c.stage, px * s, if (asleep) t * 0.5f + k else t + k, herd.squash) }
            }
            if (asleep) for (z in 0 until 2) {
                val q = (t * 0.28f + z * 0.5f + k * 0.21f) % 1f
                zed(herd.x + 14f + q * 9f + sin(t + k) * 2f, p.y - 120f * s * petScale(c.stage) - q * 20f, 3f + q * 3f, sin(q * 3.14f) * 0.9f)
            }
        }
    }
}

private fun DrawScope.zed(x: Float, y: Float, r: Float, alpha: Float) {
    val c = Color.White.copy(alpha = alpha.coerceIn(0f, 1f))
    drawLine(c, Offset(x - r, y - r), Offset(x + r, y - r), 1.5f, StrokeCap.Round)
    drawLine(c, Offset(x + r, y - r), Offset(x - r, y + r), 1.5f, StrokeCap.Round)
    drawLine(c, Offset(x - r, y + r), Offset(x + r, y + r), 1.5f, StrokeCap.Round)
}
