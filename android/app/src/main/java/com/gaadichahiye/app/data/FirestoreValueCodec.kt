package com.gaadichahiye.app.data

/**
 * Codec between Firestore REST v1 typed Value envelopes and pure Kotlin domain models.
 * Handles:
 * - empty `arrayValue: {}` (no `values` key)
 * - stringified `integerValue: "750"`
 * - `doubleValue` serialized as int or float
 * - `desiredDestinations` as either nested maps `{label, city, lat, lng}` OR seed string items
 * - `system/status.activeCities` as either `arrayValue` of strings OR `integerValue`
 */
object FirestoreValueCodec {

    fun stringField(value: String): JsonValue.JsonObject =
        SimpleJson.obj("stringValue" to SimpleJson.str(value))

    fun boolField(value: Boolean): JsonValue.JsonObject =
        SimpleJson.obj("booleanValue" to SimpleJson.bool(value))

    fun intField(value: Long): JsonValue.JsonObject =
        SimpleJson.obj("integerValue" to SimpleJson.str(value.toString()))

    fun intField(value: Int): JsonValue.JsonObject =
        intField(value.toLong())

    fun doubleField(value: Double): JsonValue.JsonObject =
        SimpleJson.obj("doubleValue" to SimpleJson.num(value))

    fun nullField(): JsonValue.JsonObject =
        SimpleJson.obj("nullValue" to JsonValue.JsonNull)

    fun arrayField(items: List<JsonValue.JsonObject>): JsonValue.JsonObject =
        SimpleJson.obj("arrayValue" to SimpleJson.obj("values" to JsonValue.JsonArray(items)))

    fun mapField(fields: Map<String, JsonValue.JsonObject>): JsonValue.JsonObject =
        SimpleJson.obj("mapValue" to SimpleJson.obj("fields" to JsonValue.JsonObject(fields)))

    fun decodeString(value: JsonValue?): String? {
        val obj = value as? JsonValue.JsonObject ?: return null
        return obj.stringOrNull("stringValue")
    }

    fun decodeBool(value: JsonValue?): Boolean? {
        val obj = value as? JsonValue.JsonObject ?: return null
        return obj.boolOrNull("booleanValue")
    }

    fun decodeLong(value: JsonValue?): Long? {
        val obj = value as? JsonValue.JsonObject ?: return null
        val intField = obj["integerValue"]
        if (intField is JsonValue.JsonString) return intField.value.toLongOrNull()
        if (intField is JsonValue.JsonNumber) return intField.asLong()
        val dblField = obj["doubleValue"]
        if (dblField is JsonValue.JsonNumber) return dblField.asDouble().toLong()
        if (dblField is JsonValue.JsonString) return dblField.value.toDoubleOrNull()?.toLong()
        return null
    }

    fun decodeDouble(value: JsonValue?): Double? {
        val obj = value as? JsonValue.JsonObject ?: return null
        val dblField = obj["doubleValue"]
        if (dblField is JsonValue.JsonNumber) return dblField.asDouble()
        if (dblField is JsonValue.JsonString) return dblField.value.toDoubleOrNull()
        val intField = obj["integerValue"]
        if (intField is JsonValue.JsonString) return intField.value.toDoubleOrNull()
        if (intField is JsonValue.JsonNumber) return intField.asDouble()
        return null
    }

    fun decodeArray(value: JsonValue?): List<JsonValue> {
        val obj = value as? JsonValue.JsonObject ?: return emptyList()
        val arrObj = obj.objOrNull("arrayValue") ?: return emptyList()
        return arrObj.arrayOrNull("values")?.items ?: emptyList()
    }

    fun decodeMap(value: JsonValue?): Map<String, JsonValue> {
        val obj = value as? JsonValue.JsonObject ?: return emptyMap()
        val mapObj = obj.objOrNull("mapValue") ?: return emptyMap()
        return mapObj.objOrNull("fields")?.fields ?: emptyMap()
    }

    fun isNull(value: JsonValue?): Boolean {
        val obj = value as? JsonValue.JsonObject ?: return true
        return "nullValue" in obj.fields
    }

    fun extractDocId(docName: String?): String =
        docName?.substringAfterLast('/')?.trim().orEmpty()

    fun encodeUser(profile: UserProfile): JsonValue.JsonObject {
        val fields = linkedMapOf<String, JsonValue>(
            "uid" to stringField(profile.uid),
            "phone" to stringField(profile.phone),
            "email" to stringField(profile.email.lowercase()),
            "fullName" to stringField(profile.fullName.trim()),
            "role" to stringField(profile.role.wireValue),
            "city" to stringField(profile.city.trim()),
            "businessName" to stringField(profile.businessName.trim()),
            "active" to boolField(profile.active),
            "autoShareLocation" to boolField(profile.autoShareLocation),
            "createdAtMs" to intField(profile.createdAtMs),
            "updatedAtMs" to intField(profile.updatedAtMs)
        )
        return SimpleJson.obj("fields" to JsonValue.JsonObject(fields))
    }

    fun decodeUser(doc: JsonValue.JsonObject): UserProfile? {
        val fields = doc.objOrNull("fields")?.fields ?: return null
        val uid = decodeString(fields["uid"]) ?: extractDocId(doc.stringOrNull("name")).ifBlank { return null }
        val phone = decodeString(fields["phone"]).orEmpty()
        val email = decodeString(fields["email"]).orEmpty()
        val fullName = decodeString(fields["fullName"]).orEmpty()
        val role = UserRole.fromWire(decodeString(fields["role"]))
        val businessName = decodeString(fields["businessName"])
            ?.ifBlank { decodeString(fields["companyName"]).orEmpty() }
            ?: decodeString(fields["companyName"]).orEmpty()
        return UserProfile(
            uid = uid,
            phone = phone,
            email = email,
            fullName = fullName,
            role = role,
            city = decodeString(fields["city"]).orEmpty(),
            businessName = businessName,
            active = decodeBool(fields["active"]) ?: true,
            autoShareLocation = decodeBool(fields["autoShareLocation"]) ?: (role == UserRole.ROLE_OWNER),
            createdAtMs = decodeLong(fields["createdAtMs"]) ?: 0L,
            updatedAtMs = decodeLong(fields["updatedAtMs"]) ?: 0L
        )
    }

    fun encodeDestination(dest: DestinationPoint): JsonValue.JsonObject {
        val mapFields = linkedMapOf<String, JsonValue.JsonObject>(
            "label" to stringField(dest.label.trim()),
            "city" to stringField(dest.city.ifBlank { dest.label }.trim())
        )
        if (dest.hasValidCoords()) {
            mapFields["lat"] = doubleField(dest.lat!!)
            mapFields["lng"] = doubleField(dest.lng!!)
        } else {
            val hub = IndianHubs.findByName(dest.city.ifBlank { dest.label })
            if (hub != null) {
                mapFields["lat"] = doubleField(hub.lat)
                mapFields["lng"] = doubleField(hub.lng)
            }
        }
        return mapField(mapFields)
    }

    fun decodeDestinations(value: JsonValue?): List<DestinationPoint> {
        return decodeArray(value).mapNotNull { entry ->
            val asString = decodeString(entry)
            if (!asString.isNullOrBlank()) {
                val hub = IndianHubs.findByName(asString)
                return@mapNotNull DestinationPoint(
                    label = asString,
                    city = hub?.city ?: asString,
                    lat = hub?.lat,
                    lng = hub?.lng
                )
            }
            val asMap = decodeMap(entry)
            if (asMap.isNotEmpty()) {
                val label = decodeString(asMap["label"]).orEmpty()
                val city = decodeString(asMap["city"]).orEmpty().ifBlank { label }
                val lat = decodeDouble(asMap["lat"])
                val lng = decodeDouble(asMap["lng"])
                val resolvedLabel = label.ifBlank { city }
                if (resolvedLabel.isNotBlank()) {
                    return@mapNotNull DestinationPoint(
                        label = resolvedLabel,
                        city = city,
                        lat = lat,
                        lng = lng
                    )
                }
            }
            null
        }
    }

    fun encodeVehicle(vehicle: Vehicle): JsonValue.JsonObject {
        val dests = vehicle.desiredDestinations
            .take(FirebaseConfig.MAX_DESTINATIONS)
            .map { encodeDestination(it) }
        val photoValues = vehicle.photoIds
            .take(FirebaseConfig.MAX_PHOTOS_PER_VEHICLE)
            .map { stringField(it) }
        val fields = linkedMapOf<String, JsonValue>(
            "vehicleId" to stringField(vehicle.vehicleId),
            "ownerUid" to stringField(vehicle.ownerUid),
            "ownerPhone" to stringField(vehicle.ownerPhone),
            "ownerName" to stringField(vehicle.ownerName),
            "title" to stringField(vehicle.title.trim()),
            "vehicleNumber" to stringField(PhoneAuthUtils.normalizeVehicleNumber(vehicle.vehicleNumber)),
            "vehicleType" to stringField(vehicle.vehicleType.wireValue),
            "bodyType" to stringField(vehicle.bodyType.wireValue),
            "capacityKg" to if (vehicle.capacityKg % 1.0 == 0.0) intField(vehicle.capacityKg.toLong()) else doubleField(vehicle.capacityKg),
            "pricePerKm" to if (vehicle.pricePerKm % 1.0 == 0.0) intField(vehicle.pricePerKm.toLong()) else doubleField(vehicle.pricePerKm),
            "isAvailable" to boolField(vehicle.isAvailable),
            "currentLat" to doubleField(vehicle.currentLat),
            "currentLng" to doubleField(vehicle.currentLng),
            "currentCity" to stringField(vehicle.currentCity.trim()),
            "currentArea" to stringField(vehicle.currentArea.trim()),
            "currentAddress" to stringField(vehicle.currentAddress.ifBlank { vehicle.displayLocation }.trim()),
            "locationSource" to stringField(vehicle.locationSource.wireValue),
            "locationUpdatedAtMs" to intField(vehicle.locationUpdatedAtMs),
            "desiredDestinations" to arrayField(dests),
            "photoIds" to arrayField(photoValues),
            "notes" to stringField(vehicle.notes.trim()),
            "createdAtMs" to intField(vehicle.createdAtMs),
            "updatedAtMs" to intField(vehicle.updatedAtMs)
        )
        return SimpleJson.obj("fields" to JsonValue.JsonObject(fields))
    }

    fun decodeVehicle(doc: JsonValue.JsonObject): Vehicle? {
        val fields = doc.objOrNull("fields")?.fields ?: return null
        val id = decodeString(fields["vehicleId"])
            ?.ifBlank { extractDocId(doc.stringOrNull("name")) }
            ?: extractDocId(doc.stringOrNull("name"))
        if (id.isBlank()) return null

        val lat = decodeDouble(fields["currentLat"]) ?: return null
        val lng = decodeDouble(fields["currentLng"]) ?: return null
        val photoIds = decodeArray(fields["photoIds"]).mapNotNull { decodeString(it) }
        val updatedAt = decodeLong(fields["updatedAtMs"]) ?: 0L
        val locUpdatedAt = decodeLong(fields["locationUpdatedAtMs"]) ?: updatedAt
        val currentArea = decodeString(fields["currentArea"]).orEmpty()
        val currentAddress = decodeString(fields["currentAddress"]).orEmpty()

        return Vehicle(
            vehicleId = id,
            ownerUid = decodeString(fields["ownerUid"]).orEmpty(),
            ownerPhone = decodeString(fields["ownerPhone"]).orEmpty(),
            ownerName = decodeString(fields["ownerName"]).orEmpty(),
            title = decodeString(fields["title"]).orEmpty(),
            vehicleNumber = decodeString(fields["vehicleNumber"]).orEmpty(),
            vehicleType = VehicleType.fromWire(decodeString(fields["vehicleType"])),
            bodyType = BodyType.fromWire(decodeString(fields["bodyType"])),
            capacityKg = decodeDouble(fields["capacityKg"]) ?: 0.0,
            pricePerKm = decodeDouble(fields["pricePerKm"]) ?: 0.0,
            isAvailable = decodeBool(fields["isAvailable"]) ?: true,
            currentLat = lat,
            currentLng = lng,
            currentCity = decodeString(fields["currentCity"]).orEmpty(),
            currentArea = currentArea.ifBlank { currentAddress },
            currentAddress = currentAddress.ifBlank { currentArea },
            locationSource = LocationSource.fromWire(decodeString(fields["locationSource"])),
            locationUpdatedAtMs = locUpdatedAt,
            desiredDestinations = decodeDestinations(fields["desiredDestinations"]),
            photoIds = photoIds,
            notes = decodeString(fields["notes"]).orEmpty(),
            createdAtMs = decodeLong(fields["createdAtMs"]) ?: updatedAt,
            updatedAtMs = updatedAt
        )
    }

    fun encodeVehicleImage(image: VehicleImage): JsonValue.JsonObject {
        val fields = linkedMapOf<String, JsonValue>(
            "imageId" to stringField(image.imageId),
            "vehicleId" to stringField(image.vehicleId),
            "ownerUid" to stringField(image.ownerUid),
            "slot" to intField(image.slot),
            "mimeType" to stringField(image.mimeType),
            "sizeBytes" to intField(image.sizeBytes),
            "imageBase64" to stringField(image.imageBase64),
            "createdAtMs" to intField(image.createdAtMs),
            "updatedAtMs" to intField(image.updatedAtMs)
        )
        return SimpleJson.obj("fields" to JsonValue.JsonObject(fields))
    }

    fun decodeVehicleImage(doc: JsonValue.JsonObject): VehicleImage? {
        val fields = doc.objOrNull("fields")?.fields ?: return null
        val id = decodeString(fields["imageId"])
            ?.ifBlank { extractDocId(doc.stringOrNull("name")) }
            ?: extractDocId(doc.stringOrNull("name"))
        val base64 = decodeString(fields["imageBase64"]) ?: return null
        if (id.isBlank() || base64.isBlank()) return null
        return VehicleImage(
            imageId = id,
            vehicleId = decodeString(fields["vehicleId"]).orEmpty(),
            ownerUid = decodeString(fields["ownerUid"]).orEmpty(),
            slot = decodeLong(fields["slot"])?.toInt() ?: 0,
            mimeType = decodeString(fields["mimeType"]).orEmpty().ifBlank { "image/jpeg" },
            sizeBytes = decodeLong(fields["sizeBytes"])?.toInt() ?: 0,
            imageBase64 = base64,
            createdAtMs = decodeLong(fields["createdAtMs"]) ?: 0L,
            updatedAtMs = decodeLong(fields["updatedAtMs"]) ?: 0L
        )
    }

    fun encodeLocationPing(ping: LocationPing): JsonValue.JsonObject {
        val fields = linkedMapOf<String, JsonValue>(
            "pingId" to stringField(ping.pingId),
            "vehicleId" to stringField(ping.vehicleId),
            "ownerUid" to stringField(ping.ownerUid),
            "lat" to doubleField(ping.lat),
            "lng" to doubleField(ping.lng),
            "city" to stringField(ping.city.trim()),
            "area" to stringField(ping.area.trim()),
            "source" to stringField(ping.source.wireValue),
            "createdAtMs" to intField(ping.createdAtMs)
        )
        if (ping.accuracyMeters != null && ping.accuracyMeters.isFinite() && ping.accuracyMeters > 0.0) {
            fields["accuracyMeters"] = doubleField(ping.accuracyMeters)
        }
        return SimpleJson.obj("fields" to JsonValue.JsonObject(fields))
    }

    fun decodeLocationPing(doc: JsonValue.JsonObject): LocationPing? {
        val fields = doc.objOrNull("fields")?.fields ?: return null
        val id = decodeString(fields["pingId"])
            ?.ifBlank { extractDocId(doc.stringOrNull("name")) }
            ?: extractDocId(doc.stringOrNull("name"))
        val lat = decodeDouble(fields["lat"]) ?: return null
        val lng = decodeDouble(fields["lng"]) ?: return null
        return LocationPing(
            pingId = id,
            vehicleId = decodeString(fields["vehicleId"]).orEmpty(),
            ownerUid = decodeString(fields["ownerUid"]).orEmpty(),
            lat = lat,
            lng = lng,
            city = decodeString(fields["city"]).orEmpty(),
            area = decodeString(fields["area"]).orEmpty(),
            source = LocationSource.fromWire(decodeString(fields["source"])),
            accuracyMeters = decodeDouble(fields["accuracyMeters"]),
            createdAtMs = decodeLong(fields["createdAtMs"]) ?: 0L
        )
    }

    fun decodeSystemStatus(doc: JsonValue.JsonObject, rttMs: Long = 0L): SystemStatus {
        val fields = doc.objOrNull("fields")?.fields ?: return SystemStatus(rttMs = rttMs)
        val rawActiveCities = fields["activeCities"]
        val cityNames = decodeArray(rawActiveCities).mapNotNull { decodeString(it) }
        val citiesCount = if (cityNames.isNotEmpty()) {
            cityNames.size
        } else {
            decodeLong(rawActiveCities)?.toInt() ?: 0
        }
        return SystemStatus(
            status = decodeString(fields["status"]) ?: "UNKNOWN",
            appName = decodeString(fields["appName"]) ?: FirebaseConfig.APP_NAME,
            totalVehicles = decodeLong(fields["totalVehicles"])?.toInt() ?: 0,
            availableVehicles = decodeLong(fields["availableVehicles"])?.toInt() ?: 0,
            activeCitiesCount = citiesCount,
            activeCityNames = cityNames,
            totalOwners = decodeLong(fields["totalOwners"])?.toInt() ?: 0,
            lastPingAtMs = decodeLong(fields["lastPingAtMs"]) ?: 0L,
            updatedAtMs = decodeLong(fields["updatedAtMs"]) ?: 0L,
            apkVersion = decodeString(fields["apkVersion"]) ?: FirebaseConfig.APP_VERSION,
            apkSizeBytes = decodeLong(fields["apkSizeBytes"]) ?: 0L,
            apkSha256 = decodeString(fields["apkSha256"]).orEmpty(),
            rttMs = rttMs
        )
    }

    fun encodeLocationPatch(
        lat: Double,
        lng: Double,
        city: String,
        area: String,
        source: LocationSource,
        nowMs: Long
    ): JsonValue.JsonObject {
        val address = listOf(area, city).filter { it.isNotBlank() }.distinct().joinToString(", ")
        val fields = linkedMapOf<String, JsonValue>(
            "currentLat" to doubleField(lat),
            "currentLng" to doubleField(lng),
            "currentCity" to stringField(city.trim()),
            "currentArea" to stringField(area.trim()),
            "currentAddress" to stringField(address),
            "locationSource" to stringField(source.wireValue),
            "locationUpdatedAtMs" to intField(nowMs),
            "updatedAtMs" to intField(nowMs)
        )
        return SimpleJson.obj("fields" to JsonValue.JsonObject(fields))
    }
}
