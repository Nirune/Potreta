package com.nirune.potreta.stamp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Reverse geocoding: Geocoder first, Nominatim (OpenStreetMap) as fallback. */
object AddressResolver {

    private const val USER_AGENT = "Stampel/0.1 (Android; location stamping)"
    private const val TIMEOUT_MS = 8000
    private const val MAX_PARTS = 5

    suspend fun resolve(context: Context, latitude: Double, longitude: Double): String? {
        val local = withContext(Dispatchers.IO) {
            PhotoMeta.reverseGeocode(context, latitude, longitude)
        }
        if (!local.isNullOrBlank()) return local
        return withContext(Dispatchers.IO) { nominatim(latitude, longitude) }
    }

    private fun nominatim(latitude: Double, longitude: Double): String? {
        return try {
            val url = URL(
                "https://nominatim.openstreetmap.org/reverse" +
                    "?format=jsonv2&lat=$latitude&lon=$longitude&accept-language=id"
            )
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("User-Agent", USER_AGENT)
                connection.setRequestProperty("Accept", "application/json")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val display = JSONObject(body).optString("display_name").trim()
                if (display.isEmpty()) return null
                display.split(",")
                    .take(MAX_PARTS)
                    .joinToString(",")
                    .trim()
                    .ifBlank { null }
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        } catch (_: Throwable) {
            null
        }
    }
}