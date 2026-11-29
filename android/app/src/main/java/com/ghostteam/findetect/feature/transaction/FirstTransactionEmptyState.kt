package com.ghostteam.findetect.feature.transaction

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.AchievementCode
import com.ghostteam.findetect.domain.model.AchievementRules

/** Пустое дело для первого расхода, дохода или операции на Главном. */
@Composable
internal fun FirstTransactionEmptyState(
    title: String,
    message: String,
    showReward: Boolean = false,
    compact: Boolean = false,
) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    if (compact) {
        FinCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
            ) {
                EmptyCaseIllustration(76.dp, FinTheme.shapes.tiny)
                Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                    Text(title, style = type.label, color = colors.navy)
                    Text(message, style = type.caption, color = colors.muted)
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = FinSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            EmptyCaseIllustration(190.dp)
            Text(title, style = type.heading, color = colors.navy, textAlign = TextAlign.Center)
            Text(
                message,
                modifier = Modifier.widthIn(max = 280.dp),
                style = type.label,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
            if (showReward) FirstClueReward()
        }
    }
}

@Composable
private fun EmptyCaseIllustration(diameter: Dp, folderShape: Shape = FinTheme.shapes.r8) {
    val colors = FinTheme.colors
    val shapes = FinTheme.shapes
    val scale = diameter / 190.dp
    val folderOutline = 2.dp * scale
    Box(Modifier.size(diameter).background(colors.cream, shapes.round)) {
        Box(
            Modifier.absoluteOffset(34.dp * scale, 48.dp * scale)
                .size(62.dp * scale, 30.dp * scale)
                .background(colors.yellow, folderShape)
                .border(folderOutline, colors.navy, folderShape),
        )
        Column(
            Modifier.absoluteOffset(29.dp * scale, 69.dp * scale)
                .size(132.dp * scale, 95.dp * scale)
                .background(colors.white, folderShape)
                .border(folderOutline, colors.navy, folderShape)
                .padding(start = 29.dp * scale),
            verticalArrangement = Arrangement.spacedBy(6.dp * scale, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(70.dp * scale, 4.dp * scale).background(colors.line, shapes.tiny))
            Box(Modifier.size(48.dp * scale, 4.dp * scale).background(colors.line, shapes.tiny))
        }
        Box(
            Modifier.absoluteOffset(108.dp * scale, 101.dp * scale)
                .size(50.dp * scale)
                .background(colors.yellow.copy(alpha = 0.43f), shapes.round),
        )
        Icon(
            painterResource(R.drawable.ic_magnifier),
            contentDescription = null,
            tint = colors.navy,
            modifier = Modifier.absoluteOffset(96.dp * scale, 88.dp * scale).size(86.dp * scale),
        )
    }
}

@Composable
private fun FirstClueReward() {
    val colors = FinTheme.colors
    Row(
        modifier = Modifier.background(colors.cream, FinTheme.shapes.chip)
            .padding(horizontal = FinSpacing.m, vertical = FinSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_trophy), null, tint = colors.navy, modifier = Modifier.size(16.dp))
        Text(
            stringResource(
                R.string.transactions_first_clue_reward,
                stringResource(R.string.achievement_first_clue),
                AchievementRules.rewards.getValue(AchievementCode.FIRST_CLUE),
            ),
            style = FinTheme.typography.captionMedium,
            color = colors.navy,
        )
    }
}

@Preview(showBackground = true, widthDp = 412, locale = "ru")
@Preview(showBackground = true, widthDp = 320, fontScale = 1.4f, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FirstTransactionEmptyStatePreview() {
    FinDetectTheme {
        FirstTransactionEmptyState(
            stringResource(R.string.transactions_clean_case),
            stringResource(R.string.transactions_first_expense_hint),
            showReward = true,
        )
    }
}
