package com.ghostteam.findetect.feature.forecast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.domain.model.SpendingForecast
import java.math.BigDecimal
import java.math.MathContext

@Composable
internal fun ForecastTimeline(forecast: SpendingForecast) {
    val income = forecast.income ?: return
    val days = requireNotNull(forecast.daysUntilIncome)
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val incomeDate = income.formatDate(LocalConfiguration.current.locales[0])

    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
        Text(
            pluralStringResource(R.plurals.forecast_days_until_income, days, days),
            style = type.label,
            color = colors.navy,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs),
        ) {
            // Longer periods use a single track so that a segment never represents multiple days.
            if (days > 14) {
                Box(Modifier.width(FinSpacing.s).height(FinSpacing.xs).background(colors.yellow, FinTheme.shapes.tiny))
                Box(Modifier.weight(1f).height(FinSpacing.xs).background(colors.line, FinTheme.shapes.tiny))
            } else {
                repeat(days) { day ->
                    Box(
                        Modifier.weight(1f).height(FinSpacing.xs)
                            .background(if (day == 0) colors.yellow else colors.line, FinTheme.shapes.tiny),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
        ) {
            Text(stringResource(R.string.forecast_timeline_today), Modifier.weight(1f), style = type.caption, color = colors.muted)
            Text(
                stringResource(R.string.forecast_timeline_income, incomeDate),
                Modifier.weight(1f),
                style = type.caption,
                color = colors.muted,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
internal fun ForecastRecommendation(forecast: SpendingForecast) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val recommended = forecast.recommended
    FinCard(background = colors.cream) {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
            if (recommended == null) {
                ForecastHistoryEmptyContent()
            } else {
                Text(stringResource(R.string.forecast_left_to_spend_today), style = type.label, color = colors.navy)
                Text(forecast.money(requireNotNull(forecast.leftToday)), style = type.balance, color = colors.navy)
                Text(
                    stringResource(R.string.forecast_spent, forecast.money(forecast.spentToday), forecast.money(recommended)),
                    style = type.caption,
                    color = colors.navy,
                )
                Text(
                    if (forecast.usualDaily != null) stringResource(R.string.forecast_known_days, forecast.knownDays)
                    else stringResource(R.string.forecast_manual_source),
                    style = type.caption,
                    color = colors.navy,
                )
            }
            ForecastPace(forecast)
            val missingInputs = when {
                forecast.plan.savings == null && forecast.plan.payments == null -> R.string.forecast_inputs_not_included
                forecast.plan.savings == null -> R.string.forecast_goal_not_included
                forecast.plan.payments == null -> R.string.forecast_no_payments
                else -> null
            }
            if (missingInputs != null) {
                Text(stringResource(missingInputs), style = type.caption, color = colors.navy)
            }
        }
    }
}

@Composable
private fun ForecastPace(forecast: SpendingForecast) {
    val daily = forecast.usualDaily ?: forecast.plan.manualDaily ?: return
    val plannedSpending = forecast.futureSpending(daily)
    val reserve = forecast.available - plannedSpending
    val colors = FinTheme.colors
    val (label, highlight) = when {
        reserve.signum() < 0 -> R.string.forecast_pace_shortfall to colors.red.copy(alpha = 0.16f)
        reserve.signum() == 0 || reserve < daily -> R.string.forecast_pace_tight to colors.yellow.copy(alpha = 0.65f)
        else -> R.string.forecast_pace_enough to colors.green.copy(alpha = 0.16f)
    }
    Text(
        stringResource(label),
        modifier = Modifier.background(highlight, FinTheme.shapes.chip)
            .padding(horizontal = FinSpacing.s, vertical = FinSpacing.xs),
        style = FinTheme.typography.captionMedium,
        color = colors.navy,
    )
    Text(
        stringResource(
            if (forecast.usualDaily != null) R.string.forecast_pace_at_usual else R.string.forecast_pace_at_manual,
            forecast.money(daily),
            forecast.money(plannedSpending),
            forecast.money(forecast.available.max(BigDecimal.ZERO)),
        ),
        style = FinTheme.typography.caption,
        color = colors.navy,
    )
}

@Composable
internal fun ForecastBudgetBreakdown(forecast: SpendingForecast) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val available = forecast.available.max(BigDecimal.ZERO)
    val goal = forecast.plan.savings
    val payments = forecast.plan.payments
    val largest = maxOf(forecast.balance.abs(), goal ?: BigDecimal.ZERO, payments ?: BigDecimal.ZERO, available)

    FinCard {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
            Text(stringResource(R.string.forecast_breakdown_title), style = type.sectionTitle, color = colors.navy)
            BudgetBreakdownRow(R.string.forecast_breakdown_balance, forecast.balance, largest, colors.navy, forecast)
            BudgetBreakdownRow(R.string.forecast_payments, payments?.negate(), largest, colors.slate, forecast)
            BudgetBreakdownRow(R.string.forecast_goal, goal?.negate(), largest, colors.slate, forecast)
            BudgetBreakdownRow(R.string.forecast_breakdown_available, available, largest, colors.yellow, forecast)
            if (forecast.available.signum() < 0) {
                Text(
                    stringResource(R.string.forecast_shortage, forecast.money(-forecast.available)),
                    style = type.label,
                    color = colors.red,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                Text(stringResource(R.string.forecast_limit), style = type.caption, color = colors.muted)
                val limit = forecast.dailyLimit
                Text(
                    limit?.let { forecast.money(it) } ?: stringResource(R.string.forecast_set_goal),
                    style = type.label,
                    color = colors.navy,
                )
                if (limit != null && forecast.spentToday.signum() > 0) {
                    val left = (limit - forecast.spentToday).max(BigDecimal.ZERO)
                    Text(
                        stringResource(R.string.forecast_ceiling_left, forecast.money(left)),
                        style = type.caption,
                        color = colors.muted,
                    )
                }
            }
            forecast.projectedBalance?.let { balance ->
                Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                    Text(stringResource(R.string.forecast_projected), style = type.caption, color = colors.muted)
                    Text(
                        stringResource(R.string.forecast_estimate, forecast.money(balance)),
                        style = type.label,
                        color = colors.navy,
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetBreakdownRow(
    label: Int,
    value: BigDecimal?,
    scale: BigDecimal,
    fill: Color,
    forecast: SpendingForecast,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
            verticalAlignment = Alignment.Top,
        ) {
            Text(stringResource(label), Modifier.weight(1f), style = type.caption, color = colors.navy)
            Text(
                value?.let { forecast.money(it) } ?: stringResource(R.string.forecast_breakdown_not_set),
                Modifier.weight(1f),
                style = type.captionMedium,
                color = colors.navy,
                textAlign = TextAlign.End,
            )
        }
        if (value != null) {
            val fraction = if (scale.signum() == 0) 0f else value.abs().divide(scale, MathContext.DECIMAL64).toFloat()
            Box(Modifier.fillMaxWidth().height(FinSpacing.xs).clip(FinTheme.shapes.tiny).background(colors.line)) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(fill, FinTheme.shapes.tiny))
            }
        }
    }
}
