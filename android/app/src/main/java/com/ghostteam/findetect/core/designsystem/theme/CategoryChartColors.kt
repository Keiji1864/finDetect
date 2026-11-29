package com.ghostteam.findetect.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ghostteam.findetect.domain.model.Category

internal data class CategoryChartColor(val fill: Color, val outlined: Boolean)

private val extraCategoryColors = listOf(
    Color(0xFF2978BA), Color(0xFFAF3E78), Color(0xFF865332), Color(0xFF5A7733),
    Color(0xFFCF8800), Color(0xFF6F478E), Color(0xFF007184), Color(0xFFC14455),
    Color(0xFF547696), Color(0xFFB985A4), Color(0xFF5475D3), Color(0xFFB9532B),
    Color(0xFF70A84F), Color(0xFF597473), Color(0xFF94661C), Color(0xFF504978),
)

/** Assigns distinct colors to categories in one chart, independent of amounts and names. */
internal fun categoryChartColors(categories: List<Category>, theme: FinColors): Map<String, CategoryChartColor> {
    val ordered = categories.distinctBy { it.id }.sortedBy { it.id }
    val palette = (listOf(
        theme.yellow, theme.navy, theme.slate, theme.cream, theme.green,
        theme.categoryCoral, theme.categoryLilac, theme.categoryTurquoise,
    ) + extraCategoryColors).distinct()
    val assigned = mutableMapOf<String, Color>()
    val used = mutableSetOf<Color>()

    // Keep familiar colors where possible and resolve even collisions between legacy aliases.
    for (category in ordered) {
        val reserved = when (category.key) {
            "groceries", "products" -> theme.yellow
            "coffee", "cafe" -> theme.navy
            "transport" -> theme.slate
            "other", "other_expense", "other_income" -> theme.cream
            "salary" -> theme.green
            else -> null
        }
        if (reserved != null && used.add(reserved)) assigned[category.id] = reserved
    }

    val available = palette.filterNot(used::contains).toMutableList()
    var generated = 0
    for (category in ordered) {
        if (category.id in assigned) continue
        val chosen = if (available.isNotEmpty()) {
            val key = if (category.isCustom) category.id else category.key
            val preferred = palette[Math.floorMod(key.hashCode(), palette.size)]
            val separation = available.associateWith { candidate ->
                used.minOfOrNull { candidate.distanceFrom(it) } ?: 0f
            }
            val farthest = available.maxBy { separation.getValue(it) }
            val color = preferred.takeIf {
                (separation[it] ?: -1f) >= separation.getValue(farthest) * 0.8f
            } ?: farthest
            available.remove(color)
            used.add(color)
            color
        } else {
            var color: Color
            do {
                val index = generated++
                color = Color.hsl(
                    hue = ((index * 137.508) % 360.0).toFloat(),
                    saturation = if (index % 2 == 0) 0.65f else 0.48f,
                    lightness = 0.36f + 0.11f * (index % 3),
                )
            } while (!used.add(color))
            color
        }
        assigned[category.id] = chosen
    }

    val background = theme.white.luminance()
    return assigned.mapValues { (_, color) ->
        val foreground = color.luminance()
        val contrast = (maxOf(foreground, background) + 0.05f) / (minOf(foreground, background) + 0.05f)
        CategoryChartColor(fill = color, outlined = contrast < 3f)
    }
}

// Redmean distance weights sRGB channels according to perceived color differences.
private fun Color.distanceFrom(other: Color): Float {
    val meanRed = (red + other.red) / 2f
    val deltaRed = red - other.red
    val deltaGreen = green - other.green
    val deltaBlue = blue - other.blue
    return (2f + meanRed) * deltaRed * deltaRed + 4f * deltaGreen * deltaGreen +
        (3f - meanRed) * deltaBlue * deltaBlue
}
