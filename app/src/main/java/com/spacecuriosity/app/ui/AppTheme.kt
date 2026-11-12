package com.spacecuriosity.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpaceBlack = Color(0xFF000000)
private val SurfaceBlack = Color(0xFF090909)
private val RaisedBlack = Color(0xFF111111)
private val White = Color(0xFFFFFFFF)
private val SecondaryWhite = Color(0xFFBDBDBD)
private val MutedGray = Color(0xFF777777)
private val OutlineGray = Color(0xFF292929)

private val SpaceColors = darkColorScheme(
    primary = White,
    onPrimary = SpaceBlack,
    secondary = SecondaryWhite,
    onSecondary = SpaceBlack,
    background = SpaceBlack,
    onBackground = White,
    surface = SurfaceBlack,
    onSurface = White,
    surfaceVariant = RaisedBlack,
    onSurfaceVariant = SecondaryWhite,
    outline = OutlineGray,
    surfaceTint = Color.Transparent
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
}
