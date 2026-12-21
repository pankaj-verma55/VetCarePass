package com.example.vetcare.data.remote.places

data class DiscoveredPharmacyPlaces(
    val placeId: String,
    val shopName: String,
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
    val isOpen24x7: Boolean = false,
    val availabilitySummary: String = "Call pharmacy to check pet medicine availability"
)