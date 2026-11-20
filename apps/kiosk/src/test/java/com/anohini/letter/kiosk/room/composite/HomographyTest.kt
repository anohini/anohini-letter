package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HomographyTest {

    private val tilted = Quad(Point(323.0, 1393.0), Point(606.0, 1408.0), Point(596.0, 1603.0), Point(313.0, 1589.0))
    private val perspective = Quad(Point(100.0, 100.0), Point(300.0, 120.0), Point(320.0, 260.0), Point(90.0, 240.0))

    private fun assertPoint(expected: Point, actual: Point?, tolerance: Double = 1e-6) {
        assertNotNull(actual)
        assertEquals(expected.x, actual!!.x, tolerance)
        assertEquals(expected.y, actual.y, tolerance)
    }

    @Test
    fun `unit square corners map onto the quad corners`() {
        listOf(tilted, perspective).forEach { quad ->
            val h = requireNotNull(Homography.unitSquareToQuad(quad))
            assertPoint(quad.topLeft, h.map(Point(0.0, 0.0)))
            assertPoint(quad.topRight, h.map(Point(1.0, 0.0)))
            assertPoint(quad.bottomRight, h.map(Point(1.0, 1.0)))
            assertPoint(quad.bottomLeft, h.map(Point(0.0, 1.0)))
        }
    }

    @Test
    fun `quad to unit square is the inverse`() {
        val h = requireNotNull(Homography.quadToUnitSquare(perspective))
        assertPoint(Point(0.0, 0.0), h.map(perspective.topLeft))
        assertPoint(Point(1.0, 1.0), h.map(perspective.bottomRight))
        val round = requireNotNull(Homography.unitSquareToQuad(perspective)).map(Point(0.3, 0.7))
        assertPoint(Point(0.3, 0.7), h.map(round!!))
    }

    @Test
    fun `a parallelogram maps affinely`() {
        val quad = Quad(Point(0.0, 0.0), Point(4.0, 0.0), Point(6.0, 2.0), Point(2.0, 2.0))
        val h = requireNotNull(Homography.unitSquareToQuad(quad))
        assertPoint(Point(3.0, 1.0), h.map(Point(0.5, 0.5)))
    }

    @Test
    fun `degenerate quads have no homography`() {
        val line = Quad(Point(0.0, 0.0), Point(1.0, 0.0), Point(2.0, 0.0), Point(3.0, 0.0))
        assertNull(Homography.quadToUnitSquare(line))
    }

    @Test
    fun `gl matrix is column major`() {
        val h = Homography(doubleArrayOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0))
        assertArrayEquals(floatArrayOf(1f, 4f, 7f, 2f, 5f, 8f, 3f, 6f, 9f), h.toGlColumnMajor(), 0f)
    }

    @Test
    fun `quad size is the mean of opposite sides`() {
        val quad = Quad(Point(0.0, 0.0), Point(4.0, 0.0), Point(4.0, 2.0), Point(0.0, 2.0))
        assertEquals(4.0, quad.width, 1e-9)
        assertEquals(2.0, quad.height, 1e-9)
        assertEquals(2.0, quad.aspect, 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a matrix needs nine values`() {
        Homography(DoubleArray(8))
    }
}
