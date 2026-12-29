package com.gaadichahiye.app.ui.state

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gaadichahiye.app.data.AuthSession
import com.gaadichahiye.app.data.CompressedPhoto
import com.gaadichahiye.app.data.FirebaseConfig
import com.gaadichahiye.app.data.FirebaseRestClient
import com.gaadichahiye.app.data.ImageCompressor
import com.gaadichahiye.app.data.IndianHubs
import com.gaadichahiye.app.data.LocationPing
import com.gaadichahiye.app.data.LocationSource
import com.gaadichahiye.app.data.NominatimClient
import com.gaadichahiye.app.data.PhoneAuthUtils
import com.gaadichahiye.app.data.SearchFilter
import com.gaadichahiye.app.data.SessionPreferences
import com.gaadichahiye.app.data.SystemStatus
import com.gaadichahiye.app.data.UserProfile
import com.gaadichahiye.app.data.UserRole
import com.gaadichahiye.app.data.Vehicle
import com.gaadichahiye.app.data.VehicleDraft
import com.gaadichahiye.app.data.VehicleImage
import com.gaadichahiye.app.data.VehicleMatch
import com.gaadichahiye.app.data.VehicleMatcher
import com.gaadichahiye.app.location.LocationHelper
import com.gaadichahiye.app.location.LocationSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class MainUiState(
    val initializing: Boolean = true,
    val session: AuthSession? = null,
    val currentUser: UserProfile? = null,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val systemStatus: SystemStatus? = null,
    val statusLoading: Boolean = false,
    val statusError: String? = null,
    val allVehicles: List<Vehicle> = emptyList(),
    val vehiclesLoading: Boolean = false,
    val vehiclesError: String? = null,
    val searchFilter: SearchFilter = SearchFilter(),
    val matchedVehicles: List<VehicleMatch> = emptyList(),
    val ownerPings: List<LocationPing> = emptyList(),
    val pingsLoading: Boolean = false,
    val imageBitmaps: Map<String, Bitmap> = emptyMap(),
    val loadingImageIds: Set<String> = emptySet(),
    val autoShareEnabled: Boolean = false,
    val jobScheduled: Boolean = false,
    val lastPingAtMs: Long = 0L,
    val lastPingSummary: String = "",
    val fleetBusy: Boolean = false,
    val snackbarMessage: String? = null
) {
    val myVehicles: List<Vehicle>
        get() {
            val uid = currentUser?.uid ?: return emptyList()
            return allVehicles.filter { it.ownerUid == uid }.sortedByDescending { it.updatedAtMs }
        }
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = SessionPreferences(application)
    private val api = FirebaseRestClient(prefs)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        restoreSession()
        refreshPublicStatus()
    }

    private fun restoreSession() {
        val ctx = getApplication<Application>()
        val savedSession = prefs.loadSession()
        val savedProfile = prefs.loadProfile()
        _uiState.update {
            it.copy(
                initializing = false,
                session = savedSession,
                currentUser = savedProfile,
                autoShareEnabled = prefs.isAutoShareEnabled(),
                jobScheduled = LocationSyncScheduler.isScheduled(ctx),
                lastPingAtMs = prefs.getLastPingAtMs(),
                lastPingSummary = prefs.getLastPingSummary()
            )
        }
        if (savedSession != null) {
            viewModelScope.launch {
                val refreshed = api.refreshSessionIfNeeded()
                refreshed.onSuccess { session ->
                    _uiState.update { it.copy(session = session) }
                    api.fetchUserProfile(session.uid).onSuccess { profile ->
                        if (profile != null) {
                            prefs.setAutoShareEnabled(profile.autoShareLocation)
                            _uiState.update {
                                it.copy(
                                    currentUser = profile,
                                    autoShareEnabled = profile.autoShareLocation
                                )
                            }
                        }
                    }
                }.onFailure {
                    // Leave cached profile visible unless token refresh explicitly failed with 400/401
                }
            }
        }
    }

    fun refreshPublicStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(statusLoading = true, statusError = null) }
            api.fetchPublicSystemStatus()
                .onSuccess { status ->
                    _uiState.update { it.copy(systemStatus = status, statusLoading = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            statusLoading = false,
                            statusError = err.message ?: "Could not reach status endpoint."
                        )
                    }
                }
        }
    }

    fun signIn(rawPhone: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            api.signIn(rawPhone, pin)
                .onSuccess { (session, profile) ->
                    val autoShare = profile.role == UserRole.ROLE_OWNER && profile.autoShareLocation
                    prefs.setAutoShareEnabled(autoShare)
                    val ctx = getApplication<Application>()
                    val scheduled = if (autoShare && LocationHelper.hasForegroundLocationPermission(ctx)) {
                        LocationSyncScheduler.schedule(ctx)
                    } else {
                        LocationSyncScheduler.isScheduled(ctx)
                    }
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            session = session,
                            currentUser = profile,
                            authError = null,
                            autoShareEnabled = autoShare,
                            jobScheduled = scheduled
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(authLoading = false, authError = err.message ?: "Sign in failed.")
                    }
                }
        }
    }

    fun register(
        rawPhone: String,
        pin: String,
        fullName: String,
        role: UserRole,
        city: String,
        businessName: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            api.register(rawPhone, pin, fullName, role, city, businessName)
                .onSuccess { (session, profile) ->
                    val autoShare = role == UserRole.ROLE_OWNER
                    prefs.setAutoShareEnabled(autoShare)
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            session = session,
                            currentUser = profile,
                            authError = null,
                            autoShareEnabled = autoShare
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(authLoading = false, authError = err.message ?: "Registration failed.")
                    }
                }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    /**
     * Triggered from MainActivity inside `LaunchedEffect(uiState.currentUser?.uid)`.
     * Never called from AuthScreen's composable coroutine scope.
     */
    fun loadPostLoginData(uid: String) {
        refreshVehicles()
        refreshPublicStatus()
        if (_uiState.value.currentUser?.role == UserRole.ROLE_OWNER) {
            refreshOwnerPings(uid)
        }
    }

    fun refreshVehicles() {
        viewModelScope.launch {
            _uiState.update { it.copy(vehiclesLoading = true, vehiclesError = null) }
            api.listAllVehicles()
                .onSuccess { list ->
                    _uiState.update { state ->
                        val matches = VehicleMatcher.filterAndSort(list, state.searchFilter)
                        state.copy(
                            allVehicles = list,
                            matchedVehicles = matches,
                            vehiclesLoading = false
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            vehiclesLoading = false,
                            vehiclesError = err.message ?: "Failed to load vehicles."
                        )
                    }
                }
        }
    }

    fun refreshOwnerPings(uid: String? = _uiState.value.currentUser?.uid) {
        val ownerUid = uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(pingsLoading = true) }
            api.fetchOwnerPings(ownerUid)
                .onSuccess { pings ->
                    _uiState.update { it.copy(ownerPings = pings, pingsLoading = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(pingsLoading = false) }
                }
        }
    }

    fun updateSearchFilter(transform: (SearchFilter) -> SearchFilter) {
        _uiState.update { state ->
            val updated = transform(state.searchFilter)
            val matches = VehicleMatcher.filterAndSort(state.allVehicles, updated)
            state.copy(searchFilter = updated, matchedVehicles = matches)
        }
    }

    fun resetFilters() {
        updateSearchFilter {
            SearchFilter()
        }
    }

    fun requestImageLoad(imageId: String) {
        val current = _uiState.value
        if (current.imageBitmaps.containsKey(imageId) || imageId in current.loadingImageIds) return
        _uiState.update { it.copy(loadingImageIds = it.loadingImageIds + imageId) }
        viewModelScope.launch {
            val result = api.fetchVehicleImage(imageId)
            val bitmap = result.getOrNull()?.let { img ->
                withContext(Dispatchers.Default) {
                    ImageCompressor.decodeBase64ToBitmap(imageId, img.imageBase64)
                }
            }
            _uiState.update { state ->
                state.copy(
                    imageBitmaps = if (bitmap != null) state.imageBitmaps + (imageId to bitmap) else state.imageBitmaps,
                    loadingImageIds = state.loadingImageIds - imageId
                )
            }
        }
    }

    fun saveVehicle(
        draft: VehicleDraft,
        newPhotoUris: List<Uri>,
        removedPhotoIds: Set<String>,
        onDone: (Boolean) -> Unit
    ) {
        val profile = _uiState.value.currentUser ?: return
        if (profile.role != UserRole.ROLE_OWNER) {
            postMessage("Only vehicle owners can add or edit vehicles.")
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(fleetBusy = true) }
            val result = runCatching {
                val now = System.currentTimeMillis()
                val vehicleId = draft.vehicleId ?: "veh_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val existing = _uiState.value.allVehicles.firstOrNull { it.vehicleId == vehicleId }
                val remainingExisting = draft.existingPhotoIds.filterNot { it in removedPhotoIds }

                // Delete removed photo docs
                for (oldId in removedPhotoIds) {
                    api.deleteVehicleImage(oldId)
                    ImageCompressor.evict(oldId)
                }

                // Assign slots 0..3 for new compressed photos
                val usedSlots = remainingExisting.mapNotNull { id ->
                    id.substringAfterLast("__").toIntOrNull()
                }.toMutableSet()
                val uploadedIds = remainingExisting.toMutableList()

                val ctx = getApplication<Application>()
                val compressedList = mutableListOf<CompressedPhoto>()
                for (uri in newPhotoUris) {
                    val slot = (0 until FirebaseConfig.MAX_PHOTOS_PER_VEHICLE).firstOrNull { it !in usedSlots } ?: break
                    val compressed = withContext(Dispatchers.IO) {
                        ImageCompressor.compressFromUri(ctx, uri, slot)
                    }.getOrThrow()
                    usedSlots.add(slot)
                    compressedList.add(compressed)
                }

                for (comp in compressedList) {
                    val imageId = "${vehicleId}__${comp.slot}"
                    val imgDoc = VehicleImage(
                        imageId = imageId,
                        vehicleId = vehicleId,
                        ownerUid = profile.uid,
                        slot = comp.slot,
                        mimeType = "image/jpeg",
                        sizeBytes = comp.rawBytes.size,
                        imageBase64 = comp.base64,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                    api.uploadVehicleImage(imgDoc).getOrThrow()
                    uploadedIds.add(imageId)
                    // Prime memory cache immediately
                    withContext(Dispatchers.Default) {
                        ImageCompressor.decodeBase64ToBitmap(imageId, comp.base64)?.let { bmp ->
                            _uiState.update { st -> st.copy(imageBitmaps = st.imageBitmaps + (imageId to bmp)) }
                        }
                    }
                }

                val vehicle = Vehicle(
                    vehicleId = vehicleId,
                    ownerUid = profile.uid,
                    ownerPhone = profile.phone,
                    ownerName = profile.fullName,
                    title = draft.title.trim(),
                    vehicleNumber = PhoneAuthUtils.normalizeVehicleNumber(draft.vehicleNumber),
                    vehicleType = draft.vehicleType,
                    bodyType = draft.bodyType,
                    capacityKg = draft.capacityKg,
                    pricePerKm = draft.pricePerKm,
                    isAvailable = draft.isAvailable,
                    currentLat = draft.currentPoint.lat,
                    currentLng = draft.currentPoint.lng,
                    currentCity = draft.currentPoint.city.ifBlank {
                        IndianHubs.nearestCity(draft.currentPoint.lat, draft.currentPoint.lng).city
                    },
                    currentArea = draft.currentPoint.area.ifBlank { draft.currentPoint.label },
                    currentAddress = draft.currentPoint.label,
                    locationSource = draft.locationSource,
                    locationUpdatedAtMs = now,
                    desiredDestinations = draft.desiredDestinations.take(FirebaseConfig.MAX_DESTINATIONS),
                    photoIds = uploadedIds.distinct().take(FirebaseConfig.MAX_PHOTOS_PER_VEHICLE),
                    notes = draft.notes.trim(),
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
                val saved = api.upsertVehicle(vehicle).getOrThrow()

                // Also append location ping record on save/create
                withContext(Dispatchers.IO) {
                    runCatching {
                        api.patchVehicleLocationAndLogPingBlocking(
                            vehicle = saved,
                            lat = saved.currentLat,
                            lng = saved.currentLng,
                            city = saved.currentCity,
                            area = saved.currentArea,
                            source = saved.locationSource,
                            accuracyMeters = null,
                            nowMs = now
                        )
                    }
                }
                saved
            }

            result.onSuccess {
                _uiState.update { it.copy(fleetBusy = false) }
                postMessage(if (draft.vehicleId == null) "Vehicle added to fleet." else "Vehicle updated.")
                refreshVehicles()
                refreshOwnerPings(profile.uid)
                onDone(true)
            }.onFailure { err ->
                _uiState.update { it.copy(fleetBusy = false) }
                postMessage(err.message ?: "Failed to save vehicle.")
                onDone(false)
            }
        }
    }

    fun toggleVehicleAvailability(vehicle: Vehicle, available: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(fleetBusy = true) }
            val updated = vehicle.copy(isAvailable = available, updatedAtMs = System.currentTimeMillis())
            api.upsertVehicle(updated)
                .onSuccess {
                    _uiState.update { it.copy(fleetBusy = false) }
                    postMessage("${vehicle.title} marked ${if (available) "Available" else "Unavailable"}.")
                    refreshVehicles()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(fleetBusy = false) }
                    postMessage(err.message ?: "Failed to update availability.")
                }
        }
    }

    fun deleteVehicle(vehicle: Vehicle) {
        viewModelScope.launch {
            _uiState.update { it.copy(fleetBusy = true) }
            api.deleteVehicleAndImages(vehicle)
                .onSuccess {
                    vehicle.photoIds.forEach { ImageCompressor.evict(it) }
                    _uiState.update { st ->
                        st.copy(
                            fleetBusy = false,
                            imageBitmaps = st.imageBitmaps - vehicle.photoIds.toSet()
                        )
                    }
                    postMessage("Deleted ${vehicle.title}.")
                    refreshVehicles()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(fleetBusy = false) }
                    postMessage(err.message ?: "Failed to delete vehicle.")
                }
        }
    }

    fun setAutoShareEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        prefs.setAutoShareEnabled(enabled)
        val scheduled = if (enabled) {
            LocationSyncScheduler.schedule(ctx)
        } else {
            LocationSyncScheduler.cancel(ctx)
            false
        }
        _uiState.update { it.copy(autoShareEnabled = enabled, jobScheduled = scheduled) }

        val profile = _uiState.value.currentUser
        if (profile != null) {
            viewModelScope.launch {
                api.updateProfileNameAndPrefs(profile.copy(autoShareLocation = enabled))
                    .onSuccess { updated ->
                        _uiState.update { it.copy(currentUser = updated) }
                    }
            }
        }
        postMessage(
            if (enabled) {
                if (scheduled) "15-minute background location sync enabled."
                else "Auto-share saved; grant location permission to schedule sync."
            } else {
                "Auto-share disabled."
            }
        )
    }

    fun sendLocationNow() {
        val ctx = getApplication<Application>()
        val profile = _uiState.value.currentUser ?: return
        val availableFleet = _uiState.value.myVehicles.filter { it.isAvailable }
        if (availableFleet.isEmpty()) {
            postMessage("Mark at least one vehicle Available to broadcast location.")
            return
        }
        if (!LocationHelper.hasForegroundLocationPermission(ctx)) {
            postMessage("Location permission required. Grant permission first.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(fleetBusy = true) }
            val fix = LocationHelper.requestFreshFix(ctx)
            if (fix == null) {
                _uiState.update { it.copy(fleetBusy = false) }
                postMessage("Unable to obtain GPS/network location. Turn on device Location.")
                return@launch
            }
            val resolved = NominatimClient.reverseGeocode(fix.lat, fix.lng)
            val now = System.currentTimeMillis()
            val updatedCount = withContext(Dispatchers.IO) {
                var count = 0
                for (veh in availableFleet) {
                    runCatching {
                        api.patchVehicleLocationAndLogPingBlocking(
                            vehicle = veh,
                            lat = fix.lat,
                            lng = fix.lng,
                            city = resolved.city,
                            area = resolved.area.ifBlank { resolved.label },
                            source = LocationSource.GPS,
                            accuracyMeters = fix.accuracyMeters,
                            nowMs = now
                        )
                        count++
                    }
                }
                count
            }
            val summary = "${resolved.area.ifBlank { resolved.city }}, ${resolved.city} (GPS · $updatedCount vehicle${if (updatedCount > 1) "s" else ""})"
            if (updatedCount > 0) {
                prefs.saveLastPing(now, summary, updatedCount)
            }
            _uiState.update {
                it.copy(
                    fleetBusy = false,
                    lastPingAtMs = if (updatedCount > 0) now else it.lastPingAtMs,
                    lastPingSummary = if (updatedCount > 0) summary else it.lastPingSummary
                )
            }
            postMessage(
                if (updatedCount > 0) "Location ping sent for $updatedCount vehicle${if (updatedCount > 1) "s" else ""}."
                else "Failed to send location ping."
            )
            refreshVehicles()
            refreshOwnerPings(profile.uid)
        }
    }

    fun resolveDeviceGpsPoint(onResult: (com.gaadichahiye.app.data.GeoPoint?) -> Unit) {
        val ctx = getApplication<Application>()
        if (!LocationHelper.hasForegroundLocationPermission(ctx)) {
            postMessage("Location permission denied. Pick a hub or search manually.")
            onResult(null)
            return
        }
        viewModelScope.launch {
            val fix = LocationHelper.requestFreshFix(ctx)
            if (fix == null) {
                postMessage("Could not read GPS fix. Pick a city hub instead.")
                onResult(null)
                return@launch
            }
            val point = NominatimClient.reverseGeocode(fix.lat, fix.lng)
            onResult(point)
        }
    }

    fun syncJobStatusFlag() {
        val ctx = getApplication<Application>()
        _uiState.update { it.copy(jobScheduled = LocationSyncScheduler.isScheduled(ctx)) }
    }

    fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun signOut() {
        val ctx = getApplication<Application>()
        LocationSyncScheduler.cancel(ctx)
        prefs.clearSession()
        ImageCompressor.clearCache()
        _uiState.update {
            MainUiState(
                initializing = false,
                systemStatus = it.systemStatus
            )
        }
    }
}
