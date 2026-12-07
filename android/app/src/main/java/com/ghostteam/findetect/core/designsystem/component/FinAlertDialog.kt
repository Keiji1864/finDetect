package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme

private val AlertShape = RoundedCornerShape(28.dp)

/** Диалог подтверждения из Figma (AlertDialog, 364 dp) с необязательным пояснением и двумя действиями. */
@Composable
internal fun FinAlertDialog(
    title: String,
    text: String? = null,
    dismissText: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    enabled: Boolean = true,
    confirmColor: Color = FinTheme.colors.red,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = enabled,
            dismissOnClickOutside = enabled,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = FinSpacing.xl).widthIn(max = 364.dp)
                    .clip(AlertShape).background(colors.paper)
                    .verticalScroll(rememberScrollState())
                    .padding(FinSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(FinSpacing.l),
            ) {
                Text(title, Modifier.semantics { heading() }, style = type.heading, color = colors.navy)
                if (text != null) Text(text, style = type.body, color = colors.navy)
                FlowRow(
                    Modifier.fillMaxWidth().padding(top = FinSpacing.s),
                    maxItemsInEachRow = if (FinTheme.largeTextLayout) 1 else Int.MAX_VALUE,
                    horizontalArrangement = Arrangement.spacedBy(FinSpacing.s, Alignment.End),
                ) {
                    AlertAction(dismissText, onDismiss, enabled, colors.navy)
                    AlertAction(confirmText, onConfirm, enabled, confirmColor)
                }
            }
        }
    }
}

@Composable
private fun AlertAction(text: String, onClick: () -> Unit, enabled: Boolean, color: Color) {
    Box(
        Modifier.heightIn(min = FinDimens.buttonHeight).clip(FinTheme.shapes.r8)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = FinSpacing.m, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = FinTheme.typography.label, color = if (enabled) color else color.copy(alpha = 0.45f))
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 400)
@Preview(showBackground = true, widthDp = 360, heightDp = 400, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinAlertDialogPreview() {
    FinDetectTheme {
        FinAlertDialog(
            title = stringResource(R.string.session_logout_title),
            dismissText = stringResource(R.string.session_stay),
            confirmText = stringResource(R.string.ui_sign_out),
            onDismiss = {},
            onConfirm = {},
        )
    }
}
