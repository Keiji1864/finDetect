package com.ghostteam.findetect.feature.startup

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import kotlin.math.hypot
import kotlin.math.pow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val IntroMillis = 1080
private const val MinimumLoadingMillis = 620L
private const val RevealMillis = 220
private val BrandSize = 144.dp

/** Plays once while the next screen is prepared behind the yellow startup surface. */
@Composable
internal fun StartupSplash(ready: Boolean, onFinished: () -> Unit, onExit: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val opacity = remember { Animatable(1f) }
    val progressState = progress.asState()
    val loading by remember { derivedStateOf { progressState.value >= 1f } }
    val nextScreenReady by rememberUpdatedState(ready)
    val finish by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        val motionEnabled = (coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f
        if (motionEnabled) {
            progress.animateTo(1f, tween(IntroMillis, easing = LinearEasing))
            delay(MinimumLoadingMillis)
        } else {
            progress.snapTo(1f)
        }
        snapshotFlow { nextScreenReady }.first { it }
        opacity.animateTo(0f, tween(RevealMillis))
        finish()
    }

    BackHandler(onBack = onExit)
    StartupSplashFrame(
        progress = progressState,
        loading = loading,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = opacity.value }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    )
}

@Composable
private fun StartupSplashFrame(progress: State<Float>, loading: Boolean, modifier: Modifier = Modifier) {
    val colors = FinTheme.colors
    Box(modifier.fillMaxSize().background(colors.yellow)) {
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.align(Alignment.Center)
                    .offset(y = 84.dp)
                    .width(84.dp)
                    .height(3.dp),
                color = colors.navy,
                trackColor = colors.navy.copy(alpha = 0.18f),
                strokeCap = StrokeCap.Round,
            )
        } else {
            StartupBrandIcon(progress)
            CenteredLens(progress)
        }
    }
}

@Composable
private fun BoxScope.StartupBrandIcon(progress: State<Float>) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { BrandSize.roundToPx() }
    val bitmap = remember(context, pixels) {
        checkNotNull(context.getDrawable(R.mipmap.ic_launcher)).toBitmap(pixels, pixels).asImageBitmap()
    }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = Modifier.align(Alignment.Center).size(BrandSize)
            .graphicsLayer { alpha = 1f - progress.value.between(0.16f, 0.24f) },
    )
}

@Composable
private fun CenteredLens(progress: State<Float>) {
    val colors = FinTheme.colors
    val lensFrame = painterResource(R.drawable.ic_magnifier)
    val frameTint = remember(colors.navy) { ColorFilter.tint(colors.navy) }
    Canvas(Modifier.fillMaxSize()) {
        val time = progress.value
        val opacity = time.between(0.21f, 0.33f) * (1f - time.between(0.91f, 1f))
        if (opacity <= 0f) return@Canvas

        // The circular opening in ic_magnifier is centered at (7, 7) with radius 4.5 in its 16×16 viewport.
        val frameSize = minOf(112.dp.toPx(), size.minDimension * 0.42f)
        if (frameSize <= 0f) return@Canvas
        val assetCenter = frameSize * 7f / 16f
        val baseApertureRadius = frameSize * 4.5f / 16f
        val viewportRadius = hypot(center.x, center.y)
        val finalScale = (viewportRadius + 2.dp.toPx()) / baseApertureRadius
        val zoom = FastOutLinearInEasing.transform(time.between(0.46f, 0.91f))
        val lensScale = finalScale.pow(zoom)
        val glassRadius = baseApertureRadius * lensScale

        drawCircle(
            brush = Brush.radialGradient(listOf(colors.yellow, lerp(colors.yellow, colors.cream, 0.62f)), center, glassRadius),
            radius = glassRadius + 0.5f,
            alpha = opacity,
        )
        val reflectionOpacity = (1f - time.between(0.43f, 0.60f)) * opacity
        if (reflectionOpacity > 0f) {
            val reflectionRadius = glassRadius * 0.70f
            drawArc(
                color = colors.white.copy(alpha = 0.75f * reflectionOpacity),
                startAngle = 218f,
                sweepAngle = 62f,
                useCenter = false,
                topLeft = center - Offset(reflectionRadius, reflectionRadius),
                size = Size(reflectionRadius * 2f, reflectionRadius * 2f),
                style = Stroke(width = 1.5.dp.toPx() * lensScale, cap = StrokeCap.Round),
            )
        }
        // Anchor the mirrored asset at the exact center of the viewport.
        scale(-lensScale, lensScale, pivot = center) {
            translate(center.x - assetCenter, center.y - assetCenter) {
                with(lensFrame) { draw(Size(frameSize, frameSize), alpha = opacity, colorFilter = frameTint) }
            }
        }
    }
}

private fun Float.between(start: Float, end: Float): Float = ((this - start) / (end - start)).coerceIn(0f, 1f)

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StartupSplashPreview() {
    FinDetectTheme {
        val progress = remember { mutableFloatStateOf(0.42f) }
        StartupSplashFrame(progress, loading = false)
    }
}
