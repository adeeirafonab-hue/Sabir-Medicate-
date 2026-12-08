package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SabirLightColorScheme = lightColorScheme(
    primary = DeepEmerald,
    onPrimary = PureWhite,
    primaryContainer = DeepEmeraldLight,
    onPrimaryContainer = DeepEmeraldDark,
    secondary = MedicalTeal,
    onSecondary = PureWhite,
    secondaryContainer = MedicalTealLight,
    onSecondaryContainer = MedicalTealDark,
    tertiary = AmberAlert,
    onTertiary = PureWhite,
    tertiaryContainer = AmberAlertContainer,
    onTertiaryContainer = AmberAlertDark,
    background = SoftMintCanvas,
    onBackground = SlateInk,
    surface = CrispSlateCard,
    onSurface = SlateInk,
    surfaceVariant = Color(0xFFE6F4EF),
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = CrispSlateCard,
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2F2EC),
    outline = SlateBorder,
    outlineVariant = SlateDivider,
    error = ClinicalRed,
    onError = PureWhite,
    errorContainer = ClinicalRedContainer,
    onErrorContainer = ClinicalRedDark
)

private val SabirDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF003826),
    primaryContainer = DeepEmeraldDark,
    onPrimaryContainer = DeepEmeraldLight,
    secondary = DarkTealSecondary,
    onSecondary = Color(0xFF003731),
    secondaryContainer = MedicalTealDark,
    onSecondaryContainer = MedicalTealLight,
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = AmberAlertDark,
    onTertiaryContainer = AmberAlertContainer,
    background = DarkCanvas,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = Color(0xFF2D4F47),
    outlineVariant = Color(0xFF1F3A34),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = ClinicalRedContainer
)

val SabirShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SabirMedicateTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    // Always preserve the branded healthcare emerald/mint palette rather than overriding with wallpaper dynamicColor
    val colorScheme = if (darkTheme) SabirDarkColorScheme else SabirLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SabirShapes,
        content = content
    )
}
