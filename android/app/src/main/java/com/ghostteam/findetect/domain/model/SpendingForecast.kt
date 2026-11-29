package com.ghostteam.findetect.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.pow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

internal const val FORECAST_HISTORY_DAYS = 28

data class ForecastPlan(
    val savings: BigDecimal? = null,
    val payments: BigDecimal? = null,
    val manualDaily: BigDecimal? = null,
)

enum class ForecastStatus { NO_DATE, DATE_PASSED, NO_ACCOUNTS, READY }

data class ForecastExpense(val date: LocalDate, val categoryId: String, val names: CategoryNames, val amount: BigDecimal)
data class CategorySpendingPeriod(val start: LocalDate, val endInclusive: LocalDate, val total: BigDecimal)

data class CategoryGrowth(
    val names: CategoryNames,
    val previous: CategorySpendingPeriod,
    val recent: CategorySpendingPeriod,
) {
    val increase: BigDecimal get() = recent.total - previous.total
}
data class SpendingForecast(
    val currency: AppCurrency,
    val today: LocalDate,
    val income: LocalDate?,
    val balance: BigDecimal,
    val accounts: Int,
    val knownDays: Int,
    val status: ForecastStatus,
    val plan: ForecastPlan,
    val spentToday: BigDecimal,
    val usualDaily: BigDecimal? = null,
    val dailyLimit: BigDecimal? = null,
    val recommended: BigDecimal? = null,
    val projectedBalance: BigDecimal? = null,
    val growth: CategoryGrowth? = null,
) {
    val daysUntilIncome get() = income?.let { it.toEpochDays() - today.toEpochDays() }
    val leftToday get() = recommended?.let(::leftForToday)
    val available get() = balance - (plan.payments ?: BigDecimal.ZERO) - (plan.savings ?: BigDecimal.ZERO)

    /** Includes the remaining part of today and the full days before the next income. */
    internal fun futureSpending(dailyAmount: BigDecimal): BigDecimal {
        val futureDays = requireNotNull(daysUntilIncome) - 1
        return leftForToday(dailyAmount) + dailyAmount * futureDays.toBigDecimal()
    }

    private fun leftForToday(dailyAmount: BigDecimal) = (dailyAmount - spentToday).max(BigDecimal.ZERO)
}

fun calculateForecast(
    currency: AppCurrency, today: LocalDate, schedule: IncomeSchedule?, balance: BigDecimal, accounts: Int,
    expenses: List<ForecastExpense>, zeroDays: List<LocalDate>, plan: ForecastPlan,
    spentToday: BigDecimal, spentFromSelectedToday: BigDecimal,
): SpendingForecast {
    val daily = zeroDays.associateWith { BigDecimal.ZERO }.toMutableMap()
    for (expense in expenses) daily.merge(expense.date, expense.amount, BigDecimal::add)
    val income = schedule?.nextAfter(today)
    val status = when {
        schedule == null -> ForecastStatus.NO_DATE
        income == null -> ForecastStatus.DATE_PASSED
        accounts == 0 -> ForecastStatus.NO_ACCOUNTS
        else -> ForecastStatus.READY
    }
    val historyStart = today.minus(FORECAST_HISTORY_DAYS, DateTimeUnit.DAY)
    val coveredDays = daily.keys.count { it >= historyStart && it < today }
    val growth = if (coveredDays == FORECAST_HISTORY_DAYS) largestGrowth(expenses, historyStart, today) else null
    val base = SpendingForecast(currency, today, income, balance, accounts, daily.size, status, plan, spentToday, growth = growth)
    if (status != ForecastStatus.READY) return base
    val days = requireNotNull(base.daysUntilIncome).toBigDecimal()
    val laterDays = days - BigDecimal.ONE
    // The current balance already includes today's purchases on the selected accounts.
    val startFunds = base.available + spentFromSelectedToday
    val evenShare = startFunds.divide(days, 2, RoundingMode.DOWN)
    val affordable = when {
        base.available.signum() <= 0 -> BigDecimal.ZERO
        laterDays.signum() > 0 -> evenShare.min(base.available.divide(laterDays, 2, RoundingMode.DOWN))
        else -> evenShare
    }.max(BigDecimal.ZERO).dailyAmount(currency)
    val usual = if (daily.size >= 3) usualDaily(daily, today).dailyAmount(currency) else null
    val recommended = (usual ?: plan.manualDaily)?.min(affordable)
    val projected = recommended?.let {
        balance - (plan.payments ?: BigDecimal.ZERO) - base.futureSpending(it)
    }
    return base.copy(usualDaily = usual, recommended = recommended, projectedBalance = projected,
        dailyLimit = affordable.takeIf { plan.savings != null })
}

private fun BigDecimal.dailyAmount(currency: AppCurrency): BigDecimal =
    setScale(if (currency == AppCurrency.RUB && this >= BigDecimal.ONE) 0 else 2, RoundingMode.DOWN)

private fun usualDaily(daily: Map<LocalDate, BigDecimal>, today: LocalDate): BigDecimal {
    val sorted = daily.entries.sortedWith(compareBy<Map.Entry<LocalDate, BigDecimal>> { it.value }.thenBy { it.key })
    val trimmed = sorted.take(sorted.size - sorted.size / 10)
    var totalWeight = BigDecimal.ZERO
    var weighted = BigDecimal.ZERO
    for ((date, amount) in trimmed) {
        val age = today.toEpochDays() - date.toEpochDays()
        val weight = BigDecimal.valueOf(0.5.pow(age / 7.0))
        totalWeight += weight
        weighted += amount * weight
    }
    return weighted.divide(totalWeight, 8, RoundingMode.DOWN)
}

private fun largestGrowth(expenses: List<ForecastExpense>, start: LocalDate, today: LocalDate): CategoryGrowth? {
    val midpoint = today.minus(FORECAST_HISTORY_DAYS / 2, DateTimeUnit.DAY)
    val previousEnd = midpoint.minus(1, DateTimeUnit.DAY)
    val recentEnd = today.minus(1, DateTimeUnit.DAY)
    return expenses.asSequence()
        .filter { it.date >= start && it.date < today }
        .groupBy { it.categoryId }.values.asSequence()
        .map { category ->
            val (recent, previous) = category.partition { it.date >= midpoint }
            CategoryGrowth(
                names = category.first().names,
                previous = CategorySpendingPeriod(start, previousEnd, previous.sumOf { it.amount }),
                recent = CategorySpendingPeriod(midpoint, recentEnd, recent.sumOf { it.amount }),
            )
        }
        .filter { it.increase.signum() > 0 }
        .maxWithOrNull(compareBy<CategoryGrowth> { it.increase }.thenBy { it.recent.total })
}
