package com.ghostteam.findetect.feature.settings

import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalConfiguration
import com.ghostteam.findetect.core.util.ApplicationLanguage
import com.ghostteam.findetect.domain.model.AppLanguage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.ghostteam.findetect.core.designsystem.component.FinNotice
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.component.FinSelectField
import com.ghostteam.findetect.core.designsystem.component.FinSubScreen
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.feature.prototype.DisplayRow

private enum class AppearanceSheet { Readability, Language }

/** Персонализация: размер текста, язык, иконка приложения и предпросмотр (Figma 07). */
@Composable
fun AppearanceSettingsScreen(
    onBack: () -> Unit = {},
    onReadabilityChange: (Boolean) -> Unit = {},
    saving: Boolean = false,
    writeError: Boolean = false,
) {
    val enhanced = FinTheme.enhancedReadability
    val activity = LocalActivity.current
    val language = if (LocalConfiguration.current.locales[0].language == "en") AppLanguage.EN else AppLanguage.RU
    var sheet by rememberSaveable { mutableStateOf<AppearanceSheet?>(null) }

    val modes = listOf(R.string.readability_standard, R.string.readability_enhanced)
        .map { stringResource(it) }
    val languages = listOf(R.string.ui_language_ru, R.string.ui_language_en)
        .map { stringResource(it) }

    FinSubScreen(title = stringResource(R.string.ui_settings_appearance), onBack = onBack) {
        FinSelectField(
            label = stringResource(R.string.readability_title),
            value = modes[if (enhanced) 1 else 0],
            enabled = !saving,
            onClick = { sheet = AppearanceSheet.Readability },
        )
        FinSelectField(
            label = stringResource(R.string.ui_language),
            value = languages[language.ordinal],
            onClick = { sheet = AppearanceSheet.Language },
        )
        if (writeError) FinNotice(stringResource(R.string.settings_write_error))
        ApplicationIconSettings()
        // The sample operation sits inside the preview card, so the card shows what the app will look like.
        FinCard {
            Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.ui_preview), style = FinTheme.typography.sectionTitle, color = FinTheme.colors.navy)
                    Text(stringResource(R.string.ui_preview_hint), style = FinTheme.typography.caption, color = FinTheme.colors.muted)
                }
                DisplayRow(R.string.ui_groceries, R.string.ui_store, R.string.ui_groceries_amount, R.drawable.ic_basket)
            }
        }
    }

    when (sheet) {
        AppearanceSheet.Readability -> SettingsChoiceSheet(
            title = stringResource(R.string.readability_title),
            options = modes,
            selectedIndex = if (enhanced) 1 else 0,
            onSelect = { index ->
                sheet = null
                if ((index == 1) != enhanced) onReadabilityChange(index == 1)
            },
            onDismiss = { sheet = null },
        )
        AppearanceSheet.Language -> SettingsChoiceSheet(
            title = stringResource(R.string.ui_language),
            options = languages,
            selectedIndex = language.ordinal,
            onSelect = { index ->
                sheet = null
                val selected = AppLanguage.entries[index]
                if (activity != null && selected != language) {
                    ApplicationLanguage.save(activity, selected)
                    activity.recreate()
                }
            },
            onDismiss = { sheet = null },
        )
        null -> Unit
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 412, heightDp = 892)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppearanceSettingsScreenPreview() { FinDetectTheme(enhancedReadability = true) { AppearanceSettingsScreen() } }