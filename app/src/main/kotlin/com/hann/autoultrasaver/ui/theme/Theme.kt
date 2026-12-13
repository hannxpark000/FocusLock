package com.hann.autoultrasaver.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AccentColors = listOf(
  Color(0xFF059669), // Emerald
  Color(0xFF2563EB), // Blue
  Color(0xFF7C3AED), // Purple
  Color(0xFFEA580C)  // Orange
)

private val DarkColorScheme = darkColorScheme(
  primary = primaryDark,
  primaryContainer = primaryContainerDark,
  secondary = secondaryDark,
  tertiary = tertiaryDark
)

private val LightColorScheme = lightColorScheme(
  primary = primaryLight,
  primaryContainer = primaryContainerLight,
  secondary = secondaryLight,
  tertiary = tertiaryLight
)

@Composable
fun AutoUltraSaverTheme(
  themeMode: Int = 0, // 0: System, 1: Light, 2: Dark
  dynamicColor: Boolean = true,
  amoledDark: Boolean = false,
  accentIndex: Int = 0,
  content: @Composable () -> Unit
) {
  val darkTheme = when (themeMode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
  }
  val isMaterialYou = accentIndex == 4 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  val accent = AccentColors.getOrElse(accentIndex) { AccentColors[0] }
  val baseScheme = when {
    (isMaterialYou || dynamicColor) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  val effectiveAccent = if (isMaterialYou) baseScheme.primary else accent
  val themedScheme = if (isMaterialYou) {
    baseScheme
  } else {
    val lightOnContainer = lerp(accent, Color.Black, 0.38f)
    baseScheme.copy(
      primary = accent,
      onPrimary = Color.White,
      primaryContainer = accent.copy(alpha = if (darkTheme) 0.28f else 0.14f),
      onPrimaryContainer = if (darkTheme) Color.White else lightOnContainer,
      secondaryContainer = accent.copy(alpha = if (darkTheme) 0.24f else 0.14f),
      onSecondaryContainer = if (darkTheme) Color.White else lightOnContainer
    )
  }
  val finalScheme = when {
    darkTheme && amoledDark -> themedScheme.copy(
      background = Color.Black,
      surface = Color(0xFF0A0D10),
      surfaceVariant = Color(0xFF14181E),
      surfaceContainer = Color(0xFF080A0C),
      surfaceContainerHigh = Color(0xFF12161C),
      surfaceContainerLowest = Color.Black,
      surfaceTint = Color.Transparent,
      outlineVariant = Color.White.copy(alpha = 0.13f),
      primary = effectiveAccent
    )
    darkTheme -> themedScheme.copy(
      background = Color(0xFF07090B),
      surface = Color(0xFF0E1217),
      surfaceVariant = Color(0xFF171C24),
      surfaceContainer = Color(0xFF0B0E12),
      surfaceContainerHigh = Color(0xFF151B23),
      surfaceContainerLowest = Color(0xFF07090B),
      surfaceTint = Color.Transparent,
      outlineVariant = Color.White.copy(alpha = 0.11f),
      primary = effectiveAccent
    )
    else -> themedScheme.copy(
      background = Color(0xFFF6F8FA),
      surface = Color.White,
      surfaceVariant = Color(0xFFEEF2F6),
      surfaceContainer = Color(0xFFF1F5F9),
      surfaceContainerHigh = Color(0xFFE9EFF5),
      surfaceContainerLowest = Color(0xFFF6F8FA),
      surfaceTint = Color.Transparent,
      outlineVariant = Color.Black.copy(alpha = 0.10f),
      primary = effectiveAccent
    )
  }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !darkTheme
      controller.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  MaterialTheme(
    colorScheme = finalScheme,
    typography = Typography,
    content = content
  )
}
