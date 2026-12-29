package com.gaadichahiye.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class ApiException(val statusCode: Int, message: String) : IOException(message)

/**
 * Pure HttpURLConnection client for Firebase Auth REST API + Cloud Firestore REST v1.
 * Zero Firebase/Retrofit/OkHttp dependencies.
 * - Uses `X-HTTP-Method-Override: PATCH` for universal Android/JDK compatibility.
 * - Automatically refreshes expired ID tokens and retries once on HTTP 401.
 * - Reads `system/status` publicly without auth token and tracks RTT latency.
 */
class FirebaseRestClient(private val sessionPrefs: SessionPreferences) {

    suspend fun signIn(rawPhone: String, pin: String): Result<Pair<AuthSession, UserProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val phone = PhoneAuthUtils.normalizeIndianPhone(rawPhone)
                    ?: error("Enter a valid 10-digit Indian mobile number starting with 6-9.")
                PhoneAuthUtils.validatePin(pin)?.let { error(it) }
                val email = "$phone@${FirebaseConfig.SYNTHETIC_EMAIL_DOMAIN}"
                val payload = SimpleJson.obj(
                    "email" to SimpleJson.str(email),
                    "password" to SimpleJson.str(pin),
                    "returnSecureToken" to SimpleJson.bool(true)
                )
                val url = "${FirebaseConfig.AUTH_BASE}/accounts:signInWithPassword?key=${FirebaseConfig.API_KEY}"
                val resp = executeRaw("POST", url, SimpleJson.stringify(payload), authToken = null)
                if (resp.code !in 200..299) {
                    throw ApiException(resp.code, parseFirebaseError(resp.body, "Invalid mobile or PIN."))
                }
                val json = SimpleJson.parseObject(resp.body)
                val session = parseAuthSession(json, email)
                sessionPrefs.saveSession(session)

                val profile = fetchUserProfileInternal(session.uid, session)
                    ?: UserProfile(
                        uid = session.uid,
                        phone = phone,
                        email = email,
                        fullName = "User $phone",
                        role = UserRole.ROLE_CUSTOMER,
                        city = "",
                        businessName = "",
                        autoShareLocation = false
                    )
                sessionPrefs.saveProfile(profile)
                session to profile
            }
        }

    suspend fun register(
        rawPhone: String,
        pin: String,
        fullName: String,
        role: UserRole,
        city: String,
        businessName: String
    ): Result<Pair<AuthSession, UserProfile>> = withContext(Dispatchers.IO) {
        runCatching {
            val phone = PhoneAuthUtils.normalizeIndianPhone(rawPhone)
                ?: error("Enter a valid 10-digit Indian mobile number starting with 6-9.")
            PhoneAuthUtils.validatePin(pin)?.let { error(it) }
            val trimmedName = fullName.trim()
            if (trimmedName.length < 2 || trimmedName.length > 100) {
                error("Full name must be between 2 and 100 characters.")
            }
            val email = "$phone@${FirebaseConfig.SYNTHETIC_EMAIL_DOMAIN}"
            val payload = SimpleJson.obj(
                "email" to SimpleJson.str(email),
                "password" to SimpleJson.str(pin),
                "returnSecureToken" to SimpleJson.bool(true)
            )
            val url = "${FirebaseConfig.AUTH_BASE}/accounts:signUp?key=${FirebaseConfig.API_KEY}"
            val resp = executeRaw("POST", url, SimpleJson.stringify(payload), authToken = null)
            if (resp.code !in 200..299) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Registration failed. Number may already exist."))
            }
            val json = SimpleJson.parseObject(resp.body)
            val session = parseAuthSession(json, email)
            sessionPrefs.saveSession(session)

            val now = System.currentTimeMillis()
            val profile = UserProfile(
                uid = session.uid,
                phone = phone,
                email = email,
                fullName = trimmedName,
                role = role,
                city = city.trim(),
                businessName = if (role == UserRole.ROLE_OWNER) businessName.trim() else "",
                active = true,
                autoShareLocation = role == UserRole.ROLE_OWNER,
                createdAtMs = now,
                updatedAtMs = now
            )
            val docBody = SimpleJson.stringify(FirestoreValueCodec.encodeUser(profile))
            val docUrl = "${FirebaseConfig.FIRESTORE_BASE}/users/${session.uid}"
            val writeResp = executeAuthorized("PATCH", docUrl, docBody, session)
            if (writeResp.code !in 200..299) {
                throw ApiException(writeResp.code, parseFirebaseError(writeResp.body, "Failed to save profile."))
            }
            sessionPrefs.saveProfile(profile)
            session to profile
        }
    }

    suspend fun refreshSessionIfNeeded(force: Boolean = false): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val current = sessionPrefs.loadSession() ?: error("Not signed in.")
                if (!force && !current.isExpired()) return@runCatching current
                refreshTokenBlocking(current.refreshToken, current.email)
            }
        }

    fun refreshTokenBlocking(refreshToken: String, fallbackEmail: String = ""): AuthSession {
        val url = "${FirebaseConfig.SECURE_TOKEN_BASE}/token?key=${FirebaseConfig.API_KEY}"
        val encoded = URLEncoder.encode(refreshToken, StandardCharsets.UTF_8.name())
        val body = "grant_type=refresh_token&refresh_token=$encoded"
        val resp = executeRaw(
            method = "POST",
            urlStr = url,
            body = body,
            authToken = null,
            contentType = "application/x-www-form-urlencoded"
        )
        if (resp.code !in 200..299) {
            throw ApiException(resp.code, parseFirebaseError(resp.body, "Session expired. Please sign in again."))
        }
        val json = SimpleJson.parseObject(resp.body)
        val newIdToken = json.stringOrNull("id_token")
            ?: throw ApiException(resp.code, "Missing refreshed id_token.")
        val newRefresh = json.stringOrNull("refresh_token") ?: refreshToken
        val uid = json.stringOrNull("user_id") ?: sessionPrefs.loadSession()?.uid.orEmpty()
        val expiresSec = json.stringOrNull("expires_in")?.toLongOrNull() ?: 3600L
        val session = AuthSession(
            uid = uid,
            email = fallbackEmail.ifBlank { sessionPrefs.loadSession()?.email.orEmpty() },
            idToken = newIdToken,
            refreshToken = newRefresh,
            expiresAtMs = System.currentTimeMillis() + (expiresSec * 1000L)
        )
        sessionPrefs.saveSession(session)
        return session
    }

    suspend fun fetchPublicSystemStatus(): Result<SystemStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val start = System.currentTimeMillis()
            val url = "${FirebaseConfig.FIRESTORE_BASE}/system/status"
            val resp = executeRaw("GET", url, body = null, authToken = null)
            val rtt = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (resp.code !in 200..299) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Status check failed (${resp.code})."))
            }
            val doc = SimpleJson.parseObject(resp.body)
            FirestoreValueCodec.decodeSystemStatus(doc, rttMs = rtt)
        }
    }

    suspend fun fetchUserProfile(uid: String): Result<UserProfile?> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            val profile = fetchUserProfileInternal(uid, session)
            if (profile != null) sessionPrefs.saveProfile(profile)
            profile
        }
    }

    suspend fun updateProfileNameAndPrefs(profile: UserProfile): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = ensureValidSession()
                val updated = profile.copy(updatedAtMs = System.currentTimeMillis())
                val mask = "updateMask.fieldPaths=fullName&updateMask.fieldPaths=city&updateMask.fieldPaths=businessName&updateMask.fieldPaths=autoShareLocation&updateMask.fieldPaths=updatedAtMs"
                val url = "${FirebaseConfig.FIRESTORE_BASE}/users/${updated.uid}?$mask"
                val body = SimpleJson.stringify(FirestoreValueCodec.encodeUser(updated))
                val resp = executeAuthorized("PATCH", url, body, session)
                if (resp.code !in 200..299) {
                    throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to update profile."))
                }
                sessionPrefs.saveProfile(updated)
                updated
            }
        }

    suspend fun listAllVehicles(): Result<List<Vehicle>> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            val all = mutableListOf<Vehicle>()
            var pageToken: String? = null
            var pages = 0
            while (pages < 5) {
                pages++
                val query = buildString {
                    append("?pageSize=200")
                    if (!pageToken.isNullOrBlank()) {
                        append("&pageToken=")
                        append(URLEncoder.encode(pageToken, StandardCharsets.UTF_8.name()))
                    }
                }
                val url = "${FirebaseConfig.FIRESTORE_BASE}/vehicles$query"
                val resp = executeAuthorized("GET", url, body = null, session = session)
                if (resp.code !in 200..299) {
                    throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to load vehicles."))
                }
                val json = SimpleJson.parseObject(resp.body)
                val docs = json.arrayOrNull("documents")?.items.orEmpty()
                for (item in docs) {
                    val obj = item as? JsonValue.JsonObject ?: continue
                    FirestoreValueCodec.decodeVehicle(obj)?.let { all.add(it) }
                }
                pageToken = json.stringOrNull("nextPageToken")
                if (pageToken.isNullOrBlank()) break
            }
            all.sortedByDescending { it.locationUpdatedAtMs }
        }
    }

    fun listOwnerVehiclesBlocking(ownerUid: String): List<Vehicle> {
        val session = ensureValidSession()
        val query = SimpleJson.obj(
            "structuredQuery" to SimpleJson.obj(
                "from" to SimpleJson.arr(SimpleJson.obj("collectionId" to SimpleJson.str("vehicles"))),
                "where" to SimpleJson.obj(
                    "fieldFilter" to SimpleJson.obj(
                        "field" to SimpleJson.obj("fieldPath" to SimpleJson.str("ownerUid")),
                        "op" to SimpleJson.str("EQUAL"),
                        "value" to FirestoreValueCodec.stringField(ownerUid)
                    )
                ),
                "limit" to SimpleJson.num(100)
            )
        )
        val url = "${FirebaseConfig.FIRESTORE_BASE}:runQuery"
        val resp = executeAuthorized("POST", url, SimpleJson.stringify(query), session)
        if (resp.code !in 200..299) {
            throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to query owner vehicles."))
        }
        val arr = SimpleJson.parseArray(resp.body)
        return arr.items.mapNotNull { item ->
            val obj = item as? JsonValue.JsonObject ?: return@mapNotNull null
            val doc = obj.objOrNull("document") ?: return@mapNotNull null
            FirestoreValueCodec.decodeVehicle(doc)
        }
    }

    suspend fun upsertVehicle(vehicle: Vehicle): Result<Vehicle> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            val url = "${FirebaseConfig.FIRESTORE_BASE}/vehicles/${vehicle.vehicleId}"
            val body = SimpleJson.stringify(FirestoreValueCodec.encodeVehicle(vehicle))
            val resp = executeAuthorized("PATCH", url, body, session)
            if (resp.code !in 200..299) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to save vehicle."))
            }
            val doc = SimpleJson.parseObject(resp.body)
            FirestoreValueCodec.decodeVehicle(doc) ?: vehicle
        }
    }

    suspend fun deleteVehicleAndImages(vehicle: Vehicle): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            // Best-effort remove associated vehicle_images docs first
            for (imageId in vehicle.photoIds.distinct()) {
                val imgUrl = "${FirebaseConfig.FIRESTORE_BASE}/vehicle_images/$imageId"
                runCatching { executeAuthorized("DELETE", imgUrl, body = null, session = session) }
            }
            val url = "${FirebaseConfig.FIRESTORE_BASE}/vehicles/${vehicle.vehicleId}"
            val resp = executeAuthorized("DELETE", url, body = null, session = session)
            if (resp.code !in 200..299 && resp.code != 404) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to delete vehicle."))
            }
        }
    }

    suspend fun fetchVehicleImage(imageId: String): Result<VehicleImage?> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            val url = "${FirebaseConfig.FIRESTORE_BASE}/vehicle_images/$imageId"
            val resp = executeAuthorized("GET", url, body = null, session = session)
            if (resp.code == 404) return@runCatching null
            if (resp.code !in 200..299) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to load image."))
            }
            FirestoreValueCodec.decodeVehicleImage(SimpleJson.parseObject(resp.body))
        }
    }

    suspend fun uploadVehicleImage(image: VehicleImage): Result<VehicleImage> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            val url = "${FirebaseConfig.FIRESTORE_BASE}/vehicle_images/${image.imageId}"
            val body = SimpleJson.stringify(FirestoreValueCodec.encodeVehicleImage(image))
            val resp = executeAuthorized("PATCH", url, body, session)
            if (resp.code !in 200..299) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to upload photo slot ${image.slot}."))
            }
            image
        }
    }

    suspend fun deleteVehicleImage(imageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = ensureValidSession()
            val url = "${FirebaseConfig.FIRESTORE_BASE}/vehicle_images/$imageId"
            val resp = executeAuthorized("DELETE", url, body = null, session = session)
            if (resp.code !in 200..299 && resp.code != 404) {
                throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to delete photo."))
            }
        }
    }

    fun patchVehicleLocationAndLogPingBlocking(
        vehicle: Vehicle,
        lat: Double,
        lng: Double,
        city: String,
        area: String,
        source: LocationSource,
        accuracyMeters: Double?,
        nowMs: Long = System.currentTimeMillis()
    ): LocationPing {
        val session = ensureValidSession()
        val mask = listOf(
            "currentLat",
            "currentLng",
            "currentCity",
            "currentArea",
            "currentAddress",
            "locationSource",
            "locationUpdatedAtMs",
            "updatedAtMs"
        ).joinToString("&") { "updateMask.fieldPaths=$it" }

        val patchUrl = "${FirebaseConfig.FIRESTORE_BASE}/vehicles/${vehicle.vehicleId}?$mask"
        val patchBody = SimpleJson.stringify(
            FirestoreValueCodec.encodeLocationPatch(lat, lng, city, area, source, nowMs)
        )
        val patchResp = executeAuthorized("PATCH", patchUrl, patchBody, session)
        if (patchResp.code !in 200..299) {
            throw ApiException(patchResp.code, parseFirebaseError(patchResp.body, "Failed to update vehicle location."))
        }

        val pingId = "ping_${vehicle.vehicleId}_$nowMs"
        val ping = LocationPing(
            pingId = pingId,
            vehicleId = vehicle.vehicleId,
            ownerUid = session.uid,
            lat = lat,
            lng = lng,
            city = city,
            area = area,
            source = source,
            accuracyMeters = accuracyMeters,
            createdAtMs = nowMs
        )
        val pingUrl = "${FirebaseConfig.FIRESTORE_BASE}/location_pings/$pingId"
        val pingBody = SimpleJson.stringify(FirestoreValueCodec.encodeLocationPing(ping))
        val pingResp = executeAuthorized("PATCH", pingUrl, pingBody, session)
        if (pingResp.code !in 200..299) {
            throw ApiException(pingResp.code, parseFirebaseError(pingResp.body, "Failed to log location ping."))
        }
        return ping
    }

    suspend fun fetchOwnerPings(ownerUid: String, limit: Int = 25): Result<List<LocationPing>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = ensureValidSession()
                val indexedQuery = SimpleJson.obj(
                    "structuredQuery" to SimpleJson.obj(
                        "from" to SimpleJson.arr(SimpleJson.obj("collectionId" to SimpleJson.str("location_pings"))),
                        "where" to SimpleJson.obj(
                            "fieldFilter" to SimpleJson.obj(
                                "field" to SimpleJson.obj("fieldPath" to SimpleJson.str("ownerUid")),
                                "op" to SimpleJson.str("EQUAL"),
                                "value" to FirestoreValueCodec.stringField(ownerUid)
                            )
                        ),
                        "orderBy" to SimpleJson.arr(
                            SimpleJson.obj(
                                "field" to SimpleJson.obj("fieldPath" to SimpleJson.str("createdAtMs")),
                                "direction" to SimpleJson.str("DESCENDING")
                            )
                        ),
                        "limit" to SimpleJson.num(limit)
                    )
                )
                val url = "${FirebaseConfig.FIRESTORE_BASE}:runQuery"
                var resp = executeAuthorized("POST", url, SimpleJson.stringify(indexedQuery), session)
                if (resp.code == 400) {
                    // Fallback without orderBy if composite index is still building
                    val fallbackQuery = SimpleJson.obj(
                        "structuredQuery" to SimpleJson.obj(
                            "from" to SimpleJson.arr(SimpleJson.obj("collectionId" to SimpleJson.str("location_pings"))),
                            "where" to SimpleJson.obj(
                                "fieldFilter" to SimpleJson.obj(
                                    "field" to SimpleJson.obj("fieldPath" to SimpleJson.str("ownerUid")),
                                    "op" to SimpleJson.str("EQUAL"),
                                    "value" to FirestoreValueCodec.stringField(ownerUid)
                                )
                            ),
                            "limit" to SimpleJson.num(limit)
                        )
                    )
                    resp = executeAuthorized("POST", url, SimpleJson.stringify(fallbackQuery), session)
                }
                if (resp.code !in 200..299) {
                    throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to load location pings."))
                }
                val arr = SimpleJson.parseArray(resp.body)
                arr.items.mapNotNull { item ->
                    val obj = item as? JsonValue.JsonObject ?: return@mapNotNull null
                    val doc = obj.objOrNull("document") ?: return@mapNotNull null
                    FirestoreValueCodec.decodeLocationPing(doc)
                }.sortedByDescending { it.createdAtMs }
            }
        }

    private fun fetchUserProfileInternal(uid: String, session: AuthSession): UserProfile? {
        val url = "${FirebaseConfig.FIRESTORE_BASE}/users/$uid"
        val resp = executeAuthorized("GET", url, body = null, session = session)
        if (resp.code == 404) return null
        if (resp.code !in 200..299) {
            throw ApiException(resp.code, parseFirebaseError(resp.body, "Failed to load user profile."))
        }
        return FirestoreValueCodec.decodeUser(SimpleJson.parseObject(resp.body))
    }

    private fun ensureValidSession(): AuthSession {
        val current = sessionPrefs.loadSession() ?: throw ApiException(401, "Please sign in first.")
        return if (current.isExpired()) {
            refreshTokenBlocking(current.refreshToken, current.email)
        } else {
            current
        }
    }

    private fun parseAuthSession(json: JsonValue.JsonObject, fallbackEmail: String): AuthSession {
        val uid = json.stringOrNull("localId") ?: error("Auth response missing localId.")
        val idToken = json.stringOrNull("idToken") ?: error("Auth response missing idToken.")
        val refreshToken = json.stringOrNull("refreshToken") ?: error("Auth response missing refreshToken.")
        val expiresSec = json.stringOrNull("expiresIn")?.toLongOrNull() ?: 3600L
        val email = json.stringOrNull("email") ?: fallbackEmail
        return AuthSession(
            uid = uid,
            email = email,
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtMs = System.currentTimeMillis() + (expiresSec * 1000L)
        )
    }

    private fun executeAuthorized(
        method: String,
        urlStr: String,
        body: String?,
        session: AuthSession
    ): HttpResult {
        val first = executeRaw(method, urlStr, body, authToken = session.idToken)
        if (first.code != 401) return first
        // Retry once after token refresh
        val refreshed = refreshTokenBlocking(session.refreshToken, session.email)
        return executeRaw(method, urlStr, body, authToken = refreshed.idToken)
    }

    private fun executeRaw(
        method: String,
        urlStr: String,
        body: String?,
        authToken: String?,
        contentType: String = "application/json; charset=UTF-8"
    ): HttpResult {
        val usePatchOverride = method.equals("PATCH", ignoreCase = true)
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = if (usePatchOverride) "POST" else method
            if (usePatchOverride) {
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            }
            connectTimeout = FirebaseConfig.CONNECT_TIMEOUT_MS
            readTimeout = FirebaseConfig.READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            if (!authToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $authToken")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
                val bytes = body.toByteArray(StandardCharsets.UTF_8)
                setFixedLengthStreamingMode(bytes.size)
                outputStream.use { it.write(bytes) }
            }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResult(code, text)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseFirebaseError(body: String, fallback: String): String {
        val rawMsg = runCatching {
            val obj = SimpleJson.parseObject(body)
            val err = obj.objOrNull("error")
            err?.stringOrNull("message") ?: obj.stringOrNull("message")
        }.getOrNull() ?: return fallback

        return when {
            rawMsg.contains("INVALID_LOGIN_CREDENTIALS", true) ||
                rawMsg.contains("INVALID_PASSWORD", true) ||
                rawMsg.contains("EMAIL_NOT_FOUND", true) -> "Invalid mobile number or PIN."
            rawMsg.contains("EMAIL_EXISTS", true) -> "This mobile number is already registered."
            rawMsg.contains("WEAK_PASSWORD", true) -> "PIN/Password must be at least 6 characters."
            rawMsg.contains("PERMISSION_DENIED", true) -> "Permission denied by Firestore rules."
            rawMsg.contains("TOO_MANY_ATTEMPTS", true) -> "Too many attempts. Please wait a moment."
            else -> rawMsg.take(160)
        }
    }

    private data class HttpResult(val code: Int, val body: String)
}
