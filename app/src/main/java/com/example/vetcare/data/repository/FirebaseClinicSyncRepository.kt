package com.example.vetcare.data.repository

import android.util.Log
import com.example.vetcare.data.remote.places.DiscoverySource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

class FirebaseClinicSyncRepository(
    private val discoverySource: DiscoverySource,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ClinicSyncRepository {

    override suspend fun syncNearbyClinicsIfNeeded(
        latitude: Double, longitude: Double, radiusKm: Double
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val gridKey = String.format(Locale.US, "%.1f_%.1f", latitude, longitude)
            Log.d(
                "ClinicSync", "1. Checking synced_areas/$gridKey for lat=$latitude, lng=$longitude"
            )

            val areaRef = db.collection("synced_areas").document(gridKey)
            db.enableNetwork().await()
            val areaSnap = areaRef.get().await()
            val lastSynced = areaSnap.getLong("lastSyncedAt") ?: 0L
            val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000

            if (System.currentTimeMillis() - lastSynced < thirtyDaysMs) {
                Log.d(
                    "ClinicSync", "2. Skipping Places API — $gridKey already synced < 30 days ago"
                )
                return@withContext Result.success(0)
            }

            Log.d("ClinicSync", "2. Calling Google Places API within ${radiusKm} km...")
            val discovered =
                discoverySource.searchNearbyClinics(latitude, longitude, radiusKm * 1000.0)
                    .getOrElse { err ->
                        Log.e("ClinicSync", "3. Places API failed: ${err.message}", err)
                        return@withContext Result.failure(err)
                    }

            Log.d(
                "ClinicSync",
                "3. Places API returned ${discovered.size} clinics. Reading existing Firestore IDs..."
            )
            val clinicsSnap = db.collection("clinics").get().await()
            val pendingSnap = db.collection("pending_partners").get().await()

            val knownPlaceIds =
                (clinicsSnap.documents.mapNotNull { it.getString("placeId") } + pendingSnap.documents.mapNotNull {
                    it.getString("placeId")
                }).filter { it.isNotBlank() }.toSet()

            val usedNumericIds = clinicsSnap.documents.mapNotNull { doc ->
                doc.id.toIntOrNull()?.takeIf { it.toString() == doc.id && it >= 1 }
            }.toMutableSet()

            fun nextId(): String {
                var id = 1
                while (id in usedNumericIds) id++
                usedNumericIds.add(id)
                return id.toString()
            }
            // Sequential ID counter for 'pending_partners' ("1", "2", "3"...)
            val usedPendingNumericIds = pendingSnap.documents.mapNotNull { doc ->
                doc.id.toIntOrNull()?.takeIf { it.toString() == doc.id && it >= 1 }
            }.toMutableSet()

            fun nextPendingId(): String {
                var id = 1
                while (id in usedPendingNumericIds) id++
                usedPendingNumericIds.add(id)
                return id.toString()
            }

            val batch = db.batch()
            val now = System.currentTimeMillis()
            var added = 0

            for (item in discovered) {
                if (item.placeId in knownPlaceIds) continue
                val docId = nextId()
                val pendingDocId = nextPendingId()

                // 1. Live 'clinics' entry (isVerified = false until Admin verifies)
                batch.set(
                    db.collection("clinics").document(docId), mapOf(
                        "id" to docId,
                        "placeId" to item.placeId,
                        "clinicName" to item.clinicName,
                        "doctorName" to "",
                        "specialty" to "Veterinary Hospital",
                        "experience" to "",
                        "consultationFee" to 0,
                        "emergencyAvailable" to false,
                        "address" to item.fullAddress,
                        "city" to item.city,
                        "countryCode" to item.countryCode,
                        "area" to "",
                        "latitude" to item.latitude,
                        "longitude" to item.longitude,
                        "phone" to item.phone,
                        "rating" to item.rating,
                        "reviewCount" to item.reviewCount,
                        "openDays" to "Monday - Saturday",
                        "openHours" to item.openHours.ifBlank { "09:30 AM - 07:30 PM" },
                        "timings" to item.openHours.ifBlank { "09:30 AM - 07:30 PM" },
                        "isOpen" to true,
                        "isVerified" to false,
                        "isActive" to true,
                        "dataSource" to "google_places",
                        "lastSyncedAt" to now,
                        "createdAt" to now
                    )
                )

                // 2. Staging 'pending_partners' entry for Admin verification
                batch.set(
                    db.collection("pending_partners")
                        .document(
                            pendingDocId
//                            "gp_${item.placeId}"
                        ), mapOf(
                        "id" to pendingDocId,
                        "targetCollection" to "clinics",
                        "clinicDocId" to docId,
                        "status" to "pending",
                        "source" to "google_places",
                        "placeId" to item.placeId,
                        "clinicName" to item.clinicName,
                        "name" to item.clinicName,
                        "address" to item.fullAddress,
                        "city" to item.city,
                        "countryCode" to item.countryCode,
                        "latitude" to item.latitude,
                        "longitude" to item.longitude,
                        "phone" to item.phone,
                        "rating" to item.rating,
                        "reviewCount" to item.reviewCount,
                        "notes" to "Auto-discovered within ${radiusKm.toInt()} km. Verify doctor & fee.",
                        "createdAt" to now
                    )
                )
                added++
            }

            if (added > 0) {
                Log.d("ClinicSync", "4. Committing $added new clinics to Firestore...")
                batch.commit().await()
            } else {
                Log.d("ClinicSync", "4. No new clinics to add (all already known or 0 returned).")
            }

            areaRef.set(
                mapOf(
                    "gridKey" to gridKey,
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "addedCount" to added,
                    "lastSyncedAt" to now
                )
            ).await()

            Log.d("ClinicSync", "5. Sync complete for $gridKey! Added $added clinics.")
            Result.success(added)
        } catch (e: Exception) {
            Log.e("ClinicSync", "Sync failed with exception: ${e.message}", e)
            Result.failure(e)
        }
    }
    override suspend fun syncNearbyPharmaciesIfNeeded(
        latitude: Double,
        longitude: Double,
        radiusKm: Double
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val gridKey = String.format(Locale.US, "%.1f_%.1f", latitude, longitude)
            Log.d("PharmacySync", "1. Checking synced_pharmacy_areas/$gridKey for lat=$latitude, lng=$longitude")

            val areaRef = db.collection("synced_pharmacy_areas").document(gridKey)
            db.enableNetwork().await()
            val areaSnap = areaRef.get().await()
            val lastSynced = areaSnap.getLong("lastSyncedAt") ?: 0L
            val previousRadiusKm = areaSnap.getDouble("radiusKm") ?: 0.0
            val effectiveRadiusKm = radiusKm.coerceIn(1.0, 50.0)
            val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000

            val isFresh = (System.currentTimeMillis() - lastSynced) < thirtyDaysMs
            val coversRequestedRadius = previousRadiusKm >= effectiveRadiusKm

            if (isFresh && coversRequestedRadius) {
                Log.d("PharmacySync", "2. Skipping Places API — $gridKey already synced within $previousRadiusKm km < 30 days ago")
                return@withContext Result.success(0)
            }

            Log.d("PharmacySync", "2. Calling Google Places API for pharmacies within $effectiveRadiusKm km...")
            val discovered = discoverySource
                .searchNearbyPharmacies(latitude, longitude, effectiveRadiusKm * 1000.0)
                .getOrElse { err ->
                    Log.e("PharmacySync", "3. Places API failed: ${err.message}", err)
                    return@withContext Result.failure(err)
                }

            Log.d("PharmacySync", "3. Places API returned ${discovered.size} pharmacies. Reading existing Firestore IDs...")
            val shopsSnap = db.collection("pharmacy_items").get().await()
            val pendingSnap = db.collection("pending_partners").get().await()

            val knownPlaceIds = (
                    shopsSnap.documents.mapNotNull { it.getString("placeId") } +
                            pendingSnap.documents.mapNotNull { it.getString("placeId") }
                    ).filter { it.isNotBlank() }.toSet()

            // Sequential ID counter for 'pharmacy_shops' ("1", "2", "3"...)
            val usedShopIds = shopsSnap.documents.mapNotNull { doc ->
                doc.id.toIntOrNull()?.takeIf { it.toString() == doc.id && it >= 1 }
            }.toMutableSet()

            fun nextShopId(): String {
                var id = 1
                while (id in usedShopIds) id++
                usedShopIds.add(id)
                return id.toString()
            }

            // Sequential ID counter for 'pending_partners' ("1", "2", "3"...)
            val usedPendingIds = pendingSnap.documents.mapNotNull { doc ->
                doc.id.toIntOrNull()?.takeIf { it.toString() == doc.id && it >= 1 }
            }.toMutableSet()

            fun nextPendingId(): String {
                var id = 1
                while (id in usedPendingIds) id++
                usedPendingIds.add(id)
                return id.toString()
            }

            val batch = db.batch()
            val now = System.currentTimeMillis()
            var added = 0

            for (item in discovered) {
                if (item.placeId in knownPlaceIds) continue
                val shopDocId = nextShopId()
                val pendingDocId = nextPendingId()

                // 1. Live 'pharmacy_shops' entry (isVerified = false until Admin verifies)
                batch.set(
                    db.collection("pharmacy_items").document(shopDocId),
                    mapOf(
                        "id" to shopDocId,
                        "placeId" to item.placeId,
                        "name" to item.shopName,
                        "address" to item.fullAddress,
                        "city" to item.city,
                        "countryCode" to item.countryCode,
                        "phone" to item.phone,
                        "imageUrl" to "",
                        "rating" to (item.rating.toDoubleOrNull() ?: 0.0),
                        "reviewCount" to item.reviewCount,
                        "distanceKm" to 0.0,
                        "isOpen" to true,
                        "isOpen24x7" to false,
                        "timings" to item.openHours.ifBlank { "09:00 AM - 10:00 PM" },
                        "isVerified" to false,
                        "hasHomeDelivery" to false,
                        "isVetApproved" to false,
                        "isActive" to true,
                        "availabilitySummary" to "Call pharmacy to check pet medicine availability",
                        "tags" to emptyList<String>(),
                        "latitude" to item.latitude,
                        "longitude" to item.longitude,
                        "dataSource" to "google_places",
                        "lastSyncedAt" to now,
                        "createdAt" to now
                    )
                )

                // 2. Staging 'pending_partners' entry for Admin verification
                batch.set(
                    db.collection("pending_partners").document(pendingDocId),
                    mapOf(
                        "id" to pendingDocId,
                        "targetCollection" to "pharmacy_items",
                        "pharmacyDocId" to shopDocId,
                        "status" to "pending",
                        "source" to "google_places",
                        "placeId" to item.placeId,
                        "name" to item.shopName,
                        "address" to item.fullAddress,
                        "city" to item.city,
                        "countryCode" to item.countryCode,
                        "latitude" to item.latitude,
                        "longitude" to item.longitude,
                        "phone" to item.phone,
                        "rating" to (item.rating.toDoubleOrNull() ?: 0.0),
                        "reviewCount" to item.reviewCount,
                        "notes" to "Auto-discovered within ${effectiveRadiusKm.toInt()} km. Verify pharmacy details & delivery.",
                        "createdAt" to now
                    )
                )
                added++
            }

            if (added > 0) {
                Log.d("PharmacySync", "4. Committing $added new pharmacies to Firestore...")
                batch.commit().await()
            } else {
                Log.d("PharmacySync", "4. No new pharmacies to add (all already known or 0 returned).")
            }

            areaRef.set(
                mapOf(
                    "gridKey" to gridKey,
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "radiusKm" to effectiveRadiusKm,
                    "addedCount" to added,
                    "lastSyncedAt" to now
                )
            ).await()

            Log.d("PharmacySync", "5. Sync complete for $gridKey! Added $added pharmacies.")
            Result.success(added)
        } catch (e: Exception) {
            Log.e("PharmacySync", "Sync failed with exception: ${e.message}", e)
            Result.failure(e)
        }
    }
}