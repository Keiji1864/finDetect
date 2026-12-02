package com.ghostteam.findetect.feature.profile

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.XpProgress
import com.ghostteam.findetect.domain.usecase.CalculateXpProgressUseCase
import com.ghostteam.findetect.feature.gamification.XpProgressUiState

private val RingWidth = 8.dp
private val RingGap = 8.dp
private val BadgeSize = 28.dp
private val BadgeBorder = 2.dp

/**
 * Аватар профиля 88 dp (Figma «Профиль»): кольцо опыта текущего уровня (navy по line, от 12 часов по часовой),
 * внутри круг cream 56 dp с иконкой и жёлтый значок уровня справа внизу.
 * [xp] = null (игровые элементы выключены) — просто круг cream без кольца и значка.
 * Пока опыт грузится или не прочитался, кольцо пустое и значка нет: уровень 0 не выдумываем.
 */
@Composable
internal fun ProfileAvatar(xp: XpProgressUiState?, modifier: Modifier = Modifier) {
    val colors = FinTheme.colors
    val progress = if (xp != null && !xp.loading && !xp.error) xp.progress else null
    val inner = if (xp != null) FinDimens.avatarProfile - (RingWidth + RingGap) * 2 else FinDimens.avatarProfile
    Box(modifier.size(FinDimens.avatarProfile), contentAlignment = Alignment.Center) {
        if (xp != null) ExperienceRing(progress, Modifier.fillMaxSize())
        Box(
            Modifier.size(inner).clip(FinTheme.shapes.round).background(colors.cream),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_user), null, tint = colors.navy,
                modifier = Modifier.size(if (xp != null) 32.dp else 40.dp),
            )
        }
        if (progress != null) {
            LevelBadge(progress.level, Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 2.dp))
        }
    }
}

@Composable
private fun ExperienceRing(progress: XpProgress?, modifier: Modifier = Modifier) {
    val track = FinTheme.colors.line
    val arc = FinTheme.colors.navy
    val fraction = progress?.progressFraction?.coerceIn(0f, 1f) ?: 0f
    val description = when {
        progress == null -> null
        progress.isMaxLevel -> stringResource(R.string.xp_max_accessibility, progress.totalXp)
        else -> stringResource(
            R.string.xp_progress_accessibility, progress.xpInCurrentLevel,
            checkNotNull(progress.xpForCurrentLevel), checkNotNull(progress.xpToNextLevel),
        )
    }
    val semanticsModifier = if (description == null) Modifier else Modifier.semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
    }
    Canvas(modifier.then(semanticsModifier)) {
        val stroke = RingWidth.toPx()
        val topLeft = Offset(stroke / 2, stroke / 2)
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        if (fraction > 0f) drawArc(arc, -90f, 360f * fraction, false, topLeft, arcSize, style = Stroke(stroke))
    }
}

@Composable
private fun LevelBadge(level: Int, modifier: Modifier = Modifier) {
    val colors = FinTheme.colors
    Box(
        modifier.size(BadgeSize)
            .background(colors.white, FinTheme.shapes.round)
            .padding(BadgeBorder)
            .background(colors.yellow, FinTheme.shapes.round),
        contentAlignment = Alignment.Center,
    ) {
        Text(level.toString(), style = FinTheme.typography.label.copy(fontWeight = FontWeight.SemiBold), color = colors.navy)
    }
}

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProfileAvatarPreview() {
    FinDetectTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProfileAvatar(XpProgressUiState(CalculateXpProgressUseCase()(250L), loading = false))
            ProfileAvatar(XpProgressUiState(CalculateXpProgressUseCase()(6_000L), loading = false))
            ProfileAvatar(XpProgressUiState())
            ProfileAvatar(null)
        }
    }
}