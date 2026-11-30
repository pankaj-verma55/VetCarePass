package com.example.vetcare.model.data

data class BoardingFacilityItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Dog Hostel", // e.g., "Dog Hostel", "Cat Boarding", "Daycare", "Luxury Suite"
    val amenities: String = "",          // e.g., "AC Kennels • 24/7 Vet on Call • CCTV"
    val location: String = "",           // e.g., "Sector 14, Gurugram"
    val pricePerNight: Int = 0,          // e.g., 899
    val rating: String = "4.8",
    val distance: String = "1.5 km",
    val isAvailable: Boolean = true,
    val phone: String = "",
    val imageUrl: String = ""
)
