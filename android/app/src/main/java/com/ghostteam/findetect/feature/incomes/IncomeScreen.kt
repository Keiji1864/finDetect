package com.ghostteam.findetect.feature.incomes

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinBottomSheet
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinMonthCalendar
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.navigation.Destination
import com.ghostteam.findetect.feature.prototype.MainScreenPreview
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.feature.transaction.FinancePeriodSelection
import com.ghostteam.findetect.feature.transaction.FinancePeriodState
import com.ghostteam.findetect.feature.transaction.TransactionsRoute
import com.ghostteam.findetect.feature.transaction.TransactionsScreen
import com.ghostteam.findetect.feature.transaction.TransactionsUiState
import com.ghostteam.findetect.feature.transaction.monthRangeLabel
import com.ghostteam.findetect.feature.transaction.transactionsPreviewSummary
import kotlinx.datetime.LocalDate

@Composable
fun IncomeRoute(
    periodSelection: FinancePeriodSelection,
    onApplyPeriod: () -> Unit,
    onAddTransaction: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onEditTransaction: (String) -> Unit = {},
) {
    val period by periodSelection.state.collectAsStateWithLifecycle()
    TransactionsRoute(
        isIncome = true,
        period = period.selected,
        onOpenPeriod = { periodSelection.open(atEnd = true) },
        onAddTransaction = onAddTransaction,
        onOpenSettings = onOpenSettings,
        onOpenAnalytics = onOpenAnalytics,
        onEditTransaction = onEditTransaction,
    )
    if (period.open) {
        IncomePeriodSheet(
            period,
            onDismiss = periodSelection::dismiss,
            onChangeYear = { periodSelection.showMonth(LocalDate(it, 1, 1)) },
            onSelectMonth = periodSelection::selectRangeMonth,
            onApply = onApplyPeriod,
        )
    }
}

/** Selects whole calendar months for the income tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IncomePeriodSheet(
    state: FinancePeriodState,
    onDismiss: () -> Unit,
    onChangeYear: (Int) -> Unit,
    onSelectMonth: (LocalDate) -> Unit,
    onApply: () -> Unit,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val locale = LocalConfiguration.current.locales[0]
    FinBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            Text(stringResource(R.string.ui_choose_period), style = type.sheetTitle, color = colors.navy)
            val start = state.draftStart
            val end = state.draftEnd
            if (start != null && end != null && start <= end) {
                Text(Period(start, end).monthRangeLabel(locale), style = type.label, color = colors.navy)
            }
            Text(
                stringResource(if (state.selectingEnd) R.string.calendar_month_range_end_hint else R.string.calendar_month_range_hint),
                style = type.caption,
                color = colors.muted,
            )
            FinMonthCalendar(
                year = state.visibleMonth.year,
                selectedStart = state.draftStart,
                selectedEnd = state.draftEnd,
                onChangeYear = onChangeYear,
                onSelect = onSelectMonth,
            )
            FinButton(stringResource(R.string.transactions_apply), onApply, enabled = state.valid)
        }
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IncomeScreenPreview() {
    MainScreenPreview(Destination.Incomes.route) {
        TransactionsScreen(TransactionsUiState(currency = AppCurrency.RUB, summary = transactionsPreviewSummary(true), loading = false),
            true, Period.lastSixCalendarMonths(LocalDate(2026, 11, 14)), {}, {})
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892, locale = "ru")
@Preview(showBackground = true, widthDp = 360, heightDp = 740, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IncomePeriodSheetPreview() {
    val period = Period(LocalDate(2026, 6, 1), LocalDate(2026, 9, 30))
    FinDetectTheme {
        IncomePeriodSheet(FinancePeriodState(period, period.start, period.start, period.end, open = true), {}, {}, {}, {})
    }
}
