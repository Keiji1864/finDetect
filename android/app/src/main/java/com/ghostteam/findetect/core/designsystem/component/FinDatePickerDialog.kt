package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.util.Period
import kotlinx.datetime.LocalDate

/** Single date selection using the same compact calendar and month browser as ranges. */
@Composable
fun FinDatePickerDialog(
    date: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
    title: String = stringResource(R.string.ui_choose_date),
    confirmLabel: String = stringResource(android.R.string.ok),
    dismissLabel: String = stringResource(android.R.string.cancel),
    canConfirm: (LocalDate) -> Boolean = { true },
) {
    var pickedDay by rememberSaveable(date) { mutableIntStateOf(date.toEpochDays()) }
    var visibleMonth by rememberSaveable(date) { mutableIntStateOf(Period.currentMonth(date).start.toEpochDays()) }
    var choosingMonth by rememberSaveable(date) { mutableStateOf(false) }
    val picked = LocalDate.fromEpochDays(pickedDay)
    FinMessageDialog(
        onDismissRequest = onDismiss,
        title = title,
        actions = if (choosingMonth) null else {
            {
                FinMessageAction(dismissLabel, onDismiss)
                FinMessageAction(
                    confirmLabel,
                    enabled = canConfirm(picked),
                    onClick = {
                        onSelect(picked)
                        onDismiss()
                    },
                )
            }
        },
    ) {
        FinCalendar(
            visibleMonth = LocalDate.fromEpochDays(visibleMonth),
            selectedStart = picked,
            choosingMonth = choosingMonth,
            onChoosingMonthChange = { choosingMonth = it },
            onShowMonth = { visibleMonth = it.toEpochDays() },
            onSelectDay = { pickedDay = it.toEpochDays() },
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 700)
@Preview(showBackground = true, widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinDatePickerDialogPreview() {
    FinDetectTheme { FinDatePickerDialog(LocalDate(2026, 10, 19), {}, {}) }
}
