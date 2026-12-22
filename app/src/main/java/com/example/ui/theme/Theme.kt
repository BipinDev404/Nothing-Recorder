package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val NothingDarkColorScheme = darkColorScheme(
    primary = NothingRed,
    onPrimary = NothingWhite,
    primaryContainer = NothingDarkSurface,
    onPrimaryContainer = NothingWhite,
    secondary = NothingWhite,
    onSecondary = NothingBlack,
    secondaryContainer = NothingDarkBorder,
    onSecondaryContainer = NothingWhite,
    tertiary = NothingGrey,
    onTertiary = NothingBlack,
    background = NothingBlack,
    onBackground = NothingWhite,
    surface = NothingBlack,
    onSurface = NothingWhite,
    surfaceVariant = NothingDarkSurface,
    onSurfaceVariant = NothingGrey,
    surfaceContainerLowest = NothingBlack,
    surfaceContainerLow = NothingDarkSurfaceAlt,
    surfaceContainer = NothingDarkSurface,
    surfaceContainerHigh = NothingDarkBorder,
    surfaceContainerHighest = NothingDarkBorder,
    outline = NothingDarkBorder,
    outlineVariant = ColorTokens.DarkDotGrid,
    error = NothingRed,
    onError = NothingWhite
)

private val NothingLightColorScheme = lightColorScheme(
    primary = NothingRed,
    onPrimary = NothingWhite,
    primaryContainer = NothingLightSurface,
    onPrimaryContainer = NothingBlack,
    secondary = NothingBlack,
    onSecondary = NothingWhite,
    secondaryContainer = NothingLightGrey,
    onSecondaryContainer = NothingBlack,
    tertiary = NothingGrey,
    onTertiary = NothingWhite,
    background = NothingWhite,
    onBackground = NothingBlack,
    surface = NothingWhite,
    onSurface = NothingBlack,
    surfaceVariant = NothingLightSurface,
    onSurfaceVariant = NothingGrey,
    surfaceContainerLowest = NothingWhite,
    surfaceContainerLow = NothingLightSurface,
    surfaceContainer = NothingLightGrey,
    surfaceContainerHigh = NothingLightGrey,
    surfaceContainerHighest = NothingLightBorder,
    outline = NothingLightBorder,
    outlineVariant = ColorTokens.LightDotGrid,
    error = NothingRed,
    onError = NothingWhite
)

private object ColorTokens {
    val DarkDotGrid = androidx.compose.ui.graphics.Color(0xFF242424)
    val LightDotGrid = androidx.compose.ui.graphics.Color(0xFFDCDCDC)
}

val NothingShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(50)
)

@Composable
fun NothingRecorderTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) NothingDarkColorScheme else NothingLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NothingTypography,
        shapes = NothingShapes,
        content = content
    )
}
