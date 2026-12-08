
package com.ghostteam.findetect.feature.register

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.BuildConfig
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.rememberOpenDocumentLink
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import androidx.compose.material3.CheckboxDefaults

@Composable
internal fun RegistrationConsent(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
) {
    val consentLabel = stringResource(R.string.registration_consent_link)
    val privacyLabel = stringResource(R.string.registration_privacy_consent_link)

    val description = stringResource(
        R.string.registration_consent_text,
        consentLabel,
        privacyLabel,
    )

    val openConsent = rememberOpenDocumentLink(
        BuildConfig.PERSONAL_DATA_CONSENT_URL,
    )

    val openPrivacy = rememberOpenDocumentLink(
        BuildConfig.PRIVACY_POLICY_URL,
    )

    val colors = FinTheme.colors

    Row(verticalAlignment = Alignment.Top) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .semantics {
                    contentDescription = description
                },
            colors = CheckboxDefaults.colors(
                checkedColor = FinTheme.colors.yellow,
                checkmarkColor = FinTheme.colors.navy,
                uncheckedColor = FinTheme.colors.muted,
                disabledCheckedColor = FinTheme.colors.yellow,
            ),
        )

        val displayText = if (enabled) {
            AnnotatedString.fromHtml(
                htmlString = stringResource(
                    R.string.registration_consent_text,
                    "<a href=\"consent\">$consentLabel</a>",
                    "<a href=\"privacy\">$privacyLabel</a>",
                ),
                linkStyles = TextLinkStyles(
                    style = SpanStyle(
                        color = colors.navy,
                        textDecoration = TextDecoration.Underline,
                    ),
                ),
                linkInteractionListener = LinkInteractionListener { link ->
                    if (link is LinkAnnotation.Url) {
                        when (link.url) {
                            "consent" -> openConsent()
                            "privacy" -> openPrivacy()
                        }
                    }
                },
            )
        } else {
            AnnotatedString(description)
        }

        Text(
            text = displayText,
            style = FinTheme.typography.label,
            color = if (enabled) colors.navy else colors.muted,
            modifier = Modifier.weight(1f),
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
private fun RegistrationDocumentText(
    @StringRes text: Int,
    label: String,
    url: String,
    enabled: Boolean,
) {
    val openDocument = rememberOpenDocumentLink(url)
    val colors = FinTheme.colors

    val displayText = if (enabled) {
        AnnotatedString.fromHtml(
            htmlString = stringResource(
                text,
                "<a href=\"document\">$label</a>",
            ),
            linkStyles = TextLinkStyles(
                style = SpanStyle(
                    color = colors.navy,
                    textDecoration = TextDecoration.Underline,
                ),
            ),
            linkInteractionListener = LinkInteractionListener {
                openDocument()
            },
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
