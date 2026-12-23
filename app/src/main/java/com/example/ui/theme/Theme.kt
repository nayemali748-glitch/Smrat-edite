package com.example.ui.theme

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
data class SmartEditColors(
    val tierAFg: Color,
    val tierABg: Color,
    val tierBFg: Color,
    val tierBBg: Color,
    val tierCFg: Color,
    val tierCBg: Color,
    val blueprintBg: Color,
    val hairline: Color
)

private val LightSmartEditColors = SmartEditColors(
    tierAFg = TierAVerified,
    tierABg = TierAVerifiedBg,
    tierBFg = TierBProbable,
    tierBBg = TierBProbableBg,
    tierCFg = TierCSubstitute,
    tierCBg = TierCSubstituteBg,
    blueprintBg = BlueprintNavy,
    hairline = HairlineLight
)

private val DarkSmartEditColors = SmartEditColors(
    tierAFg = TierAVerifiedDark,
    tierABg = TierAVerifiedDarkBg,
    tierBFg = TierBProbableDark,
    tierBBg = TierBProbableDarkBg,
    tierCFg = TierCSubstituteDark,
    tierCBg = TierCSubstituteDarkBg,
    blueprintBg = Color(0xFF0A1220),
    hairline = HairlineDark
)

val LocalSmartEditColors = staticCompositionLocalOf { LightSmartEditColors }

private val LightColorScheme = lightColorScheme(
    primary = CobaltPress,
    onPrimary = Color.White,
    primaryContainer = CobaltTint,
    onPrimaryContainer = BlueprintNavy,
    secondary = TerracottaProof,
    onSecondary = Color.White,
    secondaryContainer = TerracottaTint,
    onSecondaryContainer = Color(0xFF4A1803),
    tertiary = TierAVerified,
    onTertiary = Color.White,
    tertiaryContainer = TierAVerifiedBg,
    onTertiaryContainer = Color(0xFF064E3B),
    background = ArchivalPaper,
    onBackground = InkCharcoal,
    surface = PaperCard,
    onSurface = InkCharcoal,
    surfaceVariant = PaperSubtle,
    onSurfaceVariant = InkMuted,
    outline = HairlineLight,
    outlineVariant = Color(0xFFE7E2D8)
)

private val DarkColorScheme = darkColorScheme(
    primary = BlueprintLight,
    onPrimary = Color(0xFF081A38),
    primaryContainer = BlueprintDarkTint,
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = ProofAmber,
    onSecondary = Color(0xFF2E1202),
    secondaryContainer = ProofAmberTint,
    onSecondaryContainer = Color(0xFFFFDEC6),
    tertiary = TierAVerifiedDark,
    onTertiary = Color(0xFF052E2B),
    tertiaryContainer = TierAVerifiedDarkBg,
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = DarkroomBg,
    onBackground = ParchmentText,
    surface = DarkroomSurface,
    onSurface = ParchmentText,
    surfaceVariant = DarkroomElevated,
    onSurfaceVariant = SlateMuted,
    outline = HairlineDark,
    outlineVariant = Color(0xFF232D3F)
)

private val SmartEditShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SmartEditTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSmartEditColors else LightSmartEditColors

    CompositionLocalProvider(LocalSmartEditColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SmartEditTypography,
            shapes = SmartEditShapes,
            content = content
        )
    }
}
