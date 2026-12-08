package com.ghostteam.findetect.feature.incomes

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.navigation.Destination
import com.ghostteam.findetect.feature.prototype.MainScreenPreview
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.feature.transaction.FinancePeriodSelection
import com.ghostteam.findetect.feature.transaction.FinancePeriodState
import com.ghostteam.findetect.feature.transaction.MonthRangePeriodSheet
import com.ghostteam.findetect.feature.transaction.TransactionsRoute
import com.ghostteam.findetect.feature.transaction.TransactionsScreen
import com.ghostteam.findetect.feature.transaction.TransactionsUiState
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
        MonthRangePeriodSheet(periodSelection, onApplyPeriod)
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
        MonthRangePeriodSheet(FinancePeriodState(period, period.start, period.start, period.end, open = true), {}, {}, {}, {})
    }
}