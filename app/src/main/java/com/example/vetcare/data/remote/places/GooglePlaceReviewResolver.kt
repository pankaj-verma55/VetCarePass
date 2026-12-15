package com.example.vetcare.data.remote.places

import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.example.vetcare.BuildConfig
import com.example.vetcare.data.DoctorReview // Update package if DoctorReview is in another package
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class PlaceReviewSummary(
    val averageRating: String = "",
    val totalReviewCount: Int = 0,
    val topReviews: List<DoctorReview> = emptyList(),
    val isOpenNow: Boolean? = null,
    val businessStatus: String = "OPERATIONAL", // OPERATIONAL, CLOSED_TEMPORARILY, CLOSED_PERMANENTLY
    val nextCloseText: String = "",             // e.g. "Closes Tue, 15 Dec at 8:00 PM"
    val nextOpenText: String = "",              // e.g. "Opens Wed, 16 Dec at 9:00 AM"
    val weekdaySchedule: List<String> = emptyList()
)

object GooglePlaceReviewResolver {
    private val sessionReviewCache = ConcurrentHashMap<String, PlaceReviewSummary>()

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun fetchLiveDetails(
        placeId: String,
        maxReviews: Int = 3
    ): PlaceReviewSummary = withContext(Dispatchers.IO) {
        val cleanId = placeId.trim()
        val apiKey = BuildConfig.MAPS_API_KEY
        if (cleanId.isBlank() || apiKey.isBlank()) {
            return@withContext PlaceReviewSummary()
        }
        sessionReviewCache[cleanId]?.let { return@withContext it }

        val url = URL("https://places.googleapis.com/v1/places/$cleanId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("X-Goog-Api-Key", apiKey)
            // Request rating, total review count, and the reviews array
//            setRequestProperty("X-Goog-FieldMask", "rating,userRatingCount,reviews")
            setRequestProperty(
                "X-Goog-FieldMask",
                "rating,userRatingCount,reviews,businessStatus,currentOpeningHours,regularOpeningHours.weekdayDescriptions"
            )
            connectTimeout = 8_000
            readTimeout = 8_000
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("PlaceReviewTest", "HTTP $code for $cleanId: $err")
                return@withContext PlaceReviewSummary()
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            // 1. Rating & Reviews
            val avgRating = root.optDouble("rating", 0.0)
                .takeIf { it > 0.0 }
                ?.let { String.format("%.1f", it) }
                .orEmpty()
            val totalCount = root.optInt("userRatingCount", 0)
            val reviewsArray = root.optJSONArray("reviews")

            val mappedReviews = buildList {
                if (reviewsArray != null) {
                    for (i in 0 until minOf(reviewsArray.length(), maxReviews)) {
                        val item = reviewsArray.optJSONObject(i) ?: continue
                        val authorName = item.optJSONObject("authorAttribution")
                            ?.optString("displayName", "Google User")
                            ?.ifBlank { "Google User" }
                            ?: "Google User"
                        val ratingVal = item.optDouble("rating", 5.0).toString()
                        val relativeDate = item.optString("relativePublishTimeDescription", "Recently")
                        val commentText = item.optJSONObject("text")
                            ?.optString("text", "")
                            ?.ifBlank { item.optJSONObject("originalText")?.optString("text", "").orEmpty() }
                            .orEmpty()

                        if (commentText.isNotBlank()) {
                            add(
                                DoctorReview(
                                    reviewerName = authorName,
                                    petType = "Google Review", // Google Maps reviews don't include a petType field
                                    rating = ratingVal,
                                    date = relativeDate,
                                    comment = commentText
                                )
                            )
                        }
                    }
                }
            }

            // 2. Business Status & Opening / Closing Times
            val status = root.optString("businessStatus", "OPERATIONAL")
            val currentHours = root.optJSONObject("currentOpeningHours")
            val isOpen = if (currentHours != null && currentHours.has("openNow")) {
                currentHours.optBoolean("openNow")
            } else {
                null
            }

            val nextClose = currentHours?.optString("nextCloseTime", "").orEmpty()
                .let { formatGoogleIsoTime(it, prefix = "Closes") }
            val nextOpen = currentHours?.optString("nextOpenTime", "").orEmpty()
                .let { formatGoogleIsoTime(it, prefix = "Opens") }

            val weekdayArray = root.optJSONObject("regularOpeningHours")?.optJSONArray("weekdayDescriptions")
            val scheduleList = buildList {
                if (weekdayArray != null) {
                    for (i in 0 until weekdayArray.length()) {
                        weekdayArray.optString(i)?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }

            val summary = PlaceReviewSummary(
                averageRating = avgRating,
                totalReviewCount = totalCount,
                topReviews = mappedReviews,
                isOpenNow = isOpen,
                businessStatus = status,
                nextCloseText = nextClose,
                nextOpenText = nextOpen,
                weekdaySchedule = scheduleList
            )
            sessionReviewCache[cleanId] = summary
            Log.d("PlaceReviewTest", "Loaded ${mappedReviews.size} reviews (total=$totalCount) for $cleanId")
            summary
        } catch (e: Exception) {
            Log.e("PlaceReviewTest", "Error fetching reviews for $cleanId: ${e.message}", e)
            PlaceReviewSummary()
        } finally {
            conn.disconnect()
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun formatGoogleIsoTime(isoString: String, prefix: String): String {
        if (isoString.isBlank()) return ""
        return try {
            val dt = OffsetDateTime.parse(isoString)
            val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
            val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)
            "$prefix ${dt.format(dayFmt)} at ${dt.format(timeFmt)}"
        } catch (_: Exception) {
            ""
        }
    }

}