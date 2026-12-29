package com.gaadichahiye.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class PlaceSearchResult(
    val results: List<GeoPoint>,
    val usedFallback: Boolean,
    val note: String? = null
)

/**
 * OpenStreetMap Nominatim client strictly adhering to <= 1 req/s with in-memory caching
 * and automatic IndianHubs fallback on timeout / HTTP 429 / offline.
 */
object NominatimClient {
    private val rateMutex = Mutex()
    private var lastRequestAtMs = 0L
    private val searchCache = LinkedHashMap<String, List<GeoPoint>>()
    private val reverseCache = LinkedHashMap<String, GeoPoint>()
    private const val MAX_CACHE = 40

    suspend fun searchPlaces(rawQuery: String): PlaceSearchResult = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        val hubMatches = IndianHubs.search(query, limit = 6).map { it.toGeoPoint() }
        if (query.length < 3) {
            return@withContext PlaceSearchResult(hubMatches, usedFallback = false)
        }

        val cacheKey = query.lowercase()
        synchronized(searchCache) {
            searchCache[cacheKey]?.let { cached ->
                return@withContext PlaceSearchResult(mergeResults(hubMatches, cached), usedFallback = false)
            }
        }

        val remote = runCatching {
            rateMutex.withLock {
                val now = System.currentTimeMillis()
                val waitMs = 1_050L - (now - lastRequestAtMs)
                if (waitMs > 0L) delay(waitMs)
                lastRequestAtMs = System.currentTimeMillis()
                fetchSearch(query)
            }
        }

        val points = remote.getOrNull()
        if (points != null) {
            synchronized(searchCache) {
                if (searchCache.size >= MAX_CACHE) {
                    val firstKey = searchCache.keys.firstOrNull()
                    if (firstKey != null) searchCache.remove(firstKey)
                }
                searchCache[cacheKey] = points
            }
            PlaceSearchResult(mergeResults(hubMatches, points), usedFallback = false)
        } else {
            PlaceSearchResult(
                results = hubMatches,
                usedFallback = true,
                note = "Live address search busy; showing major Indian hubs."
            )
        }
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): GeoPoint = withContext(Dispatchers.IO) {
        val key = "%.3f,%.3f".format(lat, lng)
        synchronized(reverseCache) {
            reverseCache[key]?.let { return@withContext it.copy(lat = lat, lng = lng) }
        }

        val remote = runCatching {
            rateMutex.withLock {
                val now = System.currentTimeMillis()
                val waitMs = 1_050L - (now - lastRequestAtMs)
                if (waitMs > 0L) delay(waitMs)
                lastRequestAtMs = System.currentTimeMillis()
                fetchReverse(lat, lng)
            }
        }.getOrNull()

        val result = if (remote != null) {
            remote
        } else {
            val hub = IndianHubs.nearestCity(lat, lng)
            val dist = GeoMatcher.haversineKm(lat, lng, hub.lat, hub.lng)
            val areaText = if (dist <= 35.0) hub.name else "%.4f, %.4f".format(lat, lng)
            GeoPoint(
                lat = lat,
                lng = lng,
                label = if (dist <= 35.0) "${hub.name}, ${hub.state}" else "Near ${hub.city}",
                city = hub.city,
                area = areaText
            )
        }

        synchronized(reverseCache) {
            if (reverseCache.size >= MAX_CACHE) {
                val firstKey = reverseCache.keys.firstOrNull()
                if (firstKey != null) reverseCache.remove(firstKey)
            }
            reverseCache[key] = result
        }
        result
    }

    private fun fetchSearch(query: String): List<GeoPoint> {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val urlStr = "${FirebaseConfig.NOMINATIM_SEARCH_URL}?q=$encoded&format=jsonv2&countrycodes=in&addressdetails=1&limit=6"
        val body = httpGet(urlStr)
        val arr = SimpleJson.parseArray(body)
        return arr.items.mapNotNull { item ->
            val obj = item as? JsonValue.JsonObject ?: return@mapNotNull null
            val lat = obj.stringOrNull("lat")?.toDoubleOrNull() ?: return@mapNotNull null
            val lng = obj.stringOrNull("lon")?.toDoubleOrNull() ?: return@mapNotNull null
            val address = obj.objOrNull("address")
            val city = address?.stringOrNull("city")
                ?: address?.stringOrNull("town")
                ?: address?.stringOrNull("village")
                ?: address?.stringOrNull("state_district")
                ?: obj.stringOrNull("name").orEmpty()
            val area = address?.stringOrNull("suburb")
                ?: address?.stringOrNull("industrial")
                ?: address?.stringOrNull("neighbourhood")
                ?: address?.stringOrNull("road")
                ?: obj.stringOrNull("name").orEmpty()
            val displayName = obj.stringOrNull("display_name").orEmpty()
            val shortLabel = displayName.split(",").take(3).joinToString(",").trim()
                .ifBlank { listOf(area, city).filter { it.isNotBlank() }.joinToString(", ") }
            GeoPoint(
                lat = lat,
                lng = lng,
                label = shortLabel,
                city = city.ifBlank { IndianHubs.nearestCity(lat, lng).city },
                area = area
            )
        }
    }

    private fun fetchReverse(lat: Double, lng: Double): GeoPoint {
        val urlStr = "${FirebaseConfig.NOMINATIM_REVERSE_URL}?lat=$lat&lon=$lng&format=jsonv2&addressdetails=1"
        val body = httpGet(urlStr)
        val obj = SimpleJson.parseObject(body)
        val address = obj.objOrNull("address")
        val city = address?.stringOrNull("city")
            ?: address?.stringOrNull("town")
            ?: address?.stringOrNull("village")
            ?: address?.stringOrNull("state_district")
            ?: IndianHubs.nearestCity(lat, lng).city
        val area = address?.stringOrNull("suburb")
            ?: address?.stringOrNull("neighbourhood")
            ?: address?.stringOrNull("industrial")
            ?: address?.stringOrNull("road")
            ?: address?.stringOrNull("county")
            ?: city
        val display = obj.stringOrNull("display_name")
            ?.split(",")?.take(3)?.joinToString(",")?.trim()
            .orEmpty()
            .ifBlank { listOf(area, city).filter { it.isNotBlank() }.distinct().joinToString(", ") }
        return GeoPoint(
            lat = lat,
            lng = lng,
            label = display,
            city = city,
            area = area
        )
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", FirebaseConfig.USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Nominatim HTTP $code")
            }
            conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun mergeResults(hubs: List<GeoPoint>, remote: List<GeoPoint>): List<GeoPoint> {
        val combined = mutableListOf<GeoPoint>()
        combined.addAll(remote)
        for (h in hubs) {
            val tooClose = combined.any {
                GeoMatcher.haversineKm(it.lat, it.lng, h.lat, h.lng) < 2.5
            }
            if (!tooClose) combined.add(h)
        }
        return combined.take(8)
    }
}
