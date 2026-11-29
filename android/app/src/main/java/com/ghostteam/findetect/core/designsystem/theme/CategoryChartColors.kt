package com.ghostteam.findetect.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal data class CategoryChartColor(val fill: Color, val outlined: Boolean)

/** Four ranked categories followed by the neutral remainder. */
internal fun categoryChartColors(theme: FinColors): List<CategoryChartColor> =
    listOf(theme.yellow, theme.navy, theme.slate, theme.cream, theme.muted).map { color ->
        val background = theme.white.luminance()
        val foreground = color.luminance()
        val contrast = (maxOf(foreground, background) + 0.05f) / (minOf(foreground, background) + 0.05f)
        CategoryChartColor(fill = color, outlined = contrast < 3f)
    }
