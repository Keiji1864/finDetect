package com.ghostteam.findetect.feature.startup

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.layout


private val HatWidth = 130.dp
private const val HatAspectRatio = 388f / 225f
private val MessageMaxWidth = 300.dp
private val TapeMaxWidth = 300.dp
private const val TapeAspectRatio = 880f / 335f
/** How far the tape and magnifier are pulled up towards the message. */
private val TapePull = 16.dp

/** Reveals one message before returning the user to sign-in. */
@Composable
internal fun FarewellSplash(onFinished: () -> Unit) {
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
    FarewellFrame(R.string.farewell_see_you_soon, Modifier.graphicsLayer { alpha = opacity.value })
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_farewell_hat),
                contentDescription = null,
                modifier = Modifier.width(HatWidth).aspectRatio(HatAspectRatio),
            )
            FarewellMessage(
                text = stringResource(message),
                style = FinTheme.typography.title.copy(fontSize = 44.sp, lineHeight = 46.sp),
                color = colors.navy,
            )
            Image(
                painter = painterResource(R.drawable.ic_farewell_tape),
                contentDescription = null,
                modifier = Modifier.widthIn(max = TapeMaxWidth).fillMaxWidth().aspectRatio(TapeAspectRatio)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val pull = TapePull.roundToPx().coerceAtMost(placeable.height)
                        layout(placeable.width, placeable.height - pull) { placeable.place(0, -pull) }
                    },
            )
        }
    }
}

/**
 * Centered message that wraps between words only: if the longest word does not fit
 * the available width (large font scale, narrow screen), the font is shrunk to fit it.
 */
@Composable
private fun FarewellMessage(text: String, style: TextStyle, color: Color) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val limit = minOf(maxWidth, MessageMaxWidth)
        val fitPx = with(LocalDensity.current) { limit.toPx() } * 0.96f
        val widest = text.split(' ').maxOf { word ->
            measurer.measure(word, style, softWrap = false, maxLines = 1).size.width
        }
        val scale = if (widest > fitPx) fitPx / widest else 1f
        Text(
            text = text,
            modifier = Modifier.widthIn(max = limit),
            style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
            color = color,
            textAlign = TextAlign.Center,
        )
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