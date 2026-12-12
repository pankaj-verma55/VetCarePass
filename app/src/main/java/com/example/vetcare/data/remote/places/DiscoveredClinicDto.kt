package com.example.vetcare.data.remote.places

data class DiscoveredClinicDto(
    val placeId: String,
    val clinicName: String,
    val fullAddress: String,
    val city: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val phone: String,
    val rating: String,
    val reviewCount: Int,
    val openHours: String
)