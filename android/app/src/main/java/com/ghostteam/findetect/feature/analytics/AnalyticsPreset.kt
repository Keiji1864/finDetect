package com.ghostteam.findetect.feature.analytics

import androidx.annotation.StringRes
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.util.Period
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

internal enum class AnalyticsPreset(@get:StringRes val label: Int) {
    WEEK(R.string.analytics_preset_week),
    MONTH(R.string.analytics_preset_month),
    SIX_MONTHS(R.string.analytics_preset_six_months),
    YEAR(R.string.analytics_preset_year);

    fun period(today: LocalDate): Period = when (this) {
        WEEK -> {
            val monday = today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY)
            Period(monday, monday.plus(6, DateTimeUnit.DAY))
        }
        MONTH -> Period.currentMonth(today)
        SIX_MONTHS -> Period.lastSixCalendarMonths(today)
        YEAR -> Period(LocalDate(today.year, 1, 1), LocalDate(today.year, 12, 31))
    }
}

internal val AnalyticsRequest.preset: AnalyticsPreset?
    get() = AnalyticsPreset.entries.firstOrNull { it.period(today) == period }
