package com.ghostteam.findetect.feature.forecast

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.component.FinIconTile
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.ForecastStatus

/** Карточка с ближайшим шагом настройки, когда прогноз ещё нельзя рассчитать. */
@Composable
internal fun ForecastSetupEmptyState(status: ForecastStatus, onEditIncome: () -> Unit, onOpenAccounts: () -> Unit) {
    val (title, hint, action) = when (status) {
        ForecastStatus.NO_DATE -> Triple(R.string.forecast_empty_no_date, R.string.forecast_empty_no_date_hint, R.string.forecast_empty_set_date)
        ForecastStatus.DATE_PASSED -> Triple(R.string.forecast_empty_past_date, R.string.forecast_empty_past_date_hint, R.string.forecast_empty_update_date)
        ForecastStatus.NO_ACCOUNTS -> Triple(R.string.forecast_empty_no_accounts, R.string.forecast_empty_no_accounts_hint, R.string.forecast_accounts_action)
        ForecastStatus.READY -> return
    }
    val needsAccount = status == ForecastStatus.NO_ACCOUNTS
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val message = if (needsAccount) stringResource(hint, stringResource(R.string.ui_acc_forecast))
        else stringResource(hint)
    FinCard(Modifier.padding(top = FinSpacing.s)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
            ForecastSetupIllustration(if (needsAccount) R.drawable.ic_wallet else R.drawable.ic_calendar)
            Text(stringResource(title), style = type.heading, color = colors.navy)
            Text(message, style = type.label, color = colors.muted)
            FinButton(stringResource(action), if (needsAccount) onOpenAccounts else onEditIncome)
        }
    }
}

@Composable
private fun ForecastSetupIllustration(@DrawableRes icon: Int) {
    val colors = FinTheme.colors
    val shapes = FinTheme.shapes
    Row(
        Modifier.fillMaxWidth().height(100.dp).background(colors.cream, shapes.r16).padding(horizontal = FinSpacing.xl),
        horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).background(colors.white, shapes.round)
                .border(FinDimens.borderWidth, colors.navy, shapes.round),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(10.dp).background(colors.yellow, shapes.round))
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
            repeat(5) {
                Box(Modifier.weight(1f).height(3.dp).background(colors.slate, shapes.tiny))
            }
        }
        FinIconTile(size = 56.dp, background = colors.yellow) {
            Icon(painterResource(icon), null, Modifier.size(30.dp), tint = colors.navy)
        }
    }
}

/** Пояснение в карточке рекомендации при короткой истории расходов. */
@Composable
internal fun ForecastHistoryEmptyContent() {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Row(
        horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FinIconTile(background = colors.white) {
            Icon(painterResource(R.drawable.ic_expenses), null, Modifier.size(FinDimens.iconSize), tint = colors.navy)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
            Text(stringResource(R.string.forecast_empty_history), style = type.label, color = colors.navy)
            Text(stringResource(R.string.forecast_empty_history_hint), style = type.caption, color = colors.navy)
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.4f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ForecastSetupEmptyStatePreview() {
    FinDetectTheme {
        Column(Modifier.padding(FinDimens.screenPadding), verticalArrangement = Arrangement.spacedBy(FinDimens.blockGap)) {
            ForecastSetupEmptyState(ForecastStatus.NO_DATE, {}, {})
            ForecastSetupEmptyState(ForecastStatus.DATE_PASSED, {}, {})
            ForecastSetupEmptyState(ForecastStatus.NO_ACCOUNTS, {}, {})
        }
    }
}
