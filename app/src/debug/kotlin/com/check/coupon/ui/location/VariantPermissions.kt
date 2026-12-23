package com.check.coupon.ui.location

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build

/**
 * Debug builds talk to the mock server at 10.0.2.2, a private address. On Android 17+ (API 37)
 * that needs ACCESS_LOCAL_NETWORK, so it's requested in the same dialog as location.
 */
@SuppressLint("InlinedApi") // Guarded by the SDK_INT check.
internal fun variantRuntimePermissions(): List<String> =
    if (Build.VERSION.SDK_INT >= LOCAL_NETWORK_PROTECTION_SDK) listOf(Manifest.permission.ACCESS_LOCAL_NETWORK) else emptyList()

private const val LOCAL_NETWORK_PROTECTION_SDK = 37
