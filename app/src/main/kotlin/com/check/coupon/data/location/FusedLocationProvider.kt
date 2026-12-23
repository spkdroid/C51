package com.check.coupon.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.check.coupon.model.GeoPoint
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** [LocationProvider] backed by Google Play services' Fused Location Provider. */
class FusedLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: FusedLocationProviderClient,
) : LocationProvider {

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun currentLocation(): GeoPoint? {
        if (!hasLocationPermission()) {
            Log.i(TAG, "No location permission")
            return null
        }
        return try {
            val request = CurrentLocationRequest.Builder()
                // A single fix when the list loads, so the battery cost is small. HIGH_ACCURACY lets
                // the provider fall back to GPS when there is no Wi-Fi/cell positioning (e.g. the
                // emulator). With only coarse permission the result is still approximate.
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                // Always a fresh fix: offers depend on where the user is now, and the cached offer
                // list stays on screen while it arrives.
                .setMaxUpdateAgeMillis(0)
                .setDurationMillis(FRESH_FIX_TIMEOUT_MS)
                .build()
            val cancellation = CancellationTokenSource()
            val fresh = withTimeoutOrNull(FRESH_FIX_TIMEOUT_MS) {
                client.getCurrentLocation(request, cancellation.token).await(cancellation)
            }
            val fix = fresh ?: client.lastLocation.await()?.takeIf { it.ageMillis() <= MAX_FALLBACK_AGE_MS }
            if (fix == null) Log.i(TAG, "No location fix available")
            fix?.let { GeoPoint(it.latitude, it.longitude) }
        } catch (e: SecurityException) {
            Log.w(TAG, "Location permission revoked", e)
            null
        } catch (e: ApiException) {
            Log.w(TAG, "Play services couldn't provide a location", e)
            null
        }
    }

    private fun Location.ageMillis(): Long =
        (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "FusedLocationProvider"
        const val FRESH_FIX_TIMEOUT_MS = 10_000L

        /** How old the last known location may be when no fresh fix arrives in time. */
        const val MAX_FALLBACK_AGE_MS = 30 * 60_000L
    }
}
