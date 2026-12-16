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

// A calm emerald-and-sage palette: cooler and less saturated than the stock green
// scheme, with near-neutral surfaces so long editing sessions stay easy on the eyes.
private val LightColors = lightColorScheme(
  primary = Color(0xFF1E6B52),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFB1F0D4),
  onPrimaryContainer = Color(0xFF002116),
  secondary = Color(0xFF4B6357),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFCDE9DA),
  onSecondaryContainer = Color(0xFF082018),
  tertiary = Color(0xFF46627A),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFCBE4FB),
  onTertiaryContainer = Color(0xFF031E30),
  background = Color(0xFFF6FAF7),
  onBackground = Color(0xFF181D1A),
  surface = Color(0xFFF6FAF7),
  onSurface = Color(0xFF181D1A),
  surfaceVariant = Color(0xFFDCE5DE),
  onSurfaceVariant = Color(0xFF404942),
  outline = Color(0xFF707973),
  outlineVariant = Color(0xFFC0C9C1),
  surfaceDim = Color(0xFFD6DBD7),
  surfaceBright = Color(0xFFF6FAF7),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFF0F5F1),
  surfaceContainer = Color(0xFFEAEFEB),
  surfaceContainerHigh = Color(0xFFE5EAE6),
  surfaceContainerHighest = Color(0xFFDFE4E0),
  error = Color(0xFFBA1A1A),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF85D6B4),
  onPrimary = Color(0xFF003826),
  primaryContainer = Color(0xFF00513A),
  onPrimaryContainer = Color(0xFFA2F2CC),
  secondary = Color(0xFFB3CCBC),
  onSecondary = Color(0xFF1F3529),
  secondaryContainer = Color(0xFF354B3E),
  onSecondaryContainer = Color(0xFFCFE9D9),
  tertiary = Color(0xFFAFC9E2),
  onTertiary = Color(0xFF183246),
  tertiaryContainer = Color(0xFF324A60),
  onTertiaryContainer = Color(0xFFCBE4FC),
  background = Color(0xFF0F1512),
  onBackground = Color(0xFFDEE4DF),
  surface = Color(0xFF0F1512),
  onSurface = Color(0xFFDEE4DF),
  surfaceVariant = Color(0xFF404942),
  onSurfaceVariant = Color(0xFFC0C9C1),
  outline = Color(0xFF8A938C),
  outlineVariant = Color(0xFF404942),
  surfaceDim = Color(0xFF0F1512),
  surfaceBright = Color(0xFF353B37),
  surfaceContainerLowest = Color(0xFF0A0F0C),
  surfaceContainerLow = Color(0xFF171D1A),
  surfaceContainer = Color(0xFF1B211D),
  surfaceContainerHigh = Color(0xFF252B27),
  surfaceContainerHighest = Color(0xFF303632),
  error = Color(0xFFFFB4AB),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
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
