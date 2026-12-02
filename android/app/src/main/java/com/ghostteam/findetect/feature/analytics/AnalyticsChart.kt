package com.ghostteam.findetect.feature.analytics

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.designsystem.theme.categoryChartColors
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.core.util.currencySymbol
import com.ghostteam.findetect.core.util.formatAmount
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.AnalyticsBucket
import com.ghostteam.findetect.domain.model.AnalyticsGranularity
import com.ghostteam.findetect.domain.model.AnalyticsSummary
import com.ghostteam.findetect.feature.transaction.chartCategoryGroups
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlinx.datetime.LocalDate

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

/** The amount scale stays fixed while the plot and its date labels scroll together. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnalyticsChart(
    summary: AnalyticsSummary,
    request: AnalyticsRequest,
    currency: String,
    onOpenPeriod: (() -> Unit)? = null,
    onOpenMonth: ((Period) -> Unit)? = null,
) {
    val c = FinTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val shortMonths = stringArrayResource(R.array.calendar_short_months)
    val weekdays = remember(locale) { DateFormatSymbols(locale).shortWeekdays }
    val groups = remember(request.isIncome, summary.transactions.categories) {
        val categories = summary.transactions.categories
        if (request.isIncome) emptyList() else chartCategoryGroups(categories, if (categories.size > 4) 3 else 4)
    }
    val colors = remember(c) { categoryChartColors(c) }
    val totals = remember(summary.buckets) { summary.buckets.map(AnalyticsBucket::total) }
    val step = remember(totals) { axisStep(totals.maxOrNull() ?: BigDecimal.ZERO) }
    val maximum = step * BigDecimal(3)
    val fractions = remember(summary.buckets, groups, totals, maximum) {
        val groupIndex = buildMap {
            groups.forEachIndexed { index, group ->
                group.members.forEach { put(it.category.id, index) }
            }
        }
        summary.buckets.mapIndexed { index, bucket ->
            val parts = if (groups.isEmpty()) listOf(totals[index]) else {
                val amounts = MutableList(groups.size) { BigDecimal.ZERO }
                bucket.amounts.forEach { (id, amount) ->
                    groupIndex[id]?.let { amounts[it] += amount }
                }
                amounts
            }
            parts.map { it.divide(maximum, 12, RoundingMode.HALF_UP).toFloat() }
        }
    }

    val monthly = summary.granularity == AnalyticsGranularity.MONTH
    val showWeekdays = request.preset == AnalyticsPreset.WEEK
    val partialMonths = request.isIncome && monthly
    val labels = summary.buckets.mapIndexed { index, bucket ->
        val date = bucket.start
        val shortMonth = shortMonths[date.monthNumber - 1]
        val label = when {
            monthly && summary.buckets.size > 12 -> stringResource(R.string.analytics_month_axis, shortMonth, date.year)
            monthly -> shortMonth
            summary.granularity == AnalyticsGranularity.WEEK ->
                stringResource(R.string.analytics_date_short, date.dayOfMonth, shortMonth)
            showWeekdays -> {
                val day = date.dayOfWeek.ordinal
                weekdays[if (day == 6) Calendar.SUNDAY else Calendar.MONDAY + day]
                    .trimEnd('.').replaceFirstChar { it.titlecase(locale) }
            }
            index == 0 || index == summary.buckets.lastIndex ||
                (date.dayOfMonth % 5 == 0 && index < summary.buckets.lastIndex - 1) -> date.dayOfMonth.toString()
            else -> ""
        }
        if (partialMonths && bucket.partialMonth(request.today)) {
            stringResource(R.string.analytics_partial_label, label)
        } else label
    }

    val ticks = (0..3).map { axisLabel(step * BigDecimal(it), locale) }
    val measure = rememberTextMeasurer()
    val axisStyle = FinTheme.typography.axis
    val tickSizes = ticks.map { measure.measure(it, axisStyle, maxLines = 1).size }
    val minSlot = when {
        showWeekdays -> 24.dp
        monthly || summary.granularity == AnalyticsGranularity.WEEK -> 26.dp
        else -> 12.dp
    }
    val density = LocalDensity.current
    val axisWidth = with(density) { tickSizes.maxOf { it.width }.toDp() } + FinSpacing.s
    val halfTickHeight = with(density) { tickSizes.maxOf { it.height }.toDp() / 2 }
    val labelSizes = labels.filter { it.isNotEmpty() }.distinct().map { measure.measure(it, axisStyle, maxLines = 2).size }
    val slotLimit = maxOf(minSlot, with(density) { (labelSizes.maxOfOrNull { it.width } ?: 0).toDp() } + FinSpacing.xs)
    val labelHeight = with(density) { (labelSizes.maxOfOrNull { it.height } ?: 0).toDp() } + FinSpacing.xs

    FinCard {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
            ChartHeader(chartPeriodLabel(request.period, monthly, shortMonths, locale), currency, onOpenPeriod)
            Row(Modifier.fillMaxWidth().padding(top = halfTickHeight)) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val slot = maxOf(slotLimit, with(density) {
                        (constraints.maxWidth / summary.buckets.size.coerceAtLeast(1)).toDp()
                    })
                    Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                        for (i in 0..3) {
                            val y = size.height * i / 3f
                            drawLine(c.line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                    }
                    LazyRow(Modifier.fillMaxWidth()) {
                        itemsIndexed(summary.buckets, key = { _, bucket -> bucket.start.toString() }) { index, bucket ->
                            val dateRange = if (bucket.start == bucket.end) bucket.start.formatDate(locale) else
                                stringResource(R.string.transactions_period_range,
                                    bucket.start.formatDate(locale), bucket.end.formatDate(locale))
                            val description = stringResource(R.string.analytics_chart_bucket, dateRange,
                                formatMoney(totals[index], currency, locale))
                            val action = if (onOpenMonth == null) Modifier else Modifier.clickable(role = Role.Button) {
                                onOpenMonth(Period(bucket.start, bucket.end))
                            }
                            Column(
                                Modifier.width(slot).then(action).semantics(mergeDescendants = true) {
                                    contentDescription = description
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                                    val width = minOf((if (showWeekdays) 22.dp else 15.dp).toPx(), size.width * 0.62f)
                                    val x = (size.width - width) / 2
                                    var bottom = size.height
                                    if (totals[index].signum() == 0) {
                                        val y = bottom - 4.dp.toPx()
                                        drawLine(c.slate, Offset(x, y), Offset(x + width, y), 1.dp.toPx())
                                    }
                                    fractions[index].forEachIndexed { part, fraction ->
                                        if (fraction > 0f) {
                                            val height = size.height * fraction
                                            drawRect(colors[part].fill, Offset(x, bottom - height), Size(width, height))
                                            bottom -= height
                                        }
                                    }
                                }
                                Text(labels[index], Modifier.height(labelHeight).padding(top = FinSpacing.xs),
                                    style = axisStyle, textAlign = TextAlign.Center, color = c.muted, maxLines = 2)
                            }
                        }
                    }
                }
                Box(Modifier.width(axisWidth).height(ChartHeight)) {
                    ticks.forEachIndexed { index, label ->
                        Text(label, Modifier.align(Alignment.TopStart)
                            .offset(y = ChartHeight * (3 - index) / 3 - halfTickHeight)
                            .padding(start = FinSpacing.s),
                            style = axisStyle, color = c.muted, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (groups.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
                    verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                    groups.forEachIndexed { index, group ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                            val color = colors[index]
                            Box(Modifier.size(8.dp).clip(FinTheme.shapes.round).background(color.fill)
                                .then(if (color.outlined) Modifier.border(1.dp, c.muted, FinTheme.shapes.round) else Modifier))
                            Text(group.label(), style = FinTheme.typography.caption, color = c.navy,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (partialMonths && summary.buckets.any { it.partialMonth(request.today) }) {
                Text(stringResource(R.string.analytics_partial_month_hint), style = FinTheme.typography.caption, color = c.muted)
            }
        }
    }
}

@Composable
private fun ChartHeader(label: String, currency: String, onOpenPeriod: (() -> Unit)?) {
    Row(horizontalArrangement = Arrangement.spacedBy(FinSpacing.s), verticalAlignment = Alignment.CenterVertically) {
        val action = if (onOpenPeriod == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onOpenPeriod)
        Row(Modifier.weight(1f).clip(FinTheme.shapes.r8).then(action),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f, fill = false), style = FinTheme.typography.label, color = FinTheme.colors.navy)
            if (onOpenPeriod != null) {
                Icon(painterResource(R.drawable.ic_back), null,
                    Modifier.size(12.dp).rotate(-90f), tint = FinTheme.colors.muted)
            }
        }
        Text(currencySymbol(currency), style = FinTheme.typography.axis, color = FinTheme.colors.muted)
    }
}

private fun AnalyticsBucket.partialMonth(today: LocalDate): Boolean =
    start.dayOfMonth != 1 || end != Period.currentMonth(start).end || today in start..end

@Composable
private fun chartPeriodLabel(period: Period, monthly: Boolean, months: Array<String>, locale: Locale): String {
    val monthsOnly = monthly && period.start.dayOfMonth == 1 && period.end == Period.currentMonth(period.end).end
    val withYear = monthly || period.start.year != period.end.year
    val start = chartDateLabel(period.start, monthsOnly, withYear, months, locale)
    val end = chartDateLabel(period.end, monthsOnly, withYear, months, locale)
    return if (start == end) start else stringResource(R.string.transactions_period_range, start, end)
}

@Composable
private fun chartDateLabel(date: LocalDate, monthly: Boolean, withYear: Boolean, months: Array<String>, locale: Locale): String {
    val month = months[date.monthNumber - 1].let { if (locale.language == "ru") it.lowercase(locale) else it }
    val label = if (monthly) month else stringResource(R.string.analytics_date_short, date.dayOfMonth, month)
    return if (withYear) stringResource(R.string.analytics_date_with_year, label, date.year) else label
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AnalyticsChartPreview() {
    val state = analyticsPreviewState()
    FinDetectTheme { AnalyticsChart(requireNotNull(state.summary), state.request, "RUB", onOpenPeriod = {}) }
}
