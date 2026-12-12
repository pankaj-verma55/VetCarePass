package com.example.vetcare.data.remote.places

interface ClinicDiscoverySource {
    suspend fun searchNearbyClinics(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = 20_000.0
    ): Result<List<DiscoveredClinicDto>>
}