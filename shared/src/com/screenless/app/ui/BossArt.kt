package com.screenless.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal val HEX: (String) -> Color = { if (it.startsWith("#")) Art.hex(it) else Color.Magenta }
private val WHITE_HIT = ColorFilter.tint(Color.White.copy(alpha = 0.75f), BlendMode.SrcAtop)
private val FLOATERS = setOf("fomo", "algorithm")

/** The colour that sparks and rings take when this boss is hit. */
fun bossColor(id: String): Color = when (id) {
    "ping" -> Color(0xFFFF4D5E)
    "autoplay" -> Color(0xFF8A55FF)
    "scroll" -> Color(0xFFFFC64D)
    "leech" -> Color(0xFFE0559A)
    "goblin" -> Color(0xFF7ED957)
    "fomo" -> Color(0xFF8FA3FF)
    "algorithm" -> Color(0xFF35D6E8)
    else -> Color(0xFFFF3D8B)
}

/**
 * Draws a boss on its 200x200 grid.
 * [px] is how many pixels one unit takes up. [t] seconds, for breathing. [look] moves the pupils, -1..1. [punch] 1 = just hit. [hurt] swaps in the crossed eyes.
 */
internal fun DrawScope.drawBoss(id: String, px: Float, t: Float, look: Offset = Offset.Zero, punch: Float = 0f, hurt: Boolean = false, alpha: Float = 1f) {
    val breathe = sin(t * 2.6f)
    val float = if (id in FLOATERS) sin(t * 1.7f) * 7f else 0f
    // The Ping cannot keep still: it rings every few seconds.
    val ring = if (id == "ping" && t % 2.4f < 0.55f) sin(t * 58f) * 5f else 0f
    val filter = if (punch > 0.55f) WHITE_HIT else null
    translate(ring + punch * 13f, float) {
        rotate(punch * 9f + breathe * 0.7f, Offset(100f, 190f)) {
            scale(1f + punch * 0.13f - breathe * 0.012f, 1f - punch * 0.17f + breathe * 0.018f, Offset(100f, 190f)) {
                stamp("b.$id.body", Art.boss("$id.body"), HEX, px, alpha, filter)
                if (hurt) {
                    stamp("b.$id.hurt", Art.boss("$id.hurt"), HEX, px, alpha, filter)
                } else {
                    translate(look.x * 5f, look.y * 4f) { drawLayers(Art.boss("$id.pupils"), HEX, alpha, filter) }
                }
            }
        }
    }
}

@Composable
fun BossArt(id: String, size: Dp, clock: State<Float>, modifier: Modifier = Modifier, fx: Fx? = null, hurt: Boolean = false, look: Offset = Offset(-0.8f, 0.5f)) {
    Canvas(modifier.size(size)) {
        val t = clock.value
        val wander = Offset(sin(t * 0.9f) * 0.3f, abs(sin(t * 0.6f * PI.toFloat())) * 0.2f)
        val px = this.size.width / 200f
        scale(px, Offset.Zero) {
            drawBoss(id, px, t, look + wander, fx?.punch?.floatValue ?: 0f, hurt)
        }
    }
}
