package com.ghostteam.findetect.feature.accounts

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.BalanceSummary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.*
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.navigation.Destination
import com.ghostteam.findetect.core.util.formatMoney
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.domain.model.Account
import com.ghostteam.findetect.domain.model.AccountBalance
import com.ghostteam.findetect.feature.prototype.MainScreenPreview
import com.ghostteam.findetect.feature.prototype.PrototypeScreen
import java.math.BigDecimal
import kotlinx.datetime.Instant

@Composable
fun AccountsRoute(
    onOpenAnalytics: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: AccountsViewModel = hiltViewModel(),
    editor: AccountEditorViewModel = hiltViewModel(),
    creationRequestId: String? = null,
    onCreationRequestHandled: (String) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editorState by editor.state.collectAsStateWithLifecycle()
    val currencySwitch by editor.currencySwitch.collectAsStateWithLifecycle()
    val creationAvailable = state.currencyReady && !state.isSaving && !state.switchingCurrency &&
        !editorState.open && currencySwitch == null
    LaunchedEffect(creationRequestId, state.creationRequestId, state.formOpen, creationAvailable) {
        val requestId = creationRequestId ?: return@LaunchedEffect
        if (state.formOpen || state.creationRequestId == requestId) {
            onCreationRequestHandled(requestId)
        } else if (creationAvailable) {
            viewModel.beginCreation(requestId)
        }
    }
    Box(Modifier.fillMaxSize()) {
        AccountsScreen(state, viewModel::openForm, viewModel::retryRead, viewModel::retryCurrencySwitch, onOpenAnalytics, onOpenSettings,
            onFilterCurrency = viewModel::filterByCurrency,
            onEditAccount = { editor.open(it) }, onAdjustBalance = { editor.open(it) },
            accountActionsEnabled = !state.formOpen && !state.switchingCurrency && !editorState.open && currencySwitch == null)
        AccountManagementContent(editor, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    if (state.formOpen) {
        AccountSheet(state, viewModel::changeDraft, viewModel::openPicker, viewModel::closePicker,
            viewModel::selectCurrency, viewModel::selectIcon, viewModel::confirmIcon, viewModel::save, viewModel::closeForm)
    }
}

@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onCreate: () -> Unit,
    onRetry: () -> Unit = {},
    onRetryCurrency: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onEditAccount: (String) -> Unit = {},
    onAdjustBalance: (String) -> Unit = {},
    accountActionsEnabled: Boolean = true,
    onFilterCurrency: (AppCurrency) -> Unit = {},
) {
    val primaryAccounts = state.summary?.accounts.orEmpty()
    val empty = !state.loading && !state.readError && state.summary != null &&
        primaryAccounts.isEmpty() && state.otherAccounts.isEmpty()
    val canCreate = state.currencyReady && !state.switchingCurrency
    PrototypeScreen(
        R.string.ui_accounts,
        onAnalytics = onOpenAnalytics,
        onSettings = onOpenSettings,
        action = { FinButton(stringResource(R.string.ui_add_account), onCreate, enabled = canCreate && accountActionsEnabled) },
    ) {
        item(key = "balance") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_total_balance), modifier = Modifier.weight(1f),
                        style = FinTheme.typography.caption, color = FinTheme.colors.muted)
                    CurrencyFilterChip(state.currency, onFilterCurrency)
                }
                if (state.summary != null || (!state.loading && !state.readError)) {
                    Text(formatMoney(state.summary?.total ?: BigDecimal.ZERO, state.currency.name, LocalConfiguration.current.locales[0]),
                        style = FinTheme.typography.balance, color = FinTheme.colors.navy)
                }
            }
        }
        if (state.loading) {
            item(key = "loading") { Text(stringResource(R.string.finance_loading), color = FinTheme.colors.muted) }
        }
        if (state.readError) {
            item(key = "error") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.accounts_read_error), color = FinTheme.colors.red)
                    FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
                }
            }
        }
        if (state.pendingCurrency != null && !state.switchingCurrency) {
            item(key = "switch_error") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.accounts_currency_error), color = FinTheme.colors.red)
                    FinButton(stringResource(R.string.finance_retry), onRetryCurrency, style = FinButtonStyle.Secondary)
                }
            }
        }
        if (empty) {
            item(key = "empty") { AccountsEmptyState() }
        } else if (!state.loading && !state.readError && primaryAccounts.isEmpty() && state.otherAccounts.isNotEmpty()) {
            item(key = "empty-currency") {
                Text(
                    stringResource(R.string.accounts_empty),
                    modifier = Modifier.animateItem(),
                    style = FinTheme.typography.label,
                    color = FinTheme.colors.muted,
                )
            }
        }
        accountRows(primaryAccounts, true, accountActionsEnabled, onEditAccount, onAdjustBalance)
        if (state.otherAccounts.isNotEmpty()) {
            item(key = "other-currencies") {
                Text(
                    stringResource(R.string.accounts_other_currencies),
                    modifier = Modifier.animateItem().padding(top = FinSpacing.xs),
                    style = FinTheme.typography.label,
                    color = FinTheme.colors.muted,
                )
            }
            accountRows(state.otherAccounts, false, accountActionsEnabled, onEditAccount, onAdjustBalance)
        }
    }
}

private fun LazyListScope.accountRows(
    accounts: List<AccountBalance>,
    primaryCurrency: Boolean,
    enabled: Boolean,
    onEdit: (String) -> Unit,
    onBalance: (String) -> Unit,
) {
    items(accounts, key = { it.account.id }) { balance ->
        val id = balance.account.id
        AccountRow(
            balance,
            onEdit = { onEdit(id) },
            onBalance = { onBalance(id) },
            enabled = enabled,
            modifier = Modifier.animateItem(),
            primaryCurrency = primaryCurrency,
        )
    }
}

@Composable
private fun CurrencyFilterChip(selected: AppCurrency, onSelect: (AppCurrency) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val colors = FinTheme.colors
    val shape = FinTheme.shapes.chip
    Box {
        Row(
            modifier = Modifier.heightIn(min = 30.dp).clip(shape)
                .background(colors.white)
                .border(FinDimens.borderWidth, colors.navy, shape)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ui_acc_currency_label)) { expanded = true }
                .padding(horizontal = FinSpacing.m, vertical = FinSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(selected.name, style = FinTheme.typography.captionMedium, color = colors.navy)
            Icon(
                painterResource(R.drawable.ic_back),
                contentDescription = null,
                tint = colors.navy,
                modifier = Modifier.size(14.dp).rotate(-90f),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(140.dp),
            shape = FinTheme.shapes.r16,
            containerColor = colors.white,
            tonalElevation = 0.dp,
            shadowElevation = FinSpacing.s,
        ) {
            AppCurrency.entries.forEach { currency ->
                val active = currency == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.accounts_currency_filter_option, currency.name, currency.symbol),
                            style = if (active) FinTheme.typography.sectionTitle else FinTheme.typography.body,
                            color = colors.navy,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(currency)
                    },
                    contentPadding = PaddingValues(horizontal = FinSpacing.m),
                    modifier = Modifier.padding(horizontal = FinSpacing.xs)
                        .clip(FinTheme.shapes.r12)
                        .background(if (active) colors.cream else Color.Transparent)
                        .semantics { this.selected = active },
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 840)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MixedCurrencyAccountsPreview() {
    val date = Instant.parse("2026-11-14T12:00:00Z")
    val zero = BigDecimal.ZERO
    val primary = AccountBalance(Account("preview-eur", "Основной", "wallet", "EUR", BigDecimal("10055"), date), zero, zero, zero)
    val other = AccountBalance(Account("preview-rub", "Наличные", "cash", "RUB", BigDecimal("32000"), date), zero, zero, zero)
    MainScreenPreview(Destination.Accounts.route) {
        AccountsScreen(
            AccountsUiState(AppCurrency.EUR, currencyReady = true, loading = false,
                summary = BalanceSummary("EUR", listOf(primary)), otherAccounts = listOf(other)),
            onCreate = {},
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AccountsPreview() {
    MainScreenPreview(Destination.Accounts.route) {
        AccountsScreen(
            AccountsUiState(loading = false, currencyReady = true, summary = BalanceSummary(AppCurrency.RUB.name, emptyList())),
            onCreate = {},
        )
    }
}
