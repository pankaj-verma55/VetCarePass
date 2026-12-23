package com.example.vetcare.data

import com.example.vetcare.R
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class BoardingFacilityItem(
    val id: String = "",
    val placeId: String = "",
    val name: String = "",
    val hotelName: String = "",
    val category: String = "Hostels", // e.g., "Dog Hostel", "Cat Boarding", "Daycare", "Luxury Suite", "Home Boarding"
    val amenities: String = "",          // e.g., "AC Kennels • 24/7 Vet on Call • CCTV"
    val location: String = "",           // e.g., "Sector 14, Gurugram"
    val city: String = "",
    val pricePerNight: Int = 0,          // e.g., 899
    val rating: String = "--",
    val reviewCount: Int = 0,
    val address: String = "",
    val area: String = "",
    var distance: String = "-- km",
    val latitude: Double = 0.0,
    val servicesProvided: List<String> = emptyList(),
    val servicesSummary: String = "day care, dog boarding, cat boarding",
    val longitude: Double = 0.0,
    @get:PropertyName("isAvailable")
    var isAvailable: Boolean = true,
    @get:PropertyName("isOpen")
    var isOpen: Boolean = true,
    @get:PropertyName("isVerified")
    var isVerified: Boolean = true,
    @get:PropertyName("isActive")
    var isActive: Boolean = true,
    @get:PropertyName("homeServiceAvailable")
    var homeServiceAvailable: Boolean = false,
    val phone: String = "",
    val imageUrl: String = "",
    val hotelImageUrl: String = "",
    val openHours: String = "-- Hours Open",
    val dataSource: String = "admin",
    // Optional fields for Boarding Details screen
    val stayTypePrices: Map<String, Int> = emptyMap(),
    val houseRules: List<String> = emptyList()
) {
    @get:Exclude
    val hasValidCoordinates: Boolean
        get() = latitude != 0.0 && longitude != 0.0

    @get:Exclude
    val hasHomeService: Boolean
        get() = homeServiceAvailable
    @get:Exclude
    val displayServices: String
        get() = servicesSummary.ifBlank {
            servicesProvided.take(4).joinToString(", ").ifBlank { "Full Pet Grooming" }
        }

    @get:Exclude
    val displayAddress: String
        get() = address.ifBlank { location }

    @get:Exclude
    val primaryImageUrl: String
        get() = hotelImageUrl.ifBlank { imageUrl }.trim()

    @get:Exclude
    val fallbackImageRes: Int
        get() = R.drawable.ic_launcher_foreground // Replace with your grooming placeholder drawable

    @get:Exclude
    val displayHotelName: String
        get() = hotelName.ifBlank { name.ifBlank { "Pet Grooming Salon" } }

    @get:Exclude
    val galleryImages: List<String>
        get() = listOf(hotelImageUrl, imageUrl).map { it.trim() }
            .filter { it.isNotBlank() && (it.startsWith("http://") || it.startsWith("https://")) }
            .distinct()
}
