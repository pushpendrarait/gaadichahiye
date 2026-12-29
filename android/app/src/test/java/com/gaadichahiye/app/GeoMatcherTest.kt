package com.gaadichahiye.app

import com.gaadichahiye.app.data.BodyType
import com.gaadichahiye.app.data.DestinationPoint
import com.gaadichahiye.app.data.GeoMatcher
import com.gaadichahiye.app.data.GeoPoint
import com.gaadichahiye.app.data.LocationSource
import com.gaadichahiye.app.data.MatchType
import com.gaadichahiye.app.data.SearchFilter
import com.gaadichahiye.app.data.SortOption
import com.gaadichahiye.app.data.Vehicle
import com.gaadichahiye.app.data.VehicleMatcher
import com.gaadichahiye.app.data.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMatcherTest {

    private val mumbaiHub = GeoPoint(19.0760, 72.8777, "Mumbai", "Mumbai")
    private val puneHub = GeoPoint(18.5204, 73.8567, "Pune", "Pune")

    private fun sampleVehicle(
        id: String,
        lat: Double,
        lng: Double,
        available: Boolean = true,
        type: VehicleType = VehicleType.MINI_TRUCK,
        capacityKg: Double = 1000.0,
        pricePerKm: Double = 20.0,
        pingMs: Long = 1000L,
        destinations: List<DestinationPoint> = emptyList()
    ) = Vehicle(
        vehicleId = id,
        ownerUid = "owner_1",
        ownerPhone = "9820011001",
        ownerName = "Rajesh",
        title = "Truck $id",
        vehicleNumber = "MH01AB1234",
        vehicleType = type,
        bodyType = BodyType.OPEN,
        capacityKg = capacityKg,
        pricePerKm = pricePerKm,
        isAvailable = available,
        currentLat = lat,
        currentLng = lng,
        currentCity = "Mumbai",
        locationSource = LocationSource.GPS,
        locationUpdatedAtMs = pingMs,
        desiredDestinations = destinations
    )

    @Test
    fun haversineComputesMumbaiToPuneAccurately() {
        val km = GeoMatcher.haversineKm(19.0760, 72.8777, 18.5204, 73.8567)
        assertTrue("Expected ~118-122 km, got $km", km in 117.0..124.0)
    }

    @Test
    fun default5kmRadiusFiltersCorrectlyAndExpandsTo10km() {
        val near3km = sampleVehicle("v_3km", 19.1030, 72.8777) // ~3.0 km north
        val mid8km = sampleVehicle("v_8km", 19.1480, 72.8777) // ~8.0 km north
        val far30km = sampleVehicle("v_30km", 19.3450, 72.8777) // ~30 km north
        val unavailable = sampleVehicle("v_off", 19.0761, 72.8777, available = false)

        val default5 = VehicleMatcher.filterAndSort(
            listOf(near3km, mid8km, far30km, unavailable),
            SearchFilter(fromPoint = mumbaiHub) // default fromRadiusKm == 5.0
        )
        assertEquals(listOf("v_3km"), default5.map { it.vehicle.vehicleId })

        val at10 = VehicleMatcher.filterAndSort(
            listOf(near3km, mid8km, far30km, unavailable),
            SearchFilter(fromPoint = mumbaiHub, fromRadiusKm = 10.0)
        )
        assertEquals(listOf("v_3km", "v_8km"), at10.map { it.vehicle.vehicleId })

        val custom40 = VehicleMatcher.filterAndSort(
            listOf(near3km, mid8km, far30km, unavailable),
            SearchFilter(fromPoint = mumbaiHub, fromRadiusKm = 40.0)
        )
        assertEquals(listOf("v_3km", "v_8km", "v_30km"), custom40.map { it.vehicle.vehicleId })
    }

    @Test
    fun destinationMatchingHandlesOpenRouteToggleAndRoutePriority() {
        val exactPune = sampleVehicle(
            id = "v_pune",
            lat = 19.09,
            lng = 72.88,
            destinations = listOf(DestinationPoint("Pune", "Pune", 18.5204, 73.8567))
        )
        val openRoute = sampleVehicle(
            id = "v_open",
            lat = 19.077,
            lng = 72.878,
            destinations = emptyList()
        )
        val delhiOnly = sampleVehicle(
            id = "v_delhi",
            lat = 19.078,
            lng = 72.879,
            destinations = listOf(DestinationPoint("Delhi", "Delhi", 28.6139, 77.2090))
        )
        val seedStringDest = sampleVehicle(
            id = "v_seed_pune",
            lat = 19.085,
            lng = 72.88,
            destinations = listOf(DestinationPoint("Pune", "Pune", null, null))
        )

        val includeOpen = VehicleMatcher.filterAndSort(
            listOf(openRoute, delhiOnly, exactPune, seedStringDest),
            SearchFilter(fromPoint = mumbaiHub, toPoint = puneHub, includeOpenRoute = true)
        )
        // Route matches come before open route even though open route is closer to pickup
        assertEquals(listOf("v_seed_pune", "v_pune", "v_open"), includeOpen.map { it.vehicle.vehicleId })
        assertEquals(MatchType.ROUTE_MATCH, includeOpen[0].matchType)
        assertEquals(MatchType.OPEN_ROUTE, includeOpen[2].matchType)

        val excludeOpen = VehicleMatcher.filterAndSort(
            listOf(openRoute, delhiOnly, exactPune, seedStringDest),
            SearchFilter(fromPoint = mumbaiHub, toPoint = puneHub, includeOpenRoute = false)
        )
        assertEquals(listOf("v_seed_pune", "v_pune"), excludeOpen.map { it.vehicle.vehicleId })
    }

    @Test
    fun sortsByPriceCapacityAndPingAgeAndAppliesFilters() {
        val v1 = sampleVehicle("v1", 19.08, 72.88, type = VehicleType.PICKUP, capacityKg = 1500.0, pricePerKm = 30.0, pingMs = 5000L)
        val v2 = sampleVehicle("v2", 19.09, 72.88, type = VehicleType.LCV_14FT, capacityKg = 4500.0, pricePerKm = 20.0, pingMs = 9000L)
        val v3 = sampleVehicle("v3", 19.077, 72.878, type = VehicleType.MINI_TRUCK, capacityKg = 750.0, pricePerKm = 15.0, pingMs = 2000L)

        val byPrice = VehicleMatcher.filterAndSort(listOf(v1, v2, v3), SearchFilter(sortOption = SortOption.LOWEST_PRICE))
        assertEquals(listOf("v3", "v2", "v1"), byPrice.map { it.vehicle.vehicleId })

        val byCap = VehicleMatcher.filterAndSort(listOf(v1, v2, v3), SearchFilter(sortOption = SortOption.HIGHEST_CAPACITY))
        assertEquals(listOf("v2", "v1", "v3"), byCap.map { it.vehicle.vehicleId })

        val byPing = VehicleMatcher.filterAndSort(listOf(v1, v2, v3), SearchFilter(sortOption = SortOption.MOST_RECENT_PING))
        assertEquals(listOf("v2", "v1", "v3"), byPing.map { it.vehicle.vehicleId })

        val filtered = VehicleMatcher.filterAndSort(
            listOf(v1, v2, v3),
            SearchFilter(minCapacityKg = 1200.0, maxPricePerKm = 25.0)
        )
        assertEquals(listOf("v2"), filtered.map { it.vehicle.vehicleId })

        assertTrue(GeoMatcher.isValidRadiusKm(5.0))
        assertFalse(GeoMatcher.isValidRadiusKm(0.5))
        assertFalse(GeoMatcher.isValidRadiusKm(501.0))
    }
}
