package com.ghostteam.findetect.feature.register

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinButtonStyle
import com.ghostteam.findetect.core.designsystem.component.FinEmailCodeInput
import com.ghostteam.findetect.core.designsystem.component.FinSubScreen
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.AuthFailure
import com.ghostteam.findetect.domain.model.EMAIL_CODE_LENGTH
import com.ghostteam.findetect.feature.session.AuthUiState
import com.ghostteam.findetect.feature.session.RegistrationChallenge
import com.ghostteam.findetect.feature.session.authFieldText
import com.ghostteam.findetect.feature.session.authFormMessage
import kotlinx.coroutines.delay

@Composable
internal fun ConfirmEmailScreen(
    email: String,
    challenge: RegistrationChallenge,
    state: AuthUiState,
    onBack: () -> Unit = {},
    onCodeChange: (String) -> Unit = {},
    onResend: () -> Unit = {},
    onConfirm: () -> Unit = {},
    onOpenLogin: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val resendSeconds by produceState(challenge.resendSeconds, challenge.resendAllowedAt) {
        value = challenge.resendSeconds
        while (value > 0) {
            delay(1_000)
            value = challenge.resendSeconds
        }
    }
    val canConfirm = !state.submissionBlocked && challenge.code.length == EMAIL_CODE_LENGTH
    val submit = {
        if (canConfirm) {
            focus.clearFocus()
            onConfirm()
        }
    }
    val goBack = {
        if (!state.working) {
            focus.clearFocus()
            onBack()
        }
    }
    BackHandler(onBack = goBack)

    FinSubScreen(
        title = stringResource(R.string.registration_confirm_title),
        onBack = goBack,
        bottom = {
            if (!state.accountCreated) {
                FinButton(
                    text = stringResource(R.string.ui_register_submit),
                    onClick = submit,
                    enabled = canConfirm,
                    loading = state.working && !state.sendingCode,
                )
            }
            if (state.offerLogin) {
                FinButton(stringResource(R.string.auth_go_to_login), onOpenLogin,
                    enabled = !state.working, style = FinButtonStyle.Secondary)
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = FinSpacing.xl, bottom = FinSpacing.m),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(72.dp).background(FinTheme.colors.cream, FinTheme.shapes.r16),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_envelope), contentDescription = null,
                    modifier = Modifier.size(40.dp), tint = FinTheme.colors.navy)
            }
            Text(stringResource(R.string.registration_sent), modifier = Modifier.padding(top = FinSpacing.l),
                style = FinTheme.typography.body, color = FinTheme.colors.navy, textAlign = TextAlign.Center)
            Text(email, modifier = Modifier.padding(top = FinSpacing.xs),
                style = FinTheme.typography.subheading, color = FinTheme.colors.navy, textAlign = TextAlign.Center)
            TextButton(onClick = goBack, enabled = !state.working && !state.accountCreated) {
                Text(stringResource(R.string.registration_edit_email),
                    style = FinTheme.typography.label.copy(textDecoration = TextDecoration.Underline),
                    color = if (state.working || state.accountCreated) FinTheme.colors.muted else FinTheme.colors.navy)
            }
        }

        if (!state.accountCreated) {
            val label = stringResource(R.string.registration_code)
            val codeError = state.error == AuthFailure.REGISTRATION_CODE_INVALID
            Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                Text(label, style = FinTheme.typography.sectionTitle, color = FinTheme.colors.navy)
                FinEmailCodeInput(code = challenge.code, label = label, onCodeChange = onCodeChange, onDone = submit,
                    enabled = !state.working, isError = codeError, cellAspectRatio = 1f)
                if (codeError) {
                    Text(stringResource(R.string.registration_invalid),
                        style = FinTheme.typography.caption, color = FinTheme.colors.red)
                }
                Text(stringResource(R.string.registration_code_validity),
                    style = FinTheme.typography.caption, color = FinTheme.colors.muted)
            }
            RegistrationTermsNotice(enabled = !state.working)
            FinButton(
                text = if (resendSeconds > 0) stringResource(R.string.registration_resend_wait, resendSeconds)
                    else stringResource(R.string.registration_resend),
                onClick = { focus.clearFocus(); onResend() },
                enabled = !state.submissionBlocked && resendSeconds == 0,
                loading = state.working && state.sendingCode,
                style = FinButtonStyle.Secondary,
            )
        }
        if (state.error != AuthFailure.REGISTRATION_CODE_INVALID) {
            val message = state.fieldErrors.entries.firstOrNull()?.let { authFieldText(it.key, it.value) }
                ?: authFormMessage(state)
            if (message != null) {
                Text(message, style = FinTheme.typography.caption, color = FinTheme.colors.red)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ConfirmEmailPreview() {
    FinDetectTheme {
        ConfirmEmailScreen("anna@example.com", RegistrationChallenge("preview", 0, "482061"), AuthUiState())
    }
}
