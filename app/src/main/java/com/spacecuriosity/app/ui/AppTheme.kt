package com.spacecuriosity.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Material 3 tonal palette seeded from the SpaceCuriosity cyan, laid on true black for OLED screens.
private val SpaceBlack = Color(0xFF000000)
private val SurfaceLow = Color(0xFF0F1416)
private val SurfaceMid = Color(0xFF161C1E)
private val SurfaceHigh = Color(0xFF1D2426)
private val SurfaceHighest = Color(0xFF222A2C)
private val AccentCyan = Color(0xFF5ED5F0)
private val OnAccentColor = Color(0xFF00363F)
private val AccentContainerColor = Color(0xFF004E5C)
private val OnAccentContainerColor = Color(0xFFA9EDFF)
private val SecondaryContainerColor = Color(0xFF1F3A41)
private val OnSecondaryContainerColor = Color(0xFFCBE7EF)
private val TertiaryContainerColor = Color(0xFF3A3D63)
private val OnTertiaryContainerColor = Color(0xFFE0E0FF)
private val ErrorContainerColor = Color(0xFF93000A)
private val OnErrorContainerColor = Color(0xFFFFDAD6)
private val TextColor = Color(0xFFE3E8EA)
private val SecondaryText = Color(0xFFB3BEC2)
private val MutedText = Color(0xFF8E9A9E)
private val OutlineColor = Color(0xFF3A4549)
private val OutlineVariantColor = Color(0xFF1D2426)

private val SpaceColors = darkColorScheme(
    primary = AccentCyan,
    onPrimary = OnAccentColor,
    primaryContainer = AccentContainerColor,
    onPrimaryContainer = OnAccentContainerColor,
    secondary = Color(0xFFB2CBD2),
    onSecondary = Color(0xFF1D3439),
    secondaryContainer = SecondaryContainerColor,
    onSecondaryContainer = OnSecondaryContainerColor,
    tertiary = Color(0xFFC3C3F2),
    onTertiary = Color(0xFF2B2D52),
    tertiaryContainer = TertiaryContainerColor,
    onTertiaryContainer = OnTertiaryContainerColor,
    background = SpaceBlack,
    onBackground = TextColor,
    surface = SpaceBlack,
    onSurface = TextColor,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = SecondaryText,
    surfaceContainerLowest = SpaceBlack,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceMid,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
    error = Color(0xFFFFB4AB),
    errorContainer = ErrorContainerColor,
    onErrorContainer = OnErrorContainerColor,
    outline = OutlineColor,
    outlineVariant = OutlineVariantColor,
    surfaceTint = AccentCyan
)

@Composable
fun SpaceCuriosityTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SpaceColors, content = content)
}

object SpacePalette {
    val Black = SpaceBlack
    val Surface = SurfaceLow
    val Raised = SurfaceMid
    val High = SurfaceHigh
    val Highest = SurfaceHighest
    val Text = TextColor
    val Secondary = SecondaryText
    val Muted = MutedText
    val Outline = OutlineColor
    val OutlineVariant = OutlineVariantColor
    val Accent = AccentCyan
    val OnAccent = OnAccentColor
    val AccentContainer = AccentContainerColor
    val OnAccentContainer = OnAccentContainerColor
    val SecondaryContainer = SecondaryContainerColor
    val OnSecondaryContainer = OnSecondaryContainerColor
    val TertiaryContainer = TertiaryContainerColor
    val OnTertiaryContainer = OnTertiaryContainerColor
    val ErrorContainer = ErrorContainerColor
    val OnErrorContainer = OnErrorContainerColor
    val OnPhoto = Color(0xFFD5DEE1)
}
