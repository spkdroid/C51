package com.check.coupon.ui.common

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.check.coupon.R
import com.check.coupon.model.OfferCategory

@get:StringRes
val OfferCategory.labelRes: Int
    get() = when (this) {
        OfferCategory.PANTRY -> R.string.category_pantry
        OfferCategory.SNACKS -> R.string.category_snacks
        OfferCategory.HEALTH -> R.string.category_health
        OfferCategory.HOUSEHOLD -> R.string.category_household
        OfferCategory.PERSONAL_CARE -> R.string.category_personal_care
        OfferCategory.OTHER -> R.string.category_other
    }

/** The same accents the server uses in its product artwork, so labels and images match. */
val OfferCategory.accent: Color
    get() = when (this) {
        OfferCategory.PANTRY -> Color(0xFFC27A22)
        OfferCategory.SNACKS -> Color(0xFFC9573A)
        OfferCategory.HEALTH -> Color(0xFF2F8A5B)
        OfferCategory.HOUSEHOLD -> Color(0xFF2F6DAE)
        OfferCategory.PERSONAL_CARE -> Color(0xFF7656BF)
        OfferCategory.OTHER -> Color(0xFF5D6B63)
    }
