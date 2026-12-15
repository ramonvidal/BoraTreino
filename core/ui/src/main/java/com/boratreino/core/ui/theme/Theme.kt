package com.boratreino.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boratreino.core.ui.R

/*
 * The app's look is "Monolito" (owner's choice, December 2026): ALWAYS dark, one yellow accent (the launcher icon's #FEC204), big Space Grotesk
 * numbers, Inter text, few cards. The earlier light "Sunny" look (warm page, yellow, Figtree) is retired:
 * the phone's dark mode setting no longer matters and there is no light scheme.
 * Fonts: Space Grotesk (Medium, Bold) and Inter (Regular, Medium, SemiBold, Bold), static TTFs under the SIL
 * Open Font License, bundled in res/font; licenses in assets/licenses.
 */

/** The Monolito palette. Yellow ([Brand], the launcher icon's colour) never carries light text: use [OnBrand] on it. */
object Monolito {
    val Page = Color(0xFF0E0F0C)
    val Card = Color(0xFF1A1C17)
    val Tile = Color(0xFF23251F)
    val Line = Color(0xFF23251F)
    val Outline = Color(0xFF34372F)
    val Ink = Color(0xFFF2F2EC)
    val Muted = Color(0xFF9A9C93)
    /** The accent: the main button, selected things, the current item, progress, records. */
    val Brand = Color(0xFFFEC204)
    val OnBrand = Color(0xFF0E0F0C)
    val BrandSoft = Color(0xFF33290A)
    /** The strongest step of the body map and the charts' second series. */
    val BrandDeep = Color(0xFFB88A00)
    /** Done / success uses the accent too (no separate green). */
    val Ok = Color(0xFFFEC204)
    val OkSoft = Color(0xFF33290A)
    val Pink = Color(0xFFFF7AB0)
    val PinkSoft = Color(0xFF3A1F2B)
    /** Warnings are orange so they never read as the yellow accent. */
    val Warn = Color(0xFFFF9F5A)
    val WarnSoft = Color(0xFF2E1B0D)
    val WarnBorder = Color(0xFF6B3A14)
    val Error = Color(0xFFFF8A80)
    val ErrorContainer = Color(0xFF3A1512)
}

private val MonolitoColors = darkColorScheme(
    primary = Monolito.Brand,
    onPrimary = Monolito.OnBrand,
    primaryContainer = Monolito.Brand,
    onPrimaryContainer = Monolito.OnBrand,
    secondary = Monolito.Brand,
    onSecondary = Monolito.OnBrand,
    secondaryContainer = Monolito.BrandSoft,
    onSecondaryContainer = Monolito.Brand,
    tertiary = Monolito.Pink,
    onTertiary = Monolito.OnBrand,
    tertiaryContainer = Monolito.PinkSoft,
    onTertiaryContainer = Monolito.Pink,
    background = Monolito.Page,
    onBackground = Monolito.Ink,
    surface = Monolito.Page,
    onSurface = Monolito.Ink,
    surfaceVariant = Monolito.Tile,
    onSurfaceVariant = Monolito.Muted,
    surfaceTint = Monolito.Brand,
    surfaceContainerLowest = Monolito.Card,
    surfaceContainerLow = Monolito.Card,
    surfaceContainer = Monolito.Card,
    surfaceContainerHigh = Monolito.Card,
    surfaceContainerHighest = Monolito.Tile,
    outline = Monolito.Outline,
    outlineVariant = Monolito.Line,
    error = Monolito.Error,
    onError = Monolito.OnBrand,
    errorContainer = Monolito.ErrorContainer,
    onErrorContainer = Monolito.Error,
    inverseSurface = Monolito.Ink,
    inverseOnSurface = Monolito.Page,
    inversePrimary = Color(0xFF7A5C00),
)

/** Big numbers (weights, reps, timers, counts): Space Grotesk. */
val Numbers = FontFamily(
    Font(R.font.spacegrotesk_medium, FontWeight.Medium),
    Font(R.font.spacegrotesk_bold, FontWeight.Bold),
)

/** Text: Inter. */
private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun style(size: Int, weight: FontWeight) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.3f).sp,
)

/** Display and headline: Space Grotesk Bold, tight (-0.02 em letter spacing, 1.05x line height). */
private fun display(size: Int) = TextStyle(
    fontFamily = Numbers,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = (size * 1.05f).sp,
    letterSpacing = (-0.02f).em,
)

private val MonolitoTypography = Typography(
    displayLarge = display(32),
    displayMedium = display(32),
    displaySmall = display(28),
    headlineLarge = display(28),
    headlineMedium = display(24),
    headlineSmall = display(20),
    titleLarge = style(20, FontWeight.SemiBold),
    titleMedium = style(16, FontWeight.SemiBold),
    titleSmall = style(14, FontWeight.SemiBold),
    bodyLarge = style(16, FontWeight.Normal),
    bodyMedium = style(15, FontWeight.Normal),
    bodySmall = style(13, FontWeight.Normal),
    labelLarge = style(14, FontWeight.SemiBold),
    labelMedium = style(13, FontWeight.SemiBold),
    labelSmall = style(12, FontWeight.Medium),
)

private val PlainShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * The app has its own look, so the phone's wallpaper colours (dynamic color) are not used. The look is always
 * Monolito (dark): [darkTheme] is kept so callers and tests compile, but both values give the same colours (the
 * light Sunny look is retired).
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun BoraTreinoTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = MonolitoColors, typography = MonolitoTypography, shapes = PlainShapes, content = content)
}
