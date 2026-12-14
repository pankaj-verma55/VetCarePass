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
    // Session memory cache so scrolling/re-opening doesn't re-hit Places API
    private val sessionPhotoCache = ConcurrentHashMap<String, List<String>>()

    suspend fun fetchLivePhotoUrls(
        placeId: String,
        maxPhotos: Int = 3,
        maxWidthPx: Int = 800
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanId = placeId.trim()
        val apiKey = BuildConfig.MAPS_API_KEY
        if (cleanId.isBlank() || apiKey.isBlank()) {
            Log.w("PlacePhotoTest", "Skipped: placeId or MAPS_API_KEY is blank")
            return@withContext emptyList()
        }

        sessionPhotoCache[cleanId]?.let {
            Log.d("PlacePhotoTest", "Returning ${it.size} cached photos for $cleanId")
            return@withContext it
        }

        val url = URL("https://places.googleapis.com/v1/places/$cleanId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty("X-Goog-FieldMask", "photos.name")
            connectTimeout = 8_000
            readTimeout = 8_000
        }

        try {
            val code = conn.responseCode
            if (conn.responseCode !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("PlacePhotoTest", "HTTP $code for $cleanId: $err")
                return@withContext emptyList()
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val photos = root.optJSONArray("photos") ?: run {
                Log.d("PlacePhotoTest", "No photos found on Google Maps for $cleanId")
                return@withContext emptyList()
            }

            val urls = buildList {
                for (i in 0 until minOf(photos.length(), maxPhotos)) {
                    val photoName = photos.optJSONObject(i)?.optString("name", "").orEmpty()
                    if (photoName.isNotBlank()) {
                        add("https://places.googleapis.com/v1/$photoName/media?maxWidthPx=$maxWidthPx&key=$apiKey")
                    }
                }
            }
            Log.d("PlacePhotoTest", "Loaded ${urls.size} live photos for $cleanId")
            sessionPhotoCache[cleanId] = urls
            urls
        } catch (e: Exception) {
            Log.e("PlacePhotoTest", "Error fetching photos for $cleanId: ${e.message}", e)
            emptyList()
        } finally {
            conn.disconnect()
        }
    }
}