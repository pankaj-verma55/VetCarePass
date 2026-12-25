package com.example.vetcare.data

enum class ServiceType(val label: String) {
    CLINIC("Clinic"),
    FOOD("Pet Food"),
    PHARMA("Pharmacy"),
    BOARDING("Boarding"),
    GROOMING("Grooming")
}

data class NearbyServiceItem(
    val id: String,
    val placeId: String = "",
    val type: ServiceType,
    val title: String,
    val subtitle: String,       // specialty, services, or availabilitySummary
    val address: String,
    val phone: String,
    val rating: String,
    val imageUrl: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,     // calculated via DistanceUtils
    val formattedDistance: String,
    val isVerified: Boolean,
    val isOpen: Boolean
)