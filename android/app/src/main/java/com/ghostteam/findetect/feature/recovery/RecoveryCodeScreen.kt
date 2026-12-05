package com.ghostteam.findetect.feature.recovery

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinEmailCodeInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.ghostteam.findetect.core.designsystem.component.FinScreenHint
import com.ghostteam.findetect.core.designsystem.component.FinSubScreen
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.PasswordFailure
import com.ghostteam.findetect.domain.model.PasswordField

/** Code entry is explicit: neither typing the sixth digit nor reaching a deadline sends a request. */
@Composable
fun RecoveryCodeScreen(
    state: RecoveryUiState = RecoveryUiState(step = RecoveryStep.CODE, codeSeconds = 600, resendSeconds = 60),
    onBack: () -> Unit = {},
    onEdit: (PasswordField, String) -> Unit = { _, _ -> },
    onResend: () -> Unit = {},
    onContinue: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val editable = !state.working && !state.newCodeRequired
    val submit: () -> Unit = { if (!state.verifyBlocked) { focus.clearFocus(); onContinue() } }
    val codeError = state.fieldErrors.containsKey(PasswordField.CODE) || state.error == PasswordFailure.RESET_CODE_INVALID
    LaunchedEffect(Unit) { if (editable) focusRequester.requestFocus() }

    FinSubScreen(title = stringResource(R.string.ui_recovery_code_title),
        onBack = { if (!state.working) onBack() },
        bottom = {
            FinButton(text = if (state.verifyRetrySeconds > 0) stringResource(R.string.recovery_verify_wait, state.verifyRetrySeconds)
            else stringResource(R.string.ui_onboarding_continue), onClick = submit, enabled = !state.verifyBlocked,
                loading = state.working && state.operation == RecoveryOperation.VERIFY)
        }) {
        FinScreenHint(stringResource(R.string.ui_recovery_code_hint))
        Text(state.email, modifier = Modifier.fillMaxWidth(), style = FinTheme.typography.label.copy(fontWeight = FontWeight.Normal),
            color = FinTheme.colors.navy, textAlign = TextAlign.Center)
        FinEmailCodeInput(
            code = state.code,
            label = stringResource(R.string.registration_code),
            isError = codeError,
            enabled = editable,
            modifier = Modifier.padding(top = 4.dp).focusRequester(focusRequester),
            onCodeChange = { onEdit(PasswordField.CODE, it) },
            onDone = submit,
        )
        if (state.fieldErrors.containsKey(PasswordField.CODE)) {
            Text(stringResource(R.string.ui_recovery_code_error), style = FinTheme.typography.caption, color = FinTheme.colors.red)
        }
        if (!state.newCodeRequired) {
            Text(stringResource(R.string.recovery_code_remaining, state.codeSeconds / 60, state.codeSeconds % 60),
                style = FinTheme.typography.caption, color = FinTheme.colors.muted)
        }
        state.debugHint?.let { Text(it, style = FinTheme.typography.caption, color = FinTheme.colors.muted) }
        RecoveryFeedback(state)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui_recovery_code_no_code),
                style = FinTheme.typography.label.copy(fontWeight = FontWeight.Normal), color = FinTheme.colors.muted)
            Text(if (state.resendSeconds > 0) stringResource(R.string.recovery_resend_wait, state.resendSeconds)
            else stringResource(R.string.ui_recovery_code_resend),
                modifier = Modifier.clip(FinTheme.shapes.r8)
                    .clickable(enabled = !state.requestBlocked, role = Role.Button) { focus.clearFocus(); onResend() },
                style = FinTheme.typography.label.copy(fontWeight = FontWeight.Bold),
                color = if (state.requestBlocked) FinTheme.colors.muted else FinTheme.colors.navy)
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecoveryCodeScreenPreview() { FinDetectTheme { RecoveryCodeScreen() } }

@Preview(showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Preview(showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecoveryCodeExpiredPreview() {
    FinDetectTheme { RecoveryCodeScreen(RecoveryUiState(step = RecoveryStep.CODE, newCodeRequired = true,
        error = PasswordFailure.RESET_CODE_EXPIRED)) }
}
