package com.anohini.letter.designsystem

import androidx.compose.ui.text.font.FontFamily

/**
 * Jost (SIL OFL 1.1, github.com/google/fonts/tree/main/ofl/jost).
 *
 * PENDING: res/font/jost.ttf and its license are not in the repo yet; the download was
 * blocked in the session that wired the brand typography. Until the file is added this
 * falls back to the platform sans, so every brand style still renders.
 *
 * To finish: put the variable font `Jost[wght].ttf` at res/font/jost.ttf, its OFL.txt at
 * src/main/assets/licenses/jost-OFL.txt, and replace the value below with
 *
 *     FontFamily(
 *         jost(FontWeight.Light), jost(FontWeight.Normal),
 *         jost(FontWeight.Medium), jost(FontWeight.SemiBold)
 *     )
 *
 * where `jost(weight)` is `Font(R.font.jost, weight, variationSettings =
 * FontVariation.Settings(FontVariation.weight(weight.weight)))`. Compose applies
 * variation settings on API 26+, which is this project's minSdk.
 */
internal val JostFontFamily: FontFamily = FontFamily.Default
