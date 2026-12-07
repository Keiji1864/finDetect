package com.ghostteam.findetect.feature.register

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinBottomSheet
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.PrivacyPolicyLink
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import kotlinx.coroutines.flow.first

@Composable
internal fun RegistrationPrivacyLink(acknowledged: Boolean, enabled: Boolean, onOpen: () -> Unit) {
    val status = stringResource(
        if (acknowledged) R.string.registration_privacy_acknowledged
        else R.string.registration_privacy_pending,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FinDimens.buttonHeight)
            .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
            .semantics { stateDescription = status },
        horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = acknowledged, onCheckedChange = null, enabled = enabled)
        Text(
            text = stringResource(R.string.registration_privacy_title),
            style = FinTheme.typography.label.copy(textDecoration = TextDecoration.Underline),
            color = if (enabled) FinTheme.colors.navy else FinTheme.colors.muted,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RegistrationPrivacySheet(acknowledged: Boolean, onDismiss: () -> Unit, onAcknowledge: () -> Unit) {
    val scroll = rememberScrollState()
    var reachedEnd by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.value == scroll.maxValue }.first { it }
        reachedEnd = true
    }

    FinBottomSheet(onDismiss = onDismiss, fullScreen = true) {
        Text(
            text = stringResource(R.string.registration_privacy_title),
            modifier = Modifier.semantics { heading() },
            style = FinTheme.typography.sheetTitle,
            color = FinTheme.colors.navy,
        )
        Text(
            text = stringResource(R.string.registration_privacy_placeholder),
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
            style = FinTheme.typography.body,
            color = FinTheme.colors.navy,
        )
        PrivacyPolicyLink(R.string.registration_privacy_published_link)
        if (!acknowledged) {
            if (!reachedEnd) {
                Text(
                    text = stringResource(R.string.registration_privacy_scroll_hint),
                    style = FinTheme.typography.label,
                    color = FinTheme.colors.muted,
                )
            }
            FinButton(
                text = stringResource(R.string.registration_privacy_confirm),
                onClick = onAcknowledge,
                enabled = reachedEnd,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RegistrationPrivacySheetPreview() {
    FinDetectTheme {
        RegistrationPrivacySheet(acknowledged = false, onDismiss = {}, onAcknowledge = {})
    }
}
