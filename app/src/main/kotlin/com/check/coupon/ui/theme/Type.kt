package com.check.coupon.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.em
import com.check.coupon.R

private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

private val jakarta = GoogleFont("Plus Jakarta Sans")

/**
 * Plus Jakarta Sans, downloaded through Google Play services on first use and cached by the system.
 * Until it arrives, or on devices without Play services, text uses the system sans-serif.
 */
val AppFontFamily = FontFamily(
    Font(googleFont = jakarta, fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = jakarta, fontProvider = googleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = jakarta, fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = jakarta, fontProvider = googleFontProvider, weight = FontWeight.Bold),
    Font(googleFont = jakarta, fontProvider = googleFontProvider, weight = FontWeight.ExtraBold),
)

private val base = Typography()

private fun TextStyle.jakarta(weight: FontWeight, tracking: Double? = null) = copy(
    fontFamily = AppFontFamily,
    fontWeight = weight,
    letterSpacing = tracking?.em ?: letterSpacing,
)

val CouponTypography = Typography(
    displayLarge = base.displayLarge.jakarta(FontWeight.Bold, -0.02),
    displayMedium = base.displayMedium.jakarta(FontWeight.Bold, -0.02),
    displaySmall = base.displaySmall.jakarta(FontWeight.Bold, -0.015),
    headlineLarge = base.headlineLarge.jakarta(FontWeight.Bold, -0.01),
    headlineMedium = base.headlineMedium.jakarta(FontWeight.Bold, -0.01),
    headlineSmall = base.headlineSmall.jakarta(FontWeight.Bold, -0.005),
    titleLarge = base.titleLarge.jakarta(FontWeight.Bold),
    titleMedium = base.titleMedium.jakarta(FontWeight.SemiBold),
    titleSmall = base.titleSmall.jakarta(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.jakarta(FontWeight.Normal),
    bodyMedium = base.bodyMedium.jakarta(FontWeight.Normal),
    bodySmall = base.bodySmall.jakarta(FontWeight.Normal),
    labelLarge = base.labelLarge.jakarta(FontWeight.SemiBold),
    labelMedium = base.labelMedium.jakarta(FontWeight.SemiBold),
    labelSmall = base.labelSmall.jakarta(FontWeight.SemiBold, 0.04),
)
