package com.anohini.letter.kiosk.room

import androidx.annotation.RawRes
import com.anohini.letter.kiosk.R

/**
 * Clip name -> raw resource. Explicit references (not name lookups), so the build
 * checks every clip exists and resource shrinking keeps them.
 * Imported by apps/kiosk/scripts/import-ano-clips.sh.
 */
internal val ANO_CLIP_RESOURCES: Map<String, Int> = mapOf(
    "ano_idle" to R.raw.ano_idle,
    "ano_d_to_r04" to R.raw.ano_d_to_r04,
    "ano_r04_hold" to R.raw.ano_r04_hold,
    "ano_r04_to_d" to R.raw.ano_r04_to_d,
    "ano_r04_to_r13" to R.raw.ano_r04_to_r13,
    "ano_d_to_r06" to R.raw.ano_d_to_r06,
    "ano_r06_to_d" to R.raw.ano_r06_to_d,
    "ano_d_to_r07" to R.raw.ano_d_to_r07,
    "ano_r07_hold" to R.raw.ano_r07_hold,
    "ano_r07_to_d" to R.raw.ano_r07_to_d,
    "ano_d_to_r08" to R.raw.ano_d_to_r08,
    "ano_r08_hold" to R.raw.ano_r08_hold,
    "ano_r08_to_d" to R.raw.ano_r08_to_d,
    "ano_d_to_r09" to R.raw.ano_d_to_r09,
    "ano_r09_hold" to R.raw.ano_r09_hold,
    "ano_r09_to_d" to R.raw.ano_r09_to_d,
    "ano_d_to_r10" to R.raw.ano_d_to_r10,
    "ano_r10_hold" to R.raw.ano_r10_hold,
    "ano_r10_to_d" to R.raw.ano_r10_to_d,
    "ano_d_to_r11" to R.raw.ano_d_to_r11,
    "ano_r11_to_d" to R.raw.ano_r11_to_d,
    "ano_d_to_r13" to R.raw.ano_d_to_r13,
    "ano_r13_to_d" to R.raw.ano_r13_to_d,
    "ano_d_to_r14" to R.raw.ano_d_to_r14,
    "ano_r14_hold" to R.raw.ano_r14_hold,
    "ano_r14_to_d" to R.raw.ano_r14_to_d,
    "ano_r15_to_r17" to R.raw.ano_r15_to_r17
)

@RawRes
internal fun rawResourceOf(clip: AnoClip): Int? = ANO_CLIP_RESOURCES[clip.name]
