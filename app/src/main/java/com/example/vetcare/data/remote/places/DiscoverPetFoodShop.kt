package com.example.vetcare.data.remote.places

data class DiscoverPetFoodShop(
    val placeId: String,
    val shopName: String,
    val fullAddress: String,
    val city: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val phone: String,
    val rating: String,
    val hasHomeDelivery : Boolean = false,
    val reviewCount: Int,
    val openHours: String,
    val isOpenNow: Boolean = true,
    val servicesSummary: String = "Dog & Cat Food Available Hear"
)