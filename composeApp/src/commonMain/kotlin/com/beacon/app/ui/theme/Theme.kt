package com.beacon.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EclipseColorPalette = darkColors(
    primary = BeaconColors.SolarOrange,
    primaryVariant = BeaconColors.AuroraGold,
    secondary = BeaconColors.NeonIndigo,
    background = BeaconColors.ObsidianDeep,
    surface = BeaconColors.ObsidianCard,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = BeaconColors.TextPrimaryDark,
    onSurface = BeaconColors.TextPrimaryDark,
)

private val SolarColorPalette = lightColors(
    primary = BeaconColors.SolarOrange,
    primaryVariant = BeaconColors.AuroraGold,
    secondary = BeaconColors.NeonIndigo,
    background = BeaconColors.SolarLight,
    surface = BeaconColors.SolarCard,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = BeaconColors.TextPrimaryLight,
    onSurface = BeaconColors.TextPrimaryLight,
)

@Composable
fun BeaconTheme(
    darkTheme: Boolean = true, // Force dark for the new design
    content: @Composable () -> Unit
) {
    val colors = EclipseColorPalette // Always use dark for precision UI

    MaterialTheme(
        colors = colors,
        content = content
    )
}
