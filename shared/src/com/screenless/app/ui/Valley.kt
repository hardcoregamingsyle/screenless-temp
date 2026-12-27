package com.screenless.app.ui

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Sky(val hour: Float, val top: Long, val low: Long, val dark: Float)

private val SKIES = listOf(
    Sky(0f, 0xFF0E1238, 0xFF2A2F6B, 1f),
    Sky(4.8f, 0xFF1B1F55, 0xFF6B5AA0, 0.9f),
    Sky(6.4f, 0xFF6FA8E8, 0xFFFFC9A0, 0.25f),
    Sky(8.5f, 0xFF6EC3FF, 0xFFE4F6FF, 0f),
    Sky(16.2f, 0xFF6EC3FF, 0xFFEAF7FF, 0f),
    Sky(18.4f, 0xFF5B6BD0, 0xFFFFAE7A, 0.25f),
    Sky(20f, 0xFF2B2A7A, 0xFFB06A9A, 0.75f),
    Sky(21.6f, 0xFF0E1238, 0xFF2A2F6B, 1f),
    Sky(24f, 0xFF0E1238, 0xFF2A2F6B, 1f),
)

internal class SkyNow(val top: Color, val low: Color, val dark: Float)

internal fun skyAt(hour: Float): SkyNow {
    val h = hour.coerceIn(0f, 23.99f)
    val i = SKIES.indexOfLast { it.hour <= h }
    val a = SKIES[i]
    val b = SKIES[i + 1]
    val p = (h - a.hour) / (b.hour - a.hour)
    return SkyNow(
        lerp(Color(a.top), Color(b.top), p),
        lerp(Color(a.low), Color(b.low), p),
        a.dark + (b.dark - a.dark) * p,
    )
}

/** Stars stay put; only their twinkle moves. */
private val STARS = Random(5).let { r -> List(46) { floatArrayOf(r.nextFloat() * 400f, r.nextFloat() * 130f, 0.6f + r.nextFloat() * 1.1f, r.nextFloat() * 6f) } }

/** Which piece of the valley each boss took, in the order you win them back, with the point it grows from. */
private val PIECES = listOf("river", "windmill", "orchard", "camp", "lighthouse", "balloon", "whale", "elder")
private val ROOTS = listOf(
    Offset(250f, 225f), Offset(82f, 178f), Offset(150f, 208f), Offset(320f, 236f),
    Offset(368f, 152f), Offset(212f, 52f), Offset(130f, 46f), Offset(298f, 214f),
)

/** Where the boss stands and how big it is, in the valley's 400x300 grid. */
private val BOSS_AT = Offset(232f, 118f)
private const val BOSS_SCALE = 0.62f

/**
 * Moss's valley. [wins] pieces are home, in colour and moving; the rest are grey ghosts.
 * [hour] is the real time of day. [bloom] 0..1 grows the newest piece back in.
 */
@Composable
fun ValleyScene(
    wins: Int,
    hour: Float,
    clock: State<Float>,
    modifier: Modifier = Modifier,
    boss: String? = null,
    fx: Fx? = null,
    bloom: State<Float>? = null,
) = Scene(wins, hour, clock, modifier, boss, fx, bloom, null, null, true)

@Composable
private fun Scene(
    wins: Int, hour: Float, clock: State<Float>, modifier: Modifier, boss: String?, fx: Fx?, bloom: State<Float>?, family: Family?, herd: Herd?,
    ghosts: Boolean,
    header: Boolean = false,
    above: Dp = 0.dp,
    nest: Boolean = true,
) {
    val room = if (above > 0.dp) modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(4f / 3f)
    Canvas(room.clipToBounds()) {
        val px = size.width / 400f
        val down = above.toPx()
        translate(0f, down) {
            scale(px, Offset.Zero) {
                val t = clock.value
                valley(wins, hour, px, t, bloom?.value ?: 1f, ghosts, header, down / px)
                if (boss != null) {
                    translate(BOSS_AT.x, BOSS_AT.y) {
                        scale(BOSS_SCALE, Offset.Zero) {
                            drawOval(Color.Black.copy(alpha = 0.16f), Offset(35f, 182f), Size(130f, 18f))
                            drawBoss(boss, px * BOSS_SCALE, t, Offset(-0.9f + sin(t * 0.8f) * 0.2f, 0.6f), fx?.punch?.floatValue ?: 0f)
                        }
                    }
                }
                if (family != null && herd != null) {
                    if (nest) {
                        family(family, herd, px, t, asleepAt(hour))
                    } else {
                        // Everyone but the egg: nothing is drawn on the patch of ground where its nest would be.
                        clipRect(120f, 229f, 188f, 300f, ClipOp.Difference) { family(family, herd, px, t, asleepAt(hour)) }
                    }
                }
            }
        }
    }
}

private val RIVER_ON = PathParser().parsePathString("M214 298.6C176 320 138 352 132 424V600H322V424C318 384 292 338 318 298.6Z").toPath()
private val RIVER_ON_LIGHT = PathParser().parsePathString("M238 298.6C198 325 174 362 172 424V600H214V424C212 372 230 326 262 298.6Z").toPath()

/** Where the hills meet the sky on the fight screen, as a share of its height. */
internal const val ARENA_HORIZON = 0.5f

/**
 * The fight's backdrop: the same valley, closer up and filling a screen of any shape. Only what has been won
 * back is in it, so it gets fuller as the bosses fall.
 */
@Composable
internal fun Arena(wins: Int, hour: Float, clock: State<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().clipToBounds()) {
        val t = clock.value
        val sky = skyAt(hour)
        val w = size.width
        val h = size.height
        // A touch deeper at the very top, so the phone's clock still shows on it.
        drawRect(Brush.verticalGradient(listOf(sky.top.darken(0.2f), sky.low), 0f, h * (ARENA_HORIZON + 0.04f)))
        val z = maxOf(w / 400f, h * 0.62f / 300f)
        if (sky.dark > 0.2f) {
            for (s in STARS) {
                val tw = 0.55f + 0.45f * sin(t * 1.6f + s[3])
                drawCircle(Color.White.copy(alpha = (sky.dark * tw).coerceIn(0f, 1f)), s[2] * z * 0.8f, Offset(s[0] / 400f * w, s[1] / 130f * h * 0.42f))
            }
        }
        translate((w - 400f * z) * 0.42f, h * ARENA_HORIZON - 176f * z) {
            scale(z, Offset.Zero) {
                val cl = Color.White.copy(alpha = 0.7f - sky.dark * 0.55f)
                cloud((t * 5f + 90f) % 520f - 60f, 20f, 1.1f, cl)
                cloud((t * 3.2f + 330f) % 520f - 60f, 66f, 0.8f, cl)
                pieces(wins, z, t, 1f, ghosts = false)
                // The art ends at 300. Tall screens show more ground than that, and the river runs on through it.
                drawRect(Color(0xFF4FAE6B), Offset(-400f, 299.5f), Size(1200f, 300f))
                if (wins > 0) {
                    drawPath(RIVER_ON, Color(0xFF4FA9F0))
                    drawPath(RIVER_ON_LIGHT, Color(0xFF7BC6FB))
                }
            }
        }
        if (sky.dark > 0.02f) drawRect(Color(0xFF141A4A).copy(alpha = sky.dark * 0.42f))
    }
}

private fun DrawScope.valley(wins: Int, hour: Float, px: Float, t: Float, bloom: Float, ghosts: Boolean, header: Boolean = false, extra: Float = 0f) {
    val sky = skyAt(hour)
    val dark = sky.dark
    drawRect(Brush.verticalGradient(listOf(sky.top, sky.low), -extra, 230f), Offset(0f, -extra), Size(400f, 300f + extra))
    if (dark > 0.2f) {
        for (s in STARS) {
            val tw = 0.55f + 0.45f * sin(t * 1.6f + s[3])
            drawCircle(Color.White.copy(alpha = (dark * tw).coerceIn(0f, 1f)), s[2], Offset(s[0], s[1] / 130f * (130f + extra) - extra))
        }
    }
    // Sun by day, moon by night, both riding the same arc.
    val day = hour in 5.8f..19.2f
    val p = if (day) (hour - 5.8f) / 13.4f else ((hour + 24f - 19.2f) % 24f) / 10.6f
    // Under a header the sun and the clouds ride lower, clear of the card that hangs there.
    val drop = if (header) 44f else 0f
    val orb = Offset(30f + p * 340f, 118f + drop - sin(p.coerceIn(0f, 1f) * PI.toFloat()) * 88f)
    if (day) {
        drawCircle(Color(0x33FFF3B0), 30f + sin(t * 1.2f) * 1.5f, orb)
        drawCircle(Color(0xFFFFE27A), 17f, orb)
    } else {
        drawCircle(Color(0x22FFFFFF), 25f, orb)
        drawCircle(Color(0xFFF4F1DC), 14f, orb)
        drawCircle(Color(0xFFDAD6BC), 3.2f, orb + Offset(-4f, 3f))
        drawCircle(Color(0xFFDAD6BC), 2.1f, orb + Offset(5f, -4f))
    }
    val cl = Color.White.copy(alpha = 0.8f - dark * 0.62f)
    cloud((t * 5f + 60f) % 520f - 60f, 34f + drop, 1f, cl)
    cloud((t * 3.2f + 300f) % 520f - 60f, 62f + drop, 0.7f, cl)

    pieces(wins, px, t, bloom, ghosts)

    if (dark > 0.02f) drawRect(Color(0xFF141A4A).copy(alpha = dark * 0.4f), Offset(0f, -extra), Size(400f, 300f + extra))

    // Lights go on last, so the night does not dim them.
    if (wins > 3) fire(t, dark)
    if (wins > 4) beam(t, dark)
    if (wins > 7) lanterns(t, dark)
}

/** The land and everything on it, back to front. */
private fun DrawScope.pieces(wins: Int, px: Float, t: Float, bloom: Float, ghosts: Boolean) {
    piece(6, wins, bloom, ghosts) { translate((t * 5f + 175f) % 560f - 80f, 46f + sin(t * 0.7f) * 6f) { rotate(sin(t * 0.7f + 1f) * 3f, Offset.Zero) { art("whale", px, it) } } }
    art("mountains", px, 1f)
    piece(4, wins, bloom, ghosts) { art("lighthouse", px, it) }
    art("hillsBack", px, 1f)
    piece(7, wins, bloom, ghosts) { art("elder", px, it) }
    piece(1, wins, bloom, ghosts) {
        art("windmill", px, it)
        translate(82f, 116f) { rotate(if (wins > 1) t * 34f else 12f, Offset.Zero) { art("sails", px, it) } }
    }
    art("hillsFront", px, 1f)
    piece(0, wins, bloom, ghosts) {
        art("river", px, it)
        if (wins > 0) shimmer(t)
    }
    piece(2, wins, bloom, ghosts) {
        art("orchard", px, it)
        if (wins > 2) leaves(t)
    }
    piece(3, wins, bloom, ghosts) { art("camp", px, it) }
    piece(5, wins, bloom, ghosts) { translate(212f + sin(t * 0.35f) * 9f, 58f + sin(t * 0.6f) * 7f) { art("balloon", px, it) } }
}

private fun DrawScope.art(key: String, px: Float, alpha: Float) {
    // Ghosts are anything drawn at less than full strength.
    stamp(key, Art.valley(key), HEX, px, alpha, if (alpha < 1f) CUT_OUT else null)
}

/** A missing piece is one flat shape, so it reads as a space to fill and not as a drawing gone wrong. */
private val CUT_OUT = ColorFilter.tint(Color(0xFF5C7894), BlendMode.SrcIn)

/** Draws one piece: whole when it is home, and when it is not, a faint grey ghost if [ghosts] are wanted. */
private inline fun DrawScope.piece(i: Int, wins: Int, bloom: Float, ghosts: Boolean, draw: DrawScope.(Float) -> Unit) {
    if (i < wins) {
        val grow = if (i == wins - 1) bloom else 1f
        if (grow <= 0.001f) return
        scale(grow, Offset(ROOTS[i].x, ROOTS[i].y)) { draw(1f) }
    } else if (ghosts) {
        draw(0.3f)
    }
}

private fun DrawScope.cloud(x: Float, y: Float, s: Float, c: Color) {
    drawOval(c, Offset(x - 26f * s, y - 6f * s), Size(52f * s, 14f * s))
    drawCircle(c, 11f * s, Offset(x - 7f * s, y - 6f * s))
    drawCircle(c, 8.5f * s, Offset(x + 9f * s, y - 4f * s))
}

private val FLOW = listOf(Offset(219f, 178f), Offset(231f, 192f), Offset(212f, 210f), Offset(214f, 230f), Offset(246f, 248f), Offset(268f, 266f), Offset(252f, 292f))

private fun DrawScope.shimmer(t: Float) {
    for (k in 0 until 6) {
        val u = ((t * 0.16f + k / 6f) % 1f) * (FLOW.size - 1)
        val i = u.toInt().coerceAtMost(FLOW.size - 2)
        val a = FLOW[i]
        val b = FLOW[i + 1]
        val q = u - i
        val at = Offset(a.x + (b.x - a.x) * q, a.y + (b.y - a.y) * q)
        val w = 3f + (at.y - 178f) / 16f
        drawLine(Color.White.copy(alpha = 0.75f * sin(((t * 0.16f + k / 6f) % 1f) * PI.toFloat())), at - Offset(w, 0f), at + Offset(w, 0f), 2f, StrokeCap.Round)
    }
}

private fun DrawScope.leaves(t: Float) {
    for (k in 0 until 4) {
        val q = (t * 0.17f + k * 0.27f) % 1f
        val at = Offset(130f + k * 17f + sin(t * 2f + k) * 7f, 160f + q * 52f)
        rotate(t * 90f + k * 70f, at) {
            drawOval(Color(0xFF86DB8D).copy(alpha = (1f - q) * 0.95f), Offset(at.x - 3.4f, at.y - 1.7f), Size(6.8f, 3.4f))
        }
    }
}

private fun DrawScope.fire(t: Float, dark: Float) {
    val c = Offset(280f, 234f)
    val fl = 1f + sin(t * 13f) * 0.1f + sin(t * 7.3f) * 0.08f
    drawCircle(Color(0xFFFFA23D).copy(alpha = 0.10f + dark * 0.22f), 30f * fl, c - Offset(0f, 8f))
    for ((k, col) in listOf(0xFFFF7A2F, 0xFFFFB23D, 0xFFFFF0A0).withIndex()) {
        val s = (1f - k * 0.28f) * fl
        val lean = sin(t * 5f + k) * 2.5f
        val f = Path().apply {
            moveTo(c.x - 9f * s, c.y)
            cubicTo(c.x - 12f * s, c.y - 12f * s, c.x - 2f * s, c.y - 14f * s, c.x + lean, c.y - 26f * s)
            cubicTo(c.x + 4f * s, c.y - 14f * s, c.x + 12f * s, c.y - 10f * s, c.x + 9f * s, c.y)
            close()
        }
        drawPath(f, Color(col))
    }
    for (k in 0 until 3) {
        val q = (t * 0.6f + k * 0.33f) % 1f
        drawCircle(Color(0xFFFFD27A).copy(alpha = 1f - q), 1.3f, c + Offset(sin(t * 3f + k * 2f) * 6f, -22f - q * 30f))
    }
}

private fun DrawScope.beam(t: Float, dark: Float) {
    val o = Offset(368f, 82f)
    val a = PI.toFloat() + sin(t * 0.5f) * 0.55f
    val b = Path().apply {
        moveTo(o.x, o.y)
        lineTo(o.x + cos(a - 0.09f) * 250f, o.y + sin(a - 0.09f) * 250f)
        lineTo(o.x + cos(a + 0.09f) * 250f, o.y + sin(a + 0.09f) * 250f)
        close()
    }
    drawPath(b, Brush.radialGradient(listOf(Color(0xFFFFF3B0).copy(alpha = 0.25f + dark * 0.45f), Color(0x00FFF3B0)), o, 240f))
    drawCircle(Color(0xFFFFF6CC).copy(alpha = 0.5f + dark * 0.4f), 7f, o)
}

private val LAMPS = listOf(Offset(256f, 135f) to 0xFFFFD25E, Offset(284f, 133f) to 0xFFFF8FC0, Offset(318f, 133f) to 0xFF8CF0FF, Offset(344f, 132f) to 0xFFFFD25E)

private fun DrawScope.lanterns(t: Float, dark: Float) {
    for ((k, l) in LAMPS.withIndex()) {
        val (at, col) = l
        val g = 0.7f + 0.3f * sin(t * 1.8f + k * 1.7f)
        drawCircle(Brush.radialGradient(listOf(Color(col).copy(alpha = (0.25f + dark * 0.5f) * g), Color(col).copy(alpha = 0f)), at, 22f), 22f, at)
    }
}

/**
 * The valley with Moss in it, the boss if one is standing there, and the egg and pets of [family]. All can be poked.
 * [onPet] and [onEgg] get the spot, in units where the width is 100, so sparks can come from there.
 * With [ghosts] off, what has not been won back is left out.
 * [skyAbove] is more sky on top of the picture, for a screen that runs the valley up to its top edge.
 * With [nest] off the egg is not sitting out. Sparks and spots are still measured from the picture, not the sky.
 */
@Composable
fun LivingValley(
    wins: Int,
    hour: Float,
    boss: String?,
    mood: Mood,
    clock: State<Float>,
    fx: Fx,
    modifier: Modifier = Modifier,
    hat: String = "none",
    leaf: String = "s1",
    mossHop: State<Float>? = null,
    onMoss: () -> Unit = {},
    onBoss: () -> Unit = {},
    family: Family? = null,
    onPet: (Int, Offset) -> Unit = { _, _ -> },
    onEgg: (Offset) -> Unit = {},
    ghosts: Boolean = true,
    header: Boolean = false,
    skyAbove: Dp = 0.dp,
    nest: Boolean = true,
) {
    val herd = remember { Herd() }
    val folks by rememberUpdatedState(family)
    val tapPet by rememberUpdatedState(onPet)
    val tapEgg by rememberUpdatedState(onEgg)
    val tapMoss by rememberUpdatedState(onMoss)
    val tapBoss by rememberUpdatedState(onBoss)
    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds()) {
        val w = maxWidth
        Box(Modifier.fillMaxWidth().height(w * 0.75f + skyAbove)) {
            Scene(
                wins, hour, clock,
                Modifier.pointerInput(boss, hour, skyAbove, nest) {
                    detectTapGestures { at ->
                        val x = at.x / size.width * 400f
                        val y = (at.y - skyAbove.toPx()) / size.width * 400f
                        var who = folks?.let { herd.at(it, x, y, clock.value, asleepAt(hour)) } ?: -1
                        if (who == EGG && !nest) who = -1
                        if (who >= 0) herd.poke(who, clock.value)
                        when {
                            who == EGG -> tapEgg(herd.head(who) / 4f)
                            who >= 0 -> tapPet(who, herd.head(who) / 4f)
                            x < 140f && y > 140f -> tapMoss()
                            boss != null && x in 220f..370f && y in 110f..250f -> tapBoss()
                        }
                    }
                },
                boss, fx, null, family, herd, ghosts, header, skyAbove, nest,
            )
            Moss(
                mood, w * 0.3f,
                Modifier.offset(x = 10.dp, y = skyAbove + w * 0.75f - w * 0.3f * (292f / 240f) - 2.dp).graphicsLayer {
                    val h = mossHop?.value ?: 0f
                    transformOrigin = TransformOrigin(0.5f, 0.92f)
                    translationY = -h.coerceAtLeast(0f) * 46f * density
                    scaleY = 1f + h * (if (h < 0f) 0.2f else 0.08f)
                    scaleX = 1f - h * (if (h < 0f) 0.13f else 0.05f)
                },
                hat = hat, leaf = leaf,
            )
            FxLayer(fx, Modifier.fillMaxSize().padding(top = skyAbove))
        }
    }
}
