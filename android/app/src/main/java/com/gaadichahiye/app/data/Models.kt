package com.gaadichahiye.app.data

enum class UserRole(val wireValue: String, val label: String) {
    ROLE_OWNER("ROLE_OWNER", "Vehicle Owner"),
    ROLE_CUSTOMER("ROLE_CUSTOMER", "Customer");

    companion object {
        fun fromWire(value: String?): UserRole =
            entries.firstOrNull { it.wireValue == value } ?: ROLE_CUSTOMER
    }
}

enum class VehicleType(val wireValue: String, val label: String, val shortLabel: String) {
    THREE_WHEELER("THREE_WHEELER", "3-Wheeler Cargo", "3W"),
    MINI_TRUCK("MINI_TRUCK", "Mini Truck (Tata Ace)", "Mini"),
    PICKUP("PICKUP", "Pickup Truck", "Pickup"),
    TEMPO("TEMPO", "Tempo", "Tempo"),
    LCV_14FT("LCV_14FT", "LCV 14 ft", "14 ft"),
    TRUCK_19FT("TRUCK_19FT", "Truck 19 ft", "19 ft"),
    CONTAINER_20FT("CONTAINER_20FT", "Container 20 ft", "20 ft"),
    FLATBED("FLATBED", "Flatbed Trailer", "Flatbed");

    companion object {
        fun fromWire(value: String?): VehicleType =
            entries.firstOrNull { it.wireValue == value } ?: MINI_TRUCK
    }
}

enum class BodyType(val wireValue: String, val label: String) {
    OPEN("OPEN", "Open Body"),
    CLOSED("CLOSED", "Closed Body"),
    CONTAINER("CONTAINER", "Container"),
    REFRIGERATED("REFRIGERATED", "Refrigerated"),
    FLATBED("FLATBED", "Flatbed");

    companion object {
        fun fromWire(value: String?): BodyType =
            entries.firstOrNull { it.wireValue == value } ?: OPEN
    }
}

enum class LocationSource(val wireValue: String, val label: String) {
    GPS("GPS", "GPS"),
    MANUAL("MANUAL", "Manual"),
    BACKGROUND_15M("BACKGROUND_15M", "Auto 15m"),
    SEED("SEED", "Seed");

    companion object {
        fun fromWire(value: String?): LocationSource =
            entries.firstOrNull { it.wireValue == value } ?: MANUAL
    }
}

enum class SortOption(val label: String) {
    NEAREST_PICKUP("Nearest Pickup"),
    LOWEST_PRICE("Lowest ₹/km"),
    HIGHEST_CAPACITY("Highest Capacity"),
    MOST_RECENT_PING("Most Recent Ping")
}

enum class MatchType {
    ROUTE_MATCH,
    OPEN_ROUTE,
    PICKUP_MATCH
}

data class GeoPoint(
    val lat: Double,
    val lng: Double,
    val label: String = "",
    val city: String = "",
    val area: String = ""
) {
    fun isValid(): Boolean =
        lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0
}

data class DestinationPoint(
    val label: String,
    val city: String,
    val lat: Double? = null,
    val lng: Double? = null
) {
    fun hasValidCoords(): Boolean =
        lat != null && lng != null && lat.isFinite() && lng.isFinite() &&
            lat in -90.0..90.0 && lng in -180.0..180.0
}

data class AuthSession(
    val uid: String,
    val email: String,
    val idToken: String,
    val refreshToken: String,
    val expiresAtMs: Long
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs >= (expiresAtMs - 60_000L)
}

data class UserProfile(
    val uid: String,
    val phone: String,
    val email: String,
    val fullName: String,
    val role: UserRole,
    val city: String = "",
    val businessName: String = "",
    val active: Boolean = true,
    val autoShareLocation: Boolean = role == UserRole.ROLE_OWNER,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class Vehicle(
    val vehicleId: String,
    val ownerUid: String,
    val ownerPhone: String,
    val ownerName: String = "",
    val title: String,
    val vehicleNumber: String,
    val vehicleType: VehicleType,
    val bodyType: BodyType,
    val capacityKg: Double,
    val pricePerKm: Double,
    val isAvailable: Boolean,
    val currentLat: Double,
    val currentLng: Double,
    val currentCity: String = "",
    val currentArea: String = "",
    val currentAddress: String = "",
    val locationSource: LocationSource = LocationSource.MANUAL,
    val locationUpdatedAtMs: Long = 0L,
    val desiredDestinations: List<DestinationPoint> = emptyList(),
    val photoIds: List<String> = emptyList(),
    val notes: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    val displayLocation: String
        get() = listOf(currentArea.ifBlank { currentAddress }, currentCity)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
            .ifBlank { "%.4f, %.4f".format(currentLat, currentLng) }
}

data class VehicleImage(
    val imageId: String,
    val vehicleId: String,
    val ownerUid: String,
    val slot: Int,
    val mimeType: String,
    val sizeBytes: Int,
    val imageBase64: String,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class LocationPing(
    val pingId: String,
    val vehicleId: String,
    val ownerUid: String,
    val lat: Double,
    val lng: Double,
    val city: String = "",
    val area: String = "",
    val source: LocationSource = LocationSource.MANUAL,
    val accuracyMeters: Double? = null,
    val createdAtMs: Long = 0L
)

data class SystemStatus(
    val status: String = "UNKNOWN",
    val appName: String = FirebaseConfig.APP_NAME,
    val totalVehicles: Int = 0,
    val availableVehicles: Int = 0,
    val activeCitiesCount: Int = 0,
    val activeCityNames: List<String> = emptyList(),
    val totalOwners: Int = 0,
    val lastPingAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val apkVersion: String = FirebaseConfig.APP_VERSION,
    val apkSizeBytes: Long = 0L,
    val apkSha256: String = "",
    val rttMs: Long = 0L
) {
    val isUp: Boolean get() = status.equals("UP", ignoreCase = true)
}

data class SearchFilter(
    val fromPoint: GeoPoint? = null,
    val fromRadiusKm: Double = FirebaseConfig.DEFAULT_RADIUS_KM,
    val toPoint: GeoPoint? = null,
    val toRadiusKm: Double = FirebaseConfig.DEFAULT_RADIUS_KM,
    val includeOpenRoute: Boolean = true,
    val vehicleTypeFilter: VehicleType? = null,
    val bodyTypeFilter: BodyType? = null,
    val minCapacityKg: Double? = null,
    val maxPricePerKm: Double? = null,
    val sortOption: SortOption = SortOption.NEAREST_PICKUP
)

data class VehicleMatch(
    val vehicle: Vehicle,
    val fromDistanceKm: Double?,
    val toDistanceKm: Double?,
    val matchedDestination: DestinationPoint?,
    val matchType: MatchType
)

data class VehicleDraft(
    val vehicleId: String? = null,
    val title: String,
    val vehicleNumber: String,
    val vehicleType: VehicleType,
    val bodyType: BodyType,
    val capacityKg: Double,
    val pricePerKm: Double,
    val isAvailable: Boolean,
    val currentPoint: GeoPoint,
    val locationSource: LocationSource,
    val desiredDestinations: List<DestinationPoint>,
    val notes: String,
    val existingPhotoIds: List<String> = emptyList()
)

data class CompressedPhoto(
    val slot: Int,
    val rawBytes: ByteArray,
    val base64: String,
    val width: Int,
    val height: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CompressedPhoto) return false
        return slot == other.slot && base64 == other.base64
    }

    override fun hashCode(): Int = 31 * slot + base64.hashCode()
}
