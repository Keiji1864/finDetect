package com.ghostteam.findetect.feature.analytics

import android.content.res.Configuration
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinLazySubScreen
import com.ghostteam.findetect.core.designsystem.component.FinRow
import com.ghostteam.findetect.core.designsystem.component.FinSegmentedSwitch
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.core.util.formatAmount
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.core.util.formatMonth
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.usecase.buildAnalyticsSummary
import com.ghostteam.findetect.domain.usecase.categoryTotals
import com.ghostteam.findetect.feature.transaction.transactionsPreviewSummary
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@Composable
fun AnalyticsRoute(
    onBack: () -> Unit,
    onOpenCategory: (Boolean, String, Period) -> Unit,
    onOpenMonth: (Period) -> Unit,
    onEditTransaction: (String) -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    AnalyticsOnResume(viewModel::onResume)
    if (viewModel.monthDetail) {
        val detail by viewModel.detail.collectAsStateWithLifecycle()
        IncomeMonthDetail(detail, onBack, viewModel::retry, onOpenCategory, onEditTransaction)
    } else {
        val state by viewModel.overview.collectAsStateWithLifecycle()
        AnalyticsScreen(state, viewModel.anchor(state.income), onBack, viewModel::selectType,
            { viewModel.selectPreset(it) }, viewModel::retry, onOpenCategory, onOpenMonth,
            { year -> viewModel.selectPreset(AnalyticsPreset.YEAR, LocalDate(year, 12, 31)) },
            { date -> viewModel.rememberAnchor(state.income, state.preset, date) })
    }
}

@Composable
private fun AnalyticsScreen(
    state: TimelineState,
    anchor: LocalDate?,
    onBack: () -> Unit,
    selectType: (Boolean) -> Unit,
    selectPreset: (AnalyticsPreset) -> Unit,
    retry: () -> Unit,
    openCategory: (Boolean, String, Period) -> Unit,
    openMonth: (Period) -> Unit,
    openYear: (Int) -> Unit,
    saveAnchor: (LocalDate?) -> Unit,
) {
    val timeline = state.timeline
    // Fixed-window charts need their real bounds to open on the right day, so they get a fresh list once the timeline is ready.
    val list = key(state.income, state.preset, state.currency, timeline?.today,
        state.preset.hasFixedWindow && timeline != null) {
        rememberLazyListState(initialFirstVisibleItemIndex = when {
            timeline == null -> 0
            anchor != null -> timeline.indexOf(anchor).coerceAtMost(timeline.lastReportIndex)
            else -> timeline.defaultIndex
        })
    }
    val index = timeline?.let { list.firstVisibleItemIndex.coerceAtMost(it.lastReportIndex) } ?: 0
    val count = timeline?.reportSize(index) ?: 0
    val visibleAmounts = remember(timeline, index, count) {
        if (timeline == null) emptyList() else {
            List(count) { timeline.amountsAt(index + it) }
        }
    }
    // Totals of the whole visible window: they define the chart's stack groups and legend.
    val windowCategories = remember(visibleAmounts) {
        val amounts = mutableMapOf<Category, BigDecimal>()
        for (bucket in visibleAmounts) {
            for ((category, amount) in bucket) {
                amounts[category] = (amounts[category] ?: BigDecimal.ZERO) + amount
            }
        }
        categoryTotals(amounts)
    }
    // The tapped column (the day, or the first day of the tapped month or year), kept only while it is inside the visible window.
    var selectedRaw by rememberSaveable(state.income, state.preset) { mutableStateOf<String?>(null) }
    val selectedDay = remember(selectedRaw) { selectedRaw?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    val daySelection = if (timeline != null && selectedDay != null &&
        selectedDay <= timeline.today && timeline.indexOf(selectedDay) - index in 0 until count) selectedDay else null
    val categories = remember(timeline, daySelection, windowCategories) {
        if (timeline != null && daySelection != null) categoryTotals(timeline.amountsAt(timeline.indexOf(daySelection)))
        else windowCategories
    }
    val currency = state.currency?.name
    val locale = LocalConfiguration.current.locales[0]
    val currentSaveAnchor by rememberUpdatedState(saveAnchor)
    LaunchedEffect(timeline, index) {
        if (timeline != null) currentSaveAnchor(if (index == timeline.defaultIndex) null else timeline.date(index))
    }
    // A selection that has scrolled out of the window is dropped once the scroll settles.
    LaunchedEffect(timeline != null, selectedRaw, daySelection, list.isScrollInProgress) {
        if (timeline != null && selectedRaw != null && daySelection == null && !list.isScrollInProgress) selectedRaw = null
    }
    FinLazySubScreen(stringResource(R.string.ui_analytics), onBack) {
        item(key = "type") {
            FinSegmentedSwitch(options = listOf(false to stringResource(R.string.ui_expenses), true to stringResource(R.string.ui_income)),
                selected = state.income, onSelect = selectType, slideIndicator = true)
        }
        item(key = "presets") {
            FinSegmentedSwitch(options = AnalyticsPreset.entries.map { it to stringResource(it.label) },
                selected = state.preset, onSelect = { if (it != state.preset) selectPreset(it) },
                slideIndicator = true, compact = true)
        }
        if (timeline == null || currency == null) {
            item {
                if (state.error) {
                    Text(stringResource(R.string.analytics_read_error), color = FinTheme.colors.red)
                    FinButton(stringResource(R.string.finance_retry), retry)
                } else Text(stringResource(R.string.finance_loading), style = FinTheme.typography.caption)
            }
        } else {
            val period = daySelection?.let { if (state.preset.isDaily) Period(it, it) else timeline.period(timeline.indexOf(it)) }
                ?: Period(timeline.windowStart(index, count), minOf(timeline.today, timeline.period(index).end))
            val bucketAction: ((Period) -> Unit)? = when {
                state.preset == AnalyticsPreset.YEARS -> { bucket -> openYear(bucket.start.year) }
                else -> null
            }
            item(key = "summary") {
                PeriodSummary(categories.sumOf { it.amount }, currency, period)
                Text(stringResource(R.string.analytics_all_accounts), style = FinTheme.typography.caption, color = FinTheme.colors.muted)
            }
            item(key = "plot") {
                AnalyticsChart(timeline, index, visibleAmounts, list, windowCategories, state.income, currency, bucketAction,
                    daySelection) { day ->
                    selectedRaw = if (day == daySelection) null else day.toString()
                }
            }
            // A selected year shows its categories straight away; the year list returns once the selection is cleared.
            if (state.preset == AnalyticsPreset.YEARS && daySelection == null) {
                item {
                    Text(stringResource(R.string.analytics_years),
                        style = FinTheme.typography.sectionTitle, color = FinTheme.colors.navy)
                }
                items(count, key = { "bucket-" + timeline.date(index + it) }) { offset ->
                    val i = index + offset
                    val bucket = timeline.period(i)
                    val year = state.preset == AnalyticsPreset.YEARS
                    val partial = timeline.today in bucket.start..bucket.end
                    val title = when {
                        year && partial && timeline.today != LocalDate(bucket.start.year, 12, 31) ->
                            stringResource(R.string.analytics_year_to_date, bucket.start.year, timeline.today.formatDate(locale))
                        year -> bucket.start.year.toString()
                        else -> bucket.start.formatMonth(locale)
                    }
                    val change = if (year) timeline.yearChange(i) else null
                    FinRow(title = title, trailingBelow = FinTheme.largeTextLayout, subtitle = when {
                        change != null -> stringResource(R.string.analytics_year_change, bucket.start.year - 1,
                            (if (change.signum() > 0) "+" else "") + change.formatAmount(locale))
                        bucket.start > timeline.today -> stringResource(R.string.analytics_month_future)
                        !year && partial -> stringResource(R.string.analytics_month_unfinished)
                        else -> null
                    }, trailing = {
                        Text(formatMoney(timeline.amountsAt(i).values.sumOf { it }, currency, locale),
                            style = FinTheme.typography.label, color = FinTheme.colors.navy)
                    }, onClick = if (bucket.start <= timeline.today) bucketAction?.let { action -> { action(bucket) } } else null)
                }
            }
            if (categories.isEmpty()) {
                item { AnalyticsEmptyState(state.income) }
            } else {
                item { Text(stringResource(R.string.ui_categories), style = FinTheme.typography.sectionTitle, color = FinTheme.colors.navy) }
                items(categories, key = { it.category.id }) { category ->
                    AnalyticsCategoryRow(category, currency) { openCategory(state.income, category.category.id, period) }
                }
            }
        }
    }
}

@Composable
private fun IncomeMonthDetail(
    state: AnalyticsUiState, back: () -> Unit, retry: () -> Unit,
    openCategory: (Boolean, String, Period) -> Unit, edit: (String) -> Unit,
) {
    val summary = state.summary?.transactions
    val currency = state.currency?.name
    FinLazySubScreen(stringResource(R.string.ui_income), back) {
        item { PeriodSummary(summary?.total, currency, state.request.period) }
        item { Text(stringResource(R.string.analytics_all_accounts), style = FinTheme.typography.caption, color = FinTheme.colors.muted) }
        if (state.loading || state.error) item { AnalyticsStatus(state, retry) }
        if (summary != null && currency != null) {
            item { IncomePeriodNote(state.request) }
            if (summary.days.isEmpty()) item { AnalyticsEmptyState(true) }
            else {
                item { Text(stringResource(R.string.ui_categories), style = FinTheme.typography.sectionTitle) }
                items(summary.categories, key = { it.category.id }) { category ->
                    AnalyticsCategoryRow(category, currency) { openCategory(true, category.category.id, state.request.period) }
                }
                analyticsHistory(summary.days, edit)
            }
        }
    }
}

internal fun analyticsPreviewState(isIncome: Boolean = false): AnalyticsUiState {
    val summary = transactionsPreviewSummary(isIncome)
    val period = if (isIncome) Period(LocalDate(2026, 6, 1), LocalDate(2026, 11, 30))
    else Period(LocalDate(2026, 11, 1), LocalDate(2026, 11, 30))
    val request = AnalyticsRequest(isIncome, period, LocalDate(2026, 11, 15), TimeZone.UTC)
    return AnalyticsUiState(request, AppCurrency.RUB,
        buildAnalyticsSummary(summary, isIncome, period.start, period.end), loading = false)
}


@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AnalyticsPreview() {
    val data = analyticsPreviewState()
    val timeline = AnalyticsTimeline(AnalyticsPreset.YEARS, data.request.today,
        requireNotNull(data.summary).transactions.days.flatMap { it.transactions }, data.request.zone, false)
    FinDetectTheme {
        AnalyticsScreen(TimelineState(false, timeline.preset, data.currency, timeline), null, {}, {}, {}, {}, { _, _, _ -> }, {}, {}, {})
    }
}