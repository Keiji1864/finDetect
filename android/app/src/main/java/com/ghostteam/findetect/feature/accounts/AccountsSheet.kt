package com.ghostteam.findetect.feature.accounts

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.*
import com.ghostteam.findetect.core.designsystem.component.*
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.AccountCreationError
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.CreateAccountInput

/** Controlled creation sheet with a currency page and a separate icon dialog. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AccountSheet(
    state: AccountsUiState,
    onChange: (CreateAccountInput) -> Unit,
    onOpenPicker: (AccountPicker) -> Unit,
    onClosePicker: () -> Unit,
    onCurrency: (AppCurrency) -> Unit,
    onIcon: (String) -> Unit,
    onConfirmIcon: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val saving by rememberUpdatedState(state.isSaving)
    val choosingCurrency = state.picker == AccountPicker.CURRENCY
    key(choosingCurrency) {
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !saving },
        )
        FinBottomSheet(
            sheetState = sheetState,
            onDismiss = { if (state.picker != null) onClosePicker() else onDismiss() },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
            ) {
                if (choosingCurrency) {
                    AccountCurrencyPicker(state.draft.currency, onCurrency, onClosePicker, enabled = !state.isSaving)
                } else {
                    val draft = state.draft
                    Text(stringResource(R.string.ui_acc_new_title), style = FinTheme.typography.sheetTitle, color = FinTheme.colors.navy)
                    Row(horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                        FinTextField(
                            label = stringResource(R.string.ui_acc_name_label),
                            value = draft.name,
                            onValueChange = { onChange(draft.copy(name = it)) },
                            modifier = Modifier.weight(1f),
                            enabled = !state.isSaving,
                            errorText = if (draft.name.isNotEmpty() && state.validationError == AccountCreationError.INVALID_NAME)
                                stringResource(R.string.accounts_name_error) else null,
                        )
                        Box(
                            Modifier.height(FinDimens.fieldMinHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = { onOpenPicker(AccountPicker.ICON) },
                                enabled = !state.isSaving,
                            ) {
                                Icon(
                                    painterResource(financeIcon(draft.iconId).drawableResource),
                                    contentDescription = stringResource(R.string.ui_acc_icon_label),
                                    tint = if (state.isSaving) FinTheme.colors.muted else FinTheme.colors.navy,
                                    modifier = Modifier.size(FinDimens.iconSize),
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                        FinTextField(
                            label = stringResource(R.string.ui_acc_balance_label),
                            value = draft.initialBalanceText,
                            onValueChange = { onChange(draft.copy(initialBalanceText = it)) },
                            modifier = Modifier.weight(1f),
                            enabled = !state.isSaving,
                            placeholder = stringResource(R.string.ui_zero),
                            showPlaceholderWhenFocused = false,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            errorText = if (state.validationError == AccountCreationError.INVALID_BALANCE)
                                stringResource(R.string.accounts_balance_error) else null,
                        )
                        FinSelectField(
                            label = stringResource(R.string.ui_acc_currency_label),
                            value = draft.currency,
                            onClick = { if (!state.isSaving) onOpenPicker(AccountPicker.CURRENCY) },
                            modifier = Modifier.width(104.dp),
                        )
                    }
                    FinSwitchPanel(
                        title = stringResource(R.string.ui_acc_forecast),
                        checked = draft.includeInForecast,
                        onCheckedChange = { onChange(draft.copy(includeInForecast = it)) },
                        enabled = !state.isSaving,
                        toggleOnRowClick = true,
                    )
                    if (state.saveError != null) {
                        Text(stringResource(R.string.accounts_save_error), color = FinTheme.colors.red, style = FinTheme.typography.caption)
                    }
                    FinButton(
                        stringResource(R.string.ui_save),
                        onSave,
                        enabled = state.validationError == null && !state.isSaving,
                        loading = state.isSaving,
                    )
                }
            }
        }
    }
    if (state.picker == AccountPicker.ICON) {
        FinMessageDialog(onDismissRequest = onClosePicker, dismissEnabled = !state.isSaving) {
            FinFinanceIconPicker(
                title = stringResource(R.string.accounts_icon_title),
                selected = state.pendingIcon,
                onSelect = { onIcon(it.key) },
                onConfirm = onConfirmIcon,
                onClose = onClosePicker,
                enabled = !state.isSaving,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AccountSheetPreview() {
    FinDetectTheme { AccountSheet(AccountsUiState(formOpen = true), {}, {}, {}, {}, {}, {}, {}, {}) }
}
