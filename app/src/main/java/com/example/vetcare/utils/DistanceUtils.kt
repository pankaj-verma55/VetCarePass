package com.example.vetcare.utils

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object DistanceUtils {

    private const val EARTH_RADIUS_KM = 6371.0

    /**
     * Calculates straight-line distance in kilometers between two coordinates using Haversine.
     * Returns null if either coordinate pair is unset (0.0, 0.0).
     */
    fun calculateDistanceKm(
        userLat: Double?,
        userLng: Double?,
        clinicLat: Double,
        clinicLng: Double
    ): Double? {
        if (userLat == null || userLng == null) return null
        if (userLat == 0.0 && userLng == 0.0) return null
        if (clinicLat == 0.0 && clinicLng == 0.0) return null

        val dLat = Math.toRadians(clinicLat - userLat)
        val dLng = Math.toRadians(clinicLng - userLng)
        val originLatRad = Math.toRadians(userLat)
        val destLatRad = Math.toRadians(clinicLat)

        val a = sin(dLat / 2).pow(2.0) +
                cos(originLatRad) * cos(destLatRad) * sin(dLng / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return EARTH_RADIUS_KM * c
    }

    /**
     * Formats distance cleanly for UI badges (e.g., "0.8 KM", "2.4 KM").
     * Falls back to stored text distance if GPS coordinates are unavailable.
     */
    fun formatDistanceKm(distanceKm: Double?, fallbackText: String = ""): String {
        return when {
            distanceKm != null -> String.format(Locale.US, "%.1f KM", distanceKm)
            fallbackText.isNotBlank() -> fallbackText
            else -> "Distance N/A"
        }
    }
}