package com.anohini.letter.family.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import com.anohini.letter.designsystem.AnohiniColors

/*
 * A line drawing in the house style of Ano's pictures (thin ink line, soft colours, plenty of
 * white paper), written as the mockups' SVG: rectangles, circles, ellipses, lines and paths.
 * The waiting envelope and the character screen's example use it; the debug demo renders its
 * made-up pictures with it. iOS: `Sketch.swift` (the same markup draws the same picture).
 */

/** One shape of a sketch, in the sketch's own units. */
class SketchShape(val path: Path, val fill: Color?, val stroke: Color?, val lineWidth: Float)

/** A drawing [width] x [height] units, painted in order. */
class Sketch(val width: Float, val height: Float, svg: String) {
    val shapes: List<SketchShape> = svgShapes(svg)
}

private val ELEMENT = Regex("<(rect|circle|ellipse|line|path)\\s([^>]*)>")
private val ATTRIBUTE = Regex("([a-z][a-z0-9-]*)=\"([^\"]*)\"")
private const val HEX_COLOR_LENGTH = 7

private fun svgShapes(svg: String): List<SketchShape> =
    ELEMENT.findAll(svg).mapNotNull { match ->
        val attributes = ATTRIBUTE.findAll(match.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] }
        svgShape(match.groupValues[1], attributes)
    }.toList()

private fun svgShape(name: String, attributes: Map<String, String>): SketchShape? {
    fun number(key: String): Float = attributes[key]?.toFloatOrNull() ?: 0f
    val path = when (name) {
        "rect" -> Path().apply {
            addRoundRect(RoundRect(Rect(Offset(number("x"), number("y")), Size(number("width"), number("height"))), CornerRadius(number("rx"))))
        }
        "circle" -> Path().apply { addOval(Rect(Offset(number("cx"), number("cy")), number("r"))) }
        "ellipse" -> Path().apply {
            addOval(Rect(number("cx") - number("rx"), number("cy") - number("ry"), number("cx") + number("rx"), number("cy") + number("ry")))
        }
        "line" -> svgPath("M${number("x1")} ${number("y1")} L${number("x2")} ${number("y2")}")
        "path" -> svgPath(attributes["d"].orEmpty())
        else -> return null
    }
    val stroke = attributes["stroke"]?.let(::svgColor)
    // SVG fills black when nothing is said; here only shapes without a stroke fill in ink.
    val fill = if ("fill" in attributes) attributes["fill"]?.let(::svgColor) else AnohiniColors.DeepIndigo.takeIf { stroke == null }
    return SketchShape(path, fill, stroke, attributes["stroke-width"]?.toFloatOrNull() ?: 1f)
}

private fun svgPath(data: String): Path = PathParser().parsePathString(data).toPath()

/** "#RRGGBB" as a colour; "none" (or anything else) as none. */
private fun svgColor(value: String): Color? {
    if (!value.startsWith("#") || value.length != HEX_COLOR_LENGTH) return null
    val rgb = value.drop(1).toLongOrNull(radix = 16) ?: return null
    return Color(0xFF000000 or rgb)
}

/** Paints [sketch] scaled to cover this scope, centred (`xMidYMid slice`). */
fun DrawScope.drawSketch(sketch: Sketch) {
    val scale = maxOf(size.width / sketch.width, size.height / sketch.height)
    translate((size.width - sketch.width * scale) / 2, (size.height - sketch.height * scale) / 2) {
        scale(scale, pivot = Offset.Zero) {
            sketch.shapes.forEach { shape ->
                shape.fill?.let { drawPath(shape.path, it) }
                shape.stroke?.let { drawPath(shape.path, it, style = Stroke(width = shape.lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            }
        }
    }
}

/** A sketch filling its frame (cropped, centred). Decorative. */
@Composable
fun SketchView(sketch: Sketch, modifier: Modifier = Modifier) {
    val drawn = remember(sketch) { sketch }
    Canvas(modifier = modifier) { drawSketch(drawn) }
}
