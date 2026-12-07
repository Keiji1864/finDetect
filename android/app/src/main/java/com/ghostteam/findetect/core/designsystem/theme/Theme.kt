package com.ghostteam.findetect.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity

private val LocalEnhancedReadability = staticCompositionLocalOf { false }

/**
 * Светлая тема FinDetect. [enhancedReadability] увеличивает подписи и усиливает контраст текста.
 */
@Composable
fun FinDetectTheme(enhancedReadability: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (enhancedReadability) ReadableFinColors else LightFinColors
    val typography = if (enhancedReadability) ReadableFinTypography else FinTypography()
    val shapes = FinShapes()

    val materialScheme = lightColorScheme(
        primary = colors.navy,
        primaryContainer = colors.yellow,
        onPrimaryContainer = colors.navy,
        inversePrimary = colors.yellow,
        tertiary = colors.navy,
        onTertiary = colors.white,
        tertiaryContainer = colors.cream,
        onTertiaryContainer = colors.navy,
        surfaceTint = colors.white,
        surfaceDim = colors.paper,
        surfaceBright = colors.white,
        surfaceContainerLowest = colors.white,
        surfaceContainerLow = colors.white,
        surfaceContainer = colors.white,
        surfaceContainerHigh = colors.white,
        surfaceContainerHighest = colors.paper,
        inverseSurface = colors.navy,
        inverseOnSurface = colors.white,
        errorContainer = colors.cream,
        onErrorContainer = colors.red,
        onPrimary = colors.white,
        secondary = colors.navy,
        onSecondary = colors.white,
        secondaryContainer = colors.cream,
        onSecondaryContainer = colors.navy,
        background = colors.paper,
        onBackground = colors.navy,
        surface = colors.white,
        onSurface = colors.navy,
        surfaceVariant = colors.paper,
        onSurfaceVariant = colors.muted,
        outline = colors.line,
        outlineVariant = colors.line,
        error = colors.red,
        onError = colors.white,
        scrim = colors.navy,
    )

    CompositionLocalProvider(
        LocalEnhancedReadability provides enhancedReadability,
        LocalFinColors provides colors,
        LocalFinTypography provides typography,
        LocalFinShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = typography.toMaterial(),
            shapes = shapes.toMaterial(),
            content = content,
        )
    }
}

object FinTheme {
    val enhancedReadability: Boolean
        @Composable @ReadOnlyComposable get() = LocalEnhancedReadability.current

    /** Extra space for labels and values when either the app or the system enlarges text. */
    val largeTextLayout: Boolean
        @Composable @ReadOnlyComposable get() = enhancedReadability || LocalDensity.current.fontScale >= 1.4f

    val colors: FinColors
        @Composable @ReadOnlyComposable get() = LocalFinColors.current
    val typography: FinTypography
        @Composable @ReadOnlyComposable get() = LocalFinTypography.current
    val shapes: FinShapes
        @Composable @ReadOnlyComposable get() = LocalFinShapes.current
}
