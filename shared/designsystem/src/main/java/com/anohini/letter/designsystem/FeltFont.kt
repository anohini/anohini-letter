package com.anohini.letter.designsystem

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * The single text face of the felt UI, in both apps: Zen Maru Gothic (SIL OFL 1.1, The Zen
 * Maru Gothic Project Authors; licence in assets/licenses/zen-maru-gothic-OFL.txt), rounded
 * and hand-made in feel. Only Medium and Bold are bundled, so every felt style uses one of
 * the two (no synthesized weights).
 *
 * The kiosk keeps byte-identical copies of the two files in its own res/font (the iOS
 * kiosk's asset sync reads them from there); same-named app resources overlay this
 * module's, so both apps draw the same face.
 */
val FeltFont: FontFamily = FontFamily(
    Font(R.font.zen_maru_gothic_medium, FontWeight.Medium),
    Font(R.font.zen_maru_gothic_bold, FontWeight.Bold)
)
