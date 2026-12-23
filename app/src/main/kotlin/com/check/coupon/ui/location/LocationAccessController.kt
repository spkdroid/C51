package com.check.coupon.ui.location

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority

/** Actions the location banner can trigger. */
@Stable
class LocationAccessController internal constructor(
    private val onRequestPermission: () -> Unit,
    private val onTurnOnLocation: () -> Unit,
) {
    /** Shows the permission dialog, or the app's settings page once the user has said "don't ask again". */
    fun requestPermission() = onRequestPermission()

    /** Shows the system "turn on location" dialog, falling back to the location settings screen. */
    fun turnOnLocation() = onTurnOnLocation()
}

/**
 * Works out whether the app may use location and reports it through [onAccessChanged]:
 * on first composition (asking for permission, then for location to be switched on, once each),
 * after every dialog, and whenever the screen resumes (the user may have changed settings).
 */
@Composable
fun rememberLocationAccessController(onAccessChanged: (LocationAccess) -> Unit): LocationAccessController {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentOnAccessChanged by rememberUpdatedState(onAccessChanged)
    var askedForPermission by rememberSaveable { mutableStateOf(false) }
    var askedToTurnOnLocation by rememberSaveable { mutableStateOf(false) }
    // While a system dialog is open the answer isn't known yet, so resume events don't report.
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    // The first resume can arrive before the start-up check below. Reporting then would show
    // "permission denied" behind the permission dialog, so resumes wait until that check has run.
    var initialCheckDone by rememberSaveable { mutableStateOf(false) }

    fun report() = currentOnAccessChanged(context.locationAccess())

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        dialogOpen = false
        report()
    }

    fun turnOnLocation() {
        askedToTurnOnLocation = true
        dialogOpen = true
        val request = LocationSettingsRequest.Builder()
            .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 10_000).build())
            .build()
        LocationServices.getSettingsClient(context).checkLocationSettings(request)
            .addOnSuccessListener {
                dialogOpen = false
                report()
            }
            .addOnFailureListener { error ->
                if (error is ResolvableApiException) {
                    settingsLauncher.launch(IntentSenderRequest.Builder(error.resolution).build())
                } else {
                    // No Play services dialog available: send the user to the settings screen and
                    // pick up the change when the app resumes.
                    dialogOpen = false
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
            }
    }

    fun afterPermissionCheck() {
        if (context.locationAccess() == LocationAccess.SERVICES_OFF && !askedToTurnOnLocation) {
            turnOnLocation()
        } else {
            report()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        dialogOpen = false
        afterPermissionCheck()
    }

    fun requestPermission() {
        val canShowDialog = !askedForPermission ||
            (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION))
        if (canShowDialog) {
            askedForPermission = true
            dialogOpen = true
            permissionLauncher.launch((LOCATION_PERMISSIONS + variantRuntimePermissions()).toTypedArray())
        } else {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
        }
    }

    LaunchedEffect(Unit) {
        initialCheckDone = true
        // Someone who chose "approximate" keeps it: only ask when there is no location access at all.
        val missing = !context.hasLocationPermission() || variantRuntimePermissions().any { !context.isGranted(it) }
        if (!askedForPermission && missing) requestPermission() else afterPermissionCheck()
    }

    LifecycleResumeEffect(Unit) {
        if (initialCheckDone && !dialogOpen) report()
        onPauseOrDispose { }
    }

    return remember { LocationAccessController(::requestPermission, ::turnOnLocation) }
}

fun Context.locationAccess(): LocationAccess {
    val permitted = hasLocationPermission()
    if (!permitted) return LocationAccess.PERMISSION_DENIED
    val locationManager = getSystemService(LocationManager::class.java)
    return if (locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager)) {
        LocationAccess.GRANTED
    } else {
        LocationAccess.SERVICES_OFF
    }
}

private fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * Both are requested together, as Android 12+ expects, so the system dialog offers "precise" and
 * "approximate". Either is enough for this app.
 */
private val LOCATION_PERMISSIONS = listOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

private fun Context.hasLocationPermission(): Boolean = LOCATION_PERMISSIONS.any { isGranted(it) }
