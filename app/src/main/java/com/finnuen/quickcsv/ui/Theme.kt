package com.finnuen.quickcsv.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** How the app decides between the light and dark palettes. Persisted in settings. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val LightColors = lightColorScheme(
  primary = Color(0xFF2E7D32),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFB4F0AE),
  onPrimaryContainer = Color(0xFF002105),
  secondary = Color(0xFF52634F),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFD5E8CF),
  onSecondaryContainer = Color(0xFF101F0E),
  tertiary = Color(0xFF38656A),
  onTertiary = Color(0xFFFFFFFF),
  background = Color(0xFFF7FBF2),
  onBackground = Color(0xFF191D17),
  surface = Color(0xFFF7FBF2),
  onSurface = Color(0xFF191D17),
  surfaceVariant = Color(0xFFDEE5D8),
  onSurfaceVariant = Color(0xFF424940),
  outline = Color(0xFF72796E),
  outlineVariant = Color(0xFFC2C9BD),
  surfaceDim = Color(0xFFD8DDD2),
  surfaceBright = Color(0xFFF7FBF2),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFF1F6EC),
  surfaceContainer = Color(0xFFEDF2E6),
  surfaceContainerHigh = Color(0xFFE7ECE0),
  surfaceContainerHighest = Color(0xFFE1E6DA),
  error = Color(0xFFBA1A1A),
  onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF98D48F),
  onPrimary = Color(0xFF00390C),
  primaryContainer = Color(0xFF175C1E),
  onPrimaryContainer = Color(0xFFB4F0AE),
  secondary = Color(0xFFB9CCB3),
  onSecondary = Color(0xFF253422),
  secondaryContainer = Color(0xFF3B4B38),
  onSecondaryContainer = Color(0xFFD5E8CF),
  tertiary = Color(0xFFA0CFD4),
  onTertiary = Color(0xFF00363B),
  background = Color(0xFF11140F),
  onBackground = Color(0xFFE1E4DB),
  surface = Color(0xFF11140F),
  onSurface = Color(0xFFE1E4DB),
  surfaceVariant = Color(0xFF424940),
  onSurfaceVariant = Color(0xFFC2C9BD),
  outline = Color(0xFF8C9388),
  outlineVariant = Color(0xFF424940),
  surfaceDim = Color(0xFF11140F),
  surfaceBright = Color(0xFF373B34),
  surfaceContainerLowest = Color(0xFF0C0F0A),
  surfaceContainerLow = Color(0xFF191D17),
  surfaceContainer = Color(0xFF1D211B),
  surfaceContainerHigh = Color(0xFF272B25),
  surfaceContainerHighest = Color(0xFF32362F),
  error = Color(0xFFFFB4AB),
  onError = Color(0xFF690005),
)

@Composable
fun QuickCsvTheme(mode: ThemeMode, content: @Composable () -> Unit) {
  val dark = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  // The bars belong to the theme the user picked, not to the system's day/night setting:
  // a dark app in a light system must still get light status-bar icons.
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !dark
      controller.isAppearanceLightNavigationBars = !dark
    }
  }
  MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
