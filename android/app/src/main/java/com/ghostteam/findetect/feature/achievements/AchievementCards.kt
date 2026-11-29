package com.ghostteam.findetect.feature.achievements

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinButtonStyle
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.util.formatDate
import com.ghostteam.findetect.domain.model.AchievementCode
import com.ghostteam.findetect.domain.model.AchievementProgress
import com.ghostteam.findetect.domain.model.AchievementRules
import com.ghostteam.findetect.domain.model.AchievementsProgress
import com.ghostteam.findetect.domain.model.EarnedAchievement
import com.ghostteam.findetect.feature.prototype.UiIconTile
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/** Полная карточка достижения для каталога и превью на экране серии. */
@Composable
internal fun AchievementCard(
    achievement: AchievementProgress,
    showGoal: Boolean,
    modifier: Modifier = Modifier,
) {
    FinCard(modifier.semantics(mergeDescendants = true) {}) {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
            if (achievement.earned != null || showGoal) {
                UiIconTile(achievement.code.iconRes())
            }
            AchievementDetails(achievement, showGoal, detailed = true)
        }
    }
}

/** Home summary: latest earned badge, or the first available target when none has been earned. */
@Composable
fun AchievementsPreviewCard(state: AchievementsUiState, onOpen: () -> Unit, onRetry: () -> Unit) {
    val progress = state.progress
    FinCard(onClick = onOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = if (progress != null && !state.loading && !state.error) {
                    stringResource(R.string.achievements_home_title, progress.earnedCount, progress.totalCount)
                } else stringResource(R.string.achievements_title)
                Text(title, Modifier.weight(1f), style = FinTheme.typography.label, color = FinTheme.colors.navy)
                Icon(Icons.Outlined.ChevronRight, null, tint = FinTheme.colors.muted, modifier = Modifier.size(20.dp))
            }
            when {
                state.error -> AchievementsReadError(onRetry)
                state.loading || progress == null -> Text(stringResource(R.string.finance_loading),
                    style = FinTheme.typography.caption, color = FinTheme.colors.muted)
                else -> progress.preview?.let { badge ->
                    val showGoal = badge.code == progress.nextStreakGoal()?.code
                    Row(horizontalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
                        if (badge.earned != null || showGoal) {
                            UiIconTile(badge.code.iconRes())
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                            AchievementDetails(badge, showGoal, detailed = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AchievementsReadError(onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.achievements_read_error), style = FinTheme.typography.caption, color = FinTheme.colors.red)
        FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
    }
}

/** Сетка достижений переходит в один столбец при узком экране или крупном шрифте. */
@Composable
internal fun AchievementGrid(badges: List<AchievementProgress>, goal: AchievementCode?) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 300.dp && fontScale <= 1.35f) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
            badges.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
                ) {
                    row.forEach { badge ->
                        AchievementCard(badge, badge.code == goal, Modifier.weight(1f).fillMaxHeight())
                    }
                    if (row.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun StreakAchievementsPreview(state: AchievementsUiState, onOpen: () -> Unit, onRetry: () -> Unit) {
    val progress = state.progress
    val type = FinTheme.typography
    val colors = FinTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (progress == null) stringResource(R.string.achievements_title)
                else stringResource(R.string.achievements_home_title, progress.earnedCount, progress.totalCount),
                modifier = Modifier.weight(1f),
                style = type.sectionTitle,
                color = colors.navy,
            )
            TextButton(onClick = onOpen) { Text(stringResource(R.string.achievements_view_all)) }
        }
        when {
            state.error -> AchievementsReadError(onRetry)
            state.loading || progress == null -> Text(
                stringResource(R.string.finance_loading),
                style = type.caption,
                color = colors.muted,
            )
            else -> {
                val goal = progress.nextStreakGoal()
                val recent = progress.achievements.filter { it.earned != null }.sortedByDescending { it.earned?.earnedAt }.take(2)
                val badges = (recent + listOfNotNull(goal) + progress.achievements).distinctBy { it.code }.take(4)
                AchievementGrid(badges, goal?.code)
            }
        }
    }
}

@Composable
private fun AchievementDetails(achievement: AchievementProgress, showGoal: Boolean, detailed: Boolean) {
    val earned = achievement.earned
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Text(stringResource(achievement.code.nameRes()), style = type.label, color = colors.navy)
    if (earned != null || showGoal) {
        Text(achievementCondition(achievement.code), style = type.caption, color = colors.muted)
    } else {
        RedactedDescription()
    }
    if (earned != null) {
        if (detailed) {
            val date = earned.earnedOn.formatDate(LocalConfiguration.current.locales[0])
            Text(stringResource(R.string.achievement_earned_on, date), style = type.captionMedium, color = colors.navy)
        }
        AchievementStamp()
    } else if (showGoal) {
        val current = achievement.current
        val target = achievement.target
        if (current != null && target != null) {
            Text(stringResource(R.string.achievement_progress, current, target), style = type.caption, color = colors.navy)
        }
    }
    if (detailed) {
        Text(
            if (earned?.isLegacy == true) stringResource(R.string.achievement_legacy_reward)
            else stringResource(R.string.achievement_reward, achievement.rewardXp),
            style = type.caption,
            color = colors.muted,
        )
    }
}

@Composable
private fun RedactedDescription() {
    val colors = FinTheme.colors
    val shape = FinTheme.shapes.tiny
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
        Box(Modifier.fillMaxWidth(0.82f).height(FinSpacing.s).background(colors.navy, shape))
        Box(Modifier.fillMaxWidth(0.54f).height(FinSpacing.s).background(colors.navy, shape))
        Text(stringResource(R.string.achievement_redacted), style = FinTheme.typography.captionMedium, color = colors.muted)
    }
}

@Composable
private fun AchievementStamp() {
    val colors = FinTheme.colors
    Text(
        stringResource(R.string.achievement_stamp),
        modifier = Modifier
            .padding(horizontal = FinSpacing.xs, vertical = FinSpacing.xs)
            .rotate(-6f)
            .border(FinDimens.borderWidth, colors.navy, FinTheme.shapes.tiny)
            .padding(FinSpacing.xs),
        style = FinTheme.typography.captionMedium,
        color = colors.navy,
        textAlign = TextAlign.Center,
    )
}

internal fun achievementsPreviewProgress(earned: Boolean = true): AchievementsProgress {
    val at = Instant.parse("2026-11-17T12:00:00Z")
    val date = LocalDate(2026, 11, 17)
    return AchievementsProgress(AchievementCode.entries.map { code ->
        val badge = if (earned && code in setOf(AchievementCode.FIRST_CLUE, AchievementCode.STREAK_3)) {
            EarnedAchievement(code, at, date, isLegacy = code == AchievementCode.FIRST_CLUE, rewardPending = false)
        } else null
        val target = AchievementRules.target(code)
        val current = target?.let {
            when {
                badge != null -> it
                !earned -> 0
                code in AchievementRules.streakTargets -> minOf(it, 5)
                else -> minOf(it, 2)
            }
        }
        AchievementProgress(code, badge, current)
    })
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(showBackground = true, widthDp = 320, fontScale = 2f)
@Composable
private fun AchievementCardsPreview() {
    val progress = achievementsPreviewProgress()
    FinDetectTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AchievementsPreviewCard(AchievementsUiState(progress, loading = false), {}, {})
            StreakAchievementsPreview(AchievementsUiState(progress, loading = false), {}, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AchievementStatesPreview() {
    FinDetectTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AchievementsPreviewCard(AchievementsUiState(achievementsPreviewProgress(earned = false), loading = false), {}, {})
            AchievementsPreviewCard(AchievementsUiState(), {}, {})
            AchievementsPreviewCard(AchievementsUiState(loading = false, error = true), {}, {})
        }
    }
}
