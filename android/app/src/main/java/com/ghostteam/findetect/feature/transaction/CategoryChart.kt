package com.ghostteam.findetect.feature.transaction

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.CategoryChartColor
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.designsystem.theme.categoryChartColors
import com.ghostteam.findetect.core.util.currencySymbol
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.model.CategoryNames
import com.ghostteam.findetect.domain.model.CategoryTotal
import java.math.BigDecimal
import java.math.MathContext

private val RingDiameter = 132.dp
private val RingStroke = 21.dp

internal data class ChartCategoryGroup(val members: List<CategoryTotal>, val isOther: Boolean) {
    val id = if (isOther) "other" else "category/" + members.single().category.id
    val amount = members.sumOf { it.amount }
    val percentage = members.sumOf { it.percentage }

    @Composable
    fun label() = if (isOther) stringResource(R.string.chart_other_categories) else members.single().category.localizedName()
}

internal fun chartCategoryGroups(categories: List<CategoryTotal>, individualLimit: Int = 4): List<ChartCategoryGroup> {
    val ranked = categories.sortedWith(compareByDescending<CategoryTotal> { it.amount }.thenBy { it.category.id })
    return buildList {
        ranked.take(individualLimit).forEach { add(ChartCategoryGroup(listOf(it), isOther = false)) }
        if (ranked.size > individualLimit) add(ChartCategoryGroup(ranked.drop(individualLimit), isOther = true))
    }
}

private data class CategorySlice(
    val group: ChartCategoryGroup,
    val sweep: Float,
    val color: CategoryChartColor,
)

/**
 * Диаграмма категорий (Figma «Аналитика расходов/доходов»): кольцо 132 dp без зазоров, в центре символ валюты,
 * справа легенда «Название · 50%». На узком экране или при крупном шрифте легенда уходит под кольцо.
 */
@Composable
fun CategoryChart(categories: List<CategoryTotal>, total: BigDecimal, currency: String) {
    if (categories.isEmpty() || total.signum() <= 0) return
    val colors = FinTheme.colors
    val slices = remember(categories, total, colors) {
        val palette = categoryChartColors(colors)
        chartCategoryGroups(categories).mapIndexed { index, group ->
            val sweep = group.amount.divide(total, MathContext.DECIMAL64).toFloat() * 360f
            CategorySlice(group, sweep, palette[index])
        }
    }
    val fontScale = LocalDensity.current.fontScale

    FinCard {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 274.dp && fontScale <= 1.3f && !FinTheme.enhancedReadability) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryRing(slices, currency)
                    CategoryLegend(slices, currency, Modifier.weight(1f))
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(FinSpacing.l),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CategoryRing(slices, currency)
                    CategoryLegend(slices, currency, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Только рисунок: суммы и проценты читает легенда, поэтому для озвучки кольцо пропускается. */
@Composable
private fun CategoryRing(slices: List<CategorySlice>, currency: String) {
    Box(Modifier.size(RingDiameter).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = RingStroke.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            var start = -90f
            slices.forEach { slice ->
                drawArc(slice.color.fill, start, slice.sweep, false, topLeft, arcSize, style = Stroke(stroke))
                start += slice.sweep
            }
        }
        Text(currencySymbol(currency), style = FinTheme.typography.heading, color = FinTheme.colors.muted)
    }
}

@Composable
private fun CategoryLegend(slices: List<CategorySlice>, currency: String, modifier: Modifier = Modifier) {
    val colors = FinTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        slices.forEach { slice ->
            val group = slice.group
            val label = group.label()
            val description = stringResource(
                R.string.chart_legend_item_description,
                label,
                formatMoney(group.amount, currency, locale),
                stringResource(R.string.ui_percentage, group.percentage),
            )
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
            ) {
                Box(Modifier.size(10.dp).background(slice.color.fill, FinTheme.shapes.round))
                Column(Modifier.weight(1f)) {
                    Text(label, style = FinTheme.typography.caption, color = colors.navy)
                    if (FinTheme.enhancedReadability) {
                        Text(formatMoney(group.amount, currency, locale),
                            style = FinTheme.typography.label, color = colors.navy)
                    }
                }

                // Процент
                Text(
                    "· ${group.percentage}%",
                    style = FinTheme.typography.caption,
                    color = colors.navy,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Макет Figma «Расходы»: 24 850 ₽ — Продукты 50%, Кафе 20%, Транспорт 15%, Другое 15%. */
@Preview(showBackground = true, widthDp = 362, locale = "ru")
@Composable
private fun CategoryChartFigmaPreview() {
    fun expense(id: String, key: String, name: String, amount: String, share: Int) =
        CategoryTotal(Category(id, key, CategoryNames(name, name), "cash", false), BigDecimal(amount), share)
    val categories = listOf(
        expense("products", "products", "Продукты", "12425", 50),
        expense("cafe", "cafe", "Кафе", "4970", 20),
        expense("transport", "transport", "Транспорт", "3727.5", 15),
        expense("other", "other", "Другое", "3727.5", 15),
    )
    FinDetectTheme { CategoryChart(categories, BigDecimal("24850"), "RUB") }
}

@Preview(showBackground = true, widthDp = 412, locale = "ru")
@Preview(showBackground = true, widthDp = 320, fontScale = 1.4f, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoryChartPreview() {
    val categories = listOf(
        CategoryTotal(Category("salary", "salary", CategoryNames("Зарплата", "Salary"), "cash", true), BigDecimal("30000"), 50),
        CategoryTotal(Category("a", Category.customKey("a"), CategoryNames("Подработка", "Freelance"), "cash", true), BigDecimal("18000"), 30),
        CategoryTotal(Category("b", Category.customKey("b"), CategoryNames("Переводы", "Transfers"), "cash", true), BigDecimal("12000"), 20),
    )
    FinDetectTheme { CategoryChart(categories, BigDecimal("60000"), "RUB") }
}

@Preview(showBackground = true, widthDp = 412, locale = "ru")
@Preview(showBackground = true, widthDp = 320, fontScale = 1.4f, locale = "ru", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoryChartExtendedPalettePreview() {
    val names = listOf(
        "products" to "Продукты", "cafe" to "Кафе", "transport" to "Транспорт", "other" to "Другое",
        "f" to "Благотворительность", "g" to "Хобби", "a" to "Спорт", "b" to "Подарки",
    )
    val percentages = listOf(27, 22, 16, 11, 10, 6, 5, 3)
    val categories = names.mapIndexed { index, (id, label) ->
        val key = if (index < 4) id else Category.customKey(id)
        val share = percentages[index]
        CategoryTotal(Category(id, key, CategoryNames(label, label), "cash", false), BigDecimal(share * 100), share)
    }
    FinDetectTheme { CategoryChart(categories, BigDecimal("10000"), "RUB") }
}
