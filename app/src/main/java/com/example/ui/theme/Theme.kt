package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = SoftVioletContainer,
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = MagentaPink,
    onSecondary = Color.White,
    secondaryContainer = SoftPinkContainer,
    onSecondaryContainer = Color(0xFFFCE7F3),
    tertiary = OnlineEmerald,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = NightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = NightOutline,
    error = DangerRed,
    onError = Color.White
)

private val LateNightColorScheme = darkColorScheme(
    primary = LateNightOutgoingBubble,
    onPrimary = Color(0xFFEDE9FE),
    primaryContainer = Color(0xFF1E1938),
    onPrimaryContainer = Color(0xFFDCD6FA),
    secondary = Color(0xFFC04882),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1524),
    onSecondaryContainer = Color(0xFFF8CCE0),
    tertiary = OnlineEmerald,
    background = LateNightBg,
    onBackground = Color(0xFFE4E4EC),
    surface = LateNightSurface,
    onSurface = Color(0xFFE4E4EC),
    surfaceVariant = LateNightIncomingBubble,
    onSurfaceVariant = Color(0xFF8B8B9E),
    outline = Color(0xFF232436),
    error = DangerRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF500724),
    tertiary = OnlineEmerald,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline,
    error = DangerRed,
    onError = Color.White
)

val StrangerlyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StrangerlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    lateNightMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        lateNightMode -> LateNightColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StrangerlyTypography,
        shapes = StrangerlyShapes,
        content = content
    )
}
