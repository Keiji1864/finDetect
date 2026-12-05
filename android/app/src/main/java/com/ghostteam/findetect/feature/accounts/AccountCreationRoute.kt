package com.ghostteam.findetect.feature.accounts

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinMessageAction
import com.ghostteam.findetect.core.designsystem.component.FinMessageDialog

/** Reuses account creation from another form and reports the locally saved account's ID. */
@Composable
fun AccountCreationRoute(
    requestId: String,
    onCreated: (String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: AccountsViewModel = hiltViewModel(key = "transaction-account-creation"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activeRequest = state.creationRequestId == requestId
    val createdAccountId = state.createdAccountId
    LaunchedEffect(requestId, state.currencyReady) { viewModel.beginCreation(requestId) }
    LaunchedEffect(activeRequest, createdAccountId) {
        if (activeRequest && createdAccountId != null) onCreated(createdAccountId)
    }
    if (activeRequest && state.formOpen) {
        AccountSheet(state, viewModel::changeDraft, viewModel::openPicker, viewModel::closePicker,
            viewModel::selectCurrency, viewModel::selectIcon, viewModel::confirmIcon, viewModel::save,
            onDismiss = { if (!state.isSaving) { viewModel.closeForm(); onDismiss() } })
    } else if (!state.currencyReady && !activeRequest) {
        FinMessageDialog(
            onDismissRequest = onDismiss,
            actions = {
                FinMessageAction(stringResource(R.string.ui_close), onDismiss)
                FinMessageAction(stringResource(R.string.finance_retry), viewModel::retryRead)
            },
        ) { Text(stringResource(if (state.readError) R.string.accounts_read_error else R.string.finance_loading)) }
    }
}
