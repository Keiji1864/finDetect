package com.ghostteam.findetect.feature.forecast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostteam.findetect.core.time.LocalDayObserver
import com.ghostteam.findetect.data.repository.LocalForecastRepository
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.ForecastPlan
import com.ghostteam.findetect.domain.model.LocalDay
import com.ghostteam.findetect.domain.model.SpendingForecast
import com.ghostteam.findetect.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ForecastState(
    val result: SpendingForecast? = null,
    val failed: Boolean = false,
    val tips: Boolean = true,
    val day: LocalDay? = null,
    val refreshing: Boolean = false,
) {
    internal fun resultFor(day: LocalDay, currency: AppCurrency?): SpendingForecast? =
        result?.takeIf { this.day == day && it.currency == currency }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ForecastViewModel @Inject constructor(
    settings: SettingsRepository, days: LocalDayObserver, private val repository: LocalForecastRepository,
) : ViewModel() {
    private val reload = MutableStateFlow(0L)
    private val completedReload = MutableStateFlow(-1L)
    private val mutableState = MutableStateFlow(ForecastState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val display = settings.settings.map { it.currency to it.forecastTipsEnabled }.distinctUntilChanged()
            val day = days.observe()
            reload.collectLatest { request ->
                combine(display, day) { options, localDay -> options to localDay }
                    .flatMapLatest { (options, localDay) ->
                        val (currency, tips) = options
                        repository.observe(currency, localDay)
                            .map { ForecastState(it, tips = tips, day = localDay) }
                            .onStart {
                                mutableState.update { previous ->
                                    previous.copy(
                                        result = previous.resultFor(localDay, currency),
                                        failed = false,
                                        tips = tips,
                                        day = localDay,
                                    )
                                }
                            }
                    }
                    .catch { emit(ForecastState(failed = true)) }
                    .collect { forecast ->
                        if (request == reload.value) {
                            mutableState.update { forecast.copy(refreshing = it.refreshing) }
                            completedReload.value = request
                        }
                    }
            }
        }
    }

    // A confirmed edit can finish when navigating back to the home card.
    suspend fun save(forecast: SpendingForecast, plan: ForecastPlan) = viewModelScope.async {
        repository.save(forecast, plan)
        val request = requestReload()
        completedReload.first { it >= request }
        Unit
    }.await()

    fun refresh() {
        if (state.value.refreshing) return
        mutableState.update { it.copy(refreshing = true) }
        val request = requestReload()
        viewModelScope.launch {
            try {
                delay(MINIMUM_REFRESH_INDICATOR_MILLIS)
                completedReload.first { it >= request }
            } finally {
                mutableState.update { it.copy(refreshing = false) }
            }
        }
    }

    fun retry() { requestReload() }

    private fun requestReload() = reload.updateAndGet { it + 1 }

    private companion object {
        const val MINIMUM_REFRESH_INDICATOR_MILLIS = 700L
    }
}
