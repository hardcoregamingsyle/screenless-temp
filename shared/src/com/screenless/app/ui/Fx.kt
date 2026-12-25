package com.screenless.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Seconds since this appeared. Read it inside drawing code, so only the drawing repeats.
 * It ticks at most 90 times a second, and stands still when the system's animations are switched off.
 */
@Composable
fun rememberClock(): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
                delay(1_000)
                continue
            }
            withFrameNanos { now ->
                if (now - last >= 10_000_000L) {
                    t.floatValue += ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                    last = now
                }
            }
        }
    }
    return t
}

enum class Bit { DOT, LEAF, STAR, PAPER, SPARK, HEART }

/**
 * Everything that flies: sparks, shockwaves, thrown leaves and damage numbers, plus the shake and the tiny
 * freeze on a big hit. All positions are in units where the full width is 100, so it looks the same on any screen.
 */
class Fx(seed: Int = 7) {
    private val cap = 340
    private val x = FloatArray(cap)
    private val y = FloatArray(cap)
    private val vx = FloatArray(cap)
    private val vy = FloatArray(cap)
    private val age = FloatArray(cap)
    private val life = FloatArray(cap)
    private val sz = FloatArray(cap)
    private val rot = FloatArray(cap)
    private val spin = FloatArray(cap)
    private val grav = FloatArray(cap)
    private val col = Array(cap) { Color.White }
    private val bit = Array(cap) { Bit.DOT }
    private var n = 0
    private val rnd = Random(seed)

    private class Ring(val x: Float, val y: Float, val r: Float, val c: Color, val life: Float) { var age = 0f }
    private class Word(val text: String, val x: Float, val y: Float, val size: Float, val c: Color) { var age = 0f }
    private class Shot(
        val x0: Float, val y0: Float, val x1: Float, val y1: Float, val arc: Float,
        val life: Float, val size: Float, val c: Color, val bit: Bit, val hit: () -> Unit,
    ) { var age = 0f }

    private val rings = ArrayList<Ring>()
    private val words = ArrayList<Word>()
    private val shots = ArrayList<Shot>()

    internal val frame = mutableIntStateOf(0)
    private var freeze = 0f
    private var shakeAmp = 0f
    private val sx = mutableFloatStateOf(0f)
    private val sy = mutableFloatStateOf(0f)

    /** 1 right after a hit, fading to 0. Drives the squash of whatever was hit. */
    val punch = mutableFloatStateOf(0f)
    private val flash = mutableFloatStateOf(0f)

    /** Height of the canvas in the same units. Known after the first frame. */
    var height = 200f
        private set

    val busy: Boolean get() = shots.isNotEmpty()

    fun burst(
        count: Int, atX: Float, atY: Float, colors: List<Color>, kind: Bit = Bit.DOT,
        speed: Float = 60f, size: Float = 1.6f, life: Float = 0.8f, up: Float = 0f, gravity: Float = 90f,
    ) {
        val c = if (Feel.calm) count / 4 else count
        repeat(c) {
            if (n >= cap) return
            val a = rnd.nextFloat() * 2f * PI.toFloat()
            val v = speed * (0.25f + rnd.nextFloat() * 0.75f)
            val i = n++
            x[i] = atX; y[i] = atY
            vx[i] = cos(a) * v; vy[i] = sin(a) * v - up
            age[i] = 0f; this.life[i] = life * (0.6f + rnd.nextFloat() * 0.6f)
            sz[i] = size * (0.6f + rnd.nextFloat() * 0.8f)
            rot[i] = rnd.nextFloat() * 360f; spin[i] = (rnd.nextFloat() - 0.5f) * 720f
            grav[i] = gravity; col[i] = colors[rnd.nextInt(colors.size)]; bit[i] = kind
        }
    }

    /** Bits rush inward from [from] units away and arrive together: something is charging up. */
    fun gather(count: Int, atX: Float, atY: Float, from: Float, colors: List<Color>, kind: Bit = Bit.DOT, seconds: Float = 0.5f, size: Float = 1.2f) {
        val reach = (1f - exp(-DRAG * seconds)) / DRAG
        repeat(if (Feel.calm) count / 3 else count) {
            if (n >= cap) return
            val a = rnd.nextFloat() * 2f * PI.toFloat()
            val r = from * (0.6f + rnd.nextFloat() * 0.4f)
            val i = n++
            x[i] = atX + cos(a) * r; y[i] = atY + sin(a) * r
            vx[i] = -cos(a) * r / reach; vy[i] = -sin(a) * r / reach
            age[i] = 0f; life[i] = seconds
            sz[i] = size * (0.6f + rnd.nextFloat() * 0.8f)
            rot[i] = rnd.nextFloat() * 360f; spin[i] = 360f
            grav[i] = 0f; col[i] = colors[rnd.nextInt(colors.size)]; bit[i] = kind
        }
    }

    /** Confetti drifting down from above the top edge. */
    fun rain(count: Int, colors: List<Color>, kind: Bit = Bit.PAPER, size: Float = 1.7f) {
        repeat(if (Feel.calm) count / 4 else count) {
            if (n >= cap) return
            val i = n++
            x[i] = rnd.nextFloat() * 100f; y[i] = -4f - rnd.nextFloat() * 90f
            vx[i] = (rnd.nextFloat() - 0.5f) * 22f; vy[i] = 30f
            age[i] = 0f; life[i] = 3.2f + rnd.nextFloat() * 1.8f
            sz[i] = size * (0.6f + rnd.nextFloat() * 0.8f)
            rot[i] = rnd.nextFloat() * 360f; spin[i] = (rnd.nextFloat() - 0.5f) * 500f
            grav[i] = 60f + rnd.nextFloat() * 30f; col[i] = colors[rnd.nextInt(colors.size)]; bit[i] = kind
        }
    }

    fun ring(atX: Float, atY: Float, r: Float, c: Color, life: Float = 0.45f) { rings.add(Ring(atX, atY, r, c, life)) }

    fun word(text: String, atX: Float, atY: Float, size: Float, c: Color) {
        words.add(Word(text, atX, atY, size, c))
        if (words.size > 14) words.removeAt(0)
    }

    /** Throws something in an arc and calls [hit] in the frame it lands. */
    fun shoot(x0: Float, y0: Float, x1: Float, y1: Float, seconds: Float, size: Float, c: Color, kind: Bit, hit: () -> Unit) {
        shots.add(Shot(x0, y0, x1, y1, 14f + rnd.nextFloat() * 22f, seconds, size, c, kind, hit))
    }

    fun shake(units: Float) { if (!Feel.calm) shakeAmp = maxOf(shakeAmp, units) }

    /** Holds everything still for a moment, which is what makes a hit feel heavy. */
    fun freeze(ms: Int) { if (!Feel.calm) freeze = maxOf(freeze, ms / 1000f) }

    /** One soft brightening. Never strobes: a new one cannot start until the last has faded. */
    fun flash(strength: Float) { if (!Feel.calm && flash.floatValue < 0.05f) flash.floatValue = strength.coerceAtMost(0.6f) }

    fun clearShots() { shots.clear() }

    /** Empties the stage. Whatever was in the air when the layer went away would otherwise still hang there later. */
    fun clear() {
        n = 0
        rings.clear(); words.clear(); shots.clear()
        punch.floatValue = 0f; flash.floatValue = 0f
        shakeAmp = 0f; sx.floatValue = 0f; sy.floatValue = 0f
    }

    internal fun step(dt0: Float) {
        if (freeze > 0f) {
            freeze -= dt0
            return
        }
        val dt = dt0
        val live = n > 0 || rings.isNotEmpty() || words.isNotEmpty() || shots.isNotEmpty()
        if (punch.floatValue > 0f) punch.floatValue = (punch.floatValue * exp(-dt * 11f)).let { if (it < 0.01f) 0f else it }
        if (flash.floatValue > 0f) flash.floatValue = (flash.floatValue - dt * 1.9f).coerceAtLeast(0f)
        if (shakeAmp > 0f) {
            shakeAmp *= exp(-dt * 9f)
            if (shakeAmp < 0.05f) shakeAmp = 0f
            sx.floatValue = (rnd.nextFloat() * 2f - 1f) * shakeAmp
            sy.floatValue = (rnd.nextFloat() * 2f - 1f) * shakeAmp
        }
        if (!live) return
        val drag = exp(-dt * DRAG)
        var i = 0
        while (i < n) {
            age[i] += dt
            if (age[i] >= life[i]) {
                n--
                x[i] = x[n]; y[i] = y[n]; vx[i] = vx[n]; vy[i] = vy[n]; age[i] = age[n]; life[i] = life[n]
                sz[i] = sz[n]; rot[i] = rot[n]; spin[i] = spin[n]; grav[i] = grav[n]; col[i] = col[n]; bit[i] = bit[n]
                continue
            }
            vx[i] *= drag
            vy[i] = vy[i] * drag + grav[i] * dt
            x[i] += vx[i] * dt; y[i] += vy[i] * dt
            rot[i] += spin[i] * dt
            i++
        }
        rings.forEach { it.age += dt }
        rings.removeAll { it.age >= it.life }
        words.forEach { it.age += dt }
        words.removeAll { it.age >= WORD_LIFE }
        // Landing can add new shots or sparks, so finished shots leave the list before their callback runs.
        val done = shots.filter { it.age + dt >= it.life }
        shots.forEach { it.age += dt }
        shots.removeAll(done)
        done.forEach { it.hit() }
        frame.intValue++
    }

    internal fun DrawScope.paint(tm: TextMeasurer) {
        val u = size.width / 100f
        height = size.height / u
        // Places stretch with the screen. The things themselves do not, or a tablet would rain bricks.
        val m = min(u, BIGGEST * density)
        for (r in rings) {
            val p = r.age / r.life
            val e = 1f - (1f - p) * (1f - p)
            drawCircle(r.c.copy(alpha = (1f - p) * 0.8f), r.r * e * u, Offset(r.x * u, r.y * u), style = Stroke((1f - p) * 2.2f * m + 1f))
        }
        for (i in 0 until n) {
            val p = age[i] / life[i]
            mark(bit[i], x[i] * u, y[i] * u, sz[i] * m * (1f - p * 0.5f), rot[i], col[i].copy(alpha = (1f - p * p).coerceIn(0f, 1f)))
        }
        for (s in shots) {
            for (g in 3 downTo 0) {
                val p = ((s.age - g * 0.022f) / s.life).coerceIn(0f, 1f)
                val px = s.x0 + (s.x1 - s.x0) * p
                val py = s.y0 + (s.y1 - s.y0) * p - sin(p * PI.toFloat()) * s.arc
                mark(s.bit, px * u, py * u, s.size * m * (1f - g * 0.2f), p * 540f, s.c.copy(alpha = if (g == 0) 1f else 0.28f / g))
            }
        }
        for (w in words) {
            val p = w.age / WORD_LIFE
            val pop = if (w.age < 0.12f) 0.6f + w.age / 0.12f * 0.65f else 1.25f - min(0.25f, (w.age - 0.12f) * 2f)
            val style = TextStyle(fontFamily = Face.family, fontSize = (w.size * m / density / fontScale).sp, fontWeight = FontWeight.Black)
            val lay = tm.measure(w.text, style)
            val cx = w.x * u
            val cy = (w.y - 14f * (1f - (1f - p) * (1f - p))) * u
            val al = (1f - (p - 0.6f).coerceAtLeast(0f) / 0.4f).coerceIn(0f, 1f)
            scale(pop, Offset(cx, cy)) {
                val at = Offset(cx - lay.size.width / 2f, cy - lay.size.height / 2f)
                drawText(lay, Color(0xFF1A1030), at + Offset(0f, 0.7f * m), alpha = al * 0.55f)
                drawText(lay, w.c, at, alpha = al)
            }
        }
        // Far past the edges: the layer keeps clear of the system bars and shakes, and a flash with a border looks broken.
        if (flash.floatValue > 0f) drawRect(Color.White.copy(alpha = flash.floatValue), Offset(-size.width * 3f, -size.height), Size(size.width * 7f, size.height * 3f))
    }

    private fun DrawScope.mark(b: Bit, cx: Float, cy: Float, r: Float, deg: Float, c: Color) {
        when (b) {
            Bit.DOT -> drawCircle(c, r, Offset(cx, cy))
            Bit.PAPER -> rotate(deg, Offset(cx, cy)) {
                drawRoundRect(c, Offset(cx - r, cy - r * 0.55f), Size(r * 2f, r * 1.1f), CornerRadius(r * 0.25f))
            }
            Bit.SPARK -> rotate(deg, Offset(cx, cy)) {
                drawRoundRect(c, Offset(cx - r * 1.6f, cy - r * 0.22f), Size(r * 3.2f, r * 0.44f), CornerRadius(r * 0.22f))
            }
            Bit.LEAF -> translate(cx, cy) { rotate(deg, Offset.Zero) { scale(r, Offset.Zero) { drawPath(LEAF, c) } } }
            // Hearts stay the right way up.
            Bit.HEART -> translate(cx, cy) { rotate(sin(deg * 0.03f) * 16f, Offset.Zero) { scale(r, Offset.Zero) { drawPath(HEART, c) } } }
            Bit.STAR -> translate(cx, cy) { rotate(deg, Offset.Zero) { scale(r, Offset.Zero) { drawPath(STAR, c) } } }
        }
    }

    /** Moves whatever wears this along with the shake. */
    fun shaken(m: Modifier): Modifier = m.graphicsLayer {
        val unit = min(size.width / 100f, BIGGEST * density)
        translationX = sx.floatValue * unit
        translationY = sy.floatValue * unit
    }

    @Suppress("DEPRECATION")
    private companion object {
        const val WORD_LIFE = 0.85f
        const val DRAG = 1.7f

        /** The largest a unit gets when it measures things and not places, in dp: that of a 560 dp wide screen. */
        const val BIGGEST = 5.6f
        val LEAF = Path().apply {
            moveTo(-1.1f, 0.5f); quadraticBezierTo(-0.6f, -0.9f, 1.1f, -0.7f); quadraticBezierTo(0.9f, 0.9f, -1.1f, 0.5f); close()
        }
        val HEART = Path().apply {
            moveTo(0f, 1.15f); cubicTo(-2.1f, -0.2f, -1.1f, -1.5f, 0f, -0.55f); cubicTo(1.1f, -1.5f, 2.1f, -0.2f, 0f, 1.15f); close()
        }
        val STAR = Path().apply {
            for (i in 0 until 10) {
                val a = -PI.toFloat() / 2f + i * PI.toFloat() / 5f
                val r = if (i % 2 == 0) 1.25f else 0.55f
                if (i == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r)
            }
            close()
        }
    }
}

/** Runs and draws an [Fx]. Put it on top of the scene it belongs to. */
@Composable
fun FxLayer(fx: Fx, modifier: Modifier = Modifier.fillMaxSize()) {
    val tm = rememberTextMeasurer(cacheSize = 24)
    LaunchedEffect(fx) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            fx.step(((now - last) / 1e9f).coerceIn(0f, 0.05f))
            last = now
        }
    }
    Canvas(modifier) {
        fx.frame.intValue
        with(fx) { paint(tm) }
    }
}
