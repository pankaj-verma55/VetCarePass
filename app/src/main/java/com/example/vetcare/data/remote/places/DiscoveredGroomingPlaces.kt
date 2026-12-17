package com.example.vetcare.data.remote.places

data class DiscoveredGroomingPlaces(
    val placeId: String,
    val salonName: String,
    val fullAddress: String,
    val city: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val phone: String,
    val rating: String,
    val reviewCount: Int,
    val openHours: String,
    val isOpenNow: Boolean = true,
    val servicesSummary: String = "Bath, Haircut, Nail Trim & Pet Spa"
)
