package com.ghostteam.findetect.feature.transaction

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.CategoryChartColor
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.designsystem.theme.categoryChartColors
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.model.CategoryNames
import com.ghostteam.findetect.domain.model.CategoryTotal
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.atan2

private val SelectedRingStroke = 24.dp
private val RingStroke = 19.dp
private val LegendMaxHeight = 184.dp

internal data class ChartCategoryGroup(val members: List<CategoryTotal>, val isOther: Boolean) {
    val id = if (isOther) "other" else "category/" + members.single().category.id
    val amount = members.sumOf { it.amount }
    val percentage = members.sumOf { it.percentage }

    @Composable
    fun label() = if (isOther) stringResource(R.string.chart_other_categories) else members.single().category.localizedName()
}

internal fun chartCategoryGroups(categories: List<CategoryTotal>): List<ChartCategoryGroup> {
    val ranked = categories.sortedWith(compareByDescending<CategoryTotal> { it.amount }.thenBy { it.category.id })
    return buildList {
        ranked.take(4).forEach { add(ChartCategoryGroup(listOf(it), isOther = false)) }
        if (ranked.size > 4) add(ChartCategoryGroup(ranked.drop(4), isOther = true))
    }
}

private data class CategorySlice(
    val group: ChartCategoryGroup,
    val sweep: Float,
    val color: CategoryChartColor,
)

/** Кольцо и легенда выбирают одну категорию и показывают её сумму в центре. */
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
    val isIncome = categories.first().category.isIncome
    var selectedId by rememberSaveable(currency, isIncome) { mutableStateOf<String?>(null) }
    val selected = slices.firstOrNull { it.group.id == selectedId } ?: slices.first()
    val displayedId = selected.group.id
    LaunchedEffect(selectedId, displayedId) {
        if (selectedId != null && selectedId != displayedId) selectedId = null
    }
    val onSelect: (String) -> Unit = { selectedId = it }
    val fontScale = LocalDensity.current.fontScale

    FinCard {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 274.dp && fontScale <= 1.3f) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryRing(slices, selected, currency, 148.dp, onSelect)
                    CategoryLegend(slices, displayedId, onSelect, Modifier.weight(1f))
                }
            } else {
                val diameter = minOf(maxWidth, 176.dp)
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(FinSpacing.s),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CategoryRing(slices, selected, currency, diameter, onSelect)
                    CategoryLegend(slices, displayedId, onSelect, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun CategoryRing(
    slices: List<CategorySlice>,
    selected: CategorySlice,
    currency: String,
    diameter: Dp,
    onSelect: (String) -> Unit,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val latestSelect by rememberUpdatedState(onSelect)
    val locale = LocalConfiguration.current.locales[0]
    val name = selected.group.label()
    val value = formatMoney(selected.group.amount, currency, locale)
    val description = stringResource(R.string.transactions_chart_selection, name, value)

    Box(
        modifier = Modifier.size(diameter).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(slices) {
                detectTapGestures { point ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val distance = (point - center).getDistance()
                    val radius = minOf(size.width, size.height) / 2f
                    if (distance < radius - SelectedRingStroke.toPx() || distance > radius) return@detectTapGestures
                    val angle = (Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())) + 450) % 360
                    var end = 0f
                    val target = slices.firstOrNull {
                        end += it.sweep
                        angle < end
                    } ?: slices.last()
                    latestSelect(target.group.id)
                }
            },
        ) {
            val maxStroke = SelectedRingStroke.toPx()
            val arcSize = Size(size.width - maxStroke, size.height - maxStroke)
            val topLeft = Offset(maxStroke / 2f, maxStroke / 2f)
            var start = -90f
            slices.forEach { slice ->
                val gap = if (slices.size == 1) 0f else minOf(0.9f, slice.sweep * 0.15f)
                val angle = start + gap
                val sweep = slice.sweep - 2 * gap
                val stroke = if (slice == selected) maxStroke else RingStroke.toPx()
                if (sweep > 0f) {
                    if (slice.color.outlined) {
                        drawArc(colors.muted, angle, sweep, false, topLeft, arcSize, style = Stroke(stroke))
                    }
                    val fillWidth = if (slice.color.outlined) stroke - 2.dp.toPx() else stroke
                    drawArc(slice.color.fill, angle, sweep, false, topLeft, arcSize, style = Stroke(fillWidth))
                }
                start += slice.sweep
            }
        }
        Column(
            Modifier.width((diameter - SelectedRingStroke * 2 - FinSpacing.s).coerceAtLeast(0.dp))
                .clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                name,
                style = type.caption.copy(color = colors.navy, textAlign = TextAlign.Center),
                autoSize = TextAutoSize.StepBased(minFontSize = type.axis.fontSize, maxFontSize = type.caption.fontSize),
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                value,
                style = type.subheading.copy(
                    color = colors.navy,
                    textAlign = TextAlign.Center,
                    lineHeight = TextUnit.Unspecified,
                ),
                autoSize = TextAutoSize.StepBased(minFontSize = type.caption.fontSize, maxFontSize = type.subheading.fontSize),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryLegend(
    slices: List<CategorySlice>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val shape = FinTheme.shapes.r8
    val state = rememberLazyListState()
    val selectedIndex = slices.indexOfFirst { it.group.id == selectedId }
    LaunchedEffect(selectedId, selectedIndex) {
        val layout = state.layoutInfo
        val fullyVisible = layout.visibleItemsInfo.any {
            it.index == selectedIndex && it.offset >= layout.viewportStartOffset &&
                it.offset + it.size <= layout.viewportEndOffset
        }
        if (selectedIndex >= 0 && !fullyVisible) state.animateScrollToItem(selectedIndex)
    }
    val indicator = state.scrollIndicatorState
    LazyColumn(
        modifier = modifier.heightIn(max = LegendMaxHeight).drawWithContent {
            drawContent()
            val viewport = indicator?.viewportSize ?: return@drawWithContent
            val content = indicator.contentSize
            val offset = indicator.scrollOffset
            if (viewport <= 0 || content <= viewport || content == Int.MAX_VALUE || offset == Int.MAX_VALUE) {
                return@drawWithContent
            }
            val width = 2.dp.toPx()
            val height = (size.height * viewport / content).coerceIn(minOf(16.dp.toPx(), size.height), size.height)
            val progress = (offset.toFloat() / (content - viewport)).coerceIn(0f, 1f)
            drawRoundRect(
                color = colors.muted,
                topLeft = Offset(if (layoutDirection == LayoutDirection.Ltr) size.width - width else 0f,
                    (size.height - height) * progress),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2f),
            )
        }.padding(end = FinSpacing.xs).selectableGroup(),
        state = state,
    ) {
        items(slices, key = { it.group.id }) { slice ->
            val group = slice.group
            val selected = group.id == selectedId
            Row(
                Modifier.fillMaxWidth().heightIn(min = FinDimens.buttonHeight).clip(shape)
                    .background(if (selected) colors.cream else Color.Transparent)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(group.id) })
                    .padding(horizontal = FinSpacing.xs, vertical = FinSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs),
            ) {
                val dot = Modifier.size(10.dp).background(slice.color.fill, FinTheme.shapes.round)
                Box(if (slice.color.outlined) dot.border(FinDimens.borderWidth, colors.muted, FinTheme.shapes.round) else dot)
                Text(
                    group.label(),
                    Modifier.weight(1f),
                    style = if (selected) type.captionMedium else type.caption,
                    color = colors.navy,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.ui_percentage, group.percentage), style = type.caption, color = colors.navy)
            }
        }
    }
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
