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

private val ZarkavDarkColorScheme = darkColorScheme(
    primary = ZarkavGold,
    onPrimary = Color(0xFF1E1600),
    primaryContainer = ZarkavGoldContainerDark,
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = ZarkavTeal,
    onSecondary = Color(0xFF00201D),
    secondaryContainer = ZarkavTealContainerDark,
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = ZarkavCopper,
    onTertiary = Color(0xFF280E00),
    tertiaryContainer = ZarkavCopperContainerDark,
    onTertiaryContainer = Color(0xFFFED7AA),
    background = ZarkavBgDark,
    onBackground = ZarkavOnSurfaceDark,
    surface = ZarkavSurfaceDark,
    onSurface = ZarkavOnSurfaceDark,
    surfaceVariant = ZarkavSurfaceVariantDark,
    onSurfaceVariant = ZarkavOnSurfaceVariantDark,
    outline = ZarkavOutlineDark,
    error = ZarkavErrorDark,
    onError = Color(0xFF3F0606),
)

private val ZarkavLightColorScheme = lightColorScheme(
    primary = ZarkavGoldDark,
    onPrimary = Color.White,
    primaryContainer = ZarkavGoldContainerLight,
    onPrimaryContainer = Color(0xFF451A03),
    secondary = ZarkavTealDark,
    onSecondary = Color.White,
    secondaryContainer = ZarkavTealContainerLight,
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = ZarkavCopperDark,
    onTertiary = Color.White,
    tertiaryContainer = ZarkavCopperContainerLight,
    onTertiaryContainer = Color(0xFF431407),
    background = ZarkavBgLight,
    onBackground = ZarkavOnSurfaceLight,
    surface = ZarkavSurfaceLight,
    onSurface = ZarkavOnSurfaceLight,
    surfaceVariant = ZarkavSurfaceVariantLight,
    onSurfaceVariant = ZarkavOnSurfaceVariantLight,
    outline = ZarkavOutlineLight,
    error = ZarkavErrorLight,
    onError = Color.White,
)

val ZarkavShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun ZarkavTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ZarkavDarkColorScheme else ZarkavLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZarkavTypography,
        shapes = ZarkavShapes,
        content = content,
    )
}
