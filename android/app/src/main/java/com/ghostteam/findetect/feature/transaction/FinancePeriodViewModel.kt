package com.ghostteam.findetect.feature.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostteam.findetect.core.time.LocalDayObserver
import com.ghostteam.findetect.core.util.Period
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

enum class PeriodField { START, END }

data class FinancePeriodState(
    val selected: Period,
    val visibleMonth: LocalDate,
    val draftStart: LocalDate?,
    val draftEnd: LocalDate?,
    val open: Boolean = false,
    val selectingEnd: Boolean = false,
    val editingField: PeriodField? = null,
) {
    val valid: Boolean get() = draftStart != null && draftEnd != null && draftStart <= draftEnd
    val wholeMonth: Boolean
        get() = draftStart?.dayOfMonth == 1 && draftEnd == Period.currentMonth(draftStart).end
}

/** Independent expense and income periods. The default income period rolls forward each month. */
@HiltViewModel
class FinancePeriodViewModel @Inject constructor(days: LocalDayObserver) : ViewModel() {
    private val today = days.current().date
    val selection = FinancePeriodSelection(Period.currentMonth(today))
    val state = selection.state
    val incomeSelection = FinancePeriodSelection(Period.lastSixCalendarMonths(today))
    private var incomePeriodApplied = false

    init {
        viewModelScope.launch {
            days.observe().map { Period.lastSixCalendarMonths(it.date) }.distinctUntilChanged().collect { period ->
                if (!incomePeriodApplied) incomeSelection.updateDefault(period)
            }
        }
    }

    fun open() = selection.open()

    fun dismiss() {
        selection.dismiss()
        incomeSelection.dismiss()
    }

    fun applyIncome() {
        if (!incomeSelection.state.value.valid) return
        incomePeriodApplied = true
        incomeSelection.apply()
    }
}

/** Independent calendar draft for a screen; opening it never changes another screen's period. */
class FinancePeriodSelection(initial: Period) {
    private val mutableState = MutableStateFlow(
        FinancePeriodState(initial, Period.currentMonth(initial.start).start, initial.start, initial.end)
    )
    val state = mutableState.asStateFlow()

    fun open() = open(atEnd = false)

    fun open(atEnd: Boolean) = mutableState.update {
        val visible = if (atEnd) it.selected.end else it.selected.start
        it.copy(
            open = true, draftStart = it.selected.start, draftEnd = it.selected.end,
            visibleMonth = Period.currentMonth(visible).start, selectingEnd = false, editingField = null,
        )
    }

    internal fun updateDefault(period: Period) = mutableState.update { it.copy(selected = period) }
    fun dismiss() = mutableState.update { it.copy(open = false, editingField = null) }
    fun showMonth(month: LocalDate) = mutableState.update { it.copy(visibleMonth = month) }
    fun selectMonth() = mutableState.update {
        val month = Period.currentMonth(it.visibleMonth)
        it.copy(draftStart = month.start, draftEnd = month.end, selectingEnd = false)
    }
    fun selectDay(date: LocalDate) = mutableState.update {
        if (it.selectingEnd && it.draftStart != null && date >= it.draftStart) {
            it.copy(draftEnd = date, selectingEnd = false)
        } else it.copy(draftStart = date, draftEnd = null, selectingEnd = true)
    }

    /** First tap selects one full month. The second tap extends it in either direction. */
    fun selectRangeMonth(date: LocalDate) = mutableState.update {
        val month = Period.currentMonth(date)
        val start = it.draftStart
        if (it.selectingEnd && start != null && it.draftEnd != null) {
            it.copy(
                draftStart = minOf(start, month.start),
                draftEnd = maxOf(it.draftEnd, month.end),
                selectingEnd = false,
            )
        } else {
            it.copy(draftStart = month.start, draftEnd = month.end, selectingEnd = true)
        }
    }
    fun editField(field: PeriodField) = mutableState.update { it.copy(editingField = field) }
    fun closeField() = mutableState.update { it.copy(editingField = null) }
    fun setFieldDate(date: LocalDate) = mutableState.update {
        val month = Period.currentMonth(date).start
        when (it.editingField) {
            PeriodField.START -> it.copy(
                draftStart = date, visibleMonth = month, editingField = null, selectingEnd = it.draftEnd == null,
            )
            PeriodField.END -> it.copy(draftEnd = date, visibleMonth = month, editingField = null, selectingEnd = false)
            null -> it
        }
    }
    fun apply() {
        val current = state.value
        if (!current.valid) return
        mutableState.update { it.copy(selected = Period(requireNotNull(current.draftStart), requireNotNull(current.draftEnd)), open = false) }
    }
}
