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
    SIX_MONTHS(R.string.analytics_preset_six_months, DateTimeUnit.WEEK),
    YEAR(R.string.analytics_preset_year, DateTimeUnit.MONTH),
    YEARS(R.string.analytics_preset_years, DateTimeUnit.YEAR);

    val hasRollingReport: Boolean get() = this == SIX_MONTHS || this == YEAR

    fun bucketStart(date: LocalDate): LocalDate = when (this) {
        WEEK, MONTH -> date
        SIX_MONTHS -> date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY)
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
) {
    private val amounts = mutableMapOf<LocalDate, MutableMap<Category, BigDecimal>>()
    private val weekDays = mutableMapOf<LocalDate, MutableMap<Category, BigDecimal>>()
    private var previousYearToDate = BigDecimal.ZERO
    private val newest = if (preset == AnalyticsPreset.YEAR && showFullCurrentYear) LocalDate(today.year, 12, 1)
        else preset.bucketStart(today)

    init {
        val priorCutoff = today.minus(1, DateTimeUnit.YEAR)
        for (record in records) {
            val date = record.transaction.transactionDate.toLocalDateTime(zone).date
            val bucket = amounts.getOrPut(preset.bucketStart(date)) { mutableMapOf() }
            val amount = record.transaction.amount
            bucket[record.category] = (bucket[record.category] ?: BigDecimal.ZERO) + amount
            if (preset == AnalyticsPreset.SIX_MONTHS) {
                val day = weekDays.getOrPut(date) { mutableMapOf() }
                day[record.category] = (day[record.category] ?: BigDecimal.ZERO) + amount
            }
            if (preset == AnalyticsPreset.YEARS && date.year == priorCutoff.year && date <= priorCutoff) {
                previousYearToDate += amount
            }
        }
    }

    private val first = amounts.keys.minOrNull() ?: newest
    private val historySize = indexOf(first) + 1
    private val size = maxOf(historySize, windowSize(0))

    // Keep at least one earlier reporting window available when the recorded history is short.
    val lastReportIndex = if (preset.hasRollingReport) maxOf(historySize - 1, windowSize(0)) else size - 1

    fun reportSize(index: Int): Int =
        if (preset.hasRollingReport) windowSize(index) else minOf(windowSize(index), size - index)

    // Fill the viewport to the left of the oldest anchor so it can still reach the right edge.
    fun chartSize(visibleSlots: Int): Int =
        if (preset.hasRollingReport) lastReportIndex + visibleSlots else size

    fun indexOf(date: LocalDate): Int = when (preset) {
        AnalyticsPreset.WEEK, AnalyticsPreset.MONTH -> date.daysUntil(newest)
        AnalyticsPreset.SIX_MONTHS -> preset.bucketStart(date).daysUntil(newest) / 7
        AnalyticsPreset.YEAR -> (newest.year - date.year) * 12 + newest.monthNumber - date.monthNumber
        AnalyticsPreset.YEARS -> newest.year - date.year
    }.coerceAtLeast(0)

    fun date(index: Int): LocalDate = newest.minus(index, preset.unit)

    fun windowSize(index: Int): Int = when (preset) {
        AnalyticsPreset.WEEK -> 7
        AnalyticsPreset.MONTH -> {
            val exclusiveEnd = date(index).plus(1, DateTimeUnit.DAY)
            exclusiveEnd.minus(1, DateTimeUnit.MONTH).daysUntil(exclusiveEnd)
        }
        AnalyticsPreset.SIX_MONTHS -> indexOf(halfYearStart(index)) - index + 1
        AnalyticsPreset.YEAR -> 12
        AnalyticsPreset.YEARS -> historySize.coerceIn(1, 5)
    }

    fun period(index: Int): Period {
        val start = date(index)
        val end = start.plus(1, preset.unit).minus(1, DateTimeUnit.DAY)
        return Period(start, minOf(end, today).coerceAtLeast(start))
    }

    private fun halfYearStart(index: Int) =
        period(index).end.plus(1, DateTimeUnit.DAY).minus(6, DateTimeUnit.MONTH)

    fun windowStart(index: Int, count: Int): LocalDate =
        if (preset == AnalyticsPreset.SIX_MONTHS) halfYearStart(index) else date(index + count - 1)

    fun windowAmounts(position: Int, start: LocalDate): Map<Category, BigDecimal> {
        val monday = date(position)
        if (preset != AnalyticsPreset.SIX_MONTHS || start <= monday) return amountsAt(position)
        val amounts = mutableMapOf<Category, BigDecimal>()
        for (offset in 0..6) {
            val date = monday.plus(offset, DateTimeUnit.DAY)
            if (date >= start) weekDays[date]?.forEach { (category, amount) ->
                amounts[category] = (amounts[category] ?: BigDecimal.ZERO) + amount
            }
        }
        return amounts
    }

    fun yearChange(index: Int): BigDecimal? {
        val current = amountsAt(index)
        val previous = if (date(index).year == today.year) previousYearToDate else amountsAt(index + 1).values.sumOf { it }
        if (current.isEmpty() || previous.signum() == 0) return null
        return (current.values.sumOf { it } - previous).movePointRight(2).divide(previous, 1, RoundingMode.HALF_UP)
    }

    fun amountsAt(index: Int): Map<Category, BigDecimal> = amounts[date(index)].orEmpty()
}
