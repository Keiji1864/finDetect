package com.ghostteam.findetect.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import android.os.SystemClock
import com.ghostteam.findetect.BuildConfig
import com.ghostteam.findetect.domain.model.*
import com.ghostteam.findetect.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val working: Boolean = false,
    val error: AuthFailure? = null,
    val fieldErrors: Map<AuthField, AuthFieldError> = emptyMap(),
    val retrySeconds: Int = 0,
    val accountCreated: Boolean = false,
    val registrationMayExist: Boolean = false,
    val sendingCode: Boolean = false,
) {
    val submissionBlocked: Boolean get() = working || retrySeconds > 0 || accountCreated
    val offerLogin: Boolean get() = accountCreated || registrationMayExist
}

data class RegistrationForm(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val personalDataConsentGranted: Boolean = false,
) {
    fun errors() = AuthFormValidation.registration(name, email, password, confirmation)
}

data class RegistrationChallenge(
    val requestId: String,
    val resendAllowedAt: Long,
    val code: String = "",
    val showScreen: Boolean = true,
) {
    val resendSeconds: Int get() = secondsUntil(resendAllowedAt)
}

@HiltViewModel
class AuthViewModel @Inject constructor(private val auth: AuthRepository, private val savedState: SavedStateHandle) : ViewModel() {
    private val mutableState = MutableStateFlow(AuthUiState(accountCreated = savedState.get<Boolean>(ACCOUNT_CREATED) == true))
    val state = mutableState.asStateFlow()
    private var cooldown: Job? = null

    fun login(email: String, password: String) = submit(AuthFormValidation.login(email, password), registration = false) {
        auth.login(email.trim(), password)
    }

    private val form = MutableStateFlow(RegistrationForm(
        name = savedState.get<String>(REGISTRATION_NAME).orEmpty(),
        email = savedState.get<String>(REGISTRATION_EMAIL).orEmpty(),
    ))
    val registrationForm = form.asStateFlow()

    private val pending = MutableStateFlow<RegistrationChallenge?>(null)
    val registrationChallenge = pending.asStateFlow()

    fun setRegistrationConsent(granted: Boolean) {
        if (state.value.working || state.value.accountCreated) return
        form.update { it.copy(personalDataConsentGranted = granted) }
    }

    fun editRegistration(field: AuthField, value: String) {
        if (state.value.working || state.value.accountCreated) return
        when (field) {
            AuthField.NAME -> savedState[REGISTRATION_NAME] = value
            AuthField.EMAIL -> savedState[REGISTRATION_EMAIL] = value
            else -> Unit
        }
        form.update {
            when (field) {
                AuthField.NAME -> it.copy(name = value)
                AuthField.EMAIL -> it.copy(email = value)
                AuthField.PASSWORD -> it.copy(password = value)
                AuthField.CONFIRMATION -> it.copy(confirmation = value)
            }
        }
        fieldChanged(field)
    }

    fun continueRegistration() {
        val draft = form.value
        if (!draft.personalDataConsentGranted) return
        when {
            BuildConfig.USE_MOCK_API -> register(draft, requestId = "", code = "")
            pending.value == null -> requestRegistrationCode()
            canSubmit(draft.errors()) -> pending.update { it?.copy(showScreen = true) }
        }
    }

    fun requestRegistrationCode() {
        val draft = form.value
        if (!draft.personalDataConsentGranted) return
        val challenge = pending.value
        if (challenge != null && challenge.resendSeconds > 0) return
        submit(draft.errors(), registration = false, sendingCode = true) {
            val id = auth.requestRegistrationCode(draft.email.trim())
            pending.value = RegistrationChallenge(id, deadlineAfter(RESEND_DELAY_SECONDS))
        }
    }

    fun editRegistrationCode(value: String) {
        if (state.value.working || state.value.accountCreated) return
        val code = value.filter { it in '0'..'9' }.take(EMAIL_CODE_LENGTH)
        pending.update { it?.copy(code = code) }
        mutableState.update {
            if (it.error == AuthFailure.REGISTRATION_CODE_INVALID) it.copy(error = null) else it
        }
    }

    fun confirmRegistration() {
        val draft = form.value
        if (!draft.personalDataConsentGranted) return
        val challenge = pending.value ?: return
        if (challenge.code.length == EMAIL_CODE_LENGTH) {
            register(draft, challenge.requestId, challenge.code)
        }
    }

    fun leaveRegistrationCode() {
        if (state.value.working) return
        if (state.value.error == AuthFailure.EMAIL_TAKEN) pending.value = null
        else pending.update { it?.copy(showScreen = false) }
        if (state.value.fieldErrors.isEmpty() && !state.value.offerLogin) resetFeedback()
    }

    private fun register(draft: RegistrationForm, requestId: String, code: String) =
        submit(draft.errors(), registration = true) {
            auth.register(draft.name.trim(), draft.email.trim(), draft.password, requestId, code)
        }

    fun fieldChanged(field: AuthField) {
        if (state.value.working || state.value.accountCreated) return
        if (field == AuthField.EMAIL) pending.value = null
        val cleared = if (field == AuthField.PASSWORD) setOf(field, AuthField.CONFIRMATION) else setOf(field)
        mutableState.update {
            it.copy(fieldErrors = it.fieldErrors - cleared,
                error = it.error.takeIf { failure -> failure == AuthFailure.RATE_LIMITED && it.retrySeconds > 0 },
                registrationMayExist = it.registrationMayExist && field != AuthField.EMAIL)
        }
    }

    fun resetFeedback() {
        if (state.value.working || state.value.accountCreated) return
        mutableState.update {
            it.copy(fieldErrors = emptyMap(), registrationMayExist = false,
                error = it.error.takeIf { failure -> failure == AuthFailure.RATE_LIMITED && it.retrySeconds > 0 })
        }
    }

    private fun canSubmit(errors: Map<AuthField, AuthFieldError>): Boolean {
        if (state.value.submissionBlocked) return false
        if (errors.isEmpty()) return true
        mutableState.update { it.copy(error = AuthFailure.VALIDATION, fieldErrors = errors) }
        return false
    }

    private fun submit(
        errors: Map<AuthField, AuthFieldError>,
        registration: Boolean,
        sendingCode: Boolean = false,
        action: suspend () -> Unit,
    ) {
        if (!canSubmit(errors)) return
        mutableState.value = AuthUiState(working = true, sendingCode = sendingCode)
        viewModelScope.launch {
            try { action(); mutableState.value = AuthUiState() }
            catch (error: CancellationException) { throw error }
            catch (error: AuthException) {
                if (registration && error.accountCreated) savedState[ACCOUNT_CREATED] = true
                val fields = error.fieldErrors
                mutableState.value = AuthUiState(error = error.reason, fieldErrors = fields,
                    accountCreated = registration && error.accountCreated,
                    registrationMayExist = registration && error.reason in setOf(AuthFailure.NETWORK, AuthFailure.TIMEOUT,
                        AuthFailure.BAD_RESPONSE, AuthFailure.UNAVAILABLE))
                if (error.reason == AuthFailure.RATE_LIMITED) {
                    val retry = error.retryAfterSeconds
                    if (sendingCode && pending.value != null && retry != null && retry > 0) {
                        pending.update { it?.copy(resendAllowedAt = deadlineAfter(retry)) }
                        mutableState.update { it.copy(error = null) }
                    } else startCooldown(retry)
                }
            } catch (_: Exception) {
                mutableState.value = AuthUiState(error = AuthFailure.UNAVAILABLE, registrationMayExist = registration)
            } finally { mutableState.update { it.copy(working = false, sendingCode = false) } }
        }
    }

    private fun startCooldown(seconds: Long?) {
        cooldown?.cancel()
        if (seconds == null || seconds <= 0) return
        val deadline = deadlineAfter(seconds)
        mutableState.update { it.copy(retrySeconds = secondsUntil(deadline)) }
        cooldown = viewModelScope.launch {
            while (state.value.retrySeconds > 0) {
                delay(1_000)
                val left = secondsUntil(deadline)
                mutableState.update { it.copy(retrySeconds = left,
                    error = if (left == 0 && it.error == AuthFailure.RATE_LIMITED) null else it.error) }
            }
        }
    }

    private companion object {
        const val ACCOUNT_CREATED = "auth_confirmed_registration"
        const val REGISTRATION_NAME = "registration_name"
        const val REGISTRATION_EMAIL = "registration_email"
        const val RESEND_DELAY_SECONDS = 60L
    }
}

private fun deadlineAfter(seconds: Long): Long =
    SystemClock.elapsedRealtime() + seconds.coerceAtMost(Int.MAX_VALUE.toLong()) * 1_000

private fun secondsUntil(deadline: Long): Int =
    ((deadline - SystemClock.elapsedRealtime() + 999) / 1_000).coerceAtLeast(0).toInt()
