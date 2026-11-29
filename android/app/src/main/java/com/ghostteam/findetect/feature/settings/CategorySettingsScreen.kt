package com.ghostteam.findetect.feature.settings

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.drawableResource
import com.ghostteam.findetect.core.designsystem.financeIcon
import com.ghostteam.findetect.core.designsystem.labelResource
import com.ghostteam.findetect.core.designsystem.component.FinBottomSheet
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinButtonStyle
import com.ghostteam.findetect.core.designsystem.component.FinFinanceIconPicker
import com.ghostteam.findetect.core.designsystem.component.FinLazySubScreen
import com.ghostteam.findetect.core.designsystem.component.FinNotice
import com.ghostteam.findetect.core.designsystem.component.FinRadio
import com.ghostteam.findetect.core.designsystem.component.FinRow
import com.ghostteam.findetect.core.designsystem.component.FinSegmentedSwitch
import com.ghostteam.findetect.core.designsystem.component.FinSwitchPanel
import com.ghostteam.findetect.core.designsystem.component.FinTextField
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.Category
import com.ghostteam.findetect.domain.model.CategoryNames
import com.ghostteam.findetect.domain.model.CategorySetting
import com.ghostteam.findetect.domain.model.FinanceIcon
import com.ghostteam.findetect.feature.prototype.UiIconTile
import com.ghostteam.findetect.feature.transaction.localizedName
import java.text.Collator
import java.util.Locale

@Composable
internal fun CategorySettingsScreen(onBack: () -> Unit, viewModel: CategorySettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CategorySettingsContent(
        state = state,
        onBack = onBack,
        onType = viewModel::selectType,
        onName = viewModel::changeName,
        onIcon = viewModel::changeIcon,
        onAdd = viewModel::add,
        onEnabled = viewModel::setEnabled,
        onOpenRemoval = viewModel::openRemoval,
        onCloseRemoval = viewModel::closeRemoval,
        onRemove = viewModel::remove,
        onRetry = viewModel::retry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySettingsContent(
    state: CategorySettingsUiState,
    onBack: () -> Unit,
    onType: (Boolean) -> Unit,
    onName: (String) -> Unit,
    onIcon: (FinanceIcon) -> Unit,
    onAdd: () -> Unit,
    onEnabled: (String, Boolean) -> Unit,
    onOpenRemoval: () -> Unit,
    onCloseRemoval: () -> Unit,
    onRemove: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val locale = LocalConfiguration.current.locales[0]
    val (custom, standard) = remember(state.categories, locale) {
        val sortLocale = if (locale.language == "en") locale else Locale.forLanguageTag("ru")
        val collator = Collator.getInstance(sortLocale).apply { strength = Collator.SECONDARY }
        state.categories.sortedWith(
            compareBy<CategorySetting, String>(collator) { it.category.localizedName(locale) }
                .thenBy { it.category.id },
        ).partition { it.category.isCustom }
    }
    var pendingIconKey by rememberSaveable { mutableStateOf<String?>(null) }
    val submit: () -> Unit = {
        if (state.canAdd) {
            focus.clearFocus()
            onAdd()
        }
    }
    BackHandler(enabled = state.saving) {}
    FinLazySubScreen(
        title = stringResource(R.string.category_settings_title),
        onBack = { if (!state.saving) onBack() },
        titleMaxLines = 2,
    ) {
        item(key = "editor") {
            Column(verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap)) {
                FinSegmentedSwitch(
                    options = listOf(false to stringResource(R.string.ui_expenses), true to stringResource(R.string.ui_income)),
                    selected = state.isIncome,
                    onSelect = onType,
                )
                FinTextField(
                    label = stringResource(R.string.category_settings_name),
                    value = state.name,
                    onValueChange = onName,
                    enabled = state.canEdit,
                    errorText = if (state.name.trim().length > Category.MAX_CUSTOM_NAME_LENGTH) {
                        stringResource(R.string.category_settings_name_too_long, Category.MAX_CUSTOM_NAME_LENGTH)
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                FinRow(
                    title = stringResource(R.string.category_settings_icon),
                    subtitle = stringResource(state.icon.labelResource),
                    leading = { UiIconTile(state.icon.drawableResource) },
                    trailing = {
                        Text(
                            stringResource(R.string.accounts_icon_choose),
                            style = FinTheme.typography.captionMedium,
                            color = if (state.canEdit) FinTheme.colors.navy else FinTheme.colors.muted,
                        )
                    },
                    onClick = if (state.canEdit) {
                        {
                            focus.clearFocus()
                            pendingIconKey = state.icon.key
                        }
                    } else null,
                )
                FinButton(stringResource(R.string.category_settings_add), submit, enabled = state.canAdd)
                FinButton(
                    text = stringResource(R.string.category_settings_remove),
                    onClick = { focus.clearFocus(); onOpenRemoval() },
                    style = FinButtonStyle.Secondary,
                    enabled = state.canEdit && custom.isNotEmpty(),
                )
            }
        }
        if (state.writeError && !state.removalOpen) {
            item(key = "write_error") { CategoryWriteError() }
        }
        when {
            state.readError -> item(key = "read_error") {
                Column(verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap)) {
                    FinNotice(stringResource(R.string.category_settings_read_error))
                    FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
                }
            }
            state.loading -> item(key = "loading") {
                Text(stringResource(R.string.finance_loading), color = FinTheme.colors.muted)
            }
            state.categories.isEmpty() -> item(key = "empty") {
                FinNotice(stringResource(R.string.category_settings_empty))
            }
            else -> {
                categoryRows(custom, state.canEdit, onEnabled)
                if (custom.isNotEmpty() && standard.isNotEmpty()) {
                    item(key = "category_groups_divider") { HorizontalDivider(color = FinTheme.colors.line) }
                }
                categoryRows(standard, state.canEdit, onEnabled)
            }
        }
    }
    if (state.removalOpen) {
        CategoryRemovalSheet(custom.map { it.category }, state.saving, state.writeError, onCloseRemoval, onRemove)
    } else {
        pendingIconKey?.let { selected ->
            val close = { pendingIconKey = null }
            FinBottomSheet(onDismiss = close) {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
                ) {
                    FinFinanceIconPicker(
                        title = stringResource(R.string.category_settings_icon),
                        selected = selected,
                        onSelect = { pendingIconKey = it.key },
                        onConfirm = {
                            onIcon(financeIcon(selected))
                            close()
                        },
                        onClose = close,
                        enabled = state.canEdit,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.categoryRows(
    categories: List<CategorySetting>,
    enabled: Boolean,
    onEnabled: (String, Boolean) -> Unit,
) {
    items(categories, key = { it.category.id }) { setting ->
        val category = setting.category
        FinSwitchPanel(
            title = category.localizedName(),
            checked = setting.enabled,
            onCheckedChange = { onEnabled(category.id, it) },
            enabled = enabled,
            toggleOnRowClick = true,
            leading = { UiIconTile(financeIcon(category.iconId).drawableResource) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryRemovalSheet(
    categories: List<Category>,
    saving: Boolean,
    writeError: Boolean,
    onClose: () -> Unit,
    onRemove: (String) -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val busy by rememberUpdatedState(saving)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !busy },
    )
    FinBottomSheet(onDismiss = onClose, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
        ) {
            Text(stringResource(R.string.category_settings_remove), style = FinTheme.typography.sheetTitle, color = FinTheme.colors.navy)
            Text(stringResource(R.string.category_settings_remove_hint), style = FinTheme.typography.caption, color = FinTheme.colors.muted)
            categories.forEach { category ->
                FinRow(
                    title = category.localizedName(),
                    leading = { UiIconTile(financeIcon(category.iconId).drawableResource) },
                    inSheet = true,
                    onClick = if (saving) null else ({ selectedId = category.id }),
                    trailing = { FinRadio(selectedId == category.id, onClick = null) },
                )
            }
            if (writeError) CategoryWriteError()
            FinButton(
                text = stringResource(R.string.category_settings_remove_confirm),
                onClick = { selectedId?.let(onRemove) },
                style = FinButtonStyle.Danger,
                enabled = !saving && categories.any { it.id == selectedId },
            )
            FinButton(stringResource(R.string.ui_close), onClose, style = FinButtonStyle.Secondary, enabled = !saving)
        }
    }
}

@Composable
private fun CategoryWriteError() {
    Text(stringResource(R.string.category_settings_write_error), style = FinTheme.typography.caption, color = FinTheme.colors.red)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategorySettingsPreview() {
    val custom = Category("preview-bike", Category.customKey("preview-bike"), CategoryNames("Велосипед", "Bicycle"),
        FinanceIcon.WALLET.key, isIncome = false)
    val grocery = Category("preview-groceries", "groceries", CategoryNames("Продукты", "Groceries"),
        FinanceIcon.BASKET.key, isIncome = false)
    val state = CategorySettingsUiState(
        icon = FinanceIcon.COFFEE,
        categories = listOf(CategorySetting(grocery, enabled = true), CategorySetting(custom, enabled = false)),
        loading = false,
    )
    FinDetectTheme {
        CategorySettingsContent(state, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {})
    }
}
