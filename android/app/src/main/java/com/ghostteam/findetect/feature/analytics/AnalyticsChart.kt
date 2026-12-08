package com.ghostteam.findetect.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.math.abs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.daysUntil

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
    selectedDay: LocalDate? = null,
    onSelectDay: ((LocalDate) -> Unit)? = null,
) {
    val c = FinTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val shortMonths = stringArrayResource(R.array.calendar_short_months)
    val weekdays = remember(locale) { DateFormatSymbols(locale).shortWeekdays }
    // Income is split by category exactly like expenses: ranked groups, the rest in "Other", plus the legend.
    val groups = remember(categories) {
        chartCategoryGroups(categories, if (categories.size > 4) 3 else 4)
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
                        items(timeline.chartSize()) { position ->
                            val extraPixel = if (position % visibleSlots < available % visibleSlots) 1 else 0
                            val slot = with(density) { (available / visibleSlots + extraPixel).toDp() }
                            val period = timeline.period(position)
                            val amounts = visibleAmounts.getOrNull(position - index) ?: timeline.amountsAt(position)
                            val total = amounts.values.sumOf { it }
                            val range = periodLabel(period, locale)
                            val description = stringResource(R.string.analytics_chart_bucket, range, formatMoney(total, currency, locale))
                            val daily = timeline.preset.isDaily
                            // Slots after today stay empty: nothing is drawn, labelled, or tappable.
                            val future = timeline.isFuture(position)
                            val selected = !future && selectedDay == period.start
                            val action = when {
                                future -> Modifier
                                // A bucket that has not started yet cannot be selected.
                                onSelectDay != null && period.start <= timeline.today ->
                                    Modifier.selectable(selected, role = Role.Button) { onSelectDay(period.start) }
                                onOpenBucket == null || period.start > timeline.today -> Modifier
                                else -> Modifier.clickable(role = Role.Button) { onOpenBucket(period) }
                            }
                            val highlight = if (!daily) Modifier else Modifier
                                .padding(horizontal = 1.dp)
                                .then(
                                    if (selected) Modifier.background(
                                        c.cream,
                                        RoundedCornerShape(if (visibleSlots > 7) 3.dp else 8.dp)
                                    ) else Modifier
                                )
                            Column(
                                Modifier.width(slot).then(action)
                                    .semantics(mergeDescendants = true) {
                                        if (!future) contentDescription = description
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                                    if (future) return@Canvas
                                    val width = minOf(22.dp.toPx(), size.width * 0.62f)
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
                                val label = if (future) "" else when (timeline.preset) {
                                    AnalyticsPreset.WEEK -> weekdays[if (date.dayOfWeek.ordinal == 6) Calendar.SUNDAY
                                    else Calendar.MONDAY + date.dayOfWeek.ordinal].trimEnd('.')
                                    // Sparse labels keep a few empty slots between them in the 30-day window.
                                    // The day right next to the selected one gives way to it, so the two labels never overlap.
                                    AnalyticsPreset.MONTH -> {
                                        val besideSelected = selectedDay != null && abs(date.daysUntil(selectedDay)) == 1
                                        if (selected || (date.dayOfWeek == DayOfWeek.MONDAY && !besideSelected)) {
                                            date.dayOfMonth.toString()
                                        } else ""
                                    }
                                    AnalyticsPreset.YEAR -> shortMonths[date.monthNumber - 1].take(1).uppercase(locale)
                                    AnalyticsPreset.YEARS -> date.year.toString()
                                }
                                // Place sparse labels over neighboring empty slots on dense charts.
                                Box(
                                    Modifier.fillMaxWidth().height(dateLabelHeight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (label.isNotEmpty()) {
                                        // Unbounded width: a two-digit date wider than its slot spills over the empty neighbors instead of being cut to its first digit.
                                        Text(
                                            label,
                                            Modifier.wrapContentWidth(unbounded = true),
                                            style = if (selected) {
                                                axisStyle.copy(fontWeight = FontWeight.Bold)
                                            } else {
                                                axisStyle
                                            },
                                            color = if (selected) c.navy else c.muted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    if (selected) {
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 2.dp)
                                                .width(12.dp)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(c.cream)
                                        )
                                    }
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
                            Box(Modifier.size(8.dp).clip(FinTheme.shapes.round).background(color.fill))
                            Text(group.label(), style = FinTheme.typography.caption, color = c.navy)
                        }
                    }
                }
            }
        }
    }
}