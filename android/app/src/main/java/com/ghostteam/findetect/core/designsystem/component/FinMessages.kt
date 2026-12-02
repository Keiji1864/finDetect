package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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

/** Белый диалог FinDetect с текстовыми действиями внизу. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinMessageDialog(
    onDismissRequest: () -> Unit,
    title: String? = null,
    actions: (@Composable () -> Unit)? = null,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissEnabled,
            dismissOnClickOutside = dismissEnabled,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 388.dp).fillMaxWidth().padding(horizontal = FinDimens.screenPadding)
                    .clip(FinTheme.shapes.r24)
                    .background(colors.white)
                    .verticalScroll(rememberScrollState())
                    .padding(FinSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(FinSpacing.l),
            ) {
                title?.let {
                    Text(it, Modifier.semantics { heading() }, style = type.heading, color = colors.navy)
                }
                CompositionLocalProvider(LocalContentColor provides colors.muted) {
                    ProvideTextStyle(type.label) { content() }
                }
                if (actions != null) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FinSpacing.s, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
                    ) {
                        actions()
                    }
                }
            }
        }
    }
}

/** Текстовое действие диалога или уведомления с областью нажатия из дизайн-системы. */
@Composable
internal fun FinMessageAction(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    color: Color = FinTheme.colors.navy,
) {
    Box(
        Modifier.heightIn(min = FinDimens.buttonHeight).clip(FinTheme.shapes.r8)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = FinSpacing.s, vertical = FinSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = FinTheme.typography.label, color = if (enabled) color else color.copy(alpha = 0.45f))
    }
}

/** Плашка сохраняет очередь SnackbarHostState и поддерживает свайп, если разрешено закрытие. */
@Composable
internal fun FinSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { message ->
        val content: @Composable () -> Unit = {
            val colors = FinTheme.colors
            FinSnackbarMessage(message.visuals.message) {
                message.visuals.actionLabel?.let { label ->
                    FinMessageAction(label, message::performAction, color = colors.yellow)
                }
                if (message.visuals.withDismissAction) {
                    FinMessageAction(stringResource(R.string.ui_close), message::dismiss, color = colors.white)
                }
            }
        }
        if (message.visuals.withDismissAction) {
            SwipeToDismissBox(
                state = rememberSwipeToDismissBoxState(),
                backgroundContent = {},
                modifier = Modifier.clipToBounds(),
                onDismiss = { message.dismiss() },
            ) { content() }
        } else {
            content()
        }
    }
}

@Composable
private fun FinSnackbarMessage(message: String, actions: @Composable RowScope.() -> Unit) {
    val colors = FinTheme.colors
    FinCard(background = colors.navy) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.s),
        ) {
            Text(message, Modifier.weight(1f), style = FinTheme.typography.label, color = colors.white)
            actions()
        }
    }
}

@Preview(showBackground = true, widthDp = 412)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinMessageDialogPreview() {
    FinDetectTheme {
        FinMessageDialog(
            onDismissRequest = {},
            title = stringResource(R.string.account_delete_title, "Резерв"),
            actions = {
                FinMessageAction(stringResource(R.string.account_delete_cancel), {})
                FinMessageAction(stringResource(R.string.account_delete_confirm), {}, color = FinTheme.colors.red)
            },
        ) {
            Text(stringResource(R.string.account_delete_history_hint))
        }
    }
}

@Preview(showBackground = true, widthDp = 364)
@Preview(showBackground = true, widthDp = 312, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinSnackbarMessagePreview() {
    FinDetectTheme {
        FinSnackbarMessage(stringResource(R.string.transaction_saved)) {
            FinMessageAction(stringResource(R.string.ui_close), {}, color = FinTheme.colors.yellow)
        }
    }
}
