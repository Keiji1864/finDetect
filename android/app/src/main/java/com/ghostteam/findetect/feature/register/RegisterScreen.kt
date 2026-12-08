
package com.ghostteam.findetect.feature.register

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.Composable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.BuildConfig
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinButtonStyle
import com.ghostteam.findetect.core.designsystem.component.FinTextField
import com.ghostteam.findetect.core.designsystem.component.FinPasswordField
import com.ghostteam.findetect.core.designsystem.component.FinSubScreen
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.AuthField
import com.ghostteam.findetect.domain.model.AuthFieldError
import com.ghostteam.findetect.domain.model.PasswordValidation
import com.ghostteam.findetect.feature.session.AuthFormValidation
import com.ghostteam.findetect.feature.session.AuthUiState
import com.ghostteam.findetect.feature.session.RegistrationForm
import com.ghostteam.findetect.feature.session.authFieldText
import com.ghostteam.findetect.feature.session.authFormMessage

@Composable
fun RegisterScreen(
    onBack: () -> Unit = {},
    onContinue: () -> Unit = {},
    form: RegistrationForm = RegistrationForm(),
    state: AuthUiState = AuthUiState(),
    onEdit: (AuthField, String) -> Unit = { _, _ -> },
    onOpenLogin: (String) -> Unit = {},
    onConsentChange: (Boolean) -> Unit = {},
) {
    val password = form.password
    val passwordError = state.fieldErrors[AuthField.PASSWORD]

    val passwordErrorText = if (passwordError == AuthFieldError.PASSWORD_LENGTH) {
        stringResource(
            if (password.length > AuthFormValidation.MAX_PASSWORD)
                R.string.ui_register_password_too_long
            else R.string.ui_register_password_error,
        )
    } else authFieldText(AuthField.PASSWORD, passwordError)

    val working = state.working
    val editable = !working && !state.accountCreated
    val feedback = authFormMessage(state)
    val focus = LocalFocusManager.current
    val canSubmit = form.personalDataConsentGranted && !state.submissionBlocked

    val submit: () -> Unit = {
        if (canSubmit) {
            focus.clearFocus()
            onContinue()
        }
    }

    BackHandler(enabled = working) {}

    FinSubScreen(
        title = stringResource(R.string.ui_register_title),
        onBack = { if (!working) onBack() },
        bottom = {
            if (!state.accountCreated) {
                if (BuildConfig.USE_MOCK_API) RegistrationTermsNotice(enabled = editable)

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    RegistrationConsent(
                        checked = form.personalDataConsentGranted,
                        onCheckedChange = onConsentChange,
                        enabled = editable,
                    )
                    FinButton(
                        text = stringResource(
                            if (BuildConfig.USE_MOCK_API)
                                R.string.ui_register_submit
                            else R.string.registration_send,
                        ),
                        onClick = submit,
                        loading = working,
                        enabled = canSubmit,
                    )
                }
            }

            if (state.offerLogin) FinButton(
                stringResource(R.string.auth_go_to_login),
                { onOpenLogin(form.email.trim()) },
                enabled = !working,
                style = FinButtonStyle.Secondary,
            )
        },
    ) {
        FinTextField(
            label = stringResource(R.string.ui_register_name_label),
            value = form.name,
            onValueChange = { onEdit(AuthField.NAME, it) },
            enabled = editable,
            placeholder = stringResource(R.string.ui_register_name_placeholder),
            errorText = authFieldText(AuthField.NAME, state.fieldErrors[AuthField.NAME]),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )

        FinTextField(
            label = stringResource(R.string.ui_login_email_label),
            value = form.email,
            onValueChange = { onEdit(AuthField.EMAIL, it) },
            enabled = editable,
            placeholder = stringResource(R.string.ui_login_email_placeholder),
            errorText = authFieldText(AuthField.EMAIL, state.fieldErrors[AuthField.EMAIL]),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
        )

        FinPasswordField(
            label = stringResource(R.string.ui_login_password_label),
            value = password,
            onValueChange = { onEdit(AuthField.PASSWORD, it) },
            enabled = editable,
            placeholder = stringResource(R.string.ui_login_password_placeholder),
            errorText = passwordErrorText,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next,
            ),
        )

        // Подложка требований к паролю
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = FinTheme.colors.cream,
                    shape = RoundedCornerShape(12.dp),
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
        ) {
            PasswordRule(
                stringResource(R.string.registration_password_min),
                password.length >= AuthFormValidation.MIN_PASSWORD,
            )

            PasswordRule(
                stringResource(R.string.registration_password_letter),
                PasswordValidation.hasLetter(password),
            )

            PasswordRule(
                stringResource(R.string.registration_password_digit),
                PasswordValidation.hasDigit(password),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
            FinPasswordField(
                label = stringResource(R.string.ui_register_repeat_label),
                value = form.confirmation,
                onValueChange = { onEdit(AuthField.CONFIRMATION, it) },
                enabled = editable,
                placeholder = stringResource(R.string.ui_login_password_placeholder),
                errorText = authFieldText(
                    AuthField.CONFIRMATION,
                    state.fieldErrors[AuthField.CONFIRMATION],
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )

            if (form.confirmation.isNotEmpty()) {
                PasswordRule(
                    stringResource(R.string.registration_password_match),
                    password == form.confirmation,
                )
            }
        }

        if (feedback != null) {
            Text(
                feedback,
                style = FinTheme.typography.caption,
                color = FinTheme.colors.red,
            )
        }
    }
}

@Composable
private fun PasswordRule(label: String, satisfied: Boolean) {
    val colors = FinTheme.colors

    val status = stringResource(
        if (satisfied)
            R.string.registration_rule_met
        else
            R.string.registration_rule_pending,
    )

    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {
            stateDescription = status
        },
        horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (satisfied) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colors.green,
            )
        } else {
            Box(
                Modifier.size(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(12.dp)
                        .border(FinDimens.borderWidth, colors.muted, CircleShape)
                )
            }
        }

        Text(
            label,
            style = FinTheme.typography.caption,
            color = if (satisfied) colors.green else colors.muted,
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RegisterScreenPreview() {
    FinDetectTheme {
        RegisterScreen(form = RegistrationForm(password = "FinDetect"))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Preview(showBackground = true, widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RegisterRecoveryPreview() {
    FinDetectTheme {
        RegisterScreen(
            form = RegistrationForm(),
            state = AuthUiState(accountCreated = true),
        )
    }
}
