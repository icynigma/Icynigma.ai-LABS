package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class IcynigmaGlassTokens(
    val isLight: Boolean,
    val backdropBrush: Brush,
    val specularBorderBrush: Brush,
    val panelBorderColor: Color,
    val panelContainerColor: Color,
    val accentGlowColor: Color,
    val statusPositiveColor: Color = SignalEmerald,
    val statusWarningColor: Color = WarningAmber,
    val textMutedColor: Color = TextMuted
)

val LocalIcynigmaGlassTokens = staticCompositionLocalOf {
    IcynigmaGlassTokens(
        isLight = false,
        backdropBrush = Brush.verticalGradient(listOf(AbyssalObsidian, GraphiteAlloy, AbyssalObsidian)),
        specularBorderBrush = Brush.linearGradient(listOf(CryoCyan, UltravioletCore, ObsidianBorder)),
        panelBorderColor = ObsidianBorder,
        panelContainerColor = GraphiteAlloy,
        accentGlowColor = CryoCyan,
        statusPositiveColor = SignalEmerald,
        statusWarningColor = WarningAmber,
        textMutedColor = TextMuted
    )
}

// 1. Void Obsidian Slate (Default Dark)
private val VoidObsidianDark = darkColorScheme(
    primary = CryoCyan,
    onPrimary = AbyssalObsidian,
    primaryContainer = CryoCyanSubtle,
    onPrimaryContainer = CryoCyan,
    secondary = RogueCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = RogueVioletSubtle,
    onSecondaryContainer = TextPrimary,
    tertiary = UltravioletCore,
    onTertiary = TextPrimary,
    background = AbyssalObsidian,
    onBackground = TextPrimary,
    surface = GraphiteAlloy,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AbyssalObsidian,
    surfaceContainerLow = GraphiteAlloy,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = DeepCardOverlay,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderBright,
    error = ErrorCrimson,
    onError = AbyssalObsidian
)

// 2. Cryo Frost Glass (Light Liquid Glass 3D)
private val CryoFrostLight = lightColorScheme(
    primary = FrostCryoCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F4FF),
    onPrimaryContainer = Color(0xFF003866),
    secondary = FrostRogueCrimson,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF65001C),
    tertiary = FrostUltraviolet,
    onTertiary = Color.White,
    background = FrostCanvasBg,
    onBackground = FrostTextPrimary,
    surface = FrostGlassSurface,
    onSurface = FrostTextPrimary,
    surfaceVariant = FrostCardOverlay,
    onSurfaceVariant = FrostTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = FrostGlassSurface,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = FrostBorder,
    outlineVariant = FrostBorderBright,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

// 3. Solar Amber Forge (Dark Unique Theme)
private val SolarAmberDark = darkColorScheme(
    primary = ForgeSolarAmber,
    onPrimary = ForgeBasaltBg,
    primaryContainer = Color(0x26FF9900),
    onPrimaryContainer = ForgeSolarAmber,
    secondary = ForgeEmberCopper,
    onSecondary = ForgeTextPrimary,
    secondaryContainer = Color(0x26E25515),
    onSecondaryContainer = ForgeTextPrimary,
    tertiary = ForgePatinaTeal,
    onTertiary = ForgeBasaltBg,
    background = ForgeBasaltBg,
    onBackground = ForgeTextPrimary,
    surface = ForgeCarbonSurface,
    onSurface = ForgeTextPrimary,
    surfaceVariant = ForgeElevatedPanel,
    onSurfaceVariant = ForgeTextSecondary,
    surfaceContainerLowest = ForgeBasaltBg,
    surfaceContainerLow = ForgeCarbonSurface,
    surfaceContainer = ForgeElevatedPanel,
    surfaceContainerHigh = Color(0xFF352B22),
    outline = ForgeBorder,
    outlineVariant = Color(0xFF524032),
    error = ErrorCrimson,
    onError = ForgeBasaltBg
)

// 4. Alabaster Jade Prism (Light Unique Theme - Liquid Glass 3D)
private val AlabasterJadeLight = lightColorScheme(
    primary = JadeImperial,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1F5E4),
    onPrimaryContainer = Color(0xFF002114),
    secondary = JadeChampagne,
    onSecondary = Color(0xFF221A00),
    secondaryContainer = Color(0xFFF7E9B0),
    onSecondaryContainer = Color(0xFF221A00),
    tertiary = JadeTeal,
    onTertiary = Color.White,
    background = AlabasterBg,
    onBackground = JadeTextPrimary,
    surface = JadeGlassSurface,
    onSurface = JadeTextPrimary,
    surfaceVariant = JadeCardOverlay,
    onSurfaceVariant = JadeTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEBF2EF),
    surfaceContainer = JadeGlassSurface,
    surfaceContainerHigh = Color(0xFFDCE8E3),
    outline = JadeBorder,
    outlineVariant = Color(0xFFB3C8BD),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

// 5. Hacker Mode Terminal (Matrix green-on-void monospace override)
private val HackerVoidBg = Color(0xFF040A06)
private val HackerSurface = Color(0xFF08140C)
private val HackerSurfaceElevated = Color(0xFF0D2014)
private val HackerPrimaryGreen = Color(0xFF00FF66)
private val HackerLime = Color(0xFF7CFF00)
private val HackerTeal = Color(0xFF00D4AA)
private val HackerTextPrimary = Color(0xFFD6FFE3)
private val HackerTextSecondary = Color(0xFF76B88D)
private val HackerBorder = Color(0xFF144225)
private val HackerBorderBright = Color(0xFF28A756)

private val HackerTerminalDark = darkColorScheme(
    primary = HackerPrimaryGreen,
    onPrimary = HackerVoidBg,
    primaryContainer = Color(0xFF0A2E17),
    onPrimaryContainer = HackerPrimaryGreen,
    secondary = HackerLime,
    onSecondary = HackerVoidBg,
    secondaryContainer = Color(0xFF1B3305),
    onSecondaryContainer = HackerLime,
    tertiary = HackerTeal,
    onTertiary = HackerVoidBg,
    background = HackerVoidBg,
    onBackground = HackerTextPrimary,
    surface = HackerSurface,
    onSurface = HackerTextPrimary,
    surfaceVariant = HackerSurfaceElevated,
    onSurfaceVariant = HackerTextSecondary,
    surfaceContainerLowest = Color(0xFF020603),
    surfaceContainerLow = HackerSurface,
    surfaceContainer = HackerSurfaceElevated,
    surfaceContainerHigh = Color(0xFF122C1B),
    outline = HackerBorder,
    outlineVariant = HackerBorderBright,
    error = Color(0xFFFF3B5C),
    onError = HackerVoidBg
)

private val IcynigmaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val HackerShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp)
)

@Composable
fun IcynigmaTheme(
    themePresetId: String = "void_obsidian",
    hackerThemeEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val activePreset = if (hackerThemeEnabled) "hacker_terminal" else themePresetId
    val (colorScheme, glassTokens) = when (activePreset) {
        "hacker_terminal" -> HackerTerminalDark to IcynigmaGlassTokens(
            isLight = false,
            backdropBrush = Brush.verticalGradient(listOf(HackerVoidBg, HackerSurface, HackerVoidBg)),
            specularBorderBrush = Brush.linearGradient(
                listOf(HackerPrimaryGreen.copy(alpha = 0.85f), HackerTeal.copy(alpha = 0.55f), HackerBorder)
            ),
            panelBorderColor = HackerBorderBright.copy(alpha = 0.65f),
            panelContainerColor = HackerSurface,
            accentGlowColor = HackerPrimaryGreen,
            statusPositiveColor = HackerPrimaryGreen,
            statusWarningColor = HackerLime,
            textMutedColor = Color(0xFF4D8A62)
        )
        "cryo_frost_glass" -> CryoFrostLight to IcynigmaGlassTokens(
            isLight = true,
            backdropBrush = Brush.verticalGradient(listOf(Color(0xFFE6EEF5), Color(0xFFF7FAFC), Color(0xFFE2ECF5))),
            specularBorderBrush = Brush.linearGradient(listOf(Color.White, FrostCryoCyan.copy(alpha = 0.8f), FrostBorder)),
            panelBorderColor = FrostBorder,
            panelContainerColor = FrostGlassSurface,
            accentGlowColor = FrostCryoCyan,
            statusPositiveColor = Color(0xFF007A4D),
            statusWarningColor = Color(0xFFB26A00),
            textMutedColor = Color(0xFF64748B)
        )
        "solar_amber_forge" -> SolarAmberDark to IcynigmaGlassTokens(
            isLight = false,
            backdropBrush = Brush.verticalGradient(listOf(ForgeBasaltBg, ForgeCarbonSurface, ForgeBasaltBg)),
            specularBorderBrush = Brush.linearGradient(listOf(ForgeSolarAmber, ForgeEmberCopper, ForgeBorder)),
            panelBorderColor = ForgeBorder,
            panelContainerColor = ForgeCarbonSurface,
            accentGlowColor = ForgeSolarAmber,
            statusPositiveColor = ForgePatinaTeal,
            statusWarningColor = ForgeSolarAmber,
            textMutedColor = Color(0xFF8C7A69)
        )
        "alabaster_jade_prism" -> AlabasterJadeLight to IcynigmaGlassTokens(
            isLight = true,
            backdropBrush = Brush.verticalGradient(listOf(Color(0xFFE8F0EC), Color(0xFFF5F7F6), Color(0xFFE0ECE6))),
            specularBorderBrush = Brush.linearGradient(listOf(Color.White, JadeImperial.copy(alpha = 0.7f), JadeBorder)),
            panelBorderColor = JadeBorder,
            panelContainerColor = JadeGlassSurface,
            accentGlowColor = JadeImperial,
            statusPositiveColor = JadeImperial,
            statusWarningColor = Color(0xFF9A6F00),
            textMutedColor = Color(0xFF5D786A)
        )
        else -> VoidObsidianDark to IcynigmaGlassTokens(
            isLight = false,
            backdropBrush = Brush.verticalGradient(listOf(AbyssalObsidian, GraphiteAlloy, AbyssalObsidian)),
            specularBorderBrush = Brush.linearGradient(listOf(CryoCyan, UltravioletCore, ObsidianBorder)),
            panelBorderColor = ObsidianBorder,
            panelContainerColor = GraphiteAlloy,
            accentGlowColor = CryoCyan,
            statusPositiveColor = SignalEmerald,
            statusWarningColor = WarningAmber,
            textMutedColor = TextMuted
        )
    }

    CompositionLocalProvider(LocalIcynigmaGlassTokens provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = if (hackerThemeEnabled) HackerTypography else IcynigmaTypography,
            shapes = if (hackerThemeEnabled) HackerShapes else IcynigmaShapes,
            content = content
        )
    }
}

