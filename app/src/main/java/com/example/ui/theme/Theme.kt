package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = ForestContainer,
    onPrimaryContainer = OnForestContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracottaSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = SunAmberTertiary,
    onTertiary = OnSunAmberTertiary,
    tertiaryContainer = SunAmberContainer,
    onTertiaryContainer = OnSunAmberContainer,
    background = BlueprintPaper,
    onBackground = BlueprintInk,
    surface = BlueprintSurface,
    onSurface = BlueprintInk,
    surfaceVariant = BlueprintSurfaceVariant,
    onSurfaceVariant = BlueprintMutedInk,
    outline = BlueprintOutline,
    outlineVariant = BlueprintGridLine,
    error = StatusDueRed
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkOnForestPrimary,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = DarkOnForestContainer,
    secondary = TerracottaContainer,
    onSecondary = OnTerracottaContainer,
    secondaryContainer = TerracottaSecondary,
    onSecondaryContainer = OnTerracottaSecondary,
    tertiary = SunAmberContainer,
    onTertiary = OnSunAmberContainer,
    background = DarkStudioBg,
    onBackground = DarkStudioInk,
    surface = DarkStudioSurface,
    onSurface = DarkStudioInk,
    surfaceVariant = DarkStudioSurfaceVariant,
    onSurfaceVariant = DarkStudioMutedInk,
    outline = BlueprintMutedInk
)

@Composable
fun QHomePlantsTheme(
    darkTheme: Boolean = false,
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
        content = content
    )
}
