package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DialInDarkColorScheme = darkColorScheme(
    primary = CopperPrimary,
    onPrimary = EspressoObsidian,
    primaryContainer = CopperContainer,
    onPrimaryContainer = CopperLight,
    secondary = GoldSweetSpot,
    onSecondary = EspressoObsidian,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldSweetSpot,
    tertiary = SageReady,
    onTertiary = EspressoObsidian,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = SageReady,
    background = EspressoObsidian,
    onBackground = CremaText,
    surface = EspressoObsidian,
    onSurface = CremaText,
    surfaceVariant = EspressoElevated,
    onSurfaceVariant = FoamSecondary,
    surfaceContainerLowest = EspressoObsidian,
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = EspressoElevated,
    surfaceContainerHigh = EspressoHigh,
    surfaceContainerHighest = EspressoBorder,
    outline = EspressoBorder,
    outlineVariant = EspressoBorderSubtle,
    error = TerracottaWarn,
    onError = EspressoObsidian,
    errorContainer = TerracottaContainer,
    onErrorContainer = TerracottaWarn
)

val DialInShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DialInTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DialInDarkColorScheme,
        typography = DialInTypography,
        shapes = DialInShapes,
        content = content
    )
}
