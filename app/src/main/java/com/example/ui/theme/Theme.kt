package com.example.ui.theme

import android.app.Activity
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

private val LightColors = lightColorScheme(
    primary = ForestPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0E9DD),
    onPrimaryContainer = Color(0xFF0A2E22),
    secondary = ForestSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E2CC),
    onSecondaryContainer = Color(0xFF341E0C),
    tertiary = VerdictBrilliant,
    onTertiary = Color.White,
    background = ForestBgLight,
    onBackground = ForestInkLight,
    surface = ForestSurfaceLight,
    onSurface = ForestInkLight,
    surfaceVariant = ForestSurfaceVariantLight,
    onSurfaceVariant = ForestMutedLight,
    outline = ForestOutlineLight,
    outlineVariant = Color(0xFFDBE2DD)
)

private val DarkColors = darkColorScheme(
    primary = ForestPrimaryDark,
    onPrimary = Color(0xFF08291E),
    primaryContainer = Color(0xFF174736),
    onPrimaryContainer = Color(0xFFCFF1E2),
    secondary = ForestSecondaryDark,
    onSecondary = Color(0xFF35200D),
    secondaryContainer = Color(0xFF51341B),
    onSecondaryContainer = Color(0xFFF5E3CC),
    tertiary = VerdictBrilliant,
    onTertiary = Color(0xFF002022),
    background = ForestBgDark,
    onBackground = ForestInkDark,
    surface = ForestSurfaceDark,
    onSurface = ForestInkDark,
    surfaceVariant = ForestSurfaceVariantDark,
    onSurfaceVariant = ForestMutedDark,
    outline = ForestOutlineDark,
    outlineVariant = Color(0xFF283831)
)

val MoveVerdictShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MoveVerdictTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MoveVerdictTypography,
        shapes = MoveVerdictShapes,
        content = content
    )
}
