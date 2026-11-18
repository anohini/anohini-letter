package com.anohini.letter.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Hairline border alpha on light ground (Deep Indigo) and on night ground (Soft Silver). */
private const val DAY_HAIRLINE_ALPHA = 0.12f
private const val NIGHT_HAIRLINE_ALPHA = 0.28f

/**
 * Brand color roles that flip between the day (ivory paper) and night (Deep Indigo)
 * grounds. Shared components and kiosk UI read these instead of fixed [AnohiniColors],
 * so one theme switch turns the whole screen. Every value is a brand token or a
 * derived alpha of one; no new colors.
 */
@Immutable
data class BrandColors(
    /** The screen itself. */
    val ground: Color,
    /** A sheet of letter paper on the ground (cards). */
    val paper: Color,
    /** Primary text. */
    val ink: Color,
    /** Secondary text. */
    val inkMuted: Color,
    /** 1 dp borders and rules. */
    val hairline: Color,
    /** Backdrop behind text that sits on a photo; callers apply their own alpha. */
    val scrim: Color,
    val isNight: Boolean
)

val DayBrandColors = BrandColors(
    ground = AnohiniColors.WarmIvory,
    paper = AnohiniColors.PaperRaised,
    ink = AnohiniColors.DeepIndigo,
    inkMuted = AnohiniColors.InkMuted,
    hairline = AnohiniColors.DeepIndigo.copy(alpha = DAY_HAIRLINE_ALPHA),
    scrim = AnohiniColors.PaperRaised,
    isNight = false
)

val NightBrandColors = BrandColors(
    ground = AnohiniColors.DeepIndigo,
    paper = AnohiniColors.DeepIndigo,
    ink = AnohiniColors.WarmIvory,
    inkMuted = AnohiniColors.SoftSilver,
    hairline = AnohiniColors.SoftSilver.copy(alpha = NIGHT_HAIRLINE_ALPHA),
    scrim = AnohiniColors.DeepIndigo,
    isNight = true
)

internal val LocalBrandColors = staticCompositionLocalOf { DayBrandColors }

/** The current brand color roles: `MaterialTheme.brand.ink`, `MaterialTheme.brand.ground`, ... */
val MaterialTheme.brand: BrandColors
    @Composable
    @ReadOnlyComposable
    get() = LocalBrandColors.current
