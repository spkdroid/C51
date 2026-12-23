package com.check.coupon.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand: a deep emerald for money and "you earn this", a warm amber accent, and quiet green-grey
// neutrals so product photos carry the colour.

internal val LightColors = lightColorScheme(
    primary = Color(0xFF0B6B4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8EEDC),
    onPrimaryContainer = Color(0xFF002A1C),
    inversePrimary = Color(0xFF86D8B5),
    secondary = Color(0xFF4C6358),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E9DD),
    onSecondaryContainer = Color(0xFF0B1F16),
    tertiary = Color(0xFF8A5100),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB8),
    onTertiaryContainer = Color(0xFF2C1700),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7FAF8),
    onBackground = Color(0xFF181C1A),
    surface = Color(0xFFF7FAF8),
    onSurface = Color(0xFF181C1A),
    surfaceVariant = Color(0xFFDCE5DF),
    onSurfaceVariant = Color(0xFF404943),
    surfaceTint = Color(0xFF0B6B4F),
    inverseSurface = Color(0xFF2D312F),
    inverseOnSurface = Color(0xFFEEF2EF),
    outline = Color(0xFF707973),
    outlineVariant = Color(0xFFC0C9C2),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF7FAF8),
    surfaceDim = Color(0xFFD7DBD8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F5F2),
    surfaceContainer = Color(0xFFEBEFEC),
    surfaceContainerHigh = Color(0xFFE6E9E7),
    surfaceContainerHighest = Color(0xFFE0E3E1),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF86D8B5),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF00513D),
    onPrimaryContainer = Color(0xFFA5F4D0),
    inversePrimary = Color(0xFF0B6B4F),
    secondary = Color(0xFFB4CCBF),
    onSecondary = Color(0xFF1F352B),
    secondaryContainer = Color(0xFF354B41),
    onSecondaryContainer = Color(0xFFD0E8DA),
    tertiary = Color(0xFFFFB866),
    onTertiary = Color(0xFF492900),
    tertiaryContainer = Color(0xFF693D00),
    onTertiaryContainer = Color(0xFFFFDDB8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFDEE4E0),
    surface = Color(0xFF0F1412),
    onSurface = Color(0xFFDEE4E0),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFBFC9C2),
    surfaceTint = Color(0xFF86D8B5),
    inverseSurface = Color(0xFFDEE4E0),
    inverseOnSurface = Color(0xFF2D312F),
    outline = Color(0xFF8A938D),
    outlineVariant = Color(0xFF404943),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF353A37),
    surfaceDim = Color(0xFF0F1412),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF171D1A),
    surfaceContainer = Color(0xFF1B211E),
    surfaceContainerHigh = Color(0xFF262B29),
    surfaceContainerHighest = Color(0xFF303633),
)

/** Colours the Material scheme has no slot for. */
@Immutable
data class BrandColors(
    /** The summary card's gradient, top-left to bottom-right. */
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    /** Highlight on the summary card (the amount you can earn). */
    val heroAccent: Color,
    /** Behind product images, which are drawn on white plates. */
    val imageBackdrop: Color,
)

internal val LightBrandColors = BrandColors(
    heroStart = Color(0xFF0E7A5A),
    heroEnd = Color(0xFF064532),
    onHero = Color(0xFFFFFFFF),
    heroAccent = Color(0xFFFFD08A),
    imageBackdrop = Color(0xFFF1F4F2),
)

internal val DarkBrandColors = BrandColors(
    heroStart = Color(0xFF0D5C45),
    heroEnd = Color(0xFF06291F),
    onHero = Color(0xFFE9F5EF),
    heroAccent = Color(0xFFFFC676),
    imageBackdrop = Color(0xFF202623),
)

val LocalBrandColors = staticCompositionLocalOf { LightBrandColors }
