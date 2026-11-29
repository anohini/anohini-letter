package com.anohini.letter.family.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The few line icons the core Material set lacks, drawn in the felt's ink at a thin line
 * (the mockups' SF Symbols): the sun of the morning tag, the clock of "Today", the photo of
 * the photo count, "..." for a home's settings. Decorative: their buttons carry the words.
 */

enum class LineIcon { SUN, CLOCK, PHOTO, MORE }

private const val ICON_UNITS = 24f
private const val SUN_RAYS = 8

@Composable
fun LineIconView(icon: LineIcon, color: Color, size: Dp, modifier: Modifier = Modifier, stroke: Dp = 1.8.dp) {
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / ICON_UNITS
        val line = Stroke(width = stroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            LineIcon.SUN -> drawSun(unit, color, line)
            LineIcon.CLOCK -> drawClock(unit, color, line)
            LineIcon.PHOTO -> drawPhoto(unit, color, line)
            LineIcon.MORE -> repeat(3) { drawCircle(color, radius = 2.2f * unit, center = Offset((5f + 7f * it) * unit, 12f * unit)) }
        }
    }
}

private fun DrawScope.drawSun(unit: Float, color: Color, line: Stroke) {
    val middle = Offset(12f * unit, 12f * unit)
    drawCircle(color, radius = 4.5f * unit, center = middle, style = line)
    repeat(SUN_RAYS) { ray ->
        val angle = 2 * PI * ray / SUN_RAYS
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        drawLine(color, middle + direction * (7.5f * unit), middle + direction * (10f * unit), line.width, StrokeCap.Round)
    }
}

private fun DrawScope.drawClock(unit: Float, color: Color, line: Stroke) {
    val middle = Offset(12f * unit, 12f * unit)
    drawCircle(color, radius = 9f * unit, center = middle, style = line)
    val hands = Path().apply {
        moveTo(12f * unit, 7f * unit)
        lineTo(12f * unit, 12f * unit)
        lineTo(15.5f * unit, 14f * unit)
    }
    drawPath(hands, color, style = line)
}

private fun DrawScope.drawPhoto(unit: Float, color: Color, line: Stroke) {
    drawRoundRect(color, Offset(3f * unit, 5f * unit), Size(18f * unit, 14f * unit), CornerRadius(2.5f * unit), style = line)
    drawCircle(color, radius = 1.8f * unit, center = Offset(8.5f * unit, 10f * unit), style = line)
    val hill = Path().apply {
        moveTo(4f * unit, 17.5f * unit)
        lineTo(10f * unit, 12.5f * unit)
        lineTo(14f * unit, 15.5f * unit)
        lineTo(16.5f * unit, 13.5f * unit)
        lineTo(20f * unit, 16.5f * unit)
    }
    drawPath(hill, color, style = line)
}
