package com.ghostteam.findetect.feature.analytics

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinLazySubScreen
import com.ghostteam.findetect.core.designsystem.component.FinRow
import com.ghostteam.findetect.core.designsystem.component.FinSegmentedSwitch
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.core.util.formatMonth
import com.ghostteam.findetect.domain.model.AnalyticsGranularity
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.TransactionsSummary
import com.ghostteam.findetect.domain.usecase.buildAnalyticsSummary
import com.ghostteam.findetect.feature.transaction.FinancePeriodSheet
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
    val state by viewModel.state.collectAsStateWithLifecycle()
    val income by viewModel.isIncome.collectAsStateWithLifecycle()
    val selection = if (income) viewModel.incomePeriod else viewModel.expensePeriod
    val calendar by selection.state.collectAsStateWithLifecycle()
    AnalyticsOnResume(viewModel::onResume)
    val request = viewModel.request()
    val visibleState = state.takeIf { it.request == request } ?: AnalyticsUiState(request)
    AnalyticsScreen(visibleState, viewModel.monthDetail, onBack, viewModel::selectType, selection::open,
        viewModel::retry, onOpenCategory, onOpenMonth, onEditTransaction, viewModel::selectPreset)
    if (calendar.open) FinancePeriodSheet(selection, viewModel::applyPeriod)
}

@Composable
internal fun AnalyticsScreen(
    state: AnalyticsUiState,
    monthDetail: Boolean,
    onBack: () -> Unit,
    onSelectType: (Boolean) -> Unit,
    onOpenPeriod: () -> Unit,
    onRetry: () -> Unit,
    onOpenCategory: (Boolean, String, Period) -> Unit,
    onOpenMonth: (Period) -> Unit,
    onEditTransaction: (String) -> Unit,
    onSelectPreset: (AnalyticsPreset) -> Unit = {},
) {
    var lastResult by remember { mutableStateOf<AnalyticsUiState?>(null) }
    SideEffect { if (state.summary != null) lastResult = state }
    val visible = lastResult?.takeIf {
        !monthDetail && state.loading && it.request != state.request &&
            (state.currency == null || state.currency == it.currency)
    } ?: state
    val current by rememberUpdatedState(state)
    val request = visible.request
    val summary = visible.summary
    val currency = visible.currency?.name
    val transactions = summary?.transactions
    val selectedPreset = state.request.preset

    FinLazySubScreen(stringResource(if (monthDetail) R.string.ui_income else R.string.ui_analytics), onBack) {
        if (monthDetail) {
            item(key = "summary") { PeriodSummary(transactions?.total, currency, request.period, onOpenPeriod) }
            item(key = "accounts") { AccountsCaption() }
            if (state.loading || state.error) {
                item(key = "status") { AnalyticsStatus(state, onRetry) }
            }
            if (transactions?.days?.isEmpty() == true) {
                item(key = "empty") { AnalyticsEmptyState(true, onOpenPeriod) }
            } else if (transactions != null) {
                item(key = "month-note") { IncomePeriodNote(request) }
            }
        } else {
            item(key = "type") {
                FinSegmentedSwitch(
                    options = listOf(false to stringResource(R.string.ui_expenses), true to stringResource(R.string.ui_income)),
                    selected = state.request.isIncome,
                    onSelect = onSelectType,
                    slideIndicator = true,
                )
            }
            item(key = "presets") {
                FinSegmentedSwitch(
                    options = AnalyticsPreset.entries.map { it to stringResource(it.label) },
                    selected = selectedPreset,
                    onSelect = onSelectPreset,
                    slideIndicator = true,
                    compact = true,
                )
            }
            item(key = "overview") {
                Box {
                    AnimatedContent(
                        targetState = visible,
                        contentKey = { Triple(it.request.isIncome, it.request.period, it.currency) },
                        transitionSpec = {
                            val from = initialState.request
                            val to = targetState.request
                            val fromPreset = from.preset
                            val toPreset = to.preset
                            val forward = when {
                                from.isIncome != to.isIncome -> to.isIncome
                                fromPreset != null && toPreset != null -> toPreset > fromPreset
                                else -> to.period.start >= from.period.start
                            }
                            val direction = if (forward) 1 else -1
                            (slideInHorizontally(tween(260)) { direction * it / 6 } + fadeIn(tween(220)))
                                .togetherWith(slideOutHorizontally(tween(260)) { -direction * it / 6 } + fadeOut(tween(160)))
                        },
                        label = "analyticsOverview",
                    ) { snapshot ->
                        val interactive = snapshot.request == current.request && snapshot.currency == current.currency
                        AnalyticsOverview(
                            snapshot,
                            onOpenPeriod = onOpenPeriod.takeIf { interactive },
                            onRetry = onRetry,
                            onOpenMonth = onOpenMonth.takeIf { interactive },
                        )
                    }
                    if (state.loading && visible != state) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = FinTheme.colors.yellow)
                    }
                }
            }
        }

        if (summary != null && transactions != null && currency != null && transactions.days.isNotEmpty()) {
            item(key = "categories-title") {
                Text(stringResource(R.string.ui_categories), style = FinTheme.typography.sectionTitle, color = FinTheme.colors.navy)
            }
            items(transactions.categories, key = { "category-${it.category.id}" }) { category ->
                AnalyticsCategoryRow(category, currency) {
                    if (current.request == request && current.currency?.name == currency) {
                        onOpenCategory(request.isIncome, category.category.id, request.period)
                    }
                }
            }
            if (request.isIncome && !monthDetail && summary.granularity == AnalyticsGranularity.MONTH) {
                item(key = "months-title") {
                    Text(stringResource(R.string.analytics_months), style = FinTheme.typography.sectionTitle, color = FinTheme.colors.navy)
                }
                items(summary.buckets, key = { "month-${it.start}" }) { bucket ->
                    val locale = LocalConfiguration.current.locales[0]
                    FinRow(title = bucket.start.formatMonth(locale),
                        subtitle = if (bucket.start > request.today) stringResource(R.string.analytics_month_future)
                            else if (bucket.end >= request.today) stringResource(R.string.analytics_month_unfinished)
                            else if (bucket.start.dayOfMonth != 1 || bucket.end != Period.currentMonth(bucket.start).end)
                                stringResource(R.string.analytics_month_partial) else null,
                        trailing = { Text(formatMoney(bucket.total, currency, locale),
                            style = FinTheme.typography.label, color = FinTheme.colors.green) },
                        onClick = {
                            if (current.request == request && current.currency?.name == currency) {
                                onOpenMonth(Period(bucket.start, bucket.end))
                            }
                        })
                }
                if (summary.buckets.any { it.total.signum() == 0 }) {
                    item(key = "zero-months") {
                        Text(stringResource(R.string.analytics_zero_months_hint),
                            style = FinTheme.typography.caption, color = FinTheme.colors.muted)
                    }
                }
            }
            if (monthDetail) analyticsHistory(transactions.days, onEditTransaction)
        }
    }
}

@Composable
private fun AnalyticsOverview(
    state: AnalyticsUiState,
    onOpenPeriod: (() -> Unit)?,
    onRetry: () -> Unit,
    onOpenMonth: ((Period) -> Unit)?,
) {
    val currency = state.currency?.name
    val summary = state.summary
    val transactions = summary?.transactions
    val empty = transactions?.days?.isEmpty() == true
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
        if (transactions != null && currency != null) {
            Text(formatMoney(transactions.total, currency, LocalConfiguration.current.locales[0]),
                style = FinTheme.typography.balance, color = FinTheme.colors.navy)
        }
        AccountsCaption()
        AnalyticsStatus(state, onRetry)
        if (summary != null && currency != null && !empty) {
            AnalyticsChart(
                summary,
                state.request,
                currency,
                onOpenPeriod = onOpenPeriod,
                onOpenMonth = onOpenMonth.takeIf { state.request.isIncome && summary.granularity == AnalyticsGranularity.MONTH },
            )
        } else if (empty && onOpenPeriod != null) {
            AnalyticsEmptyState(state.request.isIncome, onOpenPeriod)
        } else if (onOpenPeriod != null) {
            PeriodSummary(null, null, state.request.period, onOpenPeriod)
        }
    }
}

@Composable
private fun AccountsCaption() {
    Text(stringResource(R.string.analytics_all_accounts), style = FinTheme.typography.caption, color = FinTheme.colors.muted)
}

internal fun analyticsPreviewState(isIncome: Boolean = false): AnalyticsUiState {
    val summary = transactionsPreviewSummary(isIncome)
    val period = if (isIncome) Period(LocalDate(2026, 6, 1), LocalDate(2026, 11, 30))
        else Period(LocalDate(2026, 11, 1), LocalDate(2026, 11, 30))
    val request = AnalyticsRequest(isIncome, period, LocalDate(2026, 11, 15), TimeZone.UTC)
    return AnalyticsUiState(request, AppCurrency.RUB,
        buildAnalyticsSummary(summary, isIncome, period.start, period.end), loading = false)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AnalyticsPreview() {
    FinDetectTheme { AnalyticsScreen(analyticsPreviewState(), false, {}, {}, {}, {}, { _, _, _ -> }, {}, {}) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IncomeAnalyticsPreview() {
    FinDetectTheme { AnalyticsScreen(analyticsPreviewState(true), false, {}, {}, {}, {}, { _, _, _ -> }, {}, {}) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IncomeMonthPreview() {
    val data = analyticsPreviewState(true)
    val month = Period.currentMonth(data.request.today)
    val state = data.copy(request = data.request.copy(period = month),
        summary = buildAnalyticsSummary(requireNotNull(data.summary).transactions, true, month.start, month.end))
    FinDetectTheme { AnalyticsScreen(state, true, {}, {}, {}, {}, { _, _, _ -> }, {}, {}) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyAnalyticsPreview() {
    EmptyAnalyticsPreviewContent(isIncome = false)
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 320, heightDp = 740, fontScale = 1.4f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyIncomeAnalyticsPreview() {
    EmptyAnalyticsPreviewContent(isIncome = true)
}

@Composable
private fun EmptyAnalyticsPreviewContent(isIncome: Boolean) {
    val data = analyticsPreviewState(isIncome)
    val empty = TransactionsSummary(BigDecimal.ZERO, emptyList(), emptyList())
    val state = data.copy(summary = buildAnalyticsSummary(empty, isIncome, data.request.period.start, data.request.period.end))
    FinDetectTheme { AnalyticsScreen(state, false, {}, {}, {}, {}, { _, _, _ -> }, {}, {}) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AnalyticsErrorPreview() {
    val state = analyticsPreviewState().copy(summary = null, loading = false, error = true)
    FinDetectTheme { AnalyticsScreen(state, false, {}, {}, {}, {}, { _, _, _ -> }, {}, {}) }
}
