package com.example.vetcare.data.repository

interface ClinicSyncRepository {
    suspend fun syncNearbyClinicsIfNeeded(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 40.0
    ): Result<Int>
}
