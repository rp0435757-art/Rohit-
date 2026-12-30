package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val InkFlowDarkScheme = darkColorScheme(
    primary = VermilionAccent,
    onPrimary = Color.White,
    primaryContainer = VermilionSoft,
    onPrimaryContainer = Color(0xFFFFB4B9),
    secondary = ManhwaCyan,
    onSecondary = Color(0xFF001F2E),
    secondaryContainer = ManhwaCyanSoft,
    onSecondaryContainer = Color(0xFFB3E5FC),
    tertiary = ManhuaAmber,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = ManhuaAmberSoft,
    onTertiaryContainer = Color(0xFFFFDFAA),
    background = InkObsidian,
    onBackground = InkTextPrimary,
    surface = InkSurface,
    onSurface = InkTextPrimary,
    surfaceVariant = InkSurfaceRaised,
    onSurfaceVariant = InkTextSecondary,
    surfaceContainerLowest = InkVoid,
    surfaceContainerLow = InkSurface,
    surfaceContainer = InkSurfaceRaised,
    surfaceContainerHigh = InkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF303542),
    outline = InkOutline,
    outlineVariant = InkOutlineSubtle
)

private val InkFlowLightScheme = lightColorScheme(
    primary = PaperVermilion,
    onPrimary = Color.White,
    primaryContainer = PaperVermilionSoft,
    onPrimaryContainer = Color(0xFF6B0F17),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF073B59),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = PaperCanvas,
    onBackground = PaperTextPrimary,
    surface = PaperSurface,
    onSurface = PaperTextPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = PaperTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperSurface,
    surfaceContainer = PaperSurfaceVariant,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDCD7CE),
    outline = PaperOutline,
    outlineVariant = Color(0xFFE9E4DC)
)

val InkFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun InkFlowTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) InkFlowDarkScheme else InkFlowLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = InkFlowTypography,
        shapes = InkFlowShapes,
        content = content
    )
}
