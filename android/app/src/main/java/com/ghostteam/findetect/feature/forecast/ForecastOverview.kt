package com.ghostteam.findetect.feature.forecast

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.component.FinExpandableField
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatDayMonth
import com.ghostteam.findetect.domain.model.SpendingForecast
import java.math.BigDecimal

/** Regular-вариант label (14/20): подсказки и пояснения в макете набраны без Medium. */
private val TextStyle.regular get() = copy(fontWeight = FontWeight.Normal)

/** «Дней до дохода: 8 · 27 октября». */
@Composable
internal fun ForecastDaysCaption(forecast: SpendingForecast) {
    val income = forecast.income ?: return
    val days = forecast.daysUntilIncome ?: return
    Text(
        stringResource(R.string.forecast_days_caption, days, income.formatDayMonth(LocalConfiguration.current.locales[0])),
        modifier = Modifier.fillMaxWidth(),
        style = FinTheme.typography.caption,
        color = FinTheme.colors.navy,
    )
}

/** Жёлтая карточка: рекомендация на день или подсказка, пока истории мало и план не задан. */
@Composable
internal fun ForecastRecommendation(forecast: SpendingForecast) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val recommended = forecast.recommended
    FinCard(background = colors.cream) {
        if (recommended == null) {
            Text(stringResource(R.string.forecast_manual_hint), style = type.label.regular, color = colors.navy)
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                Text(stringResource(R.string.forecast_recommended_per_day), style = type.label, color = colors.navy)
                Text(forecast.money(recommended), style = type.balance, color = colors.navy)
                Text(
                    if (forecast.usualDaily != null) stringResource(R.string.forecast_known_days, forecast.knownDays)
                    else stringResource(R.string.forecast_manual_source),
                    style = type.caption,
                    color = colors.muted,
                )
            }
        }
    }
}

/** Белая карточка «Предел на день»: предел, остаток к доходу при таком плане и что ещё не учтено. */
@Composable
internal fun ForecastLimit(forecast: SpendingForecast) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val limit = forecast.dailyLimit
    val projected = forecast.projectedBalance
    FinCard {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
            Text(stringResource(R.string.forecast_limit), style = type.caption, color = colors.navy)
            if (limit != null) {
                Text(forecast.money(limit), style = type.label, color = colors.navy)
            } else {
                Text(stringResource(R.string.forecast_set_goal), style = type.label.regular, color = colors.navy)
            }
            if (forecast.available.signum() < 0) {
                Text(
                    stringResource(R.string.forecast_shortage, forecast.money(-forecast.available)),
                    style = type.caption,
                    color = colors.red,
                )
            }
            if (projected != null) {
                Text(stringResource(R.string.forecast_projected), style = type.caption, color = colors.navy)
                Text(stringResource(R.string.forecast_estimate, forecast.money(projected)), style = type.label, color = colors.navy)
            }
            if (forecast.plan.payments == null) {
                Text(stringResource(R.string.forecast_no_payments), style = type.caption, color = colors.navy)
            }
        }
    }
}

/** Раскрывающаяся панель «Как рассчитано»: те же числа, что и выше, по шагам. */
@Composable
internal fun ForecastExplanation(forecast: SpendingForecast) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val days = forecast.daysUntilIncome ?: return
    val colors = FinTheme.colors
    val usual = forecast.usualDaily
    val manual = forecast.plan.manualDaily
    FinExpandableField(
        label = stringResource(R.string.forecast_explain_action),
        action = stringResource(if (expanded) R.string.forecast_hide else R.string.forecast_show),
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        when {
            usual != null -> ExplainText(R.string.forecast_usual, forecast.money(usual), forecast.knownDays.toString())
            manual != null -> ExplainText(R.string.forecast_explain_manual, forecast.money(manual))
        }
        ExplainText(R.string.forecast_explain_balance, forecast.money(forecast.balance))
        forecast.plan.savings?.let { ExplainText(R.string.forecast_explain_savings, forecast.money(it)) }
        forecast.plan.payments?.let { ExplainText(R.string.forecast_explain_payments, forecast.money(it)) }

        val spendable = forecast.money(forecast.available.max(BigDecimal.ZERO))
        val limit = forecast.dailyLimit
        if (limit != null) {
            ExplainText(R.string.forecast_explain_limit, spendable, days.toString(), forecast.money(limit), emphasizeLast = true)
        } else {
            ExplainText(R.string.forecast_explain_spendable, spendable, days.toString())
        }

        val requested = usual ?: manual
        val recommended = forecast.recommended
        if (requested != null && recommended != null && recommended < requested) {
            Text(
                stringResource(R.string.forecast_capped),
                style = FinTheme.typography.caption.copy(lineHeight = 18.sp),
                color = colors.muted,
            )
        }
    }
}

private const val BOLD_START = '\u0001'
private const val BOLD_END = '\u0002'
private const val RESULT_START = '\u0003'
private const val RESULT_END = '\u0004'

/**
 * Строка пояснения 14/22: подставленные значения выделены жирным, итог ([emphasizeLast]) — жирным 16.
 * Значения оборачиваются служебными символами до форматирования, поэтому порядок аргументов
 * в локализованной строке (%1$s, %2$s…) может быть любым. Плейсхолдеры в таких строках — только %s.
 */
@Composable
private fun ExplainText(@StringRes id: Int, vararg values: String, emphasizeLast: Boolean = false) {
    val marked = Array<Any>(values.size) { index ->
        if (emphasizeLast && index == values.lastIndex) "$RESULT_START${values[index]}$RESULT_END"
        else "$BOLD_START${values[index]}$BOLD_END"
    }
    val raw = stringResource(id, *marked)
    val text = remember(raw) {
        val bold = SpanStyle(fontWeight = FontWeight.Bold)
        val result = SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp)
        buildAnnotatedString {
            for (char in raw) {
                when (char) {
                    BOLD_START -> pushStyle(bold)
                    RESULT_START -> pushStyle(result)
                    BOLD_END, RESULT_END -> pop()
                    else -> append(char)
                }
            }
        }
    }
    Text(
        text,
        modifier = Modifier.fillMaxWidth(),
        style = FinTheme.typography.label.regular.copy(lineHeight = 22.sp),
        color = FinTheme.colors.navy,
    )
}