package com.example.vetcare.data

import com.example.vetcare.R
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class GroomingSalonItem(
    val packagePricesMedium: Map<String, Int> = emptyMap(), // e.g., mapOf("Bath & Brush" to 899, "Full Grooming" to 1199, "Spa & Haircut" to 1499)
    val location: String = "",
    val category: String = "Full Grooming",
    val supportsHomeService: Boolean = true,
    val basePriceMedium: Int = 1199,
    val slotsAvailableToday: Boolean = true,
    val prepHighlights: List<String> = emptyList(),
    val facilitiesAvailable: List<String> = emptyList(),
    val timings: String = "",


    val id: String = "",
    val placeId: String = "",
    val salonName: String = "",
    val name: String = "",
    val servicesSummary: String = "Bath, Haircut, Nail Trim & Ear Clean",
    val servicesProvided: List<String> = emptyList(),
    val address: String = "",
    val city: String = "",
    val area: String = "",
    val phone: String = "",
    val rating: String = "4.8",
    val reviewCount: Int = 0,
    val distance: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val startingPrice: Int = 0,
    val imageUrl: String = "",
    val salonImageUrl: String = "",
    @get:PropertyName("isOpen") val isOpen: Boolean = false,
    @get:PropertyName("isVerified") val isVerified: Boolean = false,
    @get:PropertyName("isActive") val isActive: Boolean = true,
    val homeServiceAvailable: Boolean = true,
    val openDays: String = "Monday - Saturday",
    val openHours: String = "09:30 AM - 07:30 PM",
    val about: String = "",
    val dataSource: String = "admin",


    ) {
    @get:Exclude
    val displaySalonName: String
        get() = salonName.ifBlank { name.ifBlank { "Pet Grooming Salon" } }

    @get:Exclude
    val displayServices: String
        get() = servicesSummary.ifBlank {
            servicesProvided.take(4).joinToString(", ").ifBlank { "Full Pet Grooming" }
        }

    @get:Exclude
    val primaryImageUrl: String
        get() = salonImageUrl.ifBlank { imageUrl }.trim()

    @get:Exclude
    val galleryImages: List<String>
        get() = listOf(salonImageUrl, imageUrl).map { it.trim() }
            .filter { it.isNotBlank() && (it.startsWith("http://") || it.startsWith("https://")) }
            .distinct()

    @get:Exclude
    val hasValidCoordinates: Boolean
        get() = latitude != 0.0 && longitude != 0.0

    @get:Exclude
    val effectiveOpenHours: String
        get() = openHours.ifBlank { timings.ifBlank { "09:30 AM - 07:30 PM" } }

    @get:Exclude
    val formattedStartingPrice: String
        get() = if (startingPrice <= 0) "Free / Inquire" else "From ₹$startingPrice"

    @get:Exclude
    val parsedRating: Double
        get() = rating.toDoubleOrNull() ?: 0.0

    @get:Exclude
    val fallbackImageRes: Int
        get() = R.drawable.ic_launcher_foreground // Replace with your grooming placeholder drawable


    @get:Exclude
    val displayAddress: String
        get() = address.ifBlank { location }

    @get:Exclude
    val hasHomeService: Boolean
        get() = homeServiceAvailable || supportsHomeService

    @get:Exclude
    val effectiveStartingPrice: Int
        get() = when {
            startingPrice > 0 -> startingPrice
            basePriceMedium > 0 -> basePriceMedium
            packagePricesMedium.isNotEmpty() -> packagePricesMedium.values.minOrNull() ?: 0
            else -> 0
        }
}