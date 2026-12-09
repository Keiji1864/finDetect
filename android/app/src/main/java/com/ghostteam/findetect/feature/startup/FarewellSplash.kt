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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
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
import kotlin.math.atan2
import kotlin.math.floor

private val HatWidth = 130.dp
private const val HatAspectRatio = 388f / 225f
private val MessageMaxWidth = 300.dp
private val TapeMaxWidth = 300.dp
private const val TapeViewportHeight = 335f
private const val TapeAspectRatio = 880f / TapeViewportHeight
/** How far the tape and magnifier are pulled up towards the message. */
private val TapePull = 16.dp

/** Reveals one message before returning the user to sign-in. */
@Composable
internal fun FarewellSplash(onFinished: () -> Unit) {
    val messageReveal = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        val motionEnabled = (coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f
        if (motionEnabled) {
            delay(120)
            messageReveal.animateTo(1f, tween(360))
        } else {
            messageReveal.snapTo(1f)
        }
        delay(1500)
        finish()
    }

    BackHandler(onBack = finish)
    FarewellFrame(R.string.farewell_see_you_soon) { messageReveal.value }
}

@Composable
private fun FarewellFrame(@StringRes message: Int, revealProgress: () -> Float = { 1f }) {
    val colors = FinTheme.colors
    Box(
        modifier = Modifier.fillMaxSize().background(colors.white)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
                revealProgress = revealProgress,
            )
            FarewellTape()
        }
    }
}

@Composable
private fun FarewellTape() {
    val navy = colorResource(R.color.launcher_icon_background)
    val yellow = colorResource(R.color.farewell_tape_yellow)
    val background = FinTheme.colors.white

    Box(
        modifier = Modifier.fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val pull = TapePull.roundToPx().coerceAtMost(placeable.height)
                layout(placeable.width, placeable.height - pull) { placeable.place(0, -pull) }
            }
            .drawBehind {
                if (size.isEmpty()) return@drawBehind

                val scale = size.height / TapeViewportHeight
                val diagonalCenter = Offset(center.x, 164f * scale)
                // Flatten the diagonal on wide screens so it stays within the illustration's height.
                val rise = minOf(size.width * 0.33f, 290f * scale)
                val angle = -atan2(rise, size.width) * (180f / Math.PI.toFloat())
                val stripePeriod = 110f * scale
                clipRect {
                    rotate(angle, pivot = diagonalCenter) {
                        drawTape(diagonalCenter.y, 36f * scale, stripePeriod, navy, yellow)
                    }

                    drawRect(background, Offset(0f, 142.5f * scale), Size(size.width, 58f * scale))
                    drawTape(171.5f * scale, 50f * scale, stripePeriod, navy, yellow)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_farewell_magnifier),
            contentDescription = null,
            modifier = Modifier.padding(horizontal = FinDimens.screenPadding)
                .widthIn(max = TapeMaxWidth).fillMaxWidth().aspectRatio(TapeAspectRatio),
        )
    }
}

private fun DrawScope.drawTape(centerY: Float, height: Float, stripePeriod: Float, navy: Color, yellow: Color) {
    // Let the rotated band overhang the viewport so its ends remain outside the screen.
    val left = -size.height
    val right = size.width + size.height
    val top = centerY - height / 2f
    val bottom = centerY + height / 2f
    drawRect(navy, Offset(left, top), Size(right - left, height))

    val slant = height * 0.8f
    val stripeWidth = stripePeriod / 2f
    val stripes = Path()
    var x = center.x + floor((left - center.x) / stripePeriod) * stripePeriod
    while (x < right) {
        stripes.moveTo(x, bottom)
        stripes.lineTo(x + slant, top)
        stripes.lineTo(x + slant + stripeWidth, top)
        stripes.lineTo(x + stripeWidth, bottom)
        stripes.close()
        x += stripePeriod
    }
    drawPath(stripes, yellow)
}

/**
 * Centered message that wraps between words only: if the longest word does not fit
 * the available width (large font scale, narrow screen), the font is shrunk to fit it.
 */
@Composable
private fun FarewellMessage(text: String, style: TextStyle, color: Color, revealProgress: () -> Float) {
    val measurer = rememberTextMeasurer()
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = FinDimens.screenPadding),
        contentAlignment = Alignment.Center,
    ) {
        val limit = minOf(maxWidth, MessageMaxWidth)
        val fitPx = with(LocalDensity.current) { limit.toPx() } * 0.96f
        val widest = text.split(' ').maxOf { word ->
            measurer.measure(word, style, softWrap = false, maxLines = 1).size.width
        }
        val scale = if (widest > fitPx) fitPx / widest else 1f
        Text(
            text = text,
            modifier = Modifier.widthIn(max = limit).drawWithContent {
                val progress = revealProgress()
                val layout = textLayout
                if (progress >= 1f) {
                    drawContent()
                } else if (progress > 0f && layout != null) {
                    for (line in 0 until layout.lineCount) {
                        val top = layout.getLineTop(line)
                        val bottom = layout.getLineBottom(line)
                        val offset = (bottom - top) * (1f - progress)
                        // Clip the translated line before it crosses its original bottom edge.
                        clipRect(top = top + offset, bottom = bottom) {
                            translate(top = offset) { this@drawWithContent.drawContent() }
                        }
                    }
                }
            },
            style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
            color = color,
            textAlign = TextAlign.Center,
            onTextLayout = { textLayout = it },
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
