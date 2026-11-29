package com.ghostteam.findetect.feature.forecast

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.*
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.*
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

@Composable
internal fun SpendingForecast.money(value: BigDecimal) =
    formatMoney(value, currency.name, LocalConfiguration.current.locales[0])

@Composable
private fun ForecastReadStatus(state: ForecastState, retry: () -> Unit) {
    if (state.failed) {
        FinNotice(stringResource(R.string.forecast_error))
        FinButton(stringResource(R.string.finance_retry), retry)
    } else Text(stringResource(R.string.finance_loading), style = FinTheme.typography.caption)
}

@Composable
internal fun SpendingForecast.unavailableText() = stringResource(when (status) {
    ForecastStatus.NO_DATE -> R.string.forecast_no_date
    ForecastStatus.DATE_PASSED -> R.string.forecast_date_passed
    ForecastStatus.NO_ACCOUNTS -> R.string.forecast_no_accounts
    ForecastStatus.READY -> R.string.forecast_manual_hint
})

@Composable
internal fun ForecastScreen(
    state: ForecastState, back: () -> Unit, retry: () -> Unit, editIncome: () -> Unit,
    accounts: () -> Unit, save: suspend (SpendingForecast, ForecastPlan) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val details = remember { BringIntoViewRequester() }
    val focus = LocalFocusManager.current
    LaunchedEffect(expanded) { if (expanded) details.bringIntoView() }
    val goBack = { if (expanded) expanded = false else back() }
    BackHandler(enabled = expanded) { expanded = false }
    FinSubScreenFrame(stringResource(R.string.forecast_title), goBack, Modifier, 2) {
        val f = state.result
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = FinDimens.screenPadding, vertical = FinDimens.blockGap),
            verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
        ) {
            when {
                f == null -> ForecastReadStatus(state, retry)
                f.status != ForecastStatus.READY -> ForecastSetupEmptyState(f.status, editIncome, accounts)
                else -> {
                    ForecastTimeline(f)
                    ForecastRecommendation(f)
                    ForecastBudgetBreakdown(f)
                    key(f.currency, f.income) { ForecastPlanFields(f, save) }
                    FinExpandableField(
                        label = stringResource(R.string.forecast_explain_action),
                        action = stringResource(if (expanded) R.string.forecast_hide else R.string.forecast_show),
                        expanded = expanded,
                        onToggle = {
                            focus.clearFocus()
                            expanded = !expanded
                        },
                        modifier = Modifier.bringIntoViewRequester(details),
                    ) {
                        ForecastDetails(f, state.tips, editIncome, accounts)
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastDetails(f: SpendingForecast, tips: Boolean, editIncome: () -> Unit, accounts: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    f.usualDaily?.let {
        Text(stringResource(R.string.forecast_usual, f.money(it), f.knownDays), style = FinTheme.typography.body)
    }
    if (f.plan.payments != null) {
        Text(stringResource(R.string.forecast_payments_update), style = FinTheme.typography.body)
    }
    if (f.dailyLimit != null) {
        Text(stringResource(R.string.forecast_limit_explanation), style = FinTheme.typography.body)
    }
    if (f.spentToday.signum() > 0) Text(stringResource(R.string.forecast_today_explanation), style = FinTheme.typography.caption)
    if (f.usualDaily != null && f.recommended != null && f.recommended < f.usualDaily)
        Text(stringResource(R.string.forecast_capped), style = FinTheme.typography.caption)
    if (tips) f.growth?.let {
        val name = if (locale.language == "en") it.names.en else it.names.ru
        FinNotice(stringResource(R.string.forecast_category, name, f.money(it.increase)),
            text = stringResource(R.string.forecast_category_action))
    }
    FinRow(stringResource(R.string.income_schedule_title), subtitle = requireNotNull(f.income).formatDate(locale), onClick = editIncome)
    FinRow(stringResource(R.string.forecast_accounts_action), subtitle = stringResource(R.string.forecast_balances,
        f.accounts, f.money(f.balance)), onClick = accounts)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 840)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ForecastPreview() {
    val forecast = calculateForecast(
        currency = AppCurrency.RUB,
        today = LocalDate(2026, 11, 22),
        schedule = IncomeSchedule(LocalDate(2026, 11, 30), IncomeRepeat.ONCE),
        balance = BigDecimal("69937"),
        accounts = 2,
        expenses = emptyList(),
        zeroDays = emptyList(),
        plan = ForecastPlan(BigDecimal("50000"), BigDecimal("8000"), BigDecimal("775")),
        spentToday = BigDecimal("300"),
        spentFromSelectedToday = BigDecimal("300"),
    )
    FinDetectTheme { ForecastScreen(ForecastState(forecast), {}, {}, {}, {}, { _, _ -> }) }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 740, fontScale = 1.3f)
@Composable
private fun ForecastShortfallPreview() {
    val forecast = calculateForecast(
        currency = AppCurrency.RUB,
        today = LocalDate(2026, 11, 22),
        schedule = IncomeSchedule(LocalDate(2026, 12, 18), IncomeRepeat.ONCE),
        balance = BigDecimal("30150"),
        accounts = 2,
        expenses = emptyList(),
        zeroDays = emptyList(),
        plan = ForecastPlan(savings = BigDecimal("5000"), manualDaily = BigDecimal("3700")),
        spentToday = BigDecimal.ZERO,
        spentFromSelectedToday = BigDecimal.ZERO,
    )
    FinDetectTheme { ForecastScreen(ForecastState(forecast), {}, {}, {}, {}, { _, _ -> }) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 320, heightDp = 740, fontScale = 1.3f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ForecastEmptyHistoryPreview() {
    val forecast = calculateForecast(
        currency = AppCurrency.RUB,
        today = LocalDate(2026, 11, 22),
        schedule = IncomeSchedule(LocalDate(2026, 11, 30), IncomeRepeat.ONCE),
        balance = BigDecimal("15000"),
        accounts = 1,
        expenses = emptyList(),
        zeroDays = emptyList(),
        plan = ForecastPlan(),
        spentToday = BigDecimal.ZERO,
        spentFromSelectedToday = BigDecimal.ZERO,
    )
    FinDetectTheme { ForecastScreen(ForecastState(forecast), {}, {}, {}, {}, { _, _ -> }) }
}
