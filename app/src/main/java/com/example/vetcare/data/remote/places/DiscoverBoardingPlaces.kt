package com.example.vetcare.data.remote.places

class DiscoverBoardingPlaces (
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
    val amenitiesSummary: String = "AC Kennels • CCTV • Daily Care"
    )