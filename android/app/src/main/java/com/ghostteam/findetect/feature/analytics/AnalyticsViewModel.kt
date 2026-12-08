package com.ghostteam.findetect.feature.analytics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.domain.model.AnalyticsSummary
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.SessionState
import com.ghostteam.findetect.domain.model.TransactionFilter
import com.ghostteam.findetect.domain.repository.AuthRepository
import com.ghostteam.findetect.domain.repository.SettingsRepository
import com.ghostteam.findetect.domain.repository.TransactionRepository
import com.ghostteam.findetect.domain.usecase.ObserveAnalyticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

internal data class AnalyticsEnvironment(val today: LocalDate, val zone: TimeZone)

internal fun Clock.analyticsEnvironment(): AnalyticsEnvironment {
    val zone = TimeZone.currentSystemDefault()
    return AnalyticsEnvironment(now().toLocalDateTime(zone).date, zone)
}

data class AnalyticsRequest(val isIncome: Boolean, val period: Period, val today: LocalDate, val zone: TimeZone)

data class AnalyticsUiState(
    val request: AnalyticsRequest,
    val currency: AppCurrency? = null,
    val summary: AnalyticsSummary? = null,
    val loading: Boolean = true,
    val error: Boolean = false,
)

/** Each new request first drops the previous filter's data, including after a currency change. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun analyticsStates(
    request: AnalyticsRequest,
    settings: SettingsRepository,
    observeAnalytics: ObserveAnalyticsUseCase,
): Flow<AnalyticsUiState> = flow {
    emitAll(settings.currency.flatMapLatest { currency ->
        flow {
            emitAll(observeAnalytics(currency.name, request.isIncome, request.period.start, request.period.end, request.zone)
                .map { AnalyticsUiState(request, currency, it, loading = false) })
        }.onStart { emit(AnalyticsUiState(request, currency)) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(AnalyticsUiState(request, currency, loading = false, error = true))
            }
    })
}.onStart { emit(AnalyticsUiState(request)) }
    .catch { error ->
        if (error is CancellationException) throw error
        emit(AnalyticsUiState(request, loading = false, error = true))
    }

internal fun SavedStateHandle.readPeriod(startKey: String, endKey: String, fallback: Period): Period =
    runCatching {
        Period(LocalDate.parse(requireNotNull(get<String>(startKey))), LocalDate.parse(requireNotNull(get<String>(endKey))))
    }.getOrDefault(fallback)

internal data class TimelineState(
    val income: Boolean,
    val preset: AnalyticsPreset,
    val currency: AppCurrency? = null,
    val timeline: AnalyticsTimeline? = null,
    val error: Boolean = false,
)

private data class TimelineSelection(val income: Boolean, val scale: AnalyticsPreset, val drillYear: Int?)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val clock: Clock,
    settings: SettingsRepository,
    auth: AuthRepository,
    transactions: TransactionRepository,
    observeAnalytics: ObserveAnalyticsUseCase,
) : ViewModel() {
    private val environment = MutableStateFlow(clock.analyticsEnvironment())
    val monthDetail: Boolean = savedState["monthDetail"] ?: false
    private val month = savedState.readPeriod("start", "end", Period.currentMonth(environment.value.today))
    private val isIncome = savedState.getStateFlow("analyticsIncome", savedState.get<String>("type") == "income")
    private val reload = MutableStateFlow(0)
    private fun prefix(income: Boolean) = if (income) "income" else "expense"
    // One period for both types: switching between expenses and income keeps the chosen mode (week, month, ...).
    private val savedScale = savedState.getStateFlow("analyticsScale", AnalyticsPreset.MONTH.name)
    private fun presetOf(name: String): AnalyticsPreset = AnalyticsPreset.entries.firstOrNull { it.name == name }
        ?: AnalyticsPreset.MONTH

    val detail = combine(environment, reload) { env, _ ->
        AnalyticsRequest(true, month, env.today, env.zone)
    }.flatMapLatest { analyticsStates(it, settings, observeAnalytics) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
            AnalyticsUiState(AnalyticsRequest(true, month, environment.value.today, environment.value.zone)))

    /** The first day the daily charts may show; null until the profile carries a registration date. */
    private val registeredAt = auth.state.map { session ->
        when (session) {
            is SessionState.Active -> session.user.createdAt
            is SessionState.ReauthenticationRequired -> session.user?.createdAt
            else -> null
        }
    }.distinctUntilChanged()

    private val selection = isIncome.flatMapLatest { income ->
        savedScale.map { scale ->
            TimelineSelection(income, presetOf(scale), savedState.get<Int>(prefix(income) + "DrillYear"))
        }
    }

    private fun pendingTimeline(): TimelineState {
        val income = isIncome.value
        return TimelineState(income, presetOf(savedScale.value))
    }

    internal val overview = combine(environment, reload) { env, _ -> env }.flatMapLatest { env ->
        settings.currency.flatMapLatest { currency ->
            val end = env.today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(env.zone)
            val history = transactions.observeDetails(TransactionFilter(currency = currency.name, toExclusive = end))
                .map { records -> records.groupBy { it.category.isIncome } }
                .flowOn(Dispatchers.Default)
            // Mode changes reuse the current Room snapshot and replace the chart only once it is ready.
            combine(history, selection, registeredAt) { records, selected, registered ->
                Triple(records[selected.income].orEmpty(), selected, registered?.toLocalDateTime(env.zone)?.date)
            }
                .mapLatest { (records, selected, registered) ->
                    val timeline = withContext(Dispatchers.Default) {
                        AnalyticsTimeline(selected.scale, env.today, records, env.zone,
                            selected.drillYear == env.today.year, registered)
                    }
                    TimelineState(selected.income, selected.scale, currency, timeline)
                }
                .onStart { emit(pendingTimeline().copy(currency = currency)) }
        }.catch { error ->
            if (error is CancellationException) throw error
            emit(pendingTimeline().copy(error = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), pendingTimeline())

    fun selectType(income: Boolean) { savedState["analyticsIncome"] = income }

    internal fun selectPreset(scale: AnalyticsPreset, anchor: LocalDate? = null) {
        // The mode is shared, so the other type's saved position (made for the old mode) is dropped too.
        for (income in listOf(false, true)) {
            val key = prefix(income)
            val current = income == isIncome.value
            savedState[key + "DrillYear"] = if (current) anchor?.year else null
            savedState[key + "Anchor"] = if (current) anchor?.toString() else null
        }
        savedState["analyticsScale"] = scale.name
    }

    internal fun anchor(income: Boolean): LocalDate? =
        savedState.get<String>(prefix(income) + "Anchor")?.let(LocalDate::parse)

    internal fun rememberAnchor(income: Boolean, scale: AnalyticsPreset, date: LocalDate?) {
        if (isIncome.value == income && savedScale.value == scale.name) {
            savedState[prefix(income) + "Anchor"] = date?.toString()
        }
    }

    fun onResume() { environment.value = clock.analyticsEnvironment() }
    fun retry() { reload.update { it + 1 } }
}