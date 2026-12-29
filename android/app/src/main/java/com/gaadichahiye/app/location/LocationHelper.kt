package com.gaadichahiye.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class DeviceFix(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Double?,
    val timestampMs: Long,
    val provider: String
)

object LocationHelper {
    fun hasForegroundLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownFix(context: Context): DeviceFix? {
        if (!hasForegroundLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || isBetterLocation(loc, best)) {
                best = loc
            }
        }
        return best?.toDeviceFix()
    }

    @SuppressLint("MissingPermission")
    suspend fun requestFreshFix(context: Context, timeoutMs: Long = 8_000L): DeviceFix? {
        if (!hasForegroundLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val lastKnown = getLastKnownFix(context)
        if (lastKnown != null && (System.currentTimeMillis() - lastKnown.timestampMs) <= 2L * 60L * 1000L) {
            return lastKnown
        }
        val activeProvider = when {
            runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            else -> return lastKnown
        }

        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<DeviceFix?> { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        runCatching { manager.removeUpdates(this) }
                        if (cont.isActive) cont.resume(location.toDeviceFix())
                    }

                    override fun onProviderDisabled(provider: String) {
                        // Ignore and let timeout fall back to lastKnown
                    }
                }
                cont.invokeOnCancellation {
                    runCatching { manager.removeUpdates(listener) }
                }
                runCatching {
                    manager.requestLocationUpdates(
                        activeProvider,
                        0L,
                        0f,
                        listener,
                        Looper.getMainLooper()
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        return fresh ?: lastKnown
    }

    private fun isBetterLocation(candidate: Location, current: Location): Boolean {
        val timeDelta = candidate.time - current.time
        if (timeDelta > 2L * 60L * 1000L) return true
        if (timeDelta < -2L * 60L * 1000L) return false
        return candidate.accuracy < current.accuracy
    }

    private fun Location.toDeviceFix(): DeviceFix = DeviceFix(
        lat = latitude,
        lng = longitude,
        accuracyMeters = if (hasAccuracy() && accuracy > 0f) accuracy.toDouble() else null,
        timestampMs = if (time > 0L) time else System.currentTimeMillis(),
        provider = provider.orEmpty()
    )
}
