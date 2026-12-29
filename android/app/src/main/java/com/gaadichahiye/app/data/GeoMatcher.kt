package com.gaadichahiye.app.data

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMatcher {
    private const val EARTH_RADIUS_KM = 6371.0

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2.0).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLng / 2.0).pow(2)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_KM * c
    }

    fun isValidRadiusKm(radiusKm: Double): Boolean =
        radiusKm.isFinite() && radiusKm in FirebaseConfig.MIN_RADIUS_KM..FirebaseConfig.MAX_RADIUS_KM

    fun formatDistance(km: Double): String = when {
        km < 1.0 -> "${(km * 1000).toInt()} m"
        km < 10.0 -> "%.1f km".format(km)
        else -> "${km.toInt()} km"
    }

    fun formatPingAge(pingAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (pingAtMs <= 0L) return "No ping yet"
        val diffSec = ((nowMs - pingAtMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Just now"
            diffSec < 3600L -> "${diffSec / 60L} min ago"
            diffSec < 86_400L -> "${diffSec / 3600L}h ago"
            else -> "${diffSec / 86_400L}d ago"
        }
    }

    fun isLivePing(pingAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        pingAtMs > 0L && (nowMs - pingAtMs) <= 30L * 60L * 1000L
}

object VehicleMatcher {
    fun filterAndSort(vehicles: List<Vehicle>, filter: SearchFilter): List<VehicleMatch> {
        val from = filter.fromPoint?.takeIf { it.isValid() }
        val to = filter.toPoint?.takeIf { it.isValid() }
        val fromRadius = filter.fromRadiusKm.coerceIn(FirebaseConfig.MIN_RADIUS_KM, FirebaseConfig.MAX_RADIUS_KM)
        val toRadius = filter.toRadiusKm.coerceIn(FirebaseConfig.MIN_RADIUS_KM, FirebaseConfig.MAX_RADIUS_KM)

        val matches = mutableListOf<VehicleMatch>()
        for (vehicle in vehicles) {
            if (!vehicle.isAvailable) continue
            if (!vehicle.currentLat.isFinite() || !vehicle.currentLng.isFinite()) continue
            if (filter.vehicleTypeFilter != null && vehicle.vehicleType != filter.vehicleTypeFilter) continue
            if (filter.bodyTypeFilter != null && vehicle.bodyType != filter.bodyTypeFilter) continue
            if (filter.minCapacityKg != null && vehicle.capacityKg < filter.minCapacityKg) continue
            if (filter.maxPricePerKm != null && vehicle.pricePerKm > filter.maxPricePerKm) continue

            val fromDist = from?.let {
                GeoMatcher.haversineKm(it.lat, it.lng, vehicle.currentLat, vehicle.currentLng)
            }
            if (fromDist != null && fromDist > fromRadius) continue

            var toDist: Double? = null
            var bestDest: DestinationPoint? = null
            val matchType: MatchType

            if (to != null) {
                if (vehicle.desiredDestinations.isEmpty()) {
                    if (!filter.includeOpenRoute) continue
                    matchType = MatchType.OPEN_ROUTE
                } else {
                    var minDist = Double.POSITIVE_INFINITY
                    var minDest: DestinationPoint? = null
                    for (dest in vehicle.desiredDestinations) {
                        val destLat: Double?
                        val destLng: Double?
                        if (dest.hasValidCoords()) {
                            destLat = dest.lat
                            destLng = dest.lng
                        } else {
                            val hub = IndianHubs.findByName(dest.city.ifBlank { dest.label })
                            destLat = hub?.lat
                            destLng = hub?.lng
                        }
                        if (destLat != null && destLng != null) {
                            val d = GeoMatcher.haversineKm(to.lat, to.lng, destLat, destLng)
                            if (d < minDist) {
                                minDist = d
                                minDest = dest
                            }
                        } else if (
                            to.city.isNotBlank() &&
                            (dest.city.equals(to.city, ignoreCase = true) ||
                                dest.label.equals(to.city, ignoreCase = true))
                        ) {
                            if (0.0 < minDist) {
                                minDist = 0.0
                                minDest = dest
                            }
                        }
                    }
                    if (minDest == null || minDist > toRadius) continue
                    toDist = minDist
                    bestDest = minDest
                    matchType = MatchType.ROUTE_MATCH
                }
            } else {
                matchType = MatchType.PICKUP_MATCH
            }

            matches.add(
                VehicleMatch(
                    vehicle = vehicle,
                    fromDistanceKm = fromDist,
                    toDistanceKm = toDist,
                    matchedDestination = bestDest,
                    matchType = matchType
                )
            )
        }

        val comparator = when (filter.sortOption) {
            SortOption.NEAREST_PICKUP -> compareBy<VehicleMatch>(
                { if (to != null && it.matchType == MatchType.ROUTE_MATCH) 0 else if (to != null) 1 else 0 },
                { it.fromDistanceKm ?: Double.MAX_VALUE },
                { it.toDistanceKm ?: Double.MAX_VALUE },
                { -it.vehicle.locationUpdatedAtMs }
            )
            SortOption.LOWEST_PRICE -> compareBy<VehicleMatch>(
                { it.vehicle.pricePerKm },
                { it.fromDistanceKm ?: Double.MAX_VALUE },
                { -it.vehicle.locationUpdatedAtMs }
            )
            SortOption.HIGHEST_CAPACITY -> compareBy<VehicleMatch>(
                { -it.vehicle.capacityKg },
                { it.fromDistanceKm ?: Double.MAX_VALUE },
                { -it.vehicle.locationUpdatedAtMs }
            )
            SortOption.MOST_RECENT_PING -> compareBy<VehicleMatch>(
                { -it.vehicle.locationUpdatedAtMs },
                { it.fromDistanceKm ?: Double.MAX_VALUE }
            )
        }
        return matches.sortedWith(comparator)
    }
}
