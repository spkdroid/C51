package com.check.coupon.ui.common

import java.util.Locale
import kotlin.math.roundToInt

/** `850 m` under a kilometre (to the nearest 10 m), `1.6 km` above it. */
fun formatDistance(km: Double, locale: Locale = Locale.getDefault()): String =
    if (km < 1.0) {
        "${((km * 1000) / 10).roundToInt() * 10} m"
    } else {
        String.format(locale, "%.1f km", km)
    }
