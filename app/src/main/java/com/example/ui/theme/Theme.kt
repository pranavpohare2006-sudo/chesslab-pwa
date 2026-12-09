package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ChessLabColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = OnLime,
    primaryContainer = LimeContainer,
    onPrimaryContainer = ElectricLime,
    secondary = SkyInfo,
    onSecondary = ObsidianBg,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = SkyInfo,
    tertiary = AmberWarning,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = CardSurface,
    onSurface = IvoryText,
    surfaceVariant = CardSurfaceHigh,
    onSurfaceVariant = SlateMuted,
    outline = SurfaceBorder,
    outlineVariant = ColorTokens.OutlineSubtle,
    error = CrimsonError,
    onError = IvoryText,
)

private object ColorTokens {
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFF0E2A3A)
    val OutlineSubtle = androidx.compose.ui.graphics.Color(0xFF212836)
}

val ChessLabShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ChessLabTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = ChessLabColorScheme,
        typography = ChessLabTypography,
        shapes = ChessLabShapes,
        content = content,
    )
}
