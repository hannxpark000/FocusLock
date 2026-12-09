package com.hann.autoultrasaver.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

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
  val accent = AccentColors.getOrElse(accentIndex) { AccentColors[0] }
  val baseScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  val finalScheme = if (darkTheme && amoledDark) {
    baseScheme.copy(
      background = Color.Black,
      surface = Color(0xFF0A0A0A),
      surfaceContainerLowest = Color.Black,
      primary = accent
    )
  } else if (accentIndex != 0) {
    baseScheme.copy(primary = accent)
  } else {
    baseScheme
  }

  MaterialTheme(
    colorScheme = finalScheme,
    typography = Typography,
    content = content
  )
}
