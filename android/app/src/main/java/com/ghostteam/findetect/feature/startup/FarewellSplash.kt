package com.ghostteam.findetect.feature.startup

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinSpacing
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import kotlinx.coroutines.delay

private val farewellMessages = listOf(
    R.string.farewell_see_you_soon,
    R.string.farewell_glad_to_see_you,
    R.string.farewell_come_back_soon,
)

/** Reveals one message before returning the user to sign-in. */
@Composable
internal fun FarewellSplash(onFinished: () -> Unit) {
    val message = rememberSaveable { farewellMessages.random() }
    val opacity = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        val motionEnabled = (coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f
        if (motionEnabled) {
            delay(120)
            opacity.animateTo(1f, tween(360))
        } else {
            opacity.snapTo(1f)
        }
        delay(1500)
        finish()
    }

    BackHandler(onBack = finish)
    FarewellFrame(message, Modifier.graphicsLayer { alpha = opacity.value })
}

@Composable
private fun FarewellFrame(@StringRes message: Int, contentModifier: Modifier = Modifier) {
    val colors = FinTheme.colors
    Box(
        modifier = Modifier.fillMaxSize().background(colors.white).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = contentModifier.widthIn(max = 420.dp).fillMaxWidth()
                .padding(horizontal = FinDimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(FinSpacing.xs),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_farewell_hat),
                contentDescription = null,
                modifier = Modifier.align(Alignment.Start).size(width = 100.dp, height = 56.dp),
            )
            Text(
                text = stringResource(message),
                modifier = Modifier.fillMaxWidth(),
                style = FinTheme.typography.title,
                color = colors.navy,
                textAlign = TextAlign.Center,
            )
            Image(
                painter = painterResource(R.drawable.ic_farewell_magnifier),
                contentDescription = null,
                modifier = Modifier.align(Alignment.End).size(64.dp),
                colorFilter = ColorFilter.tint(colors.navy),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun FarewellSplashPreview() {
    FinDetectTheme { FarewellFrame(R.string.farewell_see_you_soon) }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.4f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FarewellSplashLongMessagePreview() {
    FinDetectTheme { FarewellFrame(R.string.farewell_glad_to_see_you) }
}
