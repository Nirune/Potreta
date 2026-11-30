package com.nirune.potreta.stamp

import android.content.Context
import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class NearbyPlace(
    val name: String,
    val distanceMeters: Int,
    val street: String?
)

sealed class NearbyResult {
    data class Ok(val places: List<NearbyPlace>) : NearbyResult()
    /** A request is already running or one finished less than five seconds ago. */
    object Skipped : NearbyResult()
    object Failed : NearbyResult()
}

/**
 * Named places around a point from the public Overpass API. One request per user
 * action, cached in memory per rounded coordinate for ten minutes.
 */
object NearbyPlaces {

    private const val ENDPOINT = "https://overpass-api.de/api/interpreter"
    private const val TIMEOUT_MS = 10_000
    private const val RADIUS_M = 150
    private const val MAX_PLACES = 8
    private const val CACHE_TTL_MS = 10 * 60_000L
    private const val MIN_REFRESH_INTERVAL_MS = 5_000
    private const val DEDUPE_DISTANCE_M = 10f

    private val TAG_KEYS = listOf(
        "amenity", "shop", "tourism", "leisure", "office", "healthcare", "craft", "historic"
    )

    private class CacheEntry(val places: List<NearbyPlace>, val at: Long)

    private val cache = HashMap<String, CacheEntry>()
    private val requestMutex = Mutex()
    private var inFlight = false
    private var lastRequestAt = 0L

    private fun userAgent(context: Context): String {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.1"
        return "Potreta/$version (https://github.com/Nirune/Potreta)"
    }

    fun cacheKey(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.4f,%.4f", latitude, longitude)

    suspend fun fetch(context: Context, latitude: Double, longitude: Double): NearbyResult {
        val key = cacheKey(latitude, longitude)
        synchronized(cache) {
            val entry = cache[key]
            if (entry != null && System.currentTimeMillis() - entry.at < CACHE_TTL_MS) {
                return NearbyResult.Ok(entry.places)
            }
        }
        return requestMutex.withLock {
            if (inFlight) return@withLock NearbyResult.Skipped
            val sinceLast = System.currentTimeMillis() - lastRequestAt
            if (lastRequestAt != 0L && sinceLast < MIN_REFRESH_INTERVAL_MS) {
                return@withLock NearbyResult.Skipped
            }
            inFlight = true
            try {
                val places = try {
                    withContext(Dispatchers.IO) { request(context, latitude, longitude) }
                } catch (_: IOException) {
                    return@withLock NearbyResult.Failed
                } catch (_: Throwable) {
                    return@withLock NearbyResult.Failed
                }
                lastRequestAt = System.currentTimeMillis()
                synchronized(cache) { cache[key] = CacheEntry(places, System.currentTimeMillis()) }
                NearbyResult.Ok(places)
            } finally {
                inFlight = false
            }
        }
    }

    /** Throws on network or HTTP failure so the caller can show a failure message. */
    private fun request(context: Context, latitude: Double, longitude: Double): List<NearbyPlace> {
        val query = buildString {
            append("[out:json][timeout:10];(")
            for (tag in TAG_KEYS) {
                append("node[\"name\"][\"$tag\"](around:$RADIUS_M,$latitude,$longitude);")
                append("way[\"name\"][\"$tag\"](around:$RADIUS_M,$latitude,$longitude);")
            }
            append(");out center tags;")
        }
        val payload = JSONObject().put("data", query).toString()
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", userAgent(context))
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Overpass HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return parse(body, latitude, longitude)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(body: String, latitude: Double, longitude: Double): List<NearbyPlace> {
        val root = JSONObject(body)
        val elements = root.optJSONArray("element") ?: return emptyList()
        val candidates = mutableListOf<NearbyPlace>()
        val distance = FloatArray(1)
        for (i in 0 until elements.length()) {
            val element = elements.optJSONObject(i) ?: continue
            val tags = element.optJSONObject("tags") ?: continue
            val name = tags.optString("name").trim()
            if (name.isEmpty()) continue
            var lat = element.optDouble("lat", Double.NaN)
            var lon = element.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) {
                val center = element.optJSONObject("center") ?: continue
                lat = center.optDouble("lat", Double.NaN)
                lon = center.optDouble("lon", Double.NaN)
            }
            if (!lat.isFinite() || !lon.isFinite()) continue
            Location.distanceBetween(lat, lon, latitude, longitude, distance)
            val street = tags.optString("addr:street").trim().ifBlank { null }
            candidates.add(NearbyPlace(name, distance[0].roundToInt(), street))
        }
        candidates.sortBy { it.distanceMeters }
        val unique = mutableListOf<NearbyPlace>()
        for (place in candidates) {
            val duplicate = unique.any { existing ->
                existing.name.equals(place.name, ignoreCase = true) &&
                    abs(existing.distanceMeters - place.distanceMeters) <= DEDUPE_DISTANCE_M
            }
            if (!duplicate) unique.add(place)
        }
        return unique.take(MAX_PLACES)
    }
}
