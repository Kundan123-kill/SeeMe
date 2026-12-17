package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class KsExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val primaryPressed: Color,
    val surfaceSubtle: Color,
    val brandNavy: Color,
    val isDark: Boolean,
)

private val LightExtendedColors = KsExtendedColors(
    success = SuccessGreen,
    successContainer = SuccessContainerLight,
    warning = WarningAmber,
    warningContainer = WarningContainerLight,
    danger = DangerRed,
    dangerContainer = DangerContainerLight,
    primaryPressed = AccentBluePressed,
    surfaceSubtle = LightSurfaceSubtle,
    brandNavy = BrandNavy,
    isDark = false,
)

private val DarkExtendedColors = KsExtendedColors(
    success = SuccessGreen,
    successContainer = SuccessContainerDark,
    warning = WarningAmber,
    warningContainer = WarningContainerDark,
    danger = DangerRed,
    dangerContainer = DangerContainerDark,
    primaryPressed = AccentBluePressed,
    surfaceSubtle = DarkSurfaceSubtle,
    brandNavy = BrandNavy,
    isDark = true,
)

val LocalKsColors = staticCompositionLocalOf { LightExtendedColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

private val SeemeLightColorScheme = lightColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    primaryContainer = AccentTintLight,
    onPrimaryContainer = AccentOnTintLight,
    secondary = LightTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceSubtle,
    onSecondaryContainer = LightTextPrimary,
    tertiary = BrandNavy,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSubtle,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceSubtle,
    surfaceContainerHighest = LightBorder,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerRed,
)

private val SeemeDarkColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    primaryContainer = AccentTintDark,
    onPrimaryContainer = AccentOnTintDark,
    secondary = DarkTextSecondary,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceSubtle,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = AccentBluePressed,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceSubtle,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceSubtle,
    surfaceContainerHighest = DarkBorder,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainerDark,
    onErrorContainer = Color(0xFFF6A5A8),
)

val SeemeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun KsMeetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SeemeDarkColorScheme else SeemeLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalKsColors provides extendedColors,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KsMeetTypography,
            shapes = SeemeShapes,
            content = content,
        )
    }
}

fun motionDuration(defaultMs: Int, reduceMotion: Boolean): Int =
    if (reduceMotion) 0 else defaultMs

fun <T> seemeTween(defaultMs: Int = 180, reduceMotion: Boolean): TweenSpec<T> =
    tween(durationMillis = motionDuration(defaultMs, reduceMotion), easing = FastOutSlowInEasing)
