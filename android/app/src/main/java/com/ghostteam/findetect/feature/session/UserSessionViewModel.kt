package com.ghostteam.findetect.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostteam.findetect.domain.model.*
import com.ghostteam.findetect.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which sign-out dialog is open: the plain confirmation, or the warning that unsent changes will be lost. */
enum class LogoutPrompt { CONFIRM, UNSYNCED }

data class UserSessionUiState(val working: Boolean = false, val logoutPrompt: LogoutPrompt? = null, val error: Boolean = false)

/** Actions from an obsolete navigation owner cannot act on a later login. */
@HiltViewModel
class UserSessionViewModel @Inject constructor(private val auth: AuthRepository, private val owner: SessionIdentity,
                                               private val scope: com.ghostteam.findetect.data.session.UserDataScope) : ViewModel() {
    private val mutableState = MutableStateFlow(UserSessionUiState())
    internal val syncNotice = scope.syncNotice
    internal fun acknowledgeSyncRecovery() = scope.acknowledgeSyncRecovery()
    val state = mutableState.asStateFlow()
    private fun current() = (auth.state.value as? SessionState.Active)?.identity == owner

    private val pendingAchievements = MutableStateFlow<List<AchievementCode>>(emptyList())
    internal val achievementBanners = pendingAchievements.asStateFlow()

    init {
        viewModelScope.launch {
            val seen = scope.initialAchievements.toMutableSet()
            combine(scope.achievements.observeEarned(), scope.settings.settings) { earned, settings ->
                earned to settings.gameElementsEnabled
            }.retryWhen { _, _ ->
                if (!current()) return@retryWhen false
                delay(5_000)
                true
            }.collect { (earned, enabled) ->
                val new = earned.filter { seen.add(it.code) && !it.isLegacy }.map { it.code }
                pendingAchievements.value = if (enabled) pendingAchievements.value + new else emptyList()
            }
        }
    }

    internal fun dismissAchievement(code: AchievementCode) {
        if (pendingAchievements.value.firstOrNull() == code) {
            pendingAchievements.value = pendingAchievements.value.drop(1)
        }
    }

    fun advance(step: OnboardingStep, onSaved: () -> Unit) = run {
        auth.advanceOnboarding(step)
        if (current()) onSaved()
    }
    fun reauthenticate() = run { auth.requireReauthentication() }
    /** Opens exactly one dialog: the warning if some data is still unsynced, the plain confirmation otherwise. */
    fun requestLogout() = run {
        val prompt = if (auth.hasUnsyncedChanges()) LogoutPrompt.UNSYNCED else LogoutPrompt.CONFIRM
        if (current()) mutableState.value = UserSessionUiState(logoutPrompt = prompt)
    }
    fun logout(confirmed: Boolean = false) = run {
        val result = auth.logout(confirmed)
        // Only reachable if something new became unsynced while the plain dialog was open.
        if (current()) mutableState.value = UserSessionUiState(
            logoutPrompt = if (result == LogoutResult.NEEDS_CONFIRMATION) LogoutPrompt.UNSYNCED else null)
    }
    fun dismissLogout() { mutableState.value = UserSessionUiState() }

    private fun run(action: suspend () -> Unit) {
        if (!current() || state.value.working) return
        mutableState.value = UserSessionUiState(working = true)
        viewModelScope.launch {
            try { if (current()) action(); if (current()) mutableState.value = mutableState.value.copy(working = false) }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { if (current()) mutableState.value = UserSessionUiState(error = true) }
        }
    }
}
