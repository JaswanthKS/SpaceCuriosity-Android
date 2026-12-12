package com.spacecuriosity.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.spacecuriosity.app.R

// Black-and-white Material 3 Expressive palette on true black for OLED screens: white is the accent,
// cards are neutral greys, and only failures keep a colour.
private val SpaceBlack = Color(0xFF000000)
private val SurfaceLow = Color(0xFF121212)
private val SurfaceMid = Color(0xFF161616)
private val SurfaceHigh = Color(0xFF1F1F1F)
private val SurfaceHighest = Color(0xFF2A2A2A)
private val AccentWhite = Color(0xFFFFFFFF)
private val OnAccentColor = Color(0xFF000000)
private val AccentContainerColor = Color(0xFF2A2A2A)
private val OnAccentContainerColor = Color(0xFFFFFFFF)
private val SecondaryContainerColor = Color(0xFF2A2A2A)
private val OnSecondaryContainerColor = Color(0xFFFFFFFF)
private val TertiaryContainerColor = Color(0xFF262626)
private val OnTertiaryContainerColor = Color(0xFFF0F0F0)
private val ErrorContainerColor = Color(0xFF93000A)
private val OnErrorContainerColor = Color(0xFFFFDAD6)
private val TextColor = Color(0xFFF5F5F5)
private val SecondaryText = Color(0xFFB5B5B5)
private val MutedText = Color(0xFF9A9A9A)
private val OutlineColor = Color(0xFF3A3A3A)
private val OutlineVariantColor = Color(0xFF1C1C1C)

private val SpaceColors = darkColorScheme(
    primary = AccentWhite,
    onPrimary = OnAccentColor,
    primaryContainer = AccentContainerColor,
    onPrimaryContainer = OnAccentContainerColor,
    secondary = Color(0xFFCFCFCF),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = SecondaryContainerColor,
    onSecondaryContainer = OnSecondaryContainerColor,
    tertiary = Color(0xFFD4D4D4),
    onTertiary = Color(0xFF1A1A1A),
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
    surfaceTint = AccentWhite
)

/** Space Grotesk for headlines, countdowns and big numbers; body text stays in the system font. */
internal val DisplayFont = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold)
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
    val Accent = AccentWhite
    val OnAccent = OnAccentColor
    val AccentContainer = AccentContainerColor
    val OnAccentContainer = OnAccentContainerColor
    val SecondaryContainer = SecondaryContainerColor
    val OnSecondaryContainer = OnSecondaryContainerColor
    val TertiaryContainer = TertiaryContainerColor
    val OnTertiaryContainer = OnTertiaryContainerColor
    val ErrorContainer = ErrorContainerColor
    val OnErrorContainer = OnErrorContainerColor
    val OnPhoto = Color(0xFFD9D9D9)
    /** Bottom bar and floating toolbars, one step above black. */
    val Bar = Color(0xFF0F0F0F)
    /** Round icon buttons in top bars. */
    val RoundButton = Color(0xFF1C1C1C)
}
