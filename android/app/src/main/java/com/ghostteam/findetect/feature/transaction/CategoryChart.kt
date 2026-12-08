package com.ghostteam.findetect.feature.transaction

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val RingDiameter = 132.dp
private val RingStroke = 21.dp
/** How far the selected sector moves outwards, and the thin white gap that separates it from its neighbours. */
private val RingPush = 4.dp
private val RingGap = 1.5.dp

internal data class ChartCategoryGroup(val members: List<CategoryTotal>, val isOther: Boolean) {
    val id = if (isOther) "other" else "category/" + members.single().category.id
    val amount = members.sumOf { it.amount }
    val percentage = members.sumOf { it.percentage }

    @Composable
    fun label() = if (isOther) stringResource(R.string.chart_other_categories) else members.single().category.localizedName()
}

/**
 * Up to four categories are shown one by one; with more, only the three largest are and everything else
 * is gathered into "Other".
 */
internal fun chartCategoryGroups(
    categories: List<CategoryTotal>,
    individualLimit: Int = if (categories.size > 4) 3 else 4,
): List<ChartCategoryGroup> {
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
fun CategoryChart(
    categories: List<CategoryTotal>,
    total: BigDecimal,
    currency: String,
    selectedId: String? = null,
    onSelect: (String?) -> Unit = {},
) {
    if (categories.isEmpty() || total.signum() <= 0) return
    // The ring and the legend share one selection: tapping the selected item again clears it.
    val toggle: (String) -> Unit = { id -> onSelect(if (id == selectedId) null else id) }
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
                    CategoryRing(slices, currency, selectedId, toggle)
                    CategoryLegend(slices, currency, selectedId, toggle, Modifier.weight(1f))
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(FinSpacing.l),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CategoryRing(slices, currency, selectedId, toggle)
                    CategoryLegend(slices, currency, selectedId, toggle, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * Кольцо: тап по сектору выбирает его. Выбранный сектор выдвигается наружу на [RingPush], а между ним
 * и соседними секторами остаётся тонкий белый промежуток. Суммы и проценты читает легенда, поэтому для
 * озвучки кольцо пропускается.
 */
@Composable
private fun CategoryRing(slices: List<CategorySlice>, currency: String, selectedId: String?, onSelect: (String) -> Unit) {
    val progress = remember { Animatable(0f) }
    // The sector that is drawn lifted; it stays until its move back has finished.
    var shownId by remember { mutableStateOf(selectedId) }
    LaunchedEffect(selectedId) {
        if (selectedId == null) {
            progress.animateTo(0f, tween(150))
            shownId = null
        } else {
            if (shownId != selectedId) {
                shownId = selectedId
                progress.snapTo(0f)
            }
            progress.animateTo(1f, tween(180))
        }
    }
    val gapColor = FinTheme.colors.white
    // The tap handler outlives recompositions, so it must always call the latest callback.
    val currentOnSelect by rememberUpdatedState(onSelect)
    Box(
        Modifier
            .size(RingDiameter)
            .pointerInput(slices) {
                detectTapGestures { tap ->
                    val radius = size.width / 2f
                    val dx = tap.x - radius
                    val dy = tap.y - radius
                    val distance = hypot(dx, dy)
                    val slop = 4.dp.toPx()
                    if (distance < radius - RingStroke.toPx() - slop || distance > radius + slop) return@detectTapGestures
                    // 0° at 12 o'clock, clockwise, the same order the sectors are drawn in.
                    val degrees = atan2(dy, dx) * 180f / PI.toFloat() + 90f
                    val angle = (degrees % 360f + 360f) % 360f
                    var start = 0f
                    for (slice in slices) {
                        if (angle < start + slice.sweep) {
                            currentOnSelect(slice.group.id)
                            return@detectTapGestures
                        }
                        start += slice.sweep
                    }
                }
            }
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        // Larger than the ring so the lifted sector has room; the layout size of the ring does not change.
        Canvas(Modifier.requiredSize(RingDiameter + RingPush * 2)) {
            val stroke = RingStroke.toPx()
            val outer = RingDiameter.toPx() / 2f
            val middle = outer - stroke / 2f
            val arcSize = Size(middle * 2f, middle * 2f)
            val topLeft = Offset(center.x - middle, center.y - middle)
            val lifted = slices.takeIf { it.size > 1 }?.firstOrNull { it.group.id == shownId }
            var start = -90f
            var liftedStart = start
            slices.forEach { slice ->
                if (slice === lifted) {
                    liftedStart = start
                } else {
                    drawArc(slice.color.fill, start, slice.sweep, false, topLeft, arcSize, style = Stroke(stroke))
                }
                start += slice.sweep
            }
            if (lifted != null) {
                val amount = progress.value
                val middleAngle = (liftedStart + lifted.sweep / 2f) * PI.toFloat() / 180f
                val push = RingPush.toPx() * amount
                val inner = outer - stroke
                val sector = Path().apply {
                    arcTo(Rect(Offset(center.x - outer, center.y - outer), Size(outer * 2f, outer * 2f)),
                        liftedStart, lifted.sweep, true)
                    arcTo(Rect(Offset(center.x - inner, center.y - inner), Size(inner * 2f, inner * 2f)),
                        liftedStart + lifted.sweep, -lifted.sweep, false)
                    close()
                }
                translate(cos(middleAngle) * push, sin(middleAngle) * push) {
                    // The white outline eats into the neighbours, the fill on top keeps the sector's own size.
                    if (amount > 0.01f) {
                        drawPath(sector, gapColor, style = Stroke(RingGap.toPx() * 2f * amount, join = StrokeJoin.Round))
                    }
                    drawPath(sector, lifted.color.fill)
                }
            }
        }
        Text(currencySymbol(currency), style = FinTheme.typography.heading, color = FinTheme.colors.muted)
    }
}

@Composable
private fun CategoryLegend(
    slices: List<CategorySlice>,
    currency: String,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FinTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    // Rows are 10 dp apart as before: 5 dp of vertical padding inside each row makes the tap target larger.
    Column(modifier) {
        slices.forEach { slice ->
            val group = slice.group
            val selected = group.id == selectedId
            val label = group.label()
            val description = stringResource(
                R.string.chart_legend_item_description,
                label,
                formatMoney(group.amount, currency, locale),
                stringResource(R.string.ui_percentage, group.percentage),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = selected, onClick = { onSelect(group.id) }, role = Role.Button)
                    .padding(vertical = 5.dp)
                    .clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
            ) {
                Box(Modifier.size(10.dp).background(slice.color.fill, FinTheme.shapes.round))
                Column(Modifier.weight(1f)) {
                    // One line: a long name is cut with an ellipsis and never runs into the percentage.
                    Text(
                        label,
                        style = FinTheme.typography.caption.let { if (selected) it.copy(fontWeight = FontWeight.Bold) else it },
                        color = colors.navy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                    softWrap = false,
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