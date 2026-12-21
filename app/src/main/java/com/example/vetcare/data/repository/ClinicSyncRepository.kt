package com.example.vetcare.data.repository

interface ClinicSyncRepository {
    suspend fun syncNearbyClinicsIfNeeded(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 20.0
    ): Result<Int>
    suspend fun syncNearbyPharmaciesIfNeeded(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 20.0
    ): Result<Int>
}
