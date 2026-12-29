package com.gaadichahiye.app.location

import android.app.job.JobParameters
import android.app.job.JobService
import com.gaadichahiye.app.data.FirebaseRestClient
import com.gaadichahiye.app.data.IndianHubs
import com.gaadichahiye.app.data.LocationSource
import com.gaadichahiye.app.data.SessionPreferences
import com.gaadichahiye.app.data.UserRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Periodic 15-minute background location heartbeat using native Android JobScheduler.
 * Zero WorkManager dependency required.
 */
class LocationSyncJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val prefs = SessionPreferences(applicationContext)
        val profile = prefs.loadProfile()
        val session = prefs.loadSession()
        if (session == null || profile == null || profile.role != UserRole.ROLE_OWNER || !prefs.isAutoShareEnabled()) {
            return false
        }
        if (!LocationHelper.hasForegroundLocationPermission(applicationContext)) {
            return false
        }

        runningJob = serviceScope.launch {
            var shouldRetry = false
            try {
                val fix = LocationHelper.getLastKnownFix(applicationContext) ?: return@launch
                val client = FirebaseRestClient(prefs)
                if (session.isExpired()) {
                    client.refreshTokenBlocking(session.refreshToken, session.email)
                }
                val vehicles = client.listOwnerVehiclesBlocking(profile.uid).filter { it.isAvailable }
                if (vehicles.isEmpty()) return@launch

                val hub = IndianHubs.nearestCity(fix.lat, fix.lng)
                val now = System.currentTimeMillis()
                var updatedCount = 0
                for (vehicle in vehicles) {
                    runCatching {
                        client.patchVehicleLocationAndLogPingBlocking(
                            vehicle = vehicle,
                            lat = fix.lat,
                            lng = fix.lng,
                            city = hub.city,
                            area = hub.name,
                            source = LocationSource.BACKGROUND_15M,
                            accuracyMeters = fix.accuracyMeters,
                            nowMs = now
                        )
                        updatedCount++
                    }
                }
                if (updatedCount > 0) {
                    prefs.saveLastPing(
                        timestampMs = now,
                        summary = "${hub.name}, ${hub.city} (Auto 15m · $updatedCount vehicle${if (updatedCount > 1) "s" else ""})",
                        count = updatedCount
                    )
                }
            } catch (_: Exception) {
                shouldRetry = true
            } finally {
                jobFinished(params, shouldRetry)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }
}
