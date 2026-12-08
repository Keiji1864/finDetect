package com.ghostteam.findetect.feature.register

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import com.ghostteam.findetect.BuildConfig
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.rememberOpenDocumentLink
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

@Composable
internal fun RegistrationPrivacyLink(enabled: Boolean) {
    TextButton(
        onClick = rememberOpenDocumentLink(BuildConfig.PRIVACY_POLICY_URL),
        enabled = enabled,
        contentPadding = PaddingValues(vertical = FinSpacing.s),
    ) {
        Text(
            text = stringResource(R.string.registration_privacy_link, stringResource(R.string.privacy_policy)),
            style = FinTheme.typography.label.copy(textDecoration = TextDecoration.Underline),
            color = if (enabled) FinTheme.colors.navy else FinTheme.colors.muted,
        )
    }
}

@Composable
internal fun RegistrationConsent(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean) {
    val label = stringResource(R.string.registration_consent_link)
    val description = stringResource(R.string.registration_consent_text, label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = description },
        )
        RegistrationDocumentText(
            text = R.string.registration_consent_text,
            label = label,
            url = BuildConfig.PERSONAL_DATA_CONSENT_URL,
            enabled = enabled,
        )
    }
}

@Composable
internal fun RegistrationTermsNotice(enabled: Boolean) {
    RegistrationDocumentText(
        text = R.string.registration_terms_text,
        label = stringResource(R.string.registration_terms_link),
        url = BuildConfig.TERMS_OF_SERVICE_URL,
        enabled = enabled,
    )
}

@Composable
private fun RegistrationDocumentText(@StringRes text: Int, label: String, url: String, enabled: Boolean) {
    val openDocument = rememberOpenDocumentLink(url)
    val colors = FinTheme.colors
    val displayText = if (enabled) {
        AnnotatedString.fromHtml(
            htmlString = stringResource(text, "<a href=\"document\">$label</a>"),
            linkStyles = TextLinkStyles(style = SpanStyle(color = colors.navy, textDecoration = TextDecoration.Underline)),
            linkInteractionListener = LinkInteractionListener { openDocument() },
        )
    } else {
        AnnotatedString(stringResource(text, label))
    }
    Text(
        text = displayText,
        style = FinTheme.typography.label,
        color = if (enabled) colors.navy else colors.muted,
    )
}
