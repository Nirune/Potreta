package com.nirune.potreta.stamp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Live device location for photos without EXIF GPS.
 * Uses FusedLocationProviderClient when Play Services is available,
 * otherwise falls back to LocationManager.
 */
object LocationProvider {

    suspend fun currentLocation(context: Context): DoubleArray? = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return@withContext null

        if (GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        ) {
            val fused = runCatching { fusedLocation(context) }.getOrNull()
            if (fused != null) return@withContext fused
        }
        return@withContext managerLocation(context)
    }

    private suspend fun fusedLocation(context: Context): DoubleArray? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val current = suspendCancellableCoroutine { continuation ->
            runCatching {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
                    .addOnCanceledListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        }
        if (current != null) return toCoordinates(current)

        val last = suspendCancellableCoroutine { continuation ->
            runCatching {
                client.lastLocation
                    .addOnSuccessListener { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        }
        return last?.let { toCoordinates(it) }
    }

    private fun managerLocation(context: Context): DoubleArray? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        var best: Location? = null
        for (provider in manager.getProviders(true)) {
            val location = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
                ?: continue
            if (best == null || location.accuracy < best.accuracy) best = location
        }
        return best?.let { toCoordinates(it) }
    }

    private fun toCoordinates(location: Location): DoubleArray {
        val lat = location.latitude
        val lon = location.longitude
        if (!lat.isFinite() || !lon.isFinite()) throw IllegalStateException("Lokasi tidak valid")
        return doubleArrayOf(lat, lon)
    }
}