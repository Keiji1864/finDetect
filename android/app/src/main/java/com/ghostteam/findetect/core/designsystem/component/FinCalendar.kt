package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.core.util.formatMonth
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Compact calendar for dates and ranges. Browsing months or years leaves the selection intact. */
@Composable
internal fun FinCalendar(
    visibleMonth: LocalDate,
    selectedStart: LocalDate?,
    choosingMonth: Boolean,
    onChoosingMonthChange: (Boolean) -> Unit,
    onShowMonth: (LocalDate) -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    selectedEnd: LocalDate? = selectedStart,
    onSelectWholeMonth: (() -> Unit)? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    val month = Period.currentMonth(visibleMonth)
    var browsingYear by rememberSaveable { mutableIntStateOf(month.start.year) }

    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
        if (choosingMonth) {
            FinMonthCalendar(
                year = browsingYear,
                selectedStart = month.start,
                selectedEnd = month.start,
                onChangeYear = { browsingYear = it },
            ) {
                onShowMonth(it)
                onChoosingMonthChange(false)
            }
            Text(
                stringResource(R.string.calendar_choose_month),
                modifier = Modifier.fillMaxWidth(),
                style = FinTheme.typography.caption,
                color = FinTheme.colors.muted,
                textAlign = TextAlign.Center,
            )
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CalendarArrow(R.string.calendar_previous_month, onClick = {
                    onShowMonth(month.start.plus(-1, DateTimeUnit.MONTH))
                })
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val wholeMonth = onSelectWholeMonth != null && selectedStart == month.start && selectedEnd == month.end
                    CalendarMonthChip(
                        label = month.start.formatMonth(locale).replaceFirstChar { it.titlecase(locale) },
                        wholeMonth = wholeMonth,
                        onSelectWholeMonth = onSelectWholeMonth,
                        onBrowse = {
                            browsingYear = month.start.year
                            onChoosingMonthChange(true)
                        },
                    )
                }
                CalendarArrow(R.string.calendar_next_month, forward = true, onClick = {
                    onShowMonth(month.start.plus(1, DateTimeUnit.MONTH))
                })
            }
            CalendarDays(month, selectedStart, selectedEnd, locale, onSelectDay)
        }
    }
}

@Composable
private fun CalendarArrow(@StringRes label: Int, forward: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(FinDimens.buttonHeight).clip(FinTheme.shapes.r12).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_back),
            contentDescription = stringResource(label),
            modifier = Modifier.size(18.dp).rotate(if (forward) 180f else 0f),
            tint = FinTheme.colors.navy,
        )
    }
}

@Composable
private fun CalendarMonthChip(
    label: String,
    wholeMonth: Boolean,
    onSelectWholeMonth: (() -> Unit)?,
    onBrowse: () -> Unit,
) {
    val colors = FinTheme.colors
    val browse = stringResource(R.string.calendar_choose_month)
    Row(
        modifier = Modifier.clip(FinTheme.shapes.chip)
            .background(if (wholeMonth) colors.yellow else colors.cream)
            .then(if (onSelectWholeMonth == null) Modifier.clickable(role = Role.Button, onClickLabel = browse, onClick = onBrowse)
                else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val selectModifier = if (onSelectWholeMonth != null) {
            Modifier.clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.calendar_select_whole_month, label),
                onClick = onSelectWholeMonth,
            ).semantics { selected = wholeMonth }
        } else Modifier
        Text(
            label,
            modifier = selectModifier.weight(1f, fill = false)
                .padding(start = FinSpacing.m, end = FinSpacing.xs, top = FinSpacing.s, bottom = FinSpacing.s),
            style = FinTheme.typography.label,
            color = colors.navy,
        )
        Box(
            modifier = Modifier.size(if (FinTheme.largeTextLayout) FinDimens.buttonHeight else FinDimens.smallTile).then(
                if (onSelectWholeMonth != null) Modifier.clickable(role = Role.Button, onClick = onBrowse) else Modifier
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_back),
                contentDescription = if (onSelectWholeMonth != null) browse else null,
                modifier = Modifier.size(14.dp).rotate(-90f),
                tint = colors.navy,
            )
        }
    }
}

@Composable
private fun CalendarDays(
    month: Period,
    start: LocalDate?,
    end: LocalDate?,
    locale: Locale,
    onSelectDay: (LocalDate) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val grid = if (FinTheme.largeTextLayout) {
            val minWidth = FinDimens.buttonHeight * 7 + FinSpacing.xs * 6
            Modifier.horizontalScroll(rememberScrollState()).width(maxOf(maxWidth, minWidth))
        } else Modifier.fillMaxWidth()
        CalendarDayGrid(grid, month, start, end, locale, onSelectDay)
    }
}

@Composable
private fun CalendarDayGrid(
    modifier: Modifier,
    month: Period,
    start: LocalDate?,
    end: LocalDate?,
    locale: Locale,
    onSelectDay: (LocalDate) -> Unit,
) {
    val weekdays = DateFormatSymbols(locale).shortWeekdays
    val offset = month.start.dayOfWeek.ordinal
    val days = month.end.dayOfMonth
    val weeks = (offset + days + 6) / 7
    val colors = FinTheme.colors
    val typography = FinTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
            repeat(7) {
                val weekday = if (it == 6) Calendar.SUNDAY else Calendar.MONDAY + it
                Text(
                    weekdays[weekday].trimEnd('.').replaceFirstChar { char -> char.titlecase(locale) },
                    modifier = Modifier.weight(1f).padding(bottom = FinSpacing.xs),
                    textAlign = TextAlign.Center,
                    style = typography.caption,
                    color = colors.muted,
                )
            }
        }
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                repeat(7) { column ->
                    val day = week * 7 + column - offset + 1
                    if (day in 1..days) {
                        val date = LocalDate(month.start.year, month.start.month, day)
                        val endpoint = date == start || date == end
                        val inside = start != null && end != null && date in start..end
                        val background = when {
                            endpoint -> colors.yellow
                            inside -> colors.cream
                            else -> colors.white
                        }
                        CalendarCell(
                            String.format(locale, "%d", day), date.formatDate(locale), endpoint || inside,
                            Modifier.weight(1f), background,
                        ) { onSelectDay(date) }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Twelve months in one year, with optional highlighting of a selected range. */
@Composable
internal fun FinMonthCalendar(
    year: Int,
    selectedStart: LocalDate?,
    selectedEnd: LocalDate?,
    onChangeYear: (Int) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = FinTheme.colors
    val months = stringArrayResource(R.array.calendar_short_months)
    val start = selectedStart?.let { LocalDate(it.year, it.month, 1) }
    val end = selectedEnd?.let { LocalDate(it.year, it.month, 1) }
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CalendarArrow(R.string.calendar_previous_year, onClick = { onChangeYear(year - 1) })
            Text(
                String.format(locale, "%d", year),
                modifier = Modifier.weight(1f).background(colors.paper, FinTheme.shapes.r12).padding(FinSpacing.s),
                style = FinTheme.typography.sectionTitle,
                color = colors.navy,
                textAlign = TextAlign.Center,
            )
            CalendarArrow(R.string.calendar_next_year, forward = true, onClick = { onChangeYear(year + 1) })
        }
        repeat(4) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                repeat(3) { column ->
                    val index = row * 3 + column
                    val month = LocalDate(year, index + 1, 1)
                    val endpoint = month == start || month == end
                    val inside = start != null && end != null && month in start..end
                    CalendarCell(
                        months[index],
                        month.formatMonth(locale), endpoint || inside, Modifier.weight(1f),
                        when {
                            endpoint -> colors.yellow
                            inside -> colors.cream
                            else -> colors.paper
                        },
                    ) { onSelect(month) }
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(
    label: String,
    description: String,
    active: Boolean,
    modifier: Modifier,
    background: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier.heightIn(min = if (FinTheme.largeTextLayout) FinDimens.buttonHeight else 38.dp).clip(FinTheme.shapes.r12).background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = active; contentDescription = description }
            .padding(vertical = FinSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = FinTheme.typography.label, color = FinTheme.colors.navy, textAlign = TextAlign.Center)
    }
}

@Preview(showBackground = true, widthDp = 364, locale = "ru")
@Preview(showBackground = true, widthDp = 312, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinCalendarDaysPreview() {
    val month = Period.currentMonth(LocalDate(2026, 10, 1))
    FinDetectTheme { FinCalendar(month.start, month.start, false, {}, {}, {}, month.end, {}) }
}

@Preview(showBackground = true, widthDp = 364, locale = "ru")
@Preview(showBackground = true, widthDp = 312, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinCalendarMonthsPreview() {
    val start = LocalDate(2026, 11, 1)
    FinDetectTheme { FinCalendar(start, start, true, {}, {}, {}) }
}
