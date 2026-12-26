package com.samedhrmn.mentesebank.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The two leaves of the hinge: aubergine and brass.
object Brand {
    val Aubergine = Color(0xFF43203F)

    /** Surfaces and decoration only. Text on a light background uses the darker tertiary colour. */
    val Brass = Color(0xFFDDA83F)
    val OnBrass = Color(0xFF2B1D00)
}

private val Colors = lightColorScheme(
    primary = Color(0xFF43203F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9DCE8),
    onPrimaryContainer = Color(0xFF2E1230),
    secondary = Color(0xFF655A68),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E0EA),
    onSecondaryContainer = Color(0xFF241C27),
    tertiary = Color(0xFF7A5600),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF8E2AB),
    onTertiaryContainer = Color(0xFF3A2800),
    background = Color(0xFFF2F0F5),
    onBackground = Color(0xFF1D171F),
    surface = Color(0xFFF2F0F5),
    onSurface = Color(0xFF1D171F),
    surfaceVariant = Color(0xFFE3DEE7),
    onSurfaceVariant = Color(0xFF5B5260),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFAF8FB),
    surfaceContainerHigh = Color(0xFFEBE7EF),
    surfaceContainerHighest = Color(0xFFE3DEE7),
    outline = Color(0xFF857A8A),
    outlineVariant = Color(0xFFD5CEDA),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDCD8),
    onErrorContainer = Color(0xFF5C100B),
)

private val Base = Typography()

/** Equal-width digits, so that a balance or a countdown does not jitter. */
fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

private val Type = Typography(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp).tabular(),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp).tabular(),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp).tabular(),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold).tabular(),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp).tabular(),
    bodyLarge = Base.bodyLarge.copy(letterSpacing = 0.1.sp).tabular(),
    bodyMedium = Base.bodyMedium.copy(letterSpacing = 0.1.sp).tabular(),
)

private val Corners = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun MentesebankTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        typography = Type,
        shapes = Corners,
        content = content,
    )
}
