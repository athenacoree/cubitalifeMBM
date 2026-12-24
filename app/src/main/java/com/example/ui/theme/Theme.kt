package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.GlassOpacityLevel
import com.example.model.LiquidAccentPreset

@Immutable
data class GlassTokens(
  val barFill: Color,
  val barFillSecondary: Color,
  val barBorder: Color,
  val panelFill: Color,
  val panelCard: Color,
  val panelBorder: Color,
  val chipFill: Color,
  val chipSelectedFill: Color,
  val scrim: Color,
  val mutedText: Color,
  val accent: Color,
  val accentBright: Color,
  val isDark: Boolean,
)

val LocalGlassTokens = staticCompositionLocalOf {
  GlassTokens(
    barFill = Color(0x18FFFFFF),
    barFillSecondary = Color(0x14001420),
    barBorder = Color(0xCCF2FCFF),
    panelFill = Color.Transparent,
    panelCard = Color(0x1F041724),
    panelBorder = Color(0xCCE8FBFF),
    chipFill = Color(0x1EFFFFFF),
    chipSelectedFill = Color(0x3D23C7D9),
    scrim = Color(0x0D00080E),
    mutedText = Color(0xFFF1FBFF),
    accent = CaribbeanAqua,
    accentBright = CaribbeanAquaBright,
    isDark = true,
  )
}

private fun accentPair(preset: LiquidAccentPreset): Pair<Color, Color> = when (preset) {
  LiquidAccentPreset.AQUA -> CaribbeanAqua to CaribbeanAquaBright
  LiquidAccentPreset.CORAL -> SunsetCoral to Color(0xFFFF988A)
  LiquidAccentPreset.GOLD -> HavanaGold to Color(0xFFFFD97D)
}

private fun opacityMultiplier(level: GlassOpacityLevel): Float = when (level) {
  GlassOpacityLevel.SUBTLE -> 0.55f
  GlassOpacityLevel.MEDIUM -> 1.0f
  GlassOpacityLevel.STRONG -> 1.65f
}

private val CubitaShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(20.dp),
  large = RoundedCornerShape(28.dp),
)

@Composable
fun CubitaGoTheme(
  accentPreset: LiquidAccentPreset = LiquidAccentPreset.AQUA,
  glassOpacity: GlassOpacityLevel = GlassOpacityLevel.SUBTLE,
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val (accent, accentBright) = accentPair(accentPreset)
  val alphaMult = opacityMultiplier(glassOpacity)

  val colorScheme = if (darkTheme) {
    darkColorScheme(
      primary = accent,
      onPrimary = HavanaDeepNavy,
      primaryContainer = accent.copy(alpha = 0.25f),
      onPrimaryContainer = accentBright,
      secondary = SunsetCoral,
      onSecondary = Color.White,
      tertiary = HavanaGold,
      onTertiary = HavanaDeepNavy,
      background = HavanaDeepNavy,
      onBackground = InkPrimaryDark,
      surface = HavanaSurfaceDark,
      onSurface = InkPrimaryDark,
      surfaceVariant = Color(0xFF153D54),
      onSurfaceVariant = InkSecondaryDark,
      outline = accentBright.copy(alpha = 0.35f),
    )
  } else {
    lightColorScheme(
      primary = accent,
      onPrimary = Color.White,
      primaryContainer = accent.copy(alpha = 0.18f),
      onPrimaryContainer = HavanaDeepNavy,
      secondary = SunsetCoral,
      onSecondary = Color.White,
      tertiary = HavanaGold,
      onTertiary = HavanaDeepNavy,
      background = HavanaLightBg,
      onBackground = InkPrimaryLight,
      surface = Color.White,
      onSurface = InkPrimaryLight,
      surfaceVariant = Color(0xFFE1EFF4),
      onSurfaceVariant = InkSecondaryLight,
      outline = accent.copy(alpha = 0.42f),
    )
  }

  // Crystal-clear Liquid Glass tokens: near-invisible interior with crisp white specular rim.
  // Keeps overlays sharp and readable over both bright and dark game scenes.
  val glassTokens = GlassTokens(
    barFill = Color.White.copy(alpha = (0.09f * alphaMult).coerceIn(0.04f, 0.20f)),
    barFillSecondary = Color(0xFF001420).copy(alpha = (0.10f * alphaMult).coerceIn(0.04f, 0.24f)),
    barBorder = Color.White.copy(alpha = 0.80f),
    panelFill = Color.Transparent,
    panelCard = Color(0xFF021622).copy(alpha = (0.20f * alphaMult).coerceIn(0.11f, 0.36f)),
    panelBorder = Color.White.copy(alpha = 0.78f),
    chipFill = Color.White.copy(alpha = (0.10f * alphaMult).coerceIn(0.05f, 0.22f)),
    chipSelectedFill = accent.copy(alpha = (0.28f * alphaMult).coerceIn(0.18f, 0.44f)),
    scrim = Color.Black.copy(alpha = 0.06f),
    mutedText = Color(0xFFF3FCFF),
    accent = accent,
    accentBright = accentBright,
    isDark = darkTheme,
  )

  CompositionLocalProvider(LocalGlassTokens provides glassTokens) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = CubitaTypography,
      shapes = CubitaShapes,
      content = content,
    )
  }
}
