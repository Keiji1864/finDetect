package com.ghostteam.findetect.feature.transaction

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinBottomSheet
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinCalendar
import com.ghostteam.findetect.core.designsystem.component.FinDatePickerDialog
import com.ghostteam.findetect.core.designsystem.component.FinMonthCalendar
import com.ghostteam.findetect.core.designsystem.component.FinSelectField
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.core.util.formatMonth
import com.ghostteam.findetect.core.util.formatNumericDate
import java.util.Locale
import kotlinx.datetime.LocalDate

@Composable
internal fun Period.monthRangeLabel(locale: Locale): String {
    val first = start.formatMonth(locale)
    return if (start.year == end.year && start.month == end.month) first
    else stringResource(R.string.transactions_period_range, first, end.formatMonth(locale))
}

/** Whole calendar months only: the period of the expense and income tabs is a range of months. */
@Composable
fun MonthRangePeriodSheet(selection: FinancePeriodSelection, onApply: () -> Unit = selection::apply) {
    val state by selection.state.collectAsStateWithLifecycle()
    MonthRangePeriodSheet(
        state,
        onDismiss = selection::dismiss,
        onChangeYear = { selection.showMonth(LocalDate(it, 1, 1)) },
        onSelectMonth = selection::selectRangeMonth,
        onApply = onApply,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthRangePeriodSheet(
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

@Composable
fun FinancePeriodSheet(viewModel: FinancePeriodViewModel) {
    FinancePeriodSheet(viewModel.selection)
}

/** Reuses the same calendar for an independent period, with optional persistence on apply. */
@Composable
fun FinancePeriodSheet(selection: FinancePeriodSelection, onApply: () -> Unit = selection::apply) {
    val state by selection.state.collectAsStateWithLifecycle()
    PeriodSheet(
        state, selection::dismiss, selection::showMonth, selection::selectMonth, selection::selectDay,
        selection::editField, selection::closeField, selection::setFieldDate, onApply,
    )
}

/** Calendar draft is applied explicitly; dismissal never changes the shared period. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSheet(
    state: FinancePeriodState,
    onDismiss: () -> Unit,
    onShowMonth: (LocalDate) -> Unit,
    onSelectMonth: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onEditField: (PeriodField) -> Unit,
    onCloseField: () -> Unit,
    onFieldDate: (LocalDate) -> Unit,
    onApply: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = FinTheme.colors
    val typography = FinTheme.typography
    var choosingMonth by rememberSaveable { mutableStateOf(false) }

    FinBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            Text(stringResource(R.string.ui_choose_period), style = typography.sheetTitle, color = colors.navy)
            if (!state.wholeMonth) {
                Row(horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                    FinSelectField(
                        label = stringResource(R.string.transactions_period_start),
                        value = state.draftStart?.formatNumericDate(locale).orEmpty(),
                        onClick = { onEditField(PeriodField.START) },
                        modifier = Modifier.weight(1f),
                        placeholder = stringResource(R.string.ui_choose_date),
                    )
                    FinSelectField(
                        label = stringResource(R.string.transactions_period_end),
                        value = state.draftEnd?.formatNumericDate(locale).orEmpty(),
                        onClick = { onEditField(PeriodField.END) },
                        modifier = Modifier.weight(1f),
                        placeholder = stringResource(R.string.ui_choose_date),
                    )
                }
            } else if (!choosingMonth) {
                Text(stringResource(R.string.transactions_period_hint), style = typography.caption, color = colors.muted)
            }
            FinCalendar(
                visibleMonth = state.visibleMonth,
                selectedStart = state.draftStart,
                selectedEnd = state.draftEnd,
                choosingMonth = choosingMonth,
                onChoosingMonthChange = { choosingMonth = it },
                onShowMonth = onShowMonth,
                onSelectDay = onSelectDay,
                onSelectWholeMonth = onSelectMonth,
            )
            if (!choosingMonth) {
                if (!state.valid) {
                    val awaitingEnd = state.draftEnd == null
                    Text(
                        stringResource(if (awaitingEnd) R.string.transactions_select_end else R.string.transactions_period_error),
                        style = typography.caption,
                        color = if (awaitingEnd) colors.muted else colors.red,
                    )
                }
                FinButton(stringResource(R.string.transactions_apply), onApply, enabled = state.valid)
            }
        }
    }

    state.editingField?.let { field ->
        val date = (if (field == PeriodField.START) state.draftStart else state.draftEnd)
            ?: state.visibleMonth
        FinDatePickerDialog(
            date = date,
            onDismiss = onCloseField,
            onSelect = onFieldDate,
            title = stringResource(
                if (field == PeriodField.START) R.string.transactions_period_start else R.string.transactions_period_end
            ),
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PeriodSheetPreview() {
    val period = Period.currentMonth(LocalDate(2026, 10, 14))
    FinDetectTheme { PeriodSheet(FinancePeriodState(period, period.start, period.start, period.end), {}, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PeriodSheetRangePreview() {
    val period = Period(LocalDate(2026, 10, 1), LocalDate(2026, 10, 19))
    FinDetectTheme { PeriodSheet(FinancePeriodState(period, period.start, period.start, period.end), {}, {}, {}, {}, {}, {}, {}, {}) }
}