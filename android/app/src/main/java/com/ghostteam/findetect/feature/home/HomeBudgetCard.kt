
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

/** Карточка дневного бюджета на главном экране. */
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
    val spent = result?.spentToday ?: home.finance?.todaySpent
    val locale = LocalConfiguration.current.locales[0]
    val colors = FinTheme.colors
    val type = FinTheme.typography

    FinCard(
        onClick = onOpen,
        background = colors.white,
    ) {
        Column {
            // Заголовок и переход к подробному прогнозу.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (recommendation != null) {
                            R.string.forecast_left_to_spend_today
                        } else {
                            R.string.forecast_title
                        }
                    ),
                    style = type.label,
                    color = colors.navy,
                    modifier = Modifier.weight(1f),
                )

                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = stringResource(R.string.forecast_open),
                    modifier = Modifier.size(FinDimens.iconSize),
                    tint = colors.navy,
                )
            }

            Spacer(modifier = Modifier.height(FinSpacing.l))

            if (result != null && recommendation != null) {
                BudgetAmounts(
                    forecast = result,
                    recommendation = recommendation,
                )
            } else {
                // Состояния загрузки и ошибки сохраняются.
                if (spent != null && currency != null) {
                    Text(
                        text = stringResource(
                            R.string.home_budget_spent,
                            formatMoney(spent, currency.name, locale),
                        ),
                        style = type.captionMedium,
                        color = colors.muted,
                    )

                    Spacer(modifier = Modifier.height(FinSpacing.s))
                }

                when {
                    result != null -> {
                        Text(
                            text = result.unavailableText(),
                            style = type.caption,
                            color = colors.muted,
                        )
                    }

                    forecast.failed -> {
                        Text(
                            text = stringResource(R.string.forecast_error),
                            style = type.caption,
                            color = colors.red,
                        )
                    }

                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(FinDimens.iconSize),
                                color = colors.yellow,
                                strokeWidth = 2.dp,
                            )

                            Text(
                                text = stringResource(R.string.finance_loading),
                                style = type.caption,
                                color = colors.muted,
                            )
                        }
                    }
                }
            }

            if (forecast.failed) {
                Spacer(modifier = Modifier.height(FinSpacing.s))
                FinButton(
                    text = stringResource(R.string.finance_retry),
                    onClick = onRetry,
                )
            }
        }
    }
}

/** Сумма, дневной лимит и прогресс расходов. */
@Composable
private fun BudgetAmounts(
    forecast: SpendingForecast,
    recommendation: BigDecimal,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val spent = forecast.spentToday

    val progress = when {
        spent.signum() <= 0 -> 0f
        spent >= recommendation -> 1f
        else -> spent.divide(
            recommendation,
            MathContext.DECIMAL64,
        ).toFloat()
    }

    Column {
        // Крупная сумма остатка.
        Text(
            text = forecast.money(requireNotNull(forecast.leftToday)),
            style = type.balance,
            color = colors.navy,
        )

        Spacer(modifier = Modifier.height(FinSpacing.xl))

        // Лимит слева, потраченная сумма справа.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.home_budget_recommended,
                    forecast.money(recommendation),
                ),
                style = type.captionMedium,
                color = colors.muted,
            )

            Text(
                text = stringResource(
                    R.string.home_budget_spent,
                    forecast.money(spent),
                ),
                style = type.captionMedium,
                color = colors.muted,
            )
        }

        Spacer(modifier = Modifier.height(FinSpacing.s))

        // Полоса прогресса.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(FinTheme.shapes.tiny)
                .background(colors.line)
                .semantics {
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(progress, 0f..1f)
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .background(
                        colors.yellow,
                        FinTheme.shapes.tiny,
                    ),
            )
        }

        // Дополнительное сообщение показываем только при превышении лимита.
        if (spent > recommendation) {
            Spacer(modifier = Modifier.height(FinSpacing.s))

            Text(
                text = stringResource(
                    R.string.home_budget_overspent,
                    forecast.money(spent - recommendation),
                ),
                style = type.captionMedium,
                color = colors.red,
            )
        }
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
@Preview(
    showBackground = true,
    widthDp = 320,
    fontScale = 1.3f,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HomeBudgetCardPreview() {
    val day = HomeFinanceDay(
        LocalDate(2026, 11, 28),
        TimeZone.UTC,
    )

    val forecast = homeBudgetPreviewForecast(day)
    val result = requireNotNull(forecast.result)
    val yesterday = BigDecimal("970")
    val overspent = BigDecimal("2394")

    val home = HomeUiState(
        day = day,
        currency = result.currency,
        finance = HomeFinanceSummary(
            result.spentToday,
            yesterday,
            emptyList(),
        ),
        loading = false,
    )

    FinDetectTheme {
        Column(
            modifier = Modifier.padding(FinSpacing.l),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            HomeBudgetCard(home, forecast, {}, {})

            HomeBudgetCard(
                home.copy(
                    finance = HomeFinanceSummary(
                        overspent,
                        yesterday,
                        emptyList(),
                    ),
                ),
                forecast.copy(
                    result = result.copy(spentToday = overspent),
                ),
                {},
                {},
            )

            HomeBudgetCard(
                home,
                forecast.copy(
                    result = result.copy(
                        status = ForecastStatus.NO_DATE,
                        income = null,
                        recommended = null,
                    ),
                ),
                {},
                {},
            )
        }
    }
}
