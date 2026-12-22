package com.example.vetcare.data

import com.example.vetcare.R
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class PetFoodItem(
    val id: String = "",
    val placeId: String = "",
    val name: String = "",
    val address: String = "",
    val area: String = "",
    val city: String = "",
    val phone: String = "",
    val location: String = "",
    val imageUrl: String = "",
    val shopImageUrl: String = "",
    val rating: String? = "",
    val reviewCount: Int = 0,
    val distanceKm: Double = 0.0,
    val distance: String = "",
    val timings: String = "",
    @get:PropertyName("isOpen")
    var isOpen: Boolean = true,
    @get:PropertyName("isVerified")
    var isVerified: Boolean = false,
    @get:PropertyName("hasHomeDelivery")
    var hasHomeDelivery: Boolean = false,
    @get:PropertyName("isActive")
    var isActive: Boolean = true,
    val availabilitySummary: String = "Dog Food, Cat Food, Treats & Accessories",
    val categories: List<String> = emptyList(), // e.g., ["Dog Food", "Cat Food", "Treats", "Puppy"]
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val dataSource: String = "google_places"
) {
    @get:Exclude
    val hasValidCoordinates: Boolean
        get() = latitude != 0.0 && longitude != 0.0

    @get:Exclude
    val displayAddress: String
        get() = address.ifBlank { location }

    @get:Exclude
    val primaryImageUrl: String
        get() = shopImageUrl.ifBlank { imageUrl }.trim()

    @get:Exclude
    val fallbackImageRes: Int
        get() = R.drawable.ic_launcher_foreground // Replace with your grooming placeholder drawable

    @get:Exclude
    val galleryImages: List<String>
        get() = listOf(shopImageUrl, imageUrl).map { it.trim() }
            .filter { it.isNotBlank() && (it.startsWith("http://") || it.startsWith("https://")) }
            .distinct()
}