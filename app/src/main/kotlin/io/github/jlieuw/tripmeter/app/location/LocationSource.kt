package io.github.jlieuw.tripmeter.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/** Raw location updates: fused provider by default, or the platform GPS provider when forced. */
class LocationSource(context: Context) {
    private val ctx = context.applicationContext

    /**
     * Cold flow of fixes; registers on collection and unregisters on cancellation. Empty when fine
     * location permission is not granted. Registration failures surface as flow errors.
     */
    fun fixes(forceLocationManager: Boolean): Flow<Location> {
        if (!hasFine()) return emptyFlow()
        val flow = if (forceLocationManager) platformGps() else fused()
        return flow.buffer(Channel.UNLIMITED)
    }

    private fun hasFine() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked in fixes()
    private fun fused(): Flow<Location> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(ctx)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 50)
            .setMinUpdateIntervalMillis(0)
            .setMinUpdateDistanceMeters(0f)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(it) }
            }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            .addOnFailureListener { e -> close(e) }
        awaitClose { client.removeLocationUpdates(callback) }
    }

    @SuppressLint("MissingPermission") // checked in fixes()
    private fun platformGps(): Flow<Location> = callbackFlow {
        val lm = ctx.getSystemService(LocationManager::class.java)
            ?: throw IllegalStateException("LocationManager unavailable")
        // LocationListenerCompat supplies default bodies for the provider/status callbacks,
        // which are abstract on API < 30.
        val listener = LocationListenerCompat { trySend(it) }
        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 50, 0f, listener, Looper.getMainLooper())
        awaitClose { lm.removeUpdates(listener) }
    }
}
