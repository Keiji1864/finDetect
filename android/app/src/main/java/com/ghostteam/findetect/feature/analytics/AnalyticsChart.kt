package com.ghostteam.findetect.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.designsystem.theme.categoryChartColors
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.core.util.formatAmount
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.model.CategoryTotal
import com.ghostteam.findetect.feature.transaction.chartCategoryGroups
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

private val ChartHeight = 148.dp

/** Four ticks with a decimal scale that keeps totals above Int.MAX_VALUE and amounts in cents. */
private fun axisStep(maximum: BigDecimal): BigDecimal {
    if (maximum.signum() <= 0) return BigDecimal.ONE
    val raw = maximum.divide(BigDecimal(3), 12, RoundingMode.CEILING).stripTrailingZeros()
    val magnitude = BigDecimal.ONE.scaleByPowerOfTen(raw.precision() - raw.scale() - 1)
    return listOf("1", "1.5", "2", "3", "5", "10").map { BigDecimal(it).multiply(magnitude) }
        .first { it >= raw }.max(BigDecimal("0.01"))
}

@Composable
private fun axisLabel(amount: BigDecimal, locale: Locale): String = when {
    amount >= BigDecimal("1000000000") -> stringResource(R.string.analytics_axis_billions,
        amount.divide(BigDecimal("1000000000"), 2, RoundingMode.HALF_UP).formatAmount(locale))
    amount >= BigDecimal("1000000") -> stringResource(R.string.analytics_axis_millions,
        amount.divide(BigDecimal("1000000"), 2, RoundingMode.HALF_UP).formatAmount(locale))
    else -> amount.formatAmount(locale)
}

/** The reverse list anchors the latest interval at the right edge, with older history to the left. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnalyticsChart(
    timeline: AnalyticsTimeline,
    index: Int,
    visibleAmounts: List<Map<Category, BigDecimal>>,
    listState: LazyListState,
    categories: List<CategoryTotal>,
    income: Boolean,
    currency: String,
    onOpenBucket: ((Period) -> Unit)?,
) {
    val c = FinTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val shortMonths = stringArrayResource(R.array.calendar_short_months)
    val weekdays = remember(locale) { DateFormatSymbols(locale).shortWeekdays }
    val groups = remember(income, categories) {
        if (income) emptyList() else chartCategoryGroups(categories, if (categories.size > 4) 3 else 4)
    }
    val colors = categoryChartColors(c)
    val step = remember(visibleAmounts) {
        axisStep(visibleAmounts.maxOf { it.values.sumOf { amount -> amount } })
    }
    val maximum = step * BigDecimal(3)
    val ticks = (0..3).map { axisLabel(step * BigDecimal(it), locale) }
    val measure = rememberTextMeasurer()
    val axisStyle = FinTheme.typography.axis
    val tickSizes = ticks.map { measure.measure(it, axisStyle, maxLines = 1).size }
    val density = LocalDensity.current
    val axisWidth = with(density) { tickSizes.maxOf { it.width }.toDp() } + FinSpacing.s
    val halfTickHeight = with(density) { tickSizes.maxOf { it.height }.toDp() / 2 }
    val dateLabelHeight = maxOf(22.dp, halfTickHeight * 2 + FinSpacing.xs)
    val visibleSlots = timeline.windowSize(index)

    FinCard {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
            Row(Modifier.fillMaxWidth().padding(top = halfTickHeight)) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val available = constraints.maxWidth.coerceAtLeast(1)
                    Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                        for (i in 0..3) {
                            val y = size.height * i / 3f
                            drawLine(c.line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                    }
                    LazyRow(Modifier.fillMaxWidth(), state = listState, reverseLayout = true,
                        flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start)) {
                        items(timeline.chartSize(visibleSlots)) { position ->
                            val extraPixel = if (position % visibleSlots < available % visibleSlots) 1 else 0
                            val slot = with(density) { (available / visibleSlots + extraPixel).toDp() }
                            val period = timeline.period(position)
                            val amounts = visibleAmounts.getOrNull(position - index) ?: timeline.amountsAt(position)
                            val total = amounts.values.sumOf { it }
                            val range = periodLabel(period, locale)
                            val description = stringResource(R.string.analytics_chart_bucket, range, formatMoney(total, currency, locale))
                            val action = if (onOpenBucket == null || period.start > timeline.today) Modifier
                                else Modifier.clickable(role = Role.Button) { onOpenBucket(period) }
                            Column(Modifier.width(slot).then(action).semantics(mergeDescendants = true) {
                                contentDescription = description
                            }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                                    val width = if (timeline.preset == AnalyticsPreset.SIX_MONTHS) size.width * 0.78f
                                        else minOf(22.dp.toPx(), size.width * 0.62f)
                                    val x = (size.width - width) / 2
                                    var bottom = size.height
                                    if (total.signum() == 0) {
                                        drawLine(c.slate, Offset(x, bottom - 2.dp.toPx()),
                                            Offset(x + width, bottom - 2.dp.toPx()), 1.dp.toPx())
                                    } else {
                                        val parts = if (groups.isEmpty()) listOf(total) else groups.map { group ->
                                            group.members.sumOf { amounts[it.category] ?: BigDecimal.ZERO }
                                        }
                                        parts.forEachIndexed { part, amount ->
                                            val height = amount.divide(maximum, 8, RoundingMode.HALF_UP).toFloat() * size.height
                                            drawRect(colors[part].fill, Offset(x, bottom - height), Size(width, height))
                                            bottom -= height
                                        }
                                    }
                                }
                                val date = period.start
                                val label = when (timeline.preset) {
                                    AnalyticsPreset.WEEK -> weekdays[if (date.dayOfWeek.ordinal == 6) Calendar.SUNDAY
                                        else Calendar.MONDAY + date.dayOfWeek.ordinal].trimEnd('.')
                                    AnalyticsPreset.MONTH -> when {
                                        date.dayOfMonth in 7..21 && date.dayOfMonth % 7 == 0 -> date.dayOfMonth.toString()
                                        date.dayOfMonth >= 28 && date == Period.currentMonth(date).end -> date.dayOfMonth.toString()
                                        else -> ""
                                    }
                                    AnalyticsPreset.SIX_MONTHS -> if (date.dayOfMonth <= 7) shortMonths[date.monthNumber - 1] else ""
                                    AnalyticsPreset.YEAR -> shortMonths[date.monthNumber - 1].take(1).uppercase(locale)
                                    AnalyticsPreset.YEARS -> date.year.toString()
                                }
                                // Place sparse labels over neighboring empty slots on dense charts.
                                Box(Modifier.fillMaxWidth().height(dateLabelHeight), contentAlignment = Alignment.Center) {
                                    if (label.isNotEmpty()) Text(label, Modifier.wrapContentWidth(unbounded = true),
                                        style = axisStyle, color = c.muted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Box(Modifier.width(axisWidth).height(ChartHeight)) {
                    ticks.forEachIndexed { i, label ->
                        Text(label, Modifier.offset(y = ChartHeight * (3 - i) / 3 - halfTickHeight).padding(start = FinSpacing.s),
                            style = axisStyle, color = c.muted, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (groups.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
                    verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                    groups.forEachIndexed { i, group ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                            val color = colors[i]
                            Box(Modifier.size(8.dp).clip(FinTheme.shapes.round).background(color.fill)
                                .then(if (color.outlined) Modifier.border(1.dp, c.muted, FinTheme.shapes.round) else Modifier))
                            Text(group.label(), style = FinTheme.typography.caption, color = c.navy)
                        }
                    }
                }
            }
        }
    }
}
