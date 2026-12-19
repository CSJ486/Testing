package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = Color(0xFF0F172A),
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF1E3A5F),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = PriorityLowColor,
    background = DarkCanvas,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkCanvas,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkColumnSurface,
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLow = DarkColumnSurface,
    surfaceContainer = DarkCardSurface,
    surfaceContainerHigh = Color(0xFF233252),
    outline = DarkBorder,
    outlineVariant = Color(0xFF1E293B),
    error = PriorityUrgentColor,
    onError = Color.White,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = PriorityLowColor,
    background = LightCanvas,
    onBackground = SlateInk,
    surface = LightCanvas,
    onSurface = SlateInk,
    surfaceVariant = LightColumnSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLow = LightColumnSurface,
    surfaceContainer = LightCardSurface,
    surfaceContainerHigh = Color(0xFFF8FAFC),
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = PriorityUrgentColor,
    onError = Color.White,
  )

@Composable
fun FlowBoardTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = FlowBoardTypography,
    content = content,
  )
}
