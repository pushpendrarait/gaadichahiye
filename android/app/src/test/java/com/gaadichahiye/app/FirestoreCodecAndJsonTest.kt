package com.gaadichahiye.app

import com.gaadichahiye.app.data.BodyType
import com.gaadichahiye.app.data.DestinationPoint
import com.gaadichahiye.app.data.FirestoreValueCodec
import com.gaadichahiye.app.data.JsonParseException
import com.gaadichahiye.app.data.LocationSource
import com.gaadichahiye.app.data.SimpleJson
import com.gaadichahiye.app.data.Vehicle
import com.gaadichahiye.app.data.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreCodecAndJsonTest {

    @Test
    fun parsesEmptyArrayValueAndStringifiedIntegersAndNestedMaps() {
        val raw = """
            {
              "name": "projects/gaadichahiye-pushp/databases/(default)/documents/vehicles/veh_seed_03",
              "fields": {
                "vehicleId": { "stringValue": "veh_seed_03" },
                "ownerUid": { "stringValue": "uid_owner_1" },
                "ownerPhone": { "stringValue": "9820011001" },
                "ownerName": { "stringValue": "Rajesh Sharma" },
                "title": { "stringValue": "Eicher Pro 2049" },
                "vehicleNumber": { "stringValue": "MH-12-PQ-3109" },
                "vehicleType": { "stringValue": "LCV_14FT" },
                "bodyType": { "stringValue": "CONTAINER" },
                "capacityKg": { "integerValue": "4500" },
                "pricePerKm": { "doubleValue": 34.5 },
                "isAvailable": { "booleanValue": true },
                "currentLat": { "doubleValue": 18.7606 },
                "currentLng": { "doubleValue": 73.8636 },
                "currentCity": { "stringValue": "Pune" },
                "currentArea": { "stringValue": "Chakan" },
                "locationSource": { "stringValue": "BACKGROUND_15M" },
                "locationUpdatedAtMs": { "integerValue": "1735453400000" },
                "desiredDestinations": { "arrayValue": {} },
                "photoIds": { "arrayValue": {} },
                "notes": { "nullValue": null }
              }
            }
        """.trimIndent()

        val doc = SimpleJson.parseObject(raw)
        val decoded = FirestoreValueCodec.decodeVehicle(doc)
        assertNotNull(decoded)
        decoded!!
        assertEquals("veh_seed_03", decoded.vehicleId)
        assertEquals(VehicleType.LCV_14FT, decoded.vehicleType)
        assertEquals(BodyType.CONTAINER, decoded.bodyType)
        assertEquals(4500.0, decoded.capacityKg, 0.001)
        assertEquals(34.5, decoded.pricePerKm, 0.001)
        assertEquals(18.7606, decoded.currentLat, 0.0001)
        assertEquals(73.8636, decoded.currentLng, 0.0001)
        assertEquals(LocationSource.BACKGROUND_15M, decoded.locationSource)
        assertEquals(1735453400000L, decoded.locationUpdatedAtMs)
        assertTrue(decoded.desiredDestinations.isEmpty())
        assertTrue(decoded.photoIds.isEmpty())
        assertTrue(decoded.isAvailable)
        assertEquals("", decoded.notes)
    }

    @Test
    fun roundTripsVehicleWithNestedMapDestinations() {
        val original = Vehicle(
            vehicleId = "veh_round_1",
            ownerUid = "owner_xyz",
            ownerPhone = "9820011001",
            ownerName = "Vikram",
            title = "Tata 1512 \"LPT\"",
            vehicleNumber = "RJ-14-GL-2278",
            vehicleType = VehicleType.TRUCK_19FT,
            bodyType = BodyType.OPEN,
            capacityKg = 9500.0,
            pricePerKm = 52.0,
            isAvailable = true,
            currentLat = 26.9855,
            currentLng = 75.7764,
            currentCity = "Jaipur",
            currentArea = "Vishwakarma Hub",
            locationSource = LocationSource.GPS,
            locationUpdatedAtMs = 1735459999000L,
            desiredDestinations = listOf(
                DestinationPoint("Delhi Hub", "Delhi", 28.6139, 77.2090),
                DestinationPoint("Gurugram", "Gurugram", 28.4595, 77.0266)
            ),
            photoIds = listOf("veh_round_1__0", "veh_round_1__1"),
            notes = "Tarpaulin ready\nCall before pickup",
            createdAtMs = 1735450000000L,
            updatedAtMs = 1735459999000L
        )

        val encoded = FirestoreValueCodec.encodeVehicle(original)
        val jsonText = SimpleJson.stringify(encoded)
        val reparsed = SimpleJson.parseObject(jsonText)
        val decoded = FirestoreValueCodec.decodeVehicle(reparsed)
        assertNotNull(decoded)
        decoded!!
        assertEquals(original.title, decoded.title)
        assertEquals(original.notes, decoded.notes)
        assertEquals(2, decoded.desiredDestinations.size)
        assertEquals("Delhi Hub", decoded.desiredDestinations[0].label)
        assertEquals(28.6139, decoded.desiredDestinations[0].lat!!, 0.0001)
        assertEquals(listOf("veh_round_1__0", "veh_round_1__1"), decoded.photoIds)
        assertEquals(original.createdAtMs, decoded.createdAtMs)
    }

    @Test
    fun decodesSeedStringDestinationsAndBothStatusFormats() {
        val seedVehicleJson = """
            {
              "name": "projects/gaadichahiye-pushp/databases/(default)/documents/vehicles/veh_seed_01",
              "fields": {
                "currentLat": { "doubleValue": 19.1136 },
                "currentLng": { "integerValue": "73" },
                "desiredDestinations": {
                  "arrayValue": {
                    "values": [
                      { "stringValue": "Pune" },
                      { "stringValue": "Surat" }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val v = FirestoreValueCodec.decodeVehicle(SimpleJson.parseObject(seedVehicleJson))!!
        assertEquals(73.0, v.currentLng, 0.001)
        assertEquals(listOf("Pune", "Surat"), v.desiredDestinations.map { it.label })
        assertNotNull(v.desiredDestinations[0].lat)

        val statusWithArray = """
            {
              "fields": {
                "status": { "stringValue": "UP" },
                "totalVehicles": { "integerValue": "10" },
                "availableVehicles": { "integerValue": "9" },
                "activeCities": {
                  "arrayValue": {
                    "values": [
                      { "stringValue": "Mumbai" },
                      { "stringValue": "Pune" },
                      { "stringValue": "Delhi" }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val s1 = FirestoreValueCodec.decodeSystemStatus(SimpleJson.parseObject(statusWithArray), rttMs = 88L)
        assertTrue(s1.isUp)
        assertEquals(10, s1.totalVehicles)
        assertEquals(3, s1.activeCitiesCount)
        assertEquals(88L, s1.rttMs)

        val statusWithInt = """
            {
              "fields": {
                "status": { "stringValue": "UP" },
                "activeCities": { "integerValue": "7" }
              }
            }
        """.trimIndent()
        val s2 = FirestoreValueCodec.decodeSystemStatus(SimpleJson.parseObject(statusWithInt))
        assertEquals(7, s2.activeCitiesCount)
    }

    @Test(expected = JsonParseException::class)
    fun rejectsMalformedJson() {
        SimpleJson.parse("{\"bad\": [1, 2, }")
    }
}
