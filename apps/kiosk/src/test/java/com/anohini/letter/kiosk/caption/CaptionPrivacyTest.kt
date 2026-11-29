package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionPrivacyTest {

    private fun kept(raw: String): String? = cleanCaption(raw)?.takeUnless(::isOffLimitsCaption)

    @Test
    fun `real caption - the bathrobe aside is removed and the rest is kept`() {
        val raw = "Someone seems to be relaxing indoors, possibly in a bathrobe, with natural light coming through a window."
        assertEquals("Someone seems to be relaxing indoors, with natural light coming through a window.", kept(raw))
    }

    @Test
    fun `real caption - the clothing tail is removed and the selfie drops the caption`() {
        val raw = "Someone seems to be taking a selfie indoors, wearing glasses and a striped robe."
        assertEquals("Someone seems to be taking a selfie indoors.", cleanCaption(raw))
        assertTrue(isOffLimitsCaption("Someone seems to be taking a selfie indoors."))
        assertEquals(null, kept(raw))
    }

    @Test
    fun `a clothing tail is removed`() {
        assertEquals(
            "Someone seems to be reading on the sofa.",
            kept("Someone seems to be reading on the sofa, wearing a striped sweater.")
        )
        assertEquals(
            "Someone seems to be cooking, with the window open.",
            kept("Someone seems to be cooking, dressed in a blue coat, with the window open.")
        )
    }

    @Test
    fun `an in or with aside about appearance is removed`() {
        assertEquals("Someone seems to be reading.", kept("Someone seems to be reading, with long grey hair."))
        assertEquals("Someone seems to be resting.", kept("Someone seems to be resting, perhaps in her pajamas."))
    }

    @Test
    fun `an inline clothing phrase is removed`() {
        assertEquals("Someone seems to be relaxing on the sofa.", kept("Someone seems to be relaxing in pajamas on the sofa."))
        assertEquals("Someone seems to be reading.", kept("Someone in a red shirt seems to be reading."))
        assertEquals("Someone seems to be reading.", kept("Someone wearing glasses seems to be reading."))
        assertEquals("Someone seems to be relaxing and reading.", kept("Someone seems to be relaxing in pajamas and reading."))
    }

    @Test
    fun `a removal that would not leave a sentence is not made`() {
        assertEquals("Someone seems to be wearing a red sweater.", cleanCaption("Someone seems to be wearing a red sweater."))
        assertEquals(null, kept("Someone seems to be wearing a red sweater."))
        assertEquals(null, kept("Someone seems to be dressed in a robe."))
    }

    @Test
    fun `asides that are not about appearance are kept`() {
        val captions = listOf(
            "Someone seems to be reading, with a cup of tea nearby.",
            "Someone seems to be cooking in the kitchen.",
            "Someone seems to be putting keys in a coat pocket.",
            "Someone seems to be sitting in the living room, in the afternoon light."
        )
        captions.forEach { assertEquals(it, kept(it)) }
    }

    @Test
    fun `an aside with a private scene word is never removed, so the caption drops`() {
        assertEquals(null, kept("Someone seems to be standing in the hallway, wearing only a towel."))
        assertEquals(null, kept("Someone seems to be resting, possibly in a bathrobe after a shower."))
    }

    @Test
    fun `every off-limits word drops the caption`() {
        val words = listOf(
            "bath", "bathing", "bathtub", "bathrobe", "robe", "robes", "robed", "shower", "showering", "towel",
            "pajama", "pajamas", "pyjamas", "nightgown", "nightwear", "underwear", "naked", "nude", "undress",
            "undressing", "dressing", "getting dressed", "toilet", "bathroom", "bed", "beds", "bedside",
            "bedroom", "selfie", "selfies", "camera", "wearing"
        )
        words.forEach { word ->
            assertTrue("\"$word\" must drop", isOffLimitsCaption("Someone seems to be near the $word now."))
        }
    }

    @Test
    fun `matching ignores case`() {
        assertTrue(isOffLimitsCaption("The BATHROOM door seems to be open."))
        assertTrue(isOffLimitsCaption("Bed linen seems to be folded."))
        assertTrue(isOffLimitsCaption("Someone seems to be looking into the Camera."))
    }

    @Test
    fun `matching is whole word`() {
        val safe = listOf(
            "Someone seems to be looking at a space probe model.",
            "Someone seems to be opening the wardrobe.",
            "Robert seems to be reading.",
            "Someone seems to be sorting toiletries.",
            "Someone seems to be watering the flowerbed.",
            "A hook seems to be embedded in the wall.",
            "Someone seems to be looking at the photos on the shelf.",
            "The room seems quiet, with the curtains drawn."
        )
        safe.forEach { assertFalse("\"$it\" must be kept", isOffLimitsCaption(it)) }
    }

    @Test
    fun `salad dressing and a sofa bed are accepted collateral`() {
        assertTrue(isOffLimitsCaption("Someone seems to be making a salad dressing."))
        assertTrue(isOffLimitsCaption("Someone seems to be sitting on the sofa bed."))
    }

    @Test
    fun `ordinary captions are unchanged`() {
        val caption = "Someone seems to be watering the plants by the window."
        assertEquals(caption, kept(caption))
        assertEquals("The room seems quiet and bright.", kept("The room seems quiet and bright."))
    }
}
