package com.screenless.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape

/** One filled or stroked shape. Colours are palette slot names or #RRGGBB. */
internal class Layer(d: String, val c: String, val a: Float, val sw: Float) {
    val path: Path = PathParser().parsePathString(d).toPath()
}

/** Turns the text in [ArtData] into drawable layers, once. */
internal object Art {
    private val cache = HashMap<String, List<Layer>>()
    private val colors = HashMap<String, Color>()

    private fun parse(s: String): List<Layer> {
        if (s.isEmpty()) return emptyList()
        return s.split(';').map { part ->
            val f = part.split('|')
            Layer(f[0], f[1], f[2].toFloat(), f[3].toFloat())
        }
    }

    private fun memo(key: String, src: () -> String?): List<Layer> =
        cache.getOrPut(key) { parse(src() ?: "") }

    fun mascot(key: String): List<Layer> = memo("m.$key") { ArtData.MASCOT[key] }
    fun icon(name: String): List<Layer> = memo("i.$name") { ArtData.ICONS[name] }
    fun creature(id: String): List<Layer> = memo("c.$id") { ArtData.CREATURES[id] }
    fun boss(key: String): List<Layer> = memo("b.$key") { ArtData.BOSSES[key] }
    fun valley(key: String): List<Layer> = memo("v.$key") { ArtData.VALLEY[key] }
    fun avatar(i: Int): List<Layer> = memo("a.$i") { ArtData.AVATARS[Math.floorMod(i, ArtData.AVATARS.size)] }

    fun glyph(name: String): Path = glyphs.getOrPut(name) { PathParser().parsePathString(ArtData.GLYPHS[name] ?: "M0 0").toPath() }
    private val glyphs = HashMap<String, Path>()

    fun hex(c: String): Color = colors.getOrPut(c) {
        val v = c.removePrefix("#").toLong(16)
        Color((0xFF000000L or v).toInt())
    }
}

internal val GreyFilter: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

internal fun DrawScope.drawLayers(
    ls: List<Layer>,
    resolve: (String) -> Color,
    alpha: Float = 1f,
    filter: ColorFilter? = null,
) {
    for (l in ls) {
        val col = resolve(l.c)
        if (l.sw > 0f) {
            drawPath(l.path, col, alpha * l.a, Stroke(l.sw, cap = StrokeCap.Round, join = StrokeJoin.Round), filter)
        } else {
            drawPath(l.path, col, alpha * l.a, colorFilter = filter)
        }
    }
}

private val DEFAULT_SLOTS = mapOf(
    "main" to Color(0xFF3D9BFF), "mainDk" to Color(0xFF1F78DB), "mainLt" to Color(0xFFA8D4FF),
    "glyph" to Color.White, "glyph2" to Color(0xFF1E2A35),
)

private fun slotResolver(slots: Map<String, Color>): (String) -> Color = { c ->
    slots[c] ?: DEFAULT_SLOTS[c] ?: if (c.startsWith("#")) Art.hex(c) else Color.Magenta
}

internal val CREATURE_COLORS: (String) -> Color = slotResolver(emptyMap())

/** A full-colour illustrated icon from the design set. */
@Composable
fun Icon(name: String, size: Dp, modifier: Modifier = Modifier, grey: Boolean = false, alpha: Float = 1f, slots: Map<String, Color> = emptyMap()) {
    val ls = Art.icon(name)
    val res = slotResolver(C.look.recolor[name]?.let { it + slots } ?: slots)
    Canvas(modifier.size(size)) {
        scale(this.size.width / 64f, Offset.Zero) { drawLayers(ls, res, alpha, if (grey) GreyFilter else null) }
    }
}

/** A single-colour UI glyph (check, chevron, lock and so on). */
@Composable
fun Glyph(name: String, size: Dp, color: Color, modifier: Modifier = Modifier, width: Float = 2.2f, fill: Boolean = false) {
    val p = Art.glyph(name)
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) {
            if (fill) drawPath(p, color)
            drawPath(p, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A power emblem tinted for use on a coloured background. */
@Composable
fun PowerEmblem(power: com.screenless.app.data.Power, size: Dp, modifier: Modifier = Modifier, tint: Color = Color.White, alpha: Float = 1f) {
    Icon(power.name.lowercase(), size, modifier, alpha = alpha, slots = mapOf("glyph" to tint, "glyph2" to Color.Black))
}

/** A card pack coloured for its tier. */
@Composable
fun PackIcon(tier: Int, size: Dp, modifier: Modifier = Modifier) {
    val m = tierColor(tier)
    Icon("pack", size, modifier, slots = mapOf("main" to m, "mainDk" to tierDark(tier), "mainLt" to m.lighten(0.5f)))
}

@Composable
fun CreatureArt(id: String, modifier: Modifier = Modifier) {
    val ls = Art.creature(id)
    val res = slotResolver(emptyMap())
    Canvas(modifier) {
        scale(size.width / 200f, Offset.Zero) { drawLayers(ls, res) }
    }
}

/** The player's profile picture. A different cast from Moss, the app's mascot. */
@Composable
fun Avatar(index: Int, size: Dp, modifier: Modifier = Modifier, ring: Color? = null) {
    val ls = Art.avatar(index)
    val res = slotResolver(emptyMap())
    val bg = AVATAR_BG[Math.floorMod(index, AVATAR_BG.size)]
    Canvas(modifier.size(size).clip(CircleShape)) {
        drawRect(bg)
        val s = this.size.width / 170f
        scale(s, Offset.Zero) {
            translate(-15f, -30f) { drawLayers(ls, res) }
        }
        if (ring != null) drawCircle(ring, this.size.width / 2f - 2f, center, style = Stroke(4f))
    }
}

private val AVATAR_BG = listOf(
    Color(0xFFFFE3C8), Color(0xFFFFDCEA), Color(0xFFEBDAC8), Color(0xFFD9F5DF),
    Color(0xFFE2E8EE), Color(0xFFFFF1BD), Color(0xFFD7E3FF), Color(0xFFEADDFF),
    Color(0xFFD5F4E6), Color(0xFFF4E6D6), Color(0xFFE5DEF5), Color(0xFFD6EAFF),
)

internal fun Color.lighten(t: Float): Color = Color(red + (1f - red) * t, green + (1f - green) * t, blue + (1f - blue) * t, alpha)
internal fun Color.darken(t: Float): Color = Color(red * (1f - t), green * (1f - t), blue * (1f - t), alpha)
