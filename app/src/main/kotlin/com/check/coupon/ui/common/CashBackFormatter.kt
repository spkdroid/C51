package com.check.coupon.ui.common

import java.text.NumberFormat
import java.util.Locale

/** Formats a cash back amount as dollars, for example `1.5` as `$1.50`. */
fun formatCashBack(amount: Double, locale: Locale = Locale.US): String =
    NumberFormat.getCurrencyInstance(locale).format(amount)
