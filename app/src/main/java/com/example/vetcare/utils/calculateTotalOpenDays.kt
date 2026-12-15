package com.example.vetcare.utils

fun calculateTotalOpenDays(
    googleWeekdaySchedule: List<String>,
    fallbackOpenDays: String
): Int {
    // 1. Prefer Google Places 7-day schedule if available
    if (googleWeekdaySchedule.isNotEmpty()) {
        return googleWeekdaySchedule.count { dayLine ->
            !dayLine.substringAfter(":").trim().equals("Closed", ignoreCase = true)
        }
    }

    // 2. Fallback to Firestore clinic.openDays string
    val clean = fallbackOpenDays.trim()
    if (clean.isBlank() || clean == "-") return 0

    return when {
        clean.contains("7 days", ignoreCase = true) ||
                clean.equals("Daily", ignoreCase = true) ||
                clean.equals("Mon - Sun", ignoreCase = true) ||
                clean.equals("Monday - Sunday", ignoreCase = true) -> 7
        clean.equals("Mon - Sat", ignoreCase = true) ||
                clean.equals("Monday - Saturday", ignoreCase = true) -> 6
        clean.equals("Mon - Fri", ignoreCase = true) ||
                clean.equals("Monday - Friday", ignoreCase = true) -> 5
        clean.contains(",") -> clean.split(",").count { it.trim().isNotEmpty() }
        else -> 0
    }
}