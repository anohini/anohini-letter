package com.anohini.letter.designsystem

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeltHelpersTest {

    private val delta = 0.001f

    @Test
    fun `gold thread for on-device work, silver thread for the cloud`() {
        assertEquals(AnohiniColors.WarmGold, routeThreadColor(ProcessingSource.ON_DEVICE))
        assertEquals(
            lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, 0.25f),
            routeThreadColor(ProcessingSource.IN_CLOUD)
        )
    }

    @Test
    fun `silver thread is darker than soft silver, so it shows on ivory felt`() {
        assertNotEquals(AnohiniColors.SoftSilver, routeThreadColor(ProcessingSource.IN_CLOUD))
    }

    @Test
    fun `a route patch keeps the art's 640 x 220 aspect`() {
        assertEquals(220f, routePatchHeight(640.dp).value, delta)
        assertEquals(22f, routePatchHeight(64.dp).value, delta)
    }

    @Test
    fun `the patch shadow is 3 dp at 104 dp wide and scales with the width`() {
        assertEquals(3f, routePatchElevation(104.dp).value, delta)
        assertEquals(3f * 62f / 104f, routePatchElevation(62.dp).value, delta)
    }

    @Test
    fun `the badge art lies inside its canvas`() {
        assertTrue(BADGE_LEFT in 0f..BADGE_RIGHT)
        assertTrue(BADGE_RIGHT <= PATCH_SOURCE_WIDTH)
        assertTrue(BADGE_TOP in 0f..BADGE_BOTTOM)
        assertTrue(BADGE_BOTTOM <= PATCH_SOURCE_HEIGHT)
    }

    @Test
    fun `the night veil is Deep Indigo at 40 percent`() {
        assertEquals(0.4f, NIGHT_VEIL_ALPHA, delta)
    }

    @Test
    fun `the family scale is set in the felt face`() {
        familyStyles().forEach { (name, style) ->
            assertEquals("$name font", FeltFont, style.fontFamily)
        }
    }

    @Test
    fun `the family scale uses only the bundled Medium and Bold weights`() {
        familyStyles().forEach { (name, style) ->
            assertTrue("$name weight ${style.fontWeight}", style.fontWeight in setOf(FontWeight.Medium, FontWeight.Bold))
        }
    }

    private fun familyStyles() = with(AnohiniTypography) {
        listOf(
            "displayLarge" to displayLarge, "displayMedium" to displayMedium, "displaySmall" to displaySmall,
            "headlineLarge" to headlineLarge, "headlineMedium" to headlineMedium, "headlineSmall" to headlineSmall,
            "titleLarge" to titleLarge, "titleMedium" to titleMedium, "titleSmall" to titleSmall,
            "bodyLarge" to bodyLarge, "bodyMedium" to bodyMedium, "bodySmall" to bodySmall,
            "labelLarge" to labelLarge, "labelMedium" to labelMedium, "labelSmall" to labelSmall
        )
    }
}
