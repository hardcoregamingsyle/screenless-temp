package com.screenless.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil

/**
 * Art that never changes shape, painted once and then stamped wherever it goes. The scenes move all the time,
 * and painting every leaf and hill again for each frame is far too much work for a cheap phone.
 */
private class Stamp(val img: ImageBitmap, val at: Offset, val px: Float)

/** Pixels per unit of the art. A few fixed sizes, so two scenes of different size do not keep repainting each other's. */
private val SIZES = floatArrayOf(0.75f, 1.5f, 3f)
private val stamps = Array(SIZES.size) { HashMap<String, Stamp>() }

private fun paint(ls: List<Layer>, resolve: (String) -> Color, px: Float): Stamp {
    var box: Rect? = null
    for (l in ls) {
        val b = l.path.getBounds().inflate(l.sw / 2f + 1f)
        box = box?.let { Rect(minOf(it.left, b.left), minOf(it.top, b.top), maxOf(it.right, b.right), maxOf(it.bottom, b.bottom)) } ?: b
    }
    val r = box ?: Rect(0f, 0f, 1f, 1f)
    val img = ImageBitmap(ceil(r.width * px).toInt().coerceAtLeast(1), ceil(r.height * px).toInt().coerceAtLeast(1))
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(img.width.toFloat(), img.height.toFloat())) {
        scale(px, Offset.Zero) { translate(-r.left, -r.top) { drawLayers(ls, resolve) } }
    }
    img.prepareToDraw()
    return Stamp(img, r.topLeft, px)
}

/** Draws [ls] in its own units. [key] names the art and its colours; [px] is how many pixels one unit takes up on screen. */
internal fun DrawScope.stamp(
    key: String,
    ls: List<Layer>,
    resolve: (String) -> Color,
    px: Float,
    alpha: Float = 1f,
    filter: ColorFilter? = null,
) {
    if (ls.isEmpty()) return
    val i = SIZES.indexOfFirst { px <= it }.let { if (it < 0) SIZES.lastIndex else it }
    val s = stamps[i].getOrPut(key) { paint(ls, resolve, SIZES[i]) }
    translate(s.at.x, s.at.y) {
        scale(1f / s.px, Offset.Zero) { drawImage(s.img, Offset.Zero, alpha, colorFilter = filter) }
    }
}
