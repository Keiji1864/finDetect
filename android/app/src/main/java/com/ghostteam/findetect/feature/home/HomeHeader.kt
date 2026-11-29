package com.ghostteam.findetect.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinButton
import com.ghostteam.findetect.core.designsystem.component.FinButtonStyle
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.XpProgress
import com.ghostteam.findetect.feature.gamification.XpProgressUiState
import com.ghostteam.findetect.feature.gamification.titleRes
import java.text.NumberFormat

/** Профиль на Главном с кольцом прогресса текущего уровня. */
@Composable
internal fun HomeProfileCard(
    userName: String,
    xp: XpProgressUiState?,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val progress = xp?.takeUnless { it.loading || it.error }?.progress
    val colors = FinTheme.colors
    val type = FinTheme.typography

    FinCard(onClick = onOpen) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
        ) {
            ProfileAvatar(progress)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                Text(userName, style = type.sectionTitle, color = colors.navy, maxLines = 2, overflow = TextOverflow.Ellipsis)
                when {
                    xp == null -> Unit
                    xp.error -> {
                        Text(stringResource(R.string.xp_read_error), style = type.caption, color = colors.red)
                        FinButton(stringResource(R.string.finance_retry), onRetry, style = FinButtonStyle.Secondary)
                    }
                    progress == null -> Text(stringResource(R.string.finance_loading), style = type.caption, color = colors.muted)
                    else -> {
                        Text(
                            stringResource(R.string.xp_level_title, progress.level, stringResource(progress.title.titleRes())),
                            style = type.captionMedium,
                            color = colors.muted,
                        )
                        Text(
                            if (progress.isMaxLevel) stringResource(R.string.xp_max_level)
                            else stringResource(R.string.xp_level_progress, progress.xpInCurrentLevel, checkNotNull(progress.xpForCurrentLevel)),
                            style = type.caption,
                            color = colors.navy,
                        )
                        if (progress.isMaxLevel) {
                            Text(stringResource(R.string.xp_total, progress.totalXp), style = type.caption, color = colors.muted)
                        }
                    }
                }
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.ui_profile_title),
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ProfileAvatar(progress: XpProgress?) {
    val colors = FinTheme.colors
    Box(
        modifier = Modifier.size(56.dp).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (progress != null) {
            CircularProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier.fillMaxSize(),
                color = colors.navy,
                trackColor = colors.line,
                strokeWidth = 4.dp,
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
            )
        }
        Box(
            modifier = Modifier.size(FinDimens.rowIconTile).background(colors.cream, FinTheme.shapes.round),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_user),
                contentDescription = null,
                tint = colors.navy,
                modifier = Modifier.size(FinDimens.iconSize),
            )
        }
        if (progress != null) {
            val shape = FinTheme.shapes.round
            Box(
                modifier = Modifier.align(Alignment.BottomEnd)
                    .sizeIn(minWidth = 20.dp, minHeight = 20.dp)
                    .background(colors.yellow, shape)
                    .border(FinDimens.borderWidth, colors.white, shape)
                    .padding(horizontal = FinSpacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(localizedNumber(progress.level), style = FinTheme.typography.captionMedium, color = colors.navy, maxLines = 1)
            }
        }
    }
}

/** Короткий индикатор серии в шапке, открывающий её подробный экран. */
@Composable
internal fun HomeStreakChip(
    count: Int?,
    failed: Boolean,
    onOpen: () -> Unit,
) {
    val colors = FinTheme.colors
    val shape = FinTheme.shapes.chip
    val description = when {
        failed -> stringResource(R.string.streak_read_error)
        count != null -> pluralStringResource(R.plurals.streak_tracking_days, count, count)
        else -> stringResource(R.string.finance_loading)
    }
    Box(
        modifier = Modifier
            .sizeIn(minWidth = FinDimens.buttonHeight, minHeight = FinDimens.buttonHeight)
            .clip(shape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.streak_title), onClick = onOpen)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics {}
                .background(colors.cream, shape)
                .padding(horizontal = FinSpacing.s, vertical = FinSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(FinSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_flame),
                contentDescription = null,
                tint = if (failed) colors.muted else colors.navy,
                modifier = Modifier.size(18.dp),
            )
            if (count != null) {
                Text(localizedNumber(count), style = FinTheme.typography.captionMedium, color = colors.navy, maxLines = 1)
            } else if (!failed) {
                CircularProgressIndicator(Modifier.size(12.dp), color = colors.navy, strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun localizedNumber(value: Int): String =
    NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(value)
