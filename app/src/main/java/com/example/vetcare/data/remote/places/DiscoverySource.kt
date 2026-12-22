package com.example.vetcare.data.remote.places

interface DiscoverySource {
    suspend fun searchNearbyClinics(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = 20_000.0
    ): Result<List<DiscoveredClinicDto>>

    suspend fun searchNearbyGrooming(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = 20_000.0
    ): Result<List<DiscoveredGroomingPlaces>>

    suspend fun searchNearbyBoarding(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = 20_000.0
    ): Result<List<DiscoverBoardingPlaces>>

    suspend fun searchNearbyPharmacies(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = 20_000.0
    ): Result<List<DiscoveredPharmacyPlaces>>

    suspend fun searchNearbyPetFood(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = 20_000.0
    ): Result<List<DiscoverPetFoodShop>>
}