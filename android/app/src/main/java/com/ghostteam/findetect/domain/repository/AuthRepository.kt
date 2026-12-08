package com.ghostteam.findetect.domain.repository

import com.ghostteam.findetect.domain.model.LogoutResult
import com.ghostteam.findetect.domain.model.OnboardingStep
import com.ghostteam.findetect.domain.model.SessionState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val state: StateFlow<SessionState>
    suspend fun restore()
    suspend fun login(email: String, password: String)
    suspend fun requestRegistrationCode(email: String): String
    suspend fun register(name: String, email: String, password: String, requestId: String, code: String)
    suspend fun advanceOnboarding(step: OnboardingStep)
    suspend fun logout(discardPendingChanges: Boolean = false): LogoutResult
    /** Tries to send local changes to the server first; true if some of them are still unsent. */
    suspend fun hasUnsyncedChanges(): Boolean
    suspend fun requireReauthentication()
    suspend fun refreshUser()
}