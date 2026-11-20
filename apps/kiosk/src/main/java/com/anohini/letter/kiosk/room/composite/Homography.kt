package com.anohini.letter.kiosk.room.composite

import kotlin.math.abs
import kotlin.math.hypot

/** A point in video pixels (origin top-left, y down) or in a unit square. */
data class Point(val x: Double, val y: Double)

/** A picture area: four corners, clockwise from the picture's top-left (in image space, y down). */
data class Quad(val topLeft: Point, val topRight: Point, val bottomRight: Point, val bottomLeft: Point) {
    /** Mean of the top and bottom edge lengths. */
    val width: Double get() = (distance(topLeft, topRight) + distance(bottomLeft, bottomRight)) / 2

    /** Mean of the left and right edge lengths. */
    val height: Double get() = (distance(topLeft, bottomLeft) + distance(topRight, bottomRight)) / 2

    val aspect: Double get() = if (height > 0) width / height else 0.0
}

private fun distance(a: Point, b: Point): Double = hypot(b.x - a.x, b.y - a.y)

private const val SINGULAR_EPSILON = 1e-12

/**
 * A plane projective transform, as a row-major 3 x 3 matrix [m]: (x, y) maps to
 * ((m0 x + m1 y + m2) / w, (m3 x + m4 y + m5) / w) with w = m6 x + m7 y + m8.
 */
class Homography(m: DoubleArray) {

    private val m: DoubleArray = m.copyOf()

    init {
        require(m.size == 9) { "A homography needs 9 values, got ${m.size}" }
    }

    /** The mapped point; null where the transform is at infinity. */
    fun map(p: Point): Point? {
        val w = m[6] * p.x + m[7] * p.y + m[8]
        if (abs(w) < SINGULAR_EPSILON) return null
        return Point((m[0] * p.x + m[1] * p.y + m[2]) / w, (m[3] * p.x + m[4] * p.y + m[5]) / w)
    }

    /** The inverse transform; null when this one is singular. */
    fun inverse(): Homography? {
        val (a, b, c, d, e) = m
        val f = m[5]
        val g = m[6]
        val h = m[7]
        val i = m[8]
        val co00 = e * i - f * h
        val co01 = -(d * i - f * g)
        val co02 = d * h - e * g
        val det = a * co00 + b * co01 + c * co02
        if (abs(det) < SINGULAR_EPSILON) return null
        val adjugate = doubleArrayOf(
            co00, -(b * i - c * h), b * f - c * e,
            co01, a * i - c * g, -(a * f - c * d),
            co02, -(a * h - b * g), a * e - b * d
        )
        return Homography(DoubleArray(9) { adjugate[it] / det })
    }

    /** For a GLSL mat3 uniform (glUniformMatrix3fv without transpose): column-major floats. */
    fun toGlColumnMajor(): FloatArray = FloatArray(9) { index ->
        val column = index / 3
        val row = index % 3
        m[row * 3 + column].toFloat()
    }

    companion object {
        /**
         * Maps the unit square onto [quad]: (0,0) to its top-left, (1,0) top-right,
         * (1,1) bottom-right, (0,1) bottom-left (Heckbert's square-to-quad). Null when
         * the quad is degenerate.
         */
        fun unitSquareToQuad(quad: Quad): Homography? {
            val (x0, y0) = quad.topLeft
            val (x1, y1) = quad.topRight
            val (x2, y2) = quad.bottomRight
            val (x3, y3) = quad.bottomLeft
            val dx3 = x0 - x1 + x2 - x3
            val dy3 = y0 - y1 + y2 - y3
            val matrix = if (abs(dx3) < SINGULAR_EPSILON && abs(dy3) < SINGULAR_EPSILON) {
                doubleArrayOf(x1 - x0, x3 - x0, x0, y1 - y0, y3 - y0, y0, 0.0, 0.0, 1.0)
            } else {
                val dx1 = x1 - x2
                val dx2 = x3 - x2
                val dy1 = y1 - y2
                val dy2 = y3 - y2
                val det = dx1 * dy2 - dx2 * dy1
                if (abs(det) < SINGULAR_EPSILON) return null
                val g = (dx3 * dy2 - dx2 * dy3) / det
                val h = (dx1 * dy3 - dx3 * dy1) / det
                doubleArrayOf(x1 - x0 + g * x1, x3 - x0 + h * x3, x0, y1 - y0 + g * y1, y3 - y0 + h * y3, y0, g, h, 1.0)
            }
            return Homography(matrix).takeIf { it.inverse() != null }
        }

        /** Maps [quad] onto the unit square (the inverse of [unitSquareToQuad]). */
        fun quadToUnitSquare(quad: Quad): Homography? = unitSquareToQuad(quad)?.inverse()
    }
}
