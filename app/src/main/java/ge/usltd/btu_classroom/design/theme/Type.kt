package ge.usltd.btu_classroom.design.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun campusStyle(size: Int, height: Int, weight: FontWeight = FontWeight.Normal) =
  TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = height.sp,
  )

val AppTypography = Typography(
  displayLarge = campusStyle(36, 42, FontWeight.ExtraBold),
  displayMedium = campusStyle(28, 34, FontWeight.ExtraBold),
  displaySmall = campusStyle(28, 34, FontWeight.Bold),
  headlineLarge = campusStyle(24, 30, FontWeight.Bold),
  headlineMedium = campusStyle(20, 26, FontWeight.Bold),
  headlineSmall = campusStyle(20, 26, FontWeight.Bold),
  titleLarge = campusStyle(18, 24, FontWeight.SemiBold),
  titleMedium = campusStyle(16, 22, FontWeight.SemiBold),
  titleSmall = campusStyle(14, 20, FontWeight.SemiBold),
  bodyLarge = campusStyle(16, 22),
  bodyMedium = campusStyle(14, 20),
  bodySmall = campusStyle(12, 16),
  labelLarge = campusStyle(14, 20, FontWeight.SemiBold),
  labelMedium = campusStyle(12, 16, FontWeight.Medium),
  labelSmall = campusStyle(11, 14, FontWeight.SemiBold),
)

/** Native fallback for the reference's Fragment Mono course identifiers. */
val CampusMono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
