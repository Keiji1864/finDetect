package com.ghostteam.findetect.feature.achievements

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.component.FinCard
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.domain.model.AchievementCode
import com.ghostteam.findetect.domain.model.AchievementRules
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Shows the first queued achievement below the status bar while the app is in use. */
@Composable
internal fun AchievementBannerHost(
    code: AchievementCode?,
    onDismiss: (AchievementCode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val accessibility = LocalAccessibilityManager.current
    val dismissCurrent by rememberUpdatedState(onDismiss)
    var visible by remember { mutableStateOf<AchievementCode?>(null) }
    LaunchedEffect(code, lifecycle, accessibility) {
        visible = code
        if (code != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(accessibility?.calculateRecommendedTimeoutMillis(5_000, containsText = true) ?: 5_000)
                dismissCurrent(code)
            }
        }
    }

    AnimatedContent(
        targetState = visible,
        modifier = modifier.statusBarsPadding().padding(horizontal = FinSpacing.m, vertical = FinSpacing.s)
            .widthIn(max = 420.dp),
        contentAlignment = Alignment.TopCenter,
        transitionSpec = {
            (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
        },
        label = "Achievement banner",
    ) { badge ->
        if (badge != null) AchievementBanner(badge) { dismissCurrent(badge) }
    }
}

@Composable
private fun AchievementBanner(code: AchievementCode, onDismiss: () -> Unit) {
    var offset by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val threshold = with(density) { 40.dp.toPx() }
    val dismissLabel = stringResource(R.string.achievement_dismiss_banner)
    val colors = FinTheme.colors
    val type = FinTheme.typography
    FinCard(
        modifier = Modifier
            .offset { IntOffset(0, offset.roundToInt()) }
            .shadow(8.dp, FinTheme.shapes.r12)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { offset = (offset + it).coerceAtMost(0f) },
                onDragStopped = { if (offset <= -threshold) onDismiss() else offset = 0f },
            )
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                dismiss(dismissLabel) { onDismiss(); true }
            },
        borderColor = colors.line,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val showIllustration = maxWidth >= 290.dp && density.fontScale <= 1.3f
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinSpacing.m),
            ) {
                Box(
                    Modifier.size(44.dp).background(colors.yellow, FinTheme.shapes.r12),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(code.iconRes()), null, Modifier.size(24.dp), tint = colors.navy)
                    if (!showIllustration) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp)
                                .size(20.dp).background(colors.cream, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_magnifier), null, Modifier.size(13.dp), tint = colors.navy)
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FinSpacing.xs)) {
                    Text(stringResource(R.string.achievement_unlocked), color = colors.muted, style = type.caption)
                    Text(stringResource(code.nameRes()), color = colors.navy, style = type.label)
                    Text(
                        stringResource(R.string.achievement_reward, AchievementRules.rewards.getValue(code)),
                        color = colors.navy,
                        style = type.captionMedium,
                    )
                }
                if (showIllustration) AchievementBannerIllustration()
            }
        }
    }
}

@Composable
private fun AchievementBannerIllustration() {
    val colors = FinTheme.colors
    Box(Modifier.size(width = 60.dp, height = 52.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(46.dp).background(colors.cream, CircleShape))
        Icon(
            painterResource(R.drawable.ic_magnifier),
            contentDescription = null,
            modifier = Modifier.size(32.dp).rotate(-16f),
            tint = colors.navy,
        )
        Icon(
            painterResource(R.drawable.ic_spark),
            contentDescription = null,
            modifier = Modifier.align(Alignment.TopEnd).size(16.dp),
            tint = colors.navy.copy(alpha = 0.62f),
        )
        Icon(
            painterResource(R.drawable.ic_spark),
            contentDescription = null,
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 2.dp).size(10.dp),
            tint = colors.navy.copy(alpha = 0.42f),
        )
    }
}

@Preview(showBackground = true, widthDp = 390)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.8f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AchievementBannerPreview() {
    FinDetectTheme {
        Box(Modifier.padding(FinSpacing.m)) {
            AchievementBanner(AchievementCode.BACK_IN_ACTION) {}
        }
    }
}
