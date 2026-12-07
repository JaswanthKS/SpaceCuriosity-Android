package com.spacecuriosity.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpaceBlack = Color(0xFF070B12)
private val SurfaceBlack = Color(0xFF101927)
private val RaisedBlack = Color(0xFF172438)
private val AccentCyan = Color(0xFF35D7F4)
private val AccentContainerColor = Color(0xFF0A3948)
private val White = Color(0xFFFFFFFF)
private val SecondaryWhite = Color(0xFFB9C9D9)
private val MutedGray = Color(0xFF8293A7)
private val OutlineGray = Color(0xFF2A3B50)

private val SpaceColors = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF00212A),
    primaryContainer = AccentContainerColor,
    onPrimaryContainer = Color(0xFFB8F2FF),
    secondary = Color(0xFF79BFFF),
    onSecondary = Color(0xFF07111D),
    tertiary = Color(0xFF9EAEFF),
    onTertiary = Color(0xFF10132B),
    background = SpaceBlack,
    onBackground = White,
    surface = SurfaceBlack,
    onSurface = White,
    surfaceVariant = RaisedBlack,
    onSurfaceVariant = SecondaryWhite,
    outline = OutlineGray,
    surfaceTint = AccentCyan
)

@Composable
fun SpaceCuriosityTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SpaceColors, content = content)
}

object SpacePalette {
    val Black = SpaceBlack
    val Surface = SurfaceBlack
    val Raised = RaisedBlack
    val Text = White
    val Secondary = SecondaryWhite
    val Muted = MutedGray
    val Outline = OutlineGray
    val Accent = AccentCyan
    val AccentContainer = AccentContainerColor
}
