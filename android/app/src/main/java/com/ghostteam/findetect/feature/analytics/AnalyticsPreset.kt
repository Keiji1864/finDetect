package com.ghostteam.findetect.feature.analytics

import androidx.annotation.StringRes
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.model.TransactionDetails
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

internal enum class AnalyticsPreset(@get:StringRes val label: Int, val unit: DateTimeUnit.DateBased) {
    WEEK(R.string.analytics_preset_week, DateTimeUnit.DAY),
    MONTH(R.string.analytics_preset_month, DateTimeUnit.DAY),
    YEAR(R.string.analytics_preset_year, DateTimeUnit.MONTH),
    YEARS(R.string.analytics_preset_years, DateTimeUnit.YEAR);

    /** Day-by-day charts with a fixed window that scrolls from the registration day up to today. */
    val isDaily: Boolean get() = this == WEEK || this == MONTH

    /** Charts with a fixed window that scrolls from the registration day (month) up to today: the daily modes and the 12 months. */
    val hasFixedWindow: Boolean get() = isDaily || this == YEAR

    fun bucketStart(date: LocalDate): LocalDate = when (this) {
        WEEK, MONTH -> date
        YEAR -> LocalDate(date.year, date.monthNumber, 1)
        YEARS -> LocalDate(date.year, 1, 1)
    }
}

/** Sparse totals for a scrollable time axis. Missing dates occupy space without allocating rows. */
internal class AnalyticsTimeline(
    val preset: AnalyticsPreset,
    val today: LocalDate,
    records: List<TransactionDetails>,
    zone: TimeZone,
    showFullCurrentYear: Boolean,
    registration: LocalDate? = null,
) {
    private val amounts = mutableMapOf<LocalDate, MutableMap<Category, BigDecimal>>()
    private var previousYearToDate = BigDecimal.ZERO
    // Fixed number of slots in the viewport: 7 days for the week, 30 for the month, 12 months for the year.
    private val windowSlots = when (preset) {
        AnalyticsPreset.WEEK -> 7
        AnalyticsPreset.MONTH -> 30
        AnalyticsPreset.YEAR -> 12
        else -> 0
    }
    // A fixed viewport is anchored by its left edge, so it may end with empty (future) slots after today.
    private val newest = when {
        preset.hasFixedWindow -> preset.bucketStart(today.plus(windowSlots - 1, preset.unit))
        else -> preset.bucketStart(today)
    }

    init {
        val priorCutoff = today.minus(1, DateTimeUnit.YEAR)
        for (record in records) {
            val date = record.transaction.transactionDate.toLocalDateTime(zone).date
            val bucket = amounts.getOrPut(preset.bucketStart(date)) { mutableMapOf() }
            val amount = record.transaction.amount
            bucket[record.category] = (bucket[record.category] ?: BigDecimal.ZERO) + amount
            if (preset == AnalyticsPreset.YEARS && date.year == priorCutoff.year && date <= priorCutoff) {
                previousYearToDate += amount
            }
        }
    }

    // Fixed-window charts reach back to the registration day/month (or an earlier record) and never before it.
    private val first = if (preset.hasFixedWindow) {
        listOfNotNull(registration, amounts.keys.minOrNull()).minOrNull()?.coerceAtMost(today) ?: today
    } else amounts.keys.minOrNull() ?: newest
    private val historySize = indexOf(first) + 1
    private val size = maxOf(historySize, windowSize(0))

    // The oldest window starts at the registration day/month; shorter history leaves the rest of the window empty.
    val lastReportIndex = when {
        preset.hasFixedWindow -> size - windowSize(0)
        else -> size - 1
    }

    /** Where the chart opens: the window ending today. Other presets open on the newest interval. */
    val defaultIndex: Int = if (preset.hasFixedWindow) minOf(windowSlots - 1, lastReportIndex) else 0

    /** Only fixed-window charts show slots after today; they stay empty and cannot be selected. */
    fun isFuture(index: Int): Boolean = preset.hasFixedWindow && date(index) > today

    fun reportSize(index: Int): Int = minOf(windowSize(index), size - index)

    fun chartSize(): Int = size

    fun indexOf(date: LocalDate): Int = when (preset) {
        AnalyticsPreset.WEEK, AnalyticsPreset.MONTH -> date.daysUntil(newest)
        AnalyticsPreset.YEAR -> (newest.year - date.year) * 12 + newest.monthNumber - date.monthNumber
        AnalyticsPreset.YEARS -> newest.year - date.year
    }.coerceAtLeast(0)

    fun date(index: Int): LocalDate = newest.minus(index, preset.unit)

    fun windowSize(index: Int): Int = when (preset) {
        AnalyticsPreset.WEEK, AnalyticsPreset.MONTH, AnalyticsPreset.YEAR -> windowSlots
        AnalyticsPreset.YEARS -> historySize.coerceIn(1, 5)
    }

    fun period(index: Int): Period {
        val start = date(index)
        val end = start.plus(1, preset.unit).minus(1, DateTimeUnit.DAY)
        return Period(start, minOf(end, today).coerceAtLeast(start))
    }

    fun windowStart(index: Int, count: Int): LocalDate = date(index + count - 1)

    fun yearChange(index: Int): BigDecimal? {
        val current = amountsAt(index)
        val previous = if (date(index).year == today.year) previousYearToDate else amountsAt(index + 1).values.sumOf { it }
        if (current.isEmpty() || previous.signum() == 0) return null
        return (current.values.sumOf { it } - previous).movePointRight(2).divide(previous, 1, RoundingMode.HALF_UP)
    }

    fun amountsAt(index: Int): Map<Category, BigDecimal> = amounts[date(index)].orEmpty()
}