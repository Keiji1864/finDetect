package com.ghostteam.findetect.feature.accounts

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinSnackbarHost
import kotlinx.coroutines.withTimeoutOrNull

/** Hosts the account editor and the undo action for account deletion. */
@Composable
fun AccountManagementContent(viewModel: AccountEditorViewModel, snackbarModifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val deletions by viewModel.deletions.collectAsStateWithLifecycle()
    val undoError by viewModel.undoError.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val deleted = stringResource(R.string.account_deleted)
    val undo = stringResource(R.string.account_undo)
    val undoFailed = stringResource(R.string.account_undo_failed)
    LaunchedEffect(deletions) {
        for (deletion in deletions) {
            val remaining = viewModel.remainingUndoMillis(deletion)
            if (remaining == 0L) continue
            val result = withTimeoutOrNull(remaining) {
                snackbar.showSnackbar(deleted, actionLabel = undo, duration = SnackbarDuration.Indefinite)
            }
            if (result == SnackbarResult.ActionPerformed) viewModel.undo(deletion)
        }
    }
    LaunchedEffect(undoError) {
        if (undoError) {
            snackbar.showSnackbar(undoFailed)
            viewModel.clearUndoError()
        }
    }
    FinSnackbarHost(snackbar, modifier = snackbarModifier)
    if (state.open) {
        AccountEditorSheet(state, viewModel::changeDraft, viewModel::changeActual,
            viewModel::requestDelete, viewModel::delete, viewModel::cancelDelete, viewModel::retry, viewModel::dismiss)
    }
}
