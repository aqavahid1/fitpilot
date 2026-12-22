package com.fitpilot.fitness.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val FitPilotLightScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlueSoft,
    onPrimaryContainer = PrimaryBlueDeep,
    secondary = SecondaryPurple,
    onSecondary = Color.White,
    secondaryContainer = SecondaryPurpleSoft,
    onSecondaryContainer = DarkNavyText,
    tertiary = GreenSuccess,
    onTertiary = Color.White,
    tertiaryContainer = GreenSuccessSoft,
    onTertiaryContainer = DarkNavyText,
    background = CanvasOffWhite,
    onBackground = DarkNavyText,
    surface = SurfaceWhite,
    onSurface = DarkNavyText,
    surfaceVariant = BackgroundSubtle,
    onSurfaceVariant = MutedNavyText,
    outline = BorderBlueTint,
    outlineVariant = DividerSoft,
    error = RedDanger,
    onError = Color.White,
    errorContainer = RedDangerSoft,
    onErrorContainer = RedDanger
)

private val FitPilotDarkScheme = darkColorScheme(
    primary = PlayerAccentBlue,
    onPrimary = Color.White,
    primaryContainer = PlayerDarkSurfaceHigh,
    onPrimaryContainer = PlayerTextPrimary,
    secondary = Color(0xFF818CF8),
    onSecondary = DarkBackground,
    secondaryContainer = Color(0xFF232B52),
    onSecondaryContainer = PlayerTextPrimary,
    tertiary = Color(0xFF34D399),
    onTertiary = DarkBackground,
    tertiaryContainer = Color(0xFF103828),
    onTertiaryContainer = PlayerTextPrimary,
    background = PlayerDarkBg,
    onBackground = PlayerTextPrimary,
    surface = PlayerDarkSurface,
    onSurface = PlayerTextPrimary,
    surfaceVariant = PlayerDarkSurfaceHigh,
    onSurfaceVariant = PlayerTextMuted,
    outline = PlayerDarkBorder,
    outlineVariant = PlayerDarkBorder,
    error = Color(0xFFFF7A7A),
    onError = DarkBackground,
    errorContainer = Color(0xFF4D1A1A),
    onErrorContainer = Color(0xFFFFDADA)
)

val FitPilotShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FitPilotTheme(
    isRtl: Boolean = true,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FitPilotDarkScheme else FitPilotLightScheme
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FitPilotTypography,
            shapes = FitPilotShapes,
            content = content
        )
    }
}
