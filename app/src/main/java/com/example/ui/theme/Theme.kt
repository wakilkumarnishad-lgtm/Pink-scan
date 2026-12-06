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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppThemeMode
import com.example.data.model.PinkAccentPreset

val PinkScanShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PinkScanTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    accentPreset: PinkAccentPreset = PinkAccentPreset.SIGNATURE_PINK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val (primary, secondary, lightContainer, lightBorder) = when (accentPreset) {
        PinkAccentPreset.SIGNATURE_PINK -> QuadColor(PinkPrimary, PinkDark, PinkLight, BorderPink)
        PinkAccentPreset.BERRY_ORCHID -> QuadColor(BerryPrimary, BerryDark, BerryLight, BerryBorder)
        PinkAccentPreset.ROSE_CORAL -> QuadColor(CoralPrimary, CoralDark, CoralLight, CoralBorder)
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = PinkDarkContainer,
            onPrimaryContainer = PinkOnDarkContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = DarkSurfaceElevated,
            onSecondaryContainer = PinkOnDarkContainer,
            tertiary = PinkLight,
            onTertiary = PrimaryText,
            background = DarkBg,
            onBackground = DarkTextPrimary,
            surface = DarkSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurfaceElevated,
            onSurfaceVariant = DarkTextSecondary,
            surfaceContainerLowest = DarkBg,
            surfaceContainerLow = DarkSurface,
            surfaceContainer = DarkSurface,
            surfaceContainerHigh = DarkSurfaceElevated,
            surfaceContainerHighest = Color(0xFF35283B),
            outline = DarkBorder,
            outlineVariant = DarkBorder,
            error = ErrorRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = lightContainer,
            onPrimaryContainer = secondary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = SurfaceTintLight,
            onSecondaryContainer = PrimaryText,
            tertiary = PinkDeep,
            onTertiary = Color.White,
            background = PinkSoftBg,
            onBackground = PrimaryText,
            surface = SurfaceWhite,
            onSurface = PrimaryText,
            surfaceVariant = SurfaceTintLight,
            onSurfaceVariant = SecondaryText,
            surfaceContainerLowest = SurfaceWhite,
            surfaceContainerLow = PinkSoftBg,
            surfaceContainer = SurfaceWhite,
            surfaceContainerHigh = SurfaceTintLight,
            surfaceContainerHighest = lightContainer,
            outline = lightBorder,
            outlineVariant = lightBorder,
            error = ErrorRed,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PinkScanTypography,
        shapes = PinkScanShapes,
        content = content
    )
}

private data class QuadColor(
    val primary: Color,
    val secondary: Color,
    val lightContainer: Color,
    val border: Color
)
