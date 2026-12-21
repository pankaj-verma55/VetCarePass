package com.example.vetcare.data

import com.example.vetcare.R
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class PharmacyItem(
    val id: String = "",
    val placeId: String = "",
    val name: String = "",
    val address: String = "",
    val category: String = "",
    val city: String = "",
    val phone: String = "",
    val distance: String = "",
    val imageUrl: String = "",
    val shopImageUrl: String = "",
    val rating: String? = "",
    val reviewCount: Int = 0,
    val distanceKm: Double = 0.0,
    val location: String = "",
    val area: String = "",
    @get:PropertyName("isOpen")
    var isOpen: Boolean = true,
    @get:PropertyName("isOpen24x7")
    var isOpen24x7: Boolean = false,
    val timings: String = "",
    @get:PropertyName("isVerified")
    var isVerified: Boolean = false,
    val hasHomeDelivery: Boolean = false,
    @get:PropertyName("isVetApproved")
    var isVetApproved: Boolean = false,
    @get:PropertyName("isActive")
    var isActive: Boolean = true,
    val availabilitySummary: String = "",
    @get:PropertyName("isAvailable")
    var isAvailable: Boolean = true,
    val tags: List<String> = emptyList(),
    val latitude: Double = 0.0,
    val homeServiceAvailable: Boolean = true,
    val supportsHomeService: Boolean = true,
    val longitude: Double = 0.0,
    val dataSource: String = "admin",
) {
    @get:Exclude
    val hasValidCoordinates: Boolean
        get() = latitude != 0.0 && longitude != 0.0

    @get:Exclude
    val displayAddress: String
        get() = address.ifBlank { location }

    @get:Exclude
    val homeDeliveryAvailable: Boolean
        get() = homeServiceAvailable || supportsHomeService

    @get:Exclude
    val parsedRating: Double
        get() = rating?.toDoubleOrNull() ?: 0.0

    @get:Exclude
    val galleryImages: List<String>
        get() = listOf(shopImageUrl, imageUrl).map { it.trim() }
            .filter { it.isNotBlank() && (it.startsWith("http://") || it.startsWith("https://")) }
            .distinct()

    @get:Exclude
    val primaryImageUrl: String
        get() = shopImageUrl.ifBlank { imageUrl }.trim()

    @get:Exclude
    val fallbackImageRes: Int
        get() = R.drawable.ic_launcher_foreground // Replace with your grooming placeholder drawable

    @get:Exclude
    val displayShopName: String
        get() = name.ifBlank { name.ifBlank { "---------" } }
}

