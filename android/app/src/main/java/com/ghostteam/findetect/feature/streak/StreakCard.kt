package com.ghostteam.findetect.feature.streak

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import com.ghostteam.findetect.domain.model.StreakEvent
import com.ghostteam.findetect.domain.model.StreakProgress
import com.ghostteam.findetect.domain.usecase.CalculateStreakUseCase
import com.ghostteam.findetect.feature.achievements.nameRes
import java.text.NumberFormat
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Текущая серия, ближайшая цель и календарная неделя. */
@Composable
internal fun StreakCard(
    progress: StreakProgress?,
    loading: Boolean,
    error: Boolean,
    onRetry: () -> Unit,
    goal: AchievementProgress? = null,
) {
    val colors = FinTheme.colors
    FinCard(background = colors.cream) {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
            when {
                error -> {
                    Text(stringResource(R.string.streak_title), style = FinTheme.typography.subheading, color = colors.navy)
                    Text(stringResource(R.string.streak_read_error), style = FinTheme.typography.label, color = colors.red)
                    FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
                }
                loading || progress == null -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FinSpacing.s)) {
                        CircularProgressIndicator(Modifier.size(FinDimens.iconSize), color = colors.navy)
                        Text(stringResource(R.string.finance_loading), style = FinTheme.typography.label, color = colors.muted)
                    }
                }
                else -> {
                    StreakHeadline(progress.currentStreak)
                    if (goal != null) {
                        StreakGoal(goal, progress.currentStreak)
                    }
                    StreakWeek(progress)
                    if (progress.lastActiveDate == null) {
                        Text(stringResource(R.string.streak_start_hint), style = FinTheme.typography.label, color = colors.muted)
                    }
                    val eventText = progress.event.messageRes()
                    if (eventText != null) Text(stringResource(eventText), style = FinTheme.typography.label, color = colors.navy)
                }
            }
        }
    }
}

@Composable
private fun StreakHeadline(days: Int) {
    val colors = FinTheme.colors
    val type = FinTheme.typography
    val firstMilestone = AchievementRules.streakTargets.getValue(AchievementCode.STREAK_3)
    val blueMilestone = AchievementRules.streakTargets.getValue(AchievementCode.STREAK_30)
    val icon = if (days < firstMilestone) R.drawable.ic_spark else R.drawable.ic_flame
    val tint = when {
        days >= blueMilestone -> colors.streakBlue
        days == 0 -> colors.muted
        else -> colors.navy
    }
    val background = when {
        days >= blueMilestone -> colors.streakBlue.copy(alpha = 0.14f)
        days == 0 -> colors.line
        days < firstMilestone -> colors.yellow.copy(alpha = 0.55f)
        else -> colors.yellow
    }
    val iconLabel = when {
        days >= blueMilestone -> R.string.streak_flame_blue
        days < firstMilestone -> R.string.streak_flame_spark
        else -> R.string.streak_flame_regular
    }
    val dayCount = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(days)
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
    ) {
        Box(Modifier.size(60.dp).background(background, FinTheme.shapes.round), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(icon),
                contentDescription = if (days > 0) stringResource(iconLabel) else null,
                tint = tint,
                modifier = Modifier.size(FinDimens.rowIconTile),
            )
        }
        Text(dayCount, style = type.balance, color = colors.navy, textAlign = TextAlign.Center)
        Text(pluralStringResource(R.plurals.streak_tracking_unit, days), style = type.label, color = colors.navy)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreakGoal(goal: AchievementProgress, activeDays: Int) {
    val target = goal.target ?: return
    val remaining = (target - activeDays).coerceAtLeast(0)
    val colors = FinTheme.colors
    val type = FinTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
        ) {
            Text(stringResource(R.string.streak_goal, stringResource(goal.code.nameRes())), style = type.captionMedium, color = colors.navy)
            Text(
                if (remaining == 0) stringResource(R.string.streak_goal_reached)
                else pluralStringResource(R.plurals.streak_goal_remaining, remaining, remaining),
                style = type.caption,
                color = colors.navy,
            )
        }
        LinearProgressIndicator(
            progress = { activeDays.coerceIn(0, target).toFloat() / target },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = colors.navy,
            trackColor = colors.slate.copy(alpha = 0.5f),
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@StringRes
internal fun StreakEvent.messageRes(): Int? = when (this) {
    StreakEvent.NONE -> null
    StreakEvent.GRACE_USED -> R.string.streak_grace_used
    StreakEvent.GRACE_RESTORED -> R.string.streak_grace_restored
    StreakEvent.STREAK_RESET -> R.string.streak_reset
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreakWeek(progress: StreakProgress) {
    val colors = FinTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val names = listOf(R.string.ui_mon, R.string.ui_tue, R.string.ui_wed, R.string.ui_thu,
        R.string.ui_fri, R.string.ui_sat, R.string.ui_sun)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(FinSpacing.s), maxItemsInEachRow = 7) {
        progress.week.forEach { day ->
            val isToday = day.date == progress.today
            val status = when {
                day.isActive -> R.string.streak_day_active
                day.date > progress.today -> R.string.streak_day_future
                isToday -> R.string.streak_day_today_inactive
                else -> R.string.streak_day_inactive
            }
            val date = day.date.formatDate(locale)
            val dateLabel = if (isToday) stringResource(R.string.streak_today_date, date) else date
            val description = stringResource(R.string.streak_day_description, dateLabel, stringResource(status))
            Column(Modifier.widthIn(min = FinDimens.smallTile).clearAndSetSemantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                Box(Modifier.size(FinDimens.smallTile)
                    .background(if (day.isActive) colors.yellow else colors.white, FinTheme.shapes.chip)
                    .border(FinDimens.borderWidth, if (isToday) colors.navy else if (day.isActive) colors.yellow else colors.line,
                        FinTheme.shapes.chip), contentAlignment = Alignment.Center) {
                    if (day.isActive) Icon(painterResource(R.drawable.ic_check), null, tint = colors.navy,
                        modifier = Modifier.size(FinDimens.iconSize))
                }
                Text(stringResource(names[day.date.dayOfWeek.ordinal]), style = FinTheme.typography.caption, color = colors.muted)
            }
        }
    }
}

internal fun streakPreviewProgress(days: Int = 5): StreakProgress {
    val today = LocalDate(2026, 11, 19)
    return CalculateStreakUseCase()(List(days) { today.minus(it, DateTimeUnit.DAY) }, today)
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(showBackground = true, widthDp = 320, fontScale = 2f)
@Composable
private fun StreakCardPreview() {
    FinDetectTheme {
        Column(verticalArrangement = Arrangement.spacedBy(FinSpacing.m)) {
            listOf(1, 5, 30).forEach { days ->
                StreakCard(streakPreviewProgress(days), loading = false, error = false, onRetry = {})
            }
        }
    }
}
