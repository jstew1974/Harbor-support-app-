package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = SeafoamSage,
    onPrimary = OnSeafoamSage,
    primaryContainer = DeepPineContainer,
    onPrimaryContainer = OnDeepPineContainer,
    secondary = SoftSageDark,
    onSecondary = OnSoftSageDark,
    secondaryContainer = SageSlateContainer,
    onSecondaryContainer = OnSageSlateContainer,
    tertiary = SoftAmberTerracotta,
    onTertiary = OnSoftAmberTerracotta,
    tertiaryContainer = AmberTerracottaContainer,
    onTertiaryContainer = OnAmberTerracottaContainer,
    background = ForestNight,
    onBackground = LinenInk,
    surface = ForestNight,
    onSurface = LinenInk,
    surfaceVariant = PineSlate,
    onSurfaceVariant = MistyGray,
    surfaceContainerLowest = ForestNight,
    surfaceContainerLow = PineSlate,
    surfaceContainer = DeepMoss,
    surfaceContainerHigh = ColorTokens.DarkHigh,
    outline = MistyGray,
    outlineVariant = ColorTokens.DarkOutlineSubtle,
    error = SoftAmberTerracotta,
    errorContainer = CrisisCoralContainer,
    onErrorContainer = OnCrisisCoralContainer
)

private object ColorTokens {
    val DarkHigh = androidx.compose.ui.graphics.Color(0xFF2B3B36)
    val DarkOutlineSubtle = androidx.compose.ui.graphics.Color(0xFF394A44)
}

private val LightColorScheme = lightColorScheme(
    primary = HarborPine,
    onPrimary = OnHarborPine,
    primaryContainer = HarborPineContainer,
    onPrimaryContainer = OnHarborPineContainer,
    secondary = MutedSage,
    onSecondary = OnMutedSage,
    secondaryContainer = MutedSageContainer,
    onSecondaryContainer = OnMutedSageContainer,
    tertiary = WarmTerracotta,
    onTertiary = OnWarmTerracotta,
    tertiaryContainer = WarmTerracottaContainer,
    onTertiaryContainer = OnWarmTerracottaContainer,
    background = WarmLinen,
    onBackground = CharcoalInk,
    surface = WarmLinen,
    onSurface = CharcoalInk,
    surfaceVariant = SoftOat,
    onSurfaceVariant = SoftBark,
    surfaceContainerLowest = OnHarborPine,
    surfaceContainerLow = SoftOat,
    surfaceContainer = WarmStone,
    surfaceContainerHigh = ColorTokensLight.LightHigh,
    outline = OutlineStone,
    outlineVariant = OutlineSubtle,
    error = CrisisCoral,
    errorContainer = CrisisCoralContainer,
    onErrorContainer = OnCrisisCoralContainer
)

private object ColorTokensLight {
    val LightHigh = androidx.compose.ui.graphics.Color(0xFFDFD6C7)
}

val HarborShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun HarborTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = HarborShapes,
        content = content
    )
}
