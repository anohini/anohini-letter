package com.anohini.letter.family.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.LIGHT_FELT_ALPHA
import com.anohini.letter.designsystem.ProcessingSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterFeltTest {

    /** Mean colour of felt_texture_ivory.webp (measured from the image): the cards' felt. */
    private val ivoryFelt = Color(0xFFECE3E1)

    /** Mean colour of felt_texture_indigo.webp (measured from the image): the main pill's felt. */
    private val indigoFelt = Color(0xFF3C3746)

    /** The ivory felt lifted by Paper Raised at 45% (Felt.IVORY_LIGHT): the pills and the text fields. */
    private val lightFelt = AnohiniColors.PaperRaised.copy(alpha = LIGHT_FELT_ALPHA).compositeOver(ivoryFelt)

    private fun contrast(foreground: Color, background: Color): Float {
        val fg = foreground.compositeOver(background).luminance()
        val bg = background.luminance()
        return (maxOf(fg, bg) + 0.05f) / (minOf(fg, bg) + 0.05f)
    }

    @Test
    fun `quiet ink meets WCAG AA for small text on the felt and on the ground`() {
        listOf(ivoryFelt, lightFelt, AnohiniColors.WarmIvory).forEach { ground ->
            val ratio = contrast(LetterInkQuiet, ground)
            assertTrue("quiet ink on $ground is $ratio:1", ratio >= 4.5f)
        }
    }

    @Test
    fun `ink muted alone would miss AA on the felt, which is why the family app has a quiet ink`() {
        assertTrue(contrast(AnohiniColors.InkMuted, ivoryFelt) < 4.5f)
    }

    @Test
    fun `ink is well above AA on the felt`() {
        assertTrue(contrast(LetterInk, ivoryFelt) >= 7f)
    }

    @Test
    fun `ivory words on the Deep Indigo felt pill are well above AA`() {
        assertTrue(contrast(AnohiniColors.WarmIvory, indigoFelt) >= 7f)
    }

    @Test
    fun `the notice label in Notice red meets AA on the felt`() {
        assertTrue(contrast(AnohiniColors.Notice, ivoryFelt) >= 4.5f)
    }

    @Test
    fun `a resting text field's outline meets the 3 to 1 for controls on the felt`() {
        assertTrue(contrast(LetterInkQuiet, lightFelt) >= 3f)
    }

    @Test
    fun `the route patch tells TalkBack where the note was written`() {
        assertEquals("Written on the home terminal", routePatchDescription(ProcessingSource.ON_DEVICE))
        assertEquals("Written in the cloud", routePatchDescription(ProcessingSource.IN_CLOUD))
    }

    @Test
    fun `paper words on the Notice red felt meet AA`() {
        val noticeFelt = dyed(AnohiniColors.Notice, ivoryFelt)
        val ratio = contrast(AnohiniColors.PaperRaised, noticeFelt)
        assertTrue("ivory on the notice felt is $ratio:1", ratio >= 4.5f)
    }

    @Test
    fun `ink on the gold felt (bold labels only) is above 3 to 1`() {
        // About 3.9:1, as on iOS: the approved design puts only bold labels (15 sp and up) on gold.
        val ratio = contrast(LetterInk, dyed(AnohiniColors.WarmGold, ivoryFelt))
        assertTrue("ink on the gold felt is $ratio:1", ratio >= 3f)
    }

    @Test
    fun `ivory words on the indigo name patch are well above AA`() {
        assertTrue(contrast(AnohiniColors.WarmIvory, indigoFelt) >= 7f)
        assertTrue(TOUCH_SIZE.value >= 48f)
    }

    @Test
    fun `round icon buttons keep the 48 dp touch target`() {
        assertTrue(LETTER_TOUCH_TARGET.value >= 48f)
        assertTrue(LETTER_ROUND_BUTTON_SIZE <= LETTER_TOUCH_TARGET)
    }

    @Test
    fun `icon-only controls tell TalkBack what they do`() {
        listOf(EARLIER_LETTER_LABEL, LATER_LETTER_LABEL, BACK_LABEL).forEach { assertTrue(it.isNotBlank()) }
    }

    @Test
    fun `every felt pill is at least the 48 dp touch target`() {
        assertTrue(LETTER_PILL_MIN_HEIGHT.value >= 48f)
    }
}
