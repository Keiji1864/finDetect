package com.ghostteam.findetect.feature.home

import android.content.res.Configuration
import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.CategoryGrowth
import com.ghostteam.findetect.domain.model.CategoryNames
import com.ghostteam.findetect.domain.model.CategorySpendingPeriod
import java.math.BigDecimal
import java.math.MathContext
import java.text.FieldPosition
import java.util.concurrent.TimeUnit
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Показывает одну категорию с ростом расходов за два сопоставимых периода. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeClueCard(clue: CategoryGrowth, currency: AppCurrency) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val locale = LocalConfiguration.current.locales[0]
    val category = if (locale.language == "en") clue.names.en else clue.names.ru
    val spansYears = clue.previous.start.year != clue.recent.endInclusive.year
    val formatter = remember(locale, spansYears) {
        DateIntervalFormat.getInstance(if (spansYears) "dMMMy" else "dMMM", locale).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }
    val increase = formatMoney(clue.increase, currency.name, locale)
    val increaseDescription = stringResource(R.string.home_clue_increase_description, increase)
    val previousFraction = clue.previous.total.divide(clue.recent.total, MathContext.DECIMAL64).toFloat()

    FinCard(background = colors.cream) {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
            Text(stringResource(R.string.home_clue_label), style = type.captionMedium, color = colors.navy)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
                verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_magnifier),
                        contentDescription = null,
                        modifier = Modifier.size(FinDimens.iconSize),
                        tint = colors.navy,
                    )
                    Text(stringResource(R.string.home_clue_suspect, category), style = type.label, color = colors.navy)
                }
                Text(
                    stringResource(R.string.home_clue_increase, increase),
                    modifier = Modifier.clearAndSetSemantics { contentDescription = increaseDescription }
                        .background(colors.red.copy(alpha = 0.12f), FinTheme.shapes.chip)
                        .padding(horizontal = FinSpacing.s, vertical = FinSpacing.xs),
                    style = type.captionMedium,
                    color = colors.navy,
                )
            }
            CluePeriodBar(
                dates = formatter.formatPeriod(clue.previous),
                amount = formatMoney(clue.previous.total, currency.name, locale),
                fill = colors.slate,
                fraction = previousFraction,
            )
            CluePeriodBar(
                dates = formatter.formatPeriod(clue.recent),
                amount = formatMoney(clue.recent.total, currency.name, locale),
                fill = colors.yellow,
                fraction = 1f,
            )
        }
    }
}

@Composable
private fun CluePeriodBar(dates: String, amount: String, fill: Color, fraction: Float) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val shape = FinTheme.shapes.tiny
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
            Text(dates, Modifier.weight(1f), style = type.caption, color = colors.navy)
            Text(amount, Modifier.weight(1f), style = type.captionMedium, color = colors.navy, textAlign = TextAlign.End)
        }
        Box(Modifier.fillMaxWidth().height(FinSpacing.s).background(colors.white, shape)) {
            if (fraction > 0f) {
                Box(
                    Modifier.fillMaxWidth(fraction).fillMaxHeight()
                        .background(fill, shape)
                        .border(FinDimens.borderWidth, colors.navy.copy(alpha = 0.5f), shape),
                )
            }
        }
    }
}

private fun DateIntervalFormat.formatPeriod(period: CategorySpendingPeriod): String {
    val interval = DateInterval(
        TimeUnit.DAYS.toMillis(period.start.toEpochDays().toLong()),
        TimeUnit.DAYS.toMillis(period.endInclusive.toEpochDays().toLong()),
    )
    return format(interval, StringBuffer(), FieldPosition(0)).toString()
}

internal fun homeCluePreviewGrowth(today: LocalDate) = CategoryGrowth(
    CategoryNames(ru = "Кафе", en = "Cafes"),
    previous = CategorySpendingPeriod(
        today.minus(28, DateTimeUnit.DAY),
        today.minus(15, DateTimeUnit.DAY),
        BigDecimal("4270"),
    ),
    recent = CategorySpendingPeriod(
        today.minus(14, DateTimeUnit.DAY),
        today.minus(1, DateTimeUnit.DAY),
        BigDecimal("4970"),
    ),
)

@Preview(showBackground = true, widthDp = 360, locale = "ru")
@Preview(showBackground = true, widthDp = 320, fontScale = 1.4f, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeClueCardPreview() {
    FinDetectTheme {
        Column(Modifier.padding(FinSpacing.l)) {
            HomeClueCard(homeCluePreviewGrowth(LocalDate(2026, 1, 14)), AppCurrency.RUB)
        }
    }
}
