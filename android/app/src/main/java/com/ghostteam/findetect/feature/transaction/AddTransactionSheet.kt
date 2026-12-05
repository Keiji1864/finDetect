package com.ghostteam.findetect.feature.transaction

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.drawableResource
import com.ghostteam.findetect.core.designsystem.financeIcon
import com.ghostteam.findetect.core.designsystem.component.*
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.currencySymbol
import com.ghostteam.findetect.core.util.formatMoney
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.model.Account
import com.ghostteam.findetect.domain.model.AppCurrency
import com.ghostteam.findetect.domain.model.TransactionCreationError
import com.ghostteam.findetect.feature.accounts.AccountCreationRoute
import com.ghostteam.findetect.core.util.formatDate
import kotlinx.datetime.LocalDate

@Composable
fun AddTransactionRoute(
    sessionId: String,
    mode: AddTransactionMode,
    onDismiss: () -> Unit,
    viewModel: AddTransactionViewModel = hiltViewModel(key = "add-transaction"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(sessionId) { viewModel.startSession(sessionId, mode) }
    DisposableEffect(viewModel) { onDispose { viewModel.stopObserving() } }
    LaunchedEffect(state.sessionId, state.saved, state.promptCurrency) {
        if (state.sessionId == sessionId && state.saved && state.promptCurrency == null) onDismiss()
    }
    if (state.sessionId != sessionId) return
    val createRequest = state.createAccountRequest
    when {
        createRequest != null -> AccountCreationRoute(createRequest, viewModel::accountCreated, viewModel::cancelAccountCreation)
        state.saved && state.promptCurrency != null -> {
            TransactionCurrencyPrompt(state, viewModel::switchCurrency, viewModel::dismissCurrencyPrompt)
        }
        !state.saved -> AddTransactionSheet(state, viewModel::changeAmount, viewModel::changeComment, viewModel::changeType,
            viewModel::openPicker, viewModel::closePicker, viewModel::chooseCategory, viewModel::chooseAccount,
            viewModel::confirmAccount, viewModel::chooseDate, viewModel::createAccount, viewModel::retryData,
            viewModel::save, onDismiss)
    }
}

/** Stateless form and selectors. An edit title, validation slot and delete action also serve existing operations. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    state: AddTransactionUiState,
    onAmount: (String) -> Unit,
    onComment: (String) -> Unit,
    onType: (Boolean) -> Unit,
    onPicker: (TransactionPicker) -> Unit,
    onClosePicker: () -> Unit,
    onCategory: (String) -> Unit,
    onAccount: (String) -> Unit,
    onConfirmAccount: () -> Unit,
    onDate: (LocalDate) -> Unit,
    onCreateAccount: () -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    @StringRes editTitleResource: Int? = null,
    saveEnabled: Boolean = state.canSave,
    onDelete: (() -> Unit)? = null,
    deleteEnabled: Boolean = true,
    errorContent: (@Composable () -> Unit)? = null,
) {
    val saving by rememberUpdatedState(state.saving)
    val isEditing = editTitleResource != null
    // A fresh modal when returning from a dismissed selector makes the form visible again.
    val page = state.picker?.takeUnless { it == TransactionPicker.DATE }
    key(page) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !saving })
        FinBottomSheet(sheetState = sheetState, onDismiss = {
            if (!saving) { if (state.picker != null) onClosePicker() else onDismiss() }
        }) {
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (page) {
                    TransactionPicker.CATEGORY -> {
                        SheetTitle(R.string.ui_category)
                        if (state.categoriesLoading) LoadingText()
                        if (state.categoriesError) RetryNotice(onRetry)
                        if (!state.categoriesLoading && !state.categoriesError && state.categories.isEmpty()) {
                            FinNotice(stringResource(R.string.transaction_no_categories))
                        }
                        state.categories.forEach { category ->
                            FinRow(title = category.displayName(), inSheet = true, onClick = { onCategory(category.id) },
                                leading = { ResourceIcon(category.iconId) },
                                trailing = { FinRadio(category.id == state.categoryId, onClick = null) })
                        }
                        FinButton(stringResource(R.string.ui_close), onClosePicker, style = FinButtonStyle.Secondary)
                    }
                    TransactionPicker.ACCOUNT -> {
                        SheetTitle(R.string.ui_account)
                        if (state.accountsLoading) LoadingText()
                        if (state.accountsError) RetryNotice(onRetry)
                        if (!state.accountsLoading && !state.accountsError && state.accounts.isEmpty()) {
                            FinNotice(stringResource(R.string.transaction_no_accounts))
                        }
                        val currency = state.displayCurrency?.name
                        val accounts = remember(state.accounts, currency) {
                            state.accounts.sortedBy { it.account.currency != currency }
                        }
                        accounts.forEach { balance ->
                            FinRow(title = balance.account.displayName(),
                                subtitle = stringResource(R.string.transaction_account_balance,
                                    balance.account.currency, formatMoney(balance.balance, balance.account.currency, LocalConfiguration.current.locales[0])),
                                leading = { ResourceIcon(balance.account.iconId) }, inSheet = true,
                                onClick = { onAccount(balance.account.id) },
                                trailing = { FinRadio(state.pendingAccountId == balance.account.id, onClick = null) })
                        }
                        FinButton(stringResource(R.string.transaction_done), onConfirmAccount,
                            enabled = state.accounts.any { it.account.id == state.pendingAccountId })
                        FinButton(stringResource(R.string.ui_add_account), onCreateAccount, style = FinButtonStyle.Secondary)
                        FinButton(stringResource(R.string.ui_close), onClosePicker, style = FinButtonStyle.Secondary)
                    }
                    else -> {
                        if (state.mode == AddTransactionMode.Switchable) {
                            FinSegmentedSwitch(
                                options = listOf(false to stringResource(R.string.ui_expenses), true to stringResource(R.string.ui_income)),
                                selected = state.isIncome, onSelect = { if (!saving) onType(it) })
                        } else SheetTitle(editTitleResource ?: if (state.isIncome) R.string.ui_add_income_title else R.string.ui_add_expense_title)
                        TransactionAmountField(state, onAmount)
                        FinSelectField(stringResource(R.string.ui_category), state.selectedCategory?.displayName().orEmpty(),
                            onClick = { if (!saving) onPicker(TransactionPicker.CATEGORY) }, placeholder = stringResource(R.string.ui_choose_category))
                        FinSelectField(stringResource(R.string.ui_account), state.selectedAccount?.account?.displayName().orEmpty(),
                            onClick = { if (!saving) onPicker(TransactionPicker.ACCOUNT) }, placeholder = stringResource(R.string.ui_choose_account))
                        if (!state.accountsLoading && !state.accountsError && state.accounts.isEmpty()) {
                            FinNotice(stringResource(R.string.transaction_no_accounts))
                            FinButton(stringResource(R.string.ui_add_account), onCreateAccount,
                                style = FinButtonStyle.Secondary, enabled = !state.saving)
                        }
                        if (!state.categoriesLoading && !state.categoriesError && state.categories.isEmpty()) {
                            FinNotice(stringResource(R.string.transaction_no_categories))
                        }
                        FinSelectField(stringResource(R.string.ui_date), state.date.formatDate(LocalConfiguration.current.locales[0]),
                            onClick = { if (!saving) onPicker(TransactionPicker.DATE) })
                        FinTextField(stringResource(R.string.ui_comment), state.comment, onComment, enabled = !state.saving,
                            singleLine = false,
                            placeholder = stringResource(R.string.ui_optional),
                            errorText = if (state.comment.length > 200) stringResource(R.string.transaction_comment_error) else null)
                        if (state.accountsLoading || state.categoriesLoading) LoadingText()
                        if (state.accountsError || state.categoriesError || state.settingsError) RetryNotice(onRetry)
                        state.saveError?.let { ErrorText(it.messageResource()) }
                        errorContent?.invoke()
                        // Редактирование сохраняется автоматически при закрытии шторки, поэтому кнопок «Сохранить» и «Закрыть» нет.
                        if (!isEditing) FinButton(stringResource(R.string.ui_save), onSave, enabled = saveEnabled, loading = state.saving)
                        if (onDelete != null) FinButton(stringResource(R.string.transaction_delete), onDelete,
                            style = FinButtonStyle.Danger, enabled = deleteEnabled && !state.saving)
                    }
                }
            }
        }
    }
    if (state.picker == TransactionPicker.DATE) {
        FinDatePickerDialog(state.date, onClosePicker, onDate)
    }
}

@Composable
private fun TransactionAmountField(state: AddTransactionUiState, onAmount: (String) -> Unit) {
    val colors = FinTheme.colors
    val currency = state.selectedAccount?.account?.currency ?: state.displayCurrency?.name
    val symbol = currency?.let(::currencySymbol).orEmpty()
    val zero = stringResource(R.string.ui_zero)
    val amountPresentation = remember(symbol, zero, colors.muted) {
        VisualTransformation { input ->
            // Тысячи разделяются пробелом только на экране, в самом значении поля пробелов нет.
            val text = input.text
            val integerLength = text.indexOfFirst { !it.isDigit() }.let { if (it < 0) text.length else it }
            val separators = thousandsSeparatorPositions(integerLength)
            val grouped = buildString {
                text.forEachIndexed { index, char ->
                    if (index in separators) append(ThousandsSeparator)
                    append(char)
                }
            }
            val displayText = buildAnnotatedString {
                append(grouped)
                // Валюта серая и отделена от суммы узким пробелом.
                withStyle(SpanStyle(color = colors.muted)) {
                    if (input.isEmpty()) append(zero)
                    if (symbol.isNotEmpty()) {
                        append(CurrencySpace)
                        append(symbol)
                    }
                }
            }
            // Keep the currency and placeholder out of the editable amount.
            TransformedText(displayText, object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int =
                    offset + separators.count { it <= offset }

                override fun transformedToOriginal(offset: Int): Int {
                    // k-й разделитель стоит в отображаемом тексте на позиции (индекс символа + k).
                    val before = separators.withIndex().count { (k, index) -> index + k < offset }
                    return (offset - before).coerceIn(0, text.length)
                }
            })
        }
    }

    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicTextField(
            value = state.amount,
            onValueChange = { onAmount(normalizeAmountInput(it)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.saving,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = FinTheme.typography.amountInput.copy(
                color = colors.navy,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Ltr,
            ),
            cursorBrush = SolidColor(colors.navy),
            visualTransformation = amountPresentation,
        )
        if (state.amount.isNotEmpty() && !state.amountValid) ErrorText(R.string.transaction_amount_error)
    }
}


private const val CurrencySpace = '\u2009'

/** Копейки вводятся через точку: запятая заменяется, лишние символы и вторая точка отбрасываются. */
private fun normalizeAmountInput(raw: String): String {
    val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
    val dot = cleaned.indexOf('.')
    return if (dot < 0) cleaned else cleaned.substring(0, dot + 1) + cleaned.substring(dot + 1).replace(".", "")
}
private const val ThousandsSeparator = '\u00A0'

/** Индексы цифр целой части, перед которыми ставится разделитель тысяч: «50000» -> [2]. */
private fun thousandsSeparatorPositions(integerLength: Int): List<Int> =
    (1 until integerLength).filter { (integerLength - it) % 3 == 0 }

@Composable
private fun SheetTitle(@StringRes resource: Int) {
    Text(stringResource(resource), style = FinTheme.typography.sheetTitle, color = FinTheme.colors.navy)
}

@Composable
private fun ResourceIcon(iconId: String) {
    FinIconTile { Icon(painterResource(financeIcon(iconId).drawableResource), null,
        tint = FinTheme.colors.navy, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun LoadingText() { Text(stringResource(R.string.finance_loading), color = FinTheme.colors.muted) }

@Composable
private fun ErrorText(@StringRes resource: Int) {
    Text(stringResource(resource), style = FinTheme.typography.caption, color = FinTheme.colors.red)
}

@Composable
private fun RetryNotice(onRetry: () -> Unit) {
    ErrorText(R.string.transaction_read_error)
    FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
}

@Composable
private fun Category.displayName(): String {
    val name = if (LocalConfiguration.current.locales[0].language == "en") names.en else names.ru
    return if (isArchived) stringResource(R.string.transaction_archived_category, name) else name
}

@Composable
private fun Account.displayName(): String = if (isDeleted) stringResource(R.string.transaction_deleted_account, name) else name

/** Shown only after a local write; switching display currency never repeats that write. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionCurrencyPrompt(state: AddTransactionUiState, onSwitch: () -> Unit, onDismiss: () -> Unit) {
    val currency = state.promptCurrency ?: return
    val displayCurrency = state.displayCurrency
    val busy by rememberUpdatedState(state.switchingCurrency)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !busy },
    )
    FinBottomSheet(onDismiss = { if (!busy) onDismiss() }, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.transaction_saved), style = FinTheme.typography.subheading, color = FinTheme.colors.navy)
            Text(
                when {
                    state.switchError -> stringResource(R.string.transaction_switch_error, currency.name)
                    displayCurrency != null -> stringResource(R.string.transaction_other_currency_display, displayCurrency.name, currency.name)
                    else -> stringResource(R.string.transaction_other_currency, currency.name)
                },
                style = FinTheme.typography.label,
                color = FinTheme.colors.muted,
            )
            FinButton(stringResource(R.string.transaction_switch_currency, currency.name), onSwitch, enabled = !busy, loading = busy)
            FinButton(stringResource(R.string.transaction_understood), onDismiss, style = FinButtonStyle.Secondary, enabled = !busy)
        }
    }
}

@StringRes
private fun TransactionCreationError.messageResource(): Int = when (this) {
    TransactionCreationError.INVALID_AMOUNT -> R.string.transaction_amount_error
    TransactionCreationError.ACCOUNT_REQUIRED, TransactionCreationError.ACCOUNT_NOT_FOUND,
    TransactionCreationError.ACCOUNT_DELETED -> R.string.transaction_account_error
    TransactionCreationError.CATEGORY_REQUIRED, TransactionCreationError.CATEGORY_NOT_FOUND,
    TransactionCreationError.CATEGORY_ARCHIVED, TransactionCreationError.CATEGORY_TYPE_MISMATCH -> R.string.transaction_category_error
    TransactionCreationError.COMMENT_TOO_LONG -> R.string.transaction_comment_error
    TransactionCreationError.INVALID_DATE -> R.string.transaction_date_error
    else -> R.string.transaction_save_error
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AddTransactionPreview() {
    FinDetectTheme {
        val state = AddTransactionUiState(
            mode = AddTransactionMode.Income,
            isIncome = true,
            amount = "1250",
            amountValid = true,
            date = LocalDate(2026, 11, 14),
            displayCurrency = AppCurrency.RUB,
        )
        AddTransactionSheet(state, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 412)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TransactionCurrencyPromptPreview() {
    FinDetectTheme { TransactionCurrencyPrompt(AddTransactionUiState(saved = true, promptCurrency = AppCurrency.USD), {}, {}) }
}
