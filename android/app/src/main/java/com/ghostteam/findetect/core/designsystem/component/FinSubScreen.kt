package com.ghostteam.findetect.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp

/**
 * Каркас экрана второго уровня: стрелка "назад" и название (Title 28 Bold, как в Figma v2),
 * справа иконок нет, нижней навигации нет (DESIGN.md 5.10, 5.11).
 * Контент скроллится: отступы 24 по бокам, промежуток между блоками 12.
 */
@Composable
fun FinSubScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollActions = bottom != null && FinTheme.largeTextLayout &&
        (WindowInsets.ime.getBottom(LocalDensity.current) > 0 || LocalConfiguration.current.screenHeightDp < 480)
    FinSubScreenFrame(title, onBack, modifier) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = FinDimens.screenPadding,
                    end = FinDimens.screenPadding,
                    top = FinDimens.blockGap,
                    bottom = 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
        ) {
            content()
            if (scrollActions) bottom?.invoke(this)
        }
        // С крупным текстом на низком экране действия прокручиваются вместе с полями.
        if (bottom != null && !scrollActions) Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = FinDimens.screenPadding, end = FinDimens.screenPadding, bottom = FinDimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
            content = bottom,
        )
    }
}

/** Подсказка под заголовком экрана (Figma: Inter 14/22, muted, отступ слева 3). */
@Composable
fun FinScreenHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 3.dp, bottom = 4.dp),
        style = if (FinTheme.enhancedReadability) FinTheme.typography.body
            else FinTheme.typography.body.copy(fontSize = 14.sp, lineHeight = 22.sp),
        color = FinTheme.colors.muted,
    )
}

/** Secondary screen with lazily composed history and the standard app bar and insets. */
@Composable
fun FinLazySubScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    FinSubScreenFrame(title, onBack, modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = FinDimens.screenPadding, end = FinDimens.screenPadding,
                top = FinDimens.blockGap, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap),
            content = content,
        )
    }
}

@Composable
internal fun FinSubScreenFrame(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier,
    highlightBack: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FinTheme.colors.paper)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        FinTopBar(title = title, onBack = onBack, titleStyle = FinTheme.typography.title, highlightBack = highlightBack)
        content()
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 600)
@Preview(showBackground = true, widthDp = 412, heightDp = 600, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinSubScreenPreview() {
    FinDetectTheme {
        FinSubScreen(title = stringResource(R.string.ui_settings), onBack = {}) {
            FinRow(title = stringResource(R.string.ui_settings_currency), subtitle = stringResource(R.string.ui_settings_currency_hint))
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 600)
@Preview(showBackground = true, widthDp = 360, heightDp = 600, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinLazySubScreenPreview() {
    FinDetectTheme {
        FinLazySubScreen(title = stringResource(R.string.ui_analytics), onBack = {}) {
            item { FinRow(title = stringResource(R.string.ui_categories)) }
        }
    }
}
