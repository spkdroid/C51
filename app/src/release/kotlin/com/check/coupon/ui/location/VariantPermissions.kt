package com.check.coupon.ui.location

/** Release builds use a public HTTPS backend: nothing beyond location is needed. */
internal fun variantRuntimePermissions(): List<String> = emptyList()
