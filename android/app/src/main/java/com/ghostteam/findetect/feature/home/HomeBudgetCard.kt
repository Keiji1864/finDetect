package com.ghostteam.findetect.feature.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.ForecastPlan
import com.ghostteam.findetect.domain.model.ForecastStatus
import com.ghostteam.findetect.domain.model.HomeFinanceSummary
import com.ghostteam.findetect.domain.model.SpendingForecast
import com.ghostteam.findetect.feature.forecast.ForecastState
import com.ghostteam.findetect.feature.forecast.money
import com.ghostteam.findetect.feature.forecast.unavailableText
import java.math.BigDecimal
import java.math.MathContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus

/** Показывает остаток по дневной рекомендации и открывает подробный прогноз. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeBudgetCard(
    home: HomeUiState,
    forecast: ForecastState,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val result = forecast.resultFor(home.day, home.currency)
    val recommendation = result?.recommended
    val currency = home.currency
    val finance = home.finance
    val spent = result?.spentToday ?: finance?.todaySpent
    val locale = LocalConfiguration.current.locales[0]
    val colors = FinTheme.colors
    val type = FinTheme.typography

    FinCard(background = colors.navy, onClick = onOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(FinSpacing.s, Alignment.Start),
                    verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(if (recommendation != null) R.string.forecast_left_to_spend_today else R.string.forecast_title),
                        style = type.label,
                        color = colors.white,
                    )
                    result?.daysUntilIncome?.takeIf { it > 0 }?.let { days ->
                        Text(
                            pluralStringResource(R.plurals.forecast_days_until_income, days, days),
                            modifier = Modifier
                                .clip(FinTheme.shapes.chip)
                                .background(colors.white.copy(alpha = 0.14f))
                                .padding(horizontal = FinSpacing.s, vertical = FinSpacing.xs),
                            style = type.captionMedium,
                            color = colors.white,
                        )
                    }
                }
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = stringResource(R.string.forecast_open),
                    modifier = Modifier.size(FinDimens.iconSize),
                    tint = colors.white,
                )
            }

            if (result != null && recommendation != null) {
                BudgetAmounts(result, recommendation)
            } else {
                if (spent != null && currency != null) {
                    Text(
                        stringResource(R.string.home_budget_spent, formatMoney(spent, currency.name, locale)),
                        style = type.label,
                        color = colors.white,
                    )
                }
                when {
                    result != null -> Text(result.unavailableText(), style = type.caption, color = colors.white)
                    forecast.failed -> Text(stringResource(R.string.forecast_error), style = type.caption, color = colors.white)
                    else -> Row(
                        horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(FinDimens.iconSize),
                            color = colors.yellow,
                            strokeWidth = 2.dp,
                        )
                        Text(stringResource(R.string.finance_loading), style = type.caption, color = colors.white)
                    }
                }
            }

            // The two Room flows may deliver an updated purchase at different times.
            if (currency != null && finance != null &&
                (result == null || finance.todaySpent.compareTo(result.spentToday) == 0)
            ) {
                val difference = finance.spendingDifference
                val comparison = when {
                    finance.todaySpent.signum() == 0 && finance.yesterdaySpent.signum() == 0 ->
                        stringResource(R.string.home_no_spending_two_days)
                    difference.signum() > 0 ->
                        stringResource(R.string.home_spending_more, formatMoney(difference, currency.name, locale))
                    difference.signum() < 0 ->
                        stringResource(R.string.home_spending_less, formatMoney(difference.abs(), currency.name, locale))
                    else -> stringResource(R.string.home_spending_same)
                }
                Text(comparison, style = type.caption, color = colors.slate)
            }

            if (forecast.failed) {
                FinButton(stringResource(R.string.finance_retry), onRetry)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetAmounts(forecast: SpendingForecast, recommendation: BigDecimal) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val spent = forecast.spentToday
    val progress = when {
        spent.signum() == 0 -> 0f
        spent >= recommendation -> 1f
        else -> spent.divide(recommendation, MathContext.DECIMAL64).toFloat()
    }

    Text(forecast.money(requireNotNull(forecast.leftToday)), style = type.balance, color = colors.yellow)
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(FinTheme.shapes.tiny)
            .background(colors.slate.copy(alpha = 0.65f))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
    ) {
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.yellow, FinTheme.shapes.tiny))
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FinSpacing.m, Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
    ) {
        Text(
            stringResource(R.string.home_budget_spent, forecast.money(spent)),
            style = type.captionMedium,
            color = colors.white,
        )
        Text(
            stringResource(R.string.home_budget_recommended, forecast.money(recommendation)),
            style = type.captionMedium,
            color = colors.white,
        )
    }
    if (spent > recommendation) {
        Text(
            stringResource(R.string.home_budget_overspent, forecast.money(spent - recommendation)),
            style = type.captionMedium,
            color = colors.yellow,
        )
    }
}

internal fun homeBudgetPreviewForecast(day: HomeFinanceDay) = ForecastState(
    result = SpendingForecast(
        currency = AppCurrency.RUB,
        today = day.date,
        income = day.date.plus(8, DateTimeUnit.DAY),
        balance = BigDecimal("30150"),
        accounts = 2,
        knownDays = 14,
        status = ForecastStatus.READY,
        plan = ForecastPlan(),
        spentToday = BigDecimal("1270"),
        recommended = BigDecimal("2144"),
    ),
    day = day,
)

@Preview(showBackground = true, widthDp = 364)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeBudgetCardPreview() {
    val day = HomeFinanceDay(LocalDate(2026, 11, 28), TimeZone.UTC)
    val forecast = homeBudgetPreviewForecast(day)
    val result = requireNotNull(forecast.result)
    val yesterday = BigDecimal("970")
    val overspent = BigDecimal("2394")
    val home = HomeUiState(
        day = day,
        currency = result.currency,
        finance = HomeFinanceSummary(result.spentToday, yesterday, emptyList()),
        loading = false,
    )
    FinDetectTheme {
        Column(
            modifier = Modifier.padding(FinSpacing.l),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            HomeBudgetCard(home, forecast, {}, {})
            HomeBudgetCard(
                home.copy(finance = HomeFinanceSummary(overspent, yesterday, emptyList())),
                forecast.copy(result = result.copy(spentToday = overspent)),
                {},
                {},
            )
            HomeBudgetCard(
                home,
                forecast.copy(result = result.copy(status = ForecastStatus.NO_DATE, income = null, recommended = null)),
                {},
                {},
            )
        }
    }
}
