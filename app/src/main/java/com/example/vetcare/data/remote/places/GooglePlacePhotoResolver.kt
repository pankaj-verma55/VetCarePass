package com.example.vetcare.data.remote.places

import android.util.Log
import com.example.vetcare.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object GooglePlacePhotoResolver {
    private val sessionPhotoCache = ConcurrentHashMap<String, List<String>>()

    suspend fun fetchLivePhotoUrls(
        placeId: String,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        maxPhotos: Int = 3,
        maxWidthPx: Int = 800
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanId = placeId.trim()
        val apiKey = BuildConfig.MAPS_API_KEY
        if (apiKey.isBlank()) {
            Log.e("PlacePhotoTest", "MAPS_API_KEY is blank in BuildConfig!")
            return@withContext emptyList()
        }

        val cacheKey = cleanId.ifBlank { "$latitude,$longitude" }
        if (cacheKey == "0.0,0.0") {
            Log.w("PlacePhotoTest", "Skipped: both placeId and coordinates are missing")
            return@withContext emptyList()
        }

        sessionPhotoCache[cacheKey]?.let { return@withContext it }

        // 1. Try Google Place Photos first (owner/reviewer uploaded photos)
        val placeUrls = if (cleanId.isNotBlank()) {
            fetchPlacePhotos(cleanId, apiKey, maxPhotos, maxWidthPx)
        } else {
            emptyList()
        }

        if (placeUrls.isNotEmpty()) {
            Log.d("PlacePhotoTest", "Loaded ${placeUrls.size} Place Photos for $cleanId")
            sessionPhotoCache[cacheKey] = placeUrls
            return@withContext placeUrls
        }

        // 2. Fallback to Google Street View (outside building photo)
        val streetViewUrl = if (latitude != 0.0 && longitude != 0.0) {
            fetchStreetViewOutsidePhoto(latitude, longitude, apiKey)
        } else {
            null
        }

        val finalUrls = listOfNotNull(streetViewUrl)
        // Only cache non-empty results so transient network blips can retry later
        if (finalUrls.isNotEmpty()) {
            sessionPhotoCache[cacheKey] = finalUrls
        }
        finalUrls
    }

    private fun fetchPlacePhotos(
        placeId: String,
        apiKey: String,
        maxPhotos: Int,
        maxWidthPx: Int
    ): List<String> {
        val url = URL("https://places.googleapis.com/v1/places/$placeId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty("X-Goog-FieldMask", "photos.name")
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("PlacePhotoTest", "Place Photos HTTP $code for $placeId: $err")
                return emptyList()
            }
            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val photos = root.optJSONArray("photos") ?: return emptyList()

            buildList {
                for (i in 0 until minOf(photos.length(), maxPhotos)) {
                    val photoName = photos.optJSONObject(i)?.optString("name", "").orEmpty()
                    if (photoName.isNotBlank()) {
                        add("https://places.googleapis.com/v1/$photoName/media?maxWidthPx=$maxWidthPx&key=$apiKey")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("PlacePhotoTest", "Place Photos error for $placeId: ${e.message}")
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchStreetViewOutsidePhoto(
        latitude: Double,
        longitude: Double,
        apiKey: String
    ): String? {
        val metaUrl = URL(
            "https://maps.googleapis.com/maps/api/streetview/metadata?location=$latitude,$longitude&source=outdoor&key=$apiKey"
        )
        val conn = (metaUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.e("PlacePhotoTest", "Street View metadata HTTP $code for $latitude,$longitude")
                return null
            }
            val meta = JSONObject(conn.inputStream.bufferedReader().readText())
            val status = meta.optString("status")
            if (status == "OK") {
                Log.d("PlacePhotoTest", "Using Street View outside photo for $latitude,$longitude")
                "https://maps.googleapis.com/maps/api/streetview?size=800x450&location=$latitude,$longitude&source=outdoor&key=$apiKey"
            } else {
                val errorMsg = meta.optString("error_message", "")
                Log.w("PlacePhotoTest", "Street View status=$status for $latitude,$longitude $errorMsg")
                null
            }
        } catch (e: Exception) {
            Log.e("PlacePhotoTest", "Street View error for $latitude,$longitude: ${e.message}")
            null
        } finally {
            conn.disconnect()
        }
    }
}