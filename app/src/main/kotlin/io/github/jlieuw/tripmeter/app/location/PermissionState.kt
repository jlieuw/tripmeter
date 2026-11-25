package io.github.jlieuw.tripmeter.app.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import io.github.jlieuw.tripmeter.engine.LocationStatus

/**
 * Pure decision: the permission/services part of the location status, or null when fine location is
 * granted and location services are on (the live GPS status then applies).
 */
internal fun permissionStatus(
    locationEnabled: Boolean,
    fineGranted: Boolean,
    coarseGranted: Boolean,
    askedBefore: Boolean,
): LocationStatus? = when {
    !locationEnabled -> LocationStatus.DISABLED
    fineGranted -> null
    coarseGranted -> LocationStatus.REDUCED
    !askedBefore -> LocationStatus.NOT_ASKED
    else -> LocationStatus.DENIED
}

/** Reads the current location permission and services state. */
class PermissionState(context: Context) {
    private val ctx = context.applicationContext
    private val prefs = ctx.getSharedPreferences("permission_state", Context.MODE_PRIVATE)
    private val locationManager = ctx.getSystemService(LocationManager::class.java)

    fun hasFine(): Boolean = granted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasCoarse(): Boolean = granted(Manifest.permission.ACCESS_COARSE_LOCATION)

    fun locationEnabled(): Boolean =
        locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager)

    /** Whether the location permission has ever been requested (set by the permission UI). */
    val askedBefore: Boolean get() = prefs.getBoolean(KEY_ASKED, false)

    /** Call when the permission dialog is shown, so a later refusal reads as DENIED, not NOT_ASKED. */
    fun markAsked() {
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
    }

    /** DISABLED / NOT_ASKED / DENIED / REDUCED, or null when fine location is granted and services are on. */
    fun status(): LocationStatus? = permissionStatus(locationEnabled(), hasFine(), hasCoarse(), askedBefore)

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val KEY_ASKED = "location_permission_asked"
    }
}
