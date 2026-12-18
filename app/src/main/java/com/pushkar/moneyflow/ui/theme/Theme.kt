package com.pushkar.moneyflow.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldPrimaryDark,
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = OnEmeraldPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSlateSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = OnSlateSecondaryContainerDark,
    tertiary = GoldTertiaryDark,
    onTertiary = OnGoldTertiaryDark,
    tertiaryContainer = GoldTertiaryContainerDark,
    onTertiaryContainer = OnGoldTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF47000A),
    errorContainer = Color(0xFF690012),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldPrimaryLight,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = OnEmeraldPrimaryContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = OnSlateSecondaryLight,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = OnSlateSecondaryContainerLight,
    tertiary = GoldTertiaryLight,
    onTertiary = OnGoldTertiaryLight,
    tertiaryContainer = GoldTertiaryContainerLight,
    onTertiaryContainer = OnGoldTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private const val THEME_TRANSITION_DURATION_MS = 360

@Composable
private fun animatedThemeColor(targetValue: Color, label: String): Color {
    return animateColorAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = THEME_TRANSITION_DURATION_MS),
        label = label
    ).value
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animatedThemeColor(target.primary, "theme_primary"),
        onPrimary = animatedThemeColor(target.onPrimary, "theme_onPrimary"),
        primaryContainer = animatedThemeColor(target.primaryContainer, "theme_primaryContainer"),
        onPrimaryContainer = animatedThemeColor(target.onPrimaryContainer, "theme_onPrimaryContainer"),
        inversePrimary = animatedThemeColor(target.inversePrimary, "theme_inversePrimary"),
        secondary = animatedThemeColor(target.secondary, "theme_secondary"),
        onSecondary = animatedThemeColor(target.onSecondary, "theme_onSecondary"),
        secondaryContainer = animatedThemeColor(target.secondaryContainer, "theme_secondaryContainer"),
        onSecondaryContainer = animatedThemeColor(target.onSecondaryContainer, "theme_onSecondaryContainer"),
        tertiary = animatedThemeColor(target.tertiary, "theme_tertiary"),
        onTertiary = animatedThemeColor(target.onTertiary, "theme_onTertiary"),
        tertiaryContainer = animatedThemeColor(target.tertiaryContainer, "theme_tertiaryContainer"),
        onTertiaryContainer = animatedThemeColor(target.onTertiaryContainer, "theme_onTertiaryContainer"),
        background = animatedThemeColor(target.background, "theme_background"),
        onBackground = animatedThemeColor(target.onBackground, "theme_onBackground"),
        surface = animatedThemeColor(target.surface, "theme_surface"),
        onSurface = animatedThemeColor(target.onSurface, "theme_onSurface"),
        surfaceVariant = animatedThemeColor(target.surfaceVariant, "theme_surfaceVariant"),
        onSurfaceVariant = animatedThemeColor(target.onSurfaceVariant, "theme_onSurfaceVariant"),
        surfaceTint = animatedThemeColor(target.surfaceTint, "theme_surfaceTint"),
        inverseSurface = animatedThemeColor(target.inverseSurface, "theme_inverseSurface"),
        inverseOnSurface = animatedThemeColor(target.inverseOnSurface, "theme_inverseOnSurface"),
        error = animatedThemeColor(target.error, "theme_error"),
        onError = animatedThemeColor(target.onError, "theme_onError"),
        errorContainer = animatedThemeColor(target.errorContainer, "theme_errorContainer"),
        onErrorContainer = animatedThemeColor(target.onErrorContainer, "theme_onErrorContainer"),
        outline = animatedThemeColor(target.outline, "theme_outline"),
        outlineVariant = animatedThemeColor(target.outlineVariant, "theme_outlineVariant"),
        scrim = animatedThemeColor(target.scrim, "theme_scrim"),
        surfaceBright = animatedThemeColor(target.surfaceBright, "theme_surfaceBright"),
        surfaceDim = animatedThemeColor(target.surfaceDim, "theme_surfaceDim"),
        surfaceContainer = animatedThemeColor(target.surfaceContainer, "theme_surfaceContainer"),
        surfaceContainerHigh = animatedThemeColor(target.surfaceContainerHigh, "theme_surfaceContainerHigh"),
        surfaceContainerHighest = animatedThemeColor(target.surfaceContainerHighest, "theme_surfaceContainerHighest"),
        surfaceContainerLow = animatedThemeColor(target.surfaceContainerLow, "theme_surfaceContainerLow"),
        surfaceContainerLowest = animatedThemeColor(target.surfaceContainerLowest, "theme_surfaceContainerLowest")
    )
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

@Composable
fun MoneyFlowTheme(
    themeMode: String = "SYSTEM",
    dynamicColorEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode.uppercase()) {
        "DARK" -> true
        "LIGHT" -> false
        else -> systemDark
    }

    val context = LocalContext.current
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val targetColorScheme = when {
        dynamicColorEnabled && supportsDynamicColor && useDarkTheme -> dynamicDarkColorScheme(context)
        dynamicColorEnabled && supportsDynamicColor && !useDarkTheme -> dynamicLightColorScheme(context)
        useDarkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val animatedColorScheme = animateColorScheme(target = targetColorScheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = animatedColorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MoneyFlowTheme(
        themeMode = if (darkTheme) "DARK" else "LIGHT",
        dynamicColorEnabled = dynamicColor,
        content = content
    )
}
