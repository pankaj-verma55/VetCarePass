package com.example.vetcare.model.FirebaseRepository

import android.util.Log
import com.example.vetcare.data.BoardingFacilityItem
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.NotificationItem
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.PharmacyItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreClinicRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val clinicsCollection = db.collection("clinics")

    // Real-time stream of clinics from Firestore (No Auth required)
    fun observeClinics(): Flow<List<FirestoreClinicItem>> = callbackFlow {
        val registration = clinicsCollection.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) {
                trySend(emptyList())
                return@addSnapshotListener
            }

            val clinics = snapshot.documents.mapNotNull { doc ->
                doc.toObject(FirestoreClinicItem::class.java)?.copy(id = doc.id)
            }
            trySend(clinics)
        }

        awaitClose { registration.remove() }
    }

    fun getVeterinaryClinics(): Flow<Result<List<FirestoreClinicItem>>> = callbackFlow {
        val listener = db.collection("clinics") // Match your Firestore collection name
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
//                val clinics = snapshot?.documents?.mapNotNull { doc ->
//                    doc.toObject(FirestoreClinicItem::class.java)?.copy(id = doc.id)
//                } ?: emptyList()
                val clinics = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreClinicItem::class.java)?.copy(
                        id = doc.id,
                        isVerified = doc.getBoolean("isVerified") ?: false,
                        isActive = doc.getBoolean("isActive") ?: true,
                        isOpen = doc.getBoolean("isOpen") ?: true
                    )
                } ?: emptyList()
                trySend(Result.success(clinics))
            }
        awaitClose { listener.remove() }
    }

    fun getPharmacyItems(): Flow<Result<List<PharmacyItem>>> = callbackFlow {
        val listener = db.collection("pharmacy_items")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PharmacyItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(Result.success(items))
            }
        awaitClose { listener.remove() }
    }

    fun getBoardingFacilities(): Flow<Result<List<BoardingFacilityItem>>> = callbackFlow {
        val listener = db.collection("boarding_facilities")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val facilities = snapshot?.documents?.mapNotNull { doc ->
                    val verifiedFromDoc = doc.getBoolean("isVerified") ?: false
                    val activeFromDoc = doc.getBoolean("isActive") ?: true
                    val availableFromDoc = doc.getBoolean("isAvailable") ?: true
                    val openFromDoc = doc.getBoolean("isOpen") ?: true

                    doc.toObject(BoardingFacilityItem::class.java)?.copy(
                        id = doc.id,
                        isVerified = verifiedFromDoc,
                        isActive = activeFromDoc,
                        isAvailable = availableFromDoc,
                        isOpen = openFromDoc
                    )
                } ?: emptyList()
                trySend(Result.success(facilities))
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveDiscoveredBoardingHotels(facilities: List<BoardingFacilityItem>) {
        if (facilities.isEmpty()) {
            Log.w("GooglePlaces", "Boarding Step 3 - Aborted: list is empty")
            return
        }

        val boardingCollection = db.collection("boarding_facilities")
        val pendingCollection = db.collection("pending_partners")

        try {
            val existingBoarding = boardingCollection.get().await()
            val existingPending = pendingCollection.get().await()

            val existingPlaceIds = existingBoarding.documents
                .mapNotNull { it.getString("placeId")?.takeIf(String::isNotBlank) }
                .toSet()

            val maxBoardingId = existingBoarding.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            val maxPendingId = existingPending.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            var nextId = maxOf(maxBoardingId, maxPendingId)

            val batch = db.batch()
            var addedCount = 0

            facilities.forEach { boarding ->
                val placeId = boarding.placeId.ifBlank { boarding.id }
                if (placeId.isBlank() || placeId in existingPlaceIds) return@forEach

                nextId += 1
                val numericId = nextId.toString()

                val boardingDocRef = boardingCollection.document(numericId)
                val boardingData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId,
                    "name" to boarding.name,
                    "category" to boarding.category,
                    "amenities" to boarding.amenities.ifBlank { "AC Kennels • CCTV • Daily Care" },
                    "location" to boarding.location,
                    "city" to boarding.city,
                    "pricePerNight" to boarding.pricePerNight,
                    "phone" to boarding.phone,
                    "rating" to boarding.rating,
                    "reviewCount" to boarding.reviewCount,
                    "latitude" to boarding.latitude,
                    "longitude" to boarding.longitude,
                    "openHours" to boarding.openHours,
                    "isAvailable" to boarding.isAvailable,
                    "isOpen" to boarding.isOpen,
                    "isVerified" to false,
                    "isActive" to true,
                    "homeServiceAvailable" to boarding.homeServiceAvailable,
                    "dataSource" to "google_places",
                    "createdAt" to System.currentTimeMillis()
                )
                batch.set(boardingDocRef, boardingData, SetOptions.merge())

                val pendingDocRef = pendingCollection.document(numericId)
                val pendingData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId,
                    "partnerType" to "boarding",
                    "targetCollection" to "boarding_facilities",
                    "businessName" to boarding.name,
                    "name" to boarding.name,
                    "category" to boarding.category,
                    "amenities" to boarding.amenities,
                    "address" to boarding.location,
                    "location" to boarding.location,
                    "city" to boarding.city,
                    "phone" to boarding.phone,
                    "rating" to boarding.rating,
                    "reviewCount" to boarding.reviewCount,
                    "latitude" to boarding.latitude,
                    "longitude" to boarding.longitude,
                    "openHours" to boarding.openHours,
                    "status" to "pending",
                    "isVerified" to false,
                    "homeServiceAvailable" to boarding.homeServiceAvailable,
                    "dataSource" to "google_places",
                    "createdAt" to System.currentTimeMillis()
                )
                batch.set(pendingDocRef, pendingData, SetOptions.merge())
                addedCount++
            }

            if (addedCount == 0) {
                Log.d("GooglePlaces", "Boarding Step 3 - All ${facilities.size} facilities already exist in Firestore")
                return
            }

            batch.commit().await()
            Log.d("GooglePlaces", "Boarding Step 3 - SUCCESS: Saved $addedCount new boarding facilities")
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Boarding Step 3 - FAILED: ${e.message}", e)
        }
    }

    fun getGroomingSalons(): Flow<Result<List<GroomingSalonItem>>> = callbackFlow {
        val listener = db.collection("grooming_salons")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val salons = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(GroomingSalonItem::class.java)?.copy(
                        id = doc.id,
                        isVerified = doc.getBoolean("isVerified") ?: false,
                        isOpen = doc.getBoolean("isOpen") ?: true,
                        isActive = doc.getBoolean("isActive") ?: true,
                        homeServiceAvailable = doc.getBoolean("homeServiceAvailable") ?: false
                    )
                } ?: emptyList()
                trySend(Result.success(salons))
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveDiscoveredGroomingSalons(salons: List<GroomingSalonItem>) {
        if (salons.isEmpty()) {
            Log.w("GooglePlaces", "Step 3 - Aborted: salons list is empty")
            return
        }

        val groomingCollection = db.collection("grooming_salons")
        val pendingCollection = db.collection("pending_partners")

        try {
            // 1. Check both collections to avoid duplicates & ID collisions
            val existingGrooming = groomingCollection.get().await()
            val existingPending = pendingCollection.get().await()

            val existingPlaceIds = existingGrooming.documents
                .mapNotNull { it.getString("placeId")?.takeIf(String::isNotBlank) }
                .toSet()

            val maxGroomingId = existingGrooming.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            val maxPendingId = existingPending.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            var nextId = maxOf(maxGroomingId, maxPendingId)

            val batch = db.batch()
            var addedCount = 0

            salons.forEach { salon ->
                val placeId = salon.placeId.ifBlank { salon.id }
                if (placeId.isBlank()) return@forEach

                // Skip if this Google Place is already saved (prevents duplicate 13, 14, ... on re-sync)
                if (placeId in existingPlaceIds) {
                    return@forEach
                }

                // 2. Assign the next sequential numeric ID: "1", "2", "3", "4", "5"...
                nextId += 1
                val numericId = nextId.toString()

                val salonDocRef = groomingCollection.document(numericId)
                val salonData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId, // Keep Google placeId inside the document for photos/reviews
                    "salonName" to salon.displaySalonName,
                    "name" to salon.displaySalonName,
                    "category" to salon.category,
                    "servicesSummary" to salon.displayServices,
                    "address" to salon.displayAddress,
                    "location" to salon.displayAddress,
                    "city" to salon.city,
                    "phone" to salon.phone,
                    "rating" to salon.rating,
                    "reviewCount" to salon.reviewCount,
                    "latitude" to salon.latitude,
                    "longitude" to salon.longitude,
                    "openHours" to salon.effectiveOpenHours,
                    "isOpen" to salon.isOpen,
                    "isVerified" to false,
                    "homeServiceAvailable" to salon.homeServiceAvailable,
                    "isActive" to true,
                    "dataSource" to "google_places"
                )
                batch.set(salonDocRef, salonData, SetOptions.merge())

                val pendingDocRef = pendingCollection.document(numericId)
                val pendingData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId,
                    "partnerType" to "grooming",
                    "businessName" to salon.displaySalonName,
                    "salonName" to salon.displaySalonName,
                    "name" to salon.displaySalonName,
                    "category" to salon.category,
                    "servicesSummary" to salon.displayServices,
                    "address" to salon.displayAddress,
                    "city" to salon.city,
                    "phone" to salon.phone,
                    "rating" to salon.rating,
                    "reviewCount" to salon.reviewCount,
                    "latitude" to salon.latitude,
                    "longitude" to salon.longitude,
                    "openHours" to salon.effectiveOpenHours,
                    "status" to "pending",
                    "isVerified" to false,
                    "homeServiceAvailable" to salon.homeServiceAvailable,
                    "dataSource" to "google_places",
                    "createdAt" to System.currentTimeMillis()
                )
                batch.set(pendingDocRef, pendingData, SetOptions.merge())
                addedCount++
            }

            if (addedCount == 0) {
                Log.d("GooglePlaces", "Step 3 - All ${salons.size} salons already exist in Firestore")
                return
            }

            batch.commit().await()
            Log.d("GooglePlaces", "Step 3 - SUCCESS: Saved $addedCount new salons with numeric IDs")
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Step 3 - FAILED: ${e.message}", e)
        }
    }

    fun getNotifications(): Flow<Result<List<NotificationItem>>> = callbackFlow {
        val listener = db.collection("notifications")
            .orderBy("id", Query.Direction.DESCENDING) // Or order by a true Timestamp field
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(NotificationItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(Result.success(items))
            }
        awaitClose { listener.remove() }
    }

    suspend fun markAllAsRead() {
        try {
            val snapshot = db.collection("notifications").get().await()
            val batch = db.batch()
            for (doc in snapshot.documents) {
                batch.update(doc.reference, "isRead", true)
            }
            batch.commit().await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun submitPartnerListing(
        targetCollection: String,
        fields: Map<String, Any>
    ): Result<String> {
        return try {
            val payload = HashMap<String, Any>(fields).apply {
                put("targetCollection", targetCollection)
                put("status", "pending")
                put("createdAt", System.currentTimeMillis())
            }
            val docRef = db.collection("pending_partners").add(payload).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Save a clinic / place reference to Firestore (No Auth required)
    fun saveClinic(
        clinic: FirestoreClinicItem,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val docRef = if (clinic.placeId.isNotBlank()) {
            // Use placeId as document ID to prevent duplicate entries
            clinicsCollection.document(clinic.placeId)
        } else {
            clinicsCollection.document()
        }

        val finalClinic = clinic.copy(
            id = docRef.id,
            createdAt = System.currentTimeMillis()
        )

        docRef.set(finalClinic)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Failed to save clinic")
            }
    }

    fun getPharmacyShops1(): Flow<Result<List<PharmacyItem>>> = callbackFlow {
        val listener = db.collection("pharmacy_items")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }

                val shops = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val rawRating = doc.get("rating")
                        val ratingString = when (rawRating) {
                            is Number -> rawRating.toDouble().toString()
                            is String -> rawRating.trim().ifBlank { "0.0" }
                            else -> "0.0"
                        }

                        val rawDistance = doc.get("distanceKm")
                        val distanceKm = when (rawDistance) {
                            is Number -> rawDistance.toDouble()
                            is String -> rawDistance.trim().toDoubleOrNull() ?: 0.0
                            else -> 0.0
                        }

                        val rawReviewCount = doc.get("reviewCount")
                        val reviewCount = when (rawReviewCount) {
                            is Number -> rawReviewCount.toInt()
                            is String -> rawReviewCount.trim().toIntOrNull() ?: 0
                            else -> 0
                        }

                        PharmacyItem(
                            id = doc.id,
                            placeId = doc.getString("placeId").orEmpty(),
                            name = doc.getString("name")
                                ?: doc.getString("pharmaName").orEmpty(),
                            address = doc.getString("address")
                                ?: doc.getString("location").orEmpty(),
                            city = doc.getString("city").orEmpty(),
                            phone = doc.getString("phone").orEmpty(),
                            imageUrl = doc.getString("imageUrl").orEmpty(),
                            rating = ratingString,
                            reviewCount = reviewCount,
                            distanceKm = distanceKm,
                            isOpen = doc.getBoolean("isOpen") ?: true,
                            isOpen24x7 = doc.getBoolean("isOpen24x7") ?: false,
                            timings = doc.getString("timings").orEmpty(),
                            isVerified = doc.getBoolean("isVerified") ?: false,
                            hasHomeDelivery = doc.getBoolean("hasHomeDelivery") ?: false,
                            isVetApproved = doc.getBoolean("isVetApproved") ?: false,
                            isActive = doc.getBoolean("isActive") ?: true,
                            availabilitySummary = doc.getString("availabilitySummary")
                                ?: doc.getString("servicesSummary").orEmpty(),
                            latitude = doc.getDouble("latitude") ?: 0.0,
                            longitude = doc.getDouble("longitude") ?: 0.0
                        )
                    } catch (e: Exception) {
                        Log.e("FirestoreRepo", "Skipping malformed pharmacy doc ${doc.id}: ${e.message}")
                        null
                    }
                } ?: emptyList()

                trySend(Result.success(shops))
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveDiscoveredPharmacies(pharma: List<PharmacyItem>) {
        if (pharma.isEmpty()) {
            Log.w("GooglePlaces", "Step 3 - Aborted: salons list is empty")
            return
        }

        val pharmaCollection = db.collection("pharmacy_items")
        val pendingCollection = db.collection("pending_partners")

        try {
            // 1. Check both collections to avoid duplicates & ID collisions
            val existingPharma = pharmaCollection.get().await()
            val existingPending = pendingCollection.get().await()

            val existingPlaceIds = existingPharma.documents
                .mapNotNull { it.getString("placeId")?.takeIf(String::isNotBlank) }
                .toSet()

            val maxGroomingId = existingPharma.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            val maxPendingId = existingPending.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            var nextId = maxOf(maxGroomingId, maxPendingId)

            val batch = db.batch()
            var addedCount = 0

            pharma.forEach { pharma ->
                val placeId = pharma.placeId.ifBlank { pharma.id }
                if (placeId.isBlank()) return@forEach

                // Skip if this Google Place is already saved (prevents duplicate 13, 14, ... on re-sync)
                if (placeId in existingPlaceIds) {
                    return@forEach
                }

                // 2. Assign the next sequential numeric ID: "1", "2", "3", "4", "5"...
                nextId += 1
                val numericId = nextId.toString()

                val pharmaDocRef = pharmaCollection.document(numericId)
                val pharmaData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId, // Keep Google placeId inside the document for photos/reviews
                    "pharmaName" to pharma.name,
                    "name" to pharma.name,
                    "category" to pharma.category,
                    "servicesSummary" to pharma.availabilitySummary,
                    "address" to pharma.displayAddress,
                    "location" to pharma.displayAddress,
                    "city" to pharma.city,
                    "phone" to pharma.phone,
                    "rating" to pharma.rating,
                    "reviewCount" to pharma.reviewCount,
                    "latitude" to pharma.latitude,
                    "longitude" to pharma.longitude,
                    "isOpen24x7" to pharma.isOpen24x7,
                    "isOpen" to pharma.isOpen,
                    "isVerified" to false,
                    "isActive" to true,
                    "dataSource" to "google_places"
                )
                batch.set(pharmaDocRef, pharmaData, SetOptions.merge())

                val pendingDocRef = pendingCollection.document(numericId)
                val pendingData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId,
                    "partnerType" to "pharmacy",
                    "targetCollection" to "pharmacy_items",
                    "businessName" to pharma.name,
                    "name" to pharma.name,
                    "category" to pharma.category,
                    "servicesSummary" to pharma.availabilitySummary,
                    "address" to pharma.displayAddress,
                    "city" to pharma.city,
                    "phone" to pharma.phone,
                    "rating" to pharma.rating,
                    "reviewCount" to pharma.reviewCount,
                    "latitude" to pharma.latitude,
                    "longitude" to pharma.longitude,
                    "isOpen24x7" to pharma.isOpen24x7,
                    "status" to "pending",
                    "isVerified" to false,
                    "dataSource" to "google_places",
                    "createdAt" to System.currentTimeMillis()
                )
                batch.set(pendingDocRef, pendingData, SetOptions.merge())
                addedCount++
            }

            if (addedCount == 0) {
                Log.d("GooglePlaces", "Step 3 - All ${pharma.size} salons already exist in Firestore")
                return
            }

            batch.commit().await()
            Log.d("GooglePlaces", "Step 3 - SUCCESS: Saved $addedCount new salons with numeric IDs")
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Step 3 - FAILED: ${e.message}", e)
        }
    }

    suspend fun saveDiscoveredPetShop(food: List<PetFoodItem>) {
        if (food.isEmpty()) {
            Log.w("GooglePlaces", "Step 3 - Aborted: salons list is empty")
            return
        }

        val petFoodCollection = db.collection("pet_food")
        val pendingCollection = db.collection("pending_partners")

        try {
            // 1. Check both collections to avoid duplicates & ID collisions
            val existingPetFood = petFoodCollection.get().await()
            val existingPending = pendingCollection.get().await()

            val existingPlaceIds = existingPetFood.documents
                .mapNotNull { it.getString("placeId")?.takeIf(String::isNotBlank) }
                .toSet()

            val maxPetFoodId = existingPetFood.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            val maxPendingId = existingPending.documents.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0
            var nextId = maxOf(maxPetFoodId, maxPendingId)

            val batch = db.batch()
            var addedCount = 0

            food.forEach { food ->
                val placeId = food.placeId.ifBlank { food.id }
                if (placeId.isBlank()) return@forEach

                // Skip if this Google Place is already saved (prevents duplicate 13, 14, ... on re-sync)
                if (placeId in existingPlaceIds) {
                    return@forEach
                }

                // 2. Assign the next sequential numeric ID: "1", "2", "3", "4", "5"...
                nextId += 1
                val numericId = nextId.toString()

                val foodDocRef = petFoodCollection.document(numericId)
                val petFoodData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId, // Keep Google placeId inside the document for photos/reviews
                    "pharmaName" to food.name,
                    "name" to food.name,
//                    "category" to food.category,
                    "servicesSummary" to food.availabilitySummary,
                    "address" to food.displayAddress,
                    "location" to food.displayAddress,
                    "hasHomeDelivery" to food.hasHomeDelivery,
                    "city" to food.city,
                    "phone" to food.phone,
                    "rating" to food.rating,
                    "reviewCount" to food.reviewCount,
                    "latitude" to food.latitude,
                    "longitude" to food.longitude,
                    "isOpen" to food.isOpen,
                    "isVerified" to false,
                    "isActive" to true,
                    "dataSource" to "google_places"
                )
                batch.set(foodDocRef, petFoodData, SetOptions.merge())

                val pendingDocRef = pendingCollection.document(numericId)
                val pendingData = hashMapOf(
                    "id" to numericId,
                    "placeId" to placeId,
                    "partnerType" to "pharmacy",
                    "targetCollection" to "pharmacy_items",
                    "businessName" to food.name,
                    "name" to food.name,
//                    "category" to food.category,
                    "servicesSummary" to food.availabilitySummary,
                    "address" to food.displayAddress,
                    "city" to food.city,
                    "phone" to food.phone,
                    "rating" to food.rating,
                    "hasHomeDelivery" to food.hasHomeDelivery,
                    "reviewCount" to food.reviewCount,
                    "latitude" to food.latitude,
                    "longitude" to food.longitude,
                    "status" to "pending",
                    "isVerified" to false,
                    "dataSource" to "google_places",
                    "createdAt" to System.currentTimeMillis()
                )
                batch.set(pendingDocRef, pendingData, SetOptions.merge())
                addedCount++
            }

            if (addedCount == 0) {
                Log.d("GooglePlaces", "Step 3 - All ${food.size} salons already exist in Firestore")
                return
            }

            batch.commit().await()
            Log.d("GooglePlaces", "Step 3 - SUCCESS: Saved $addedCount new salons with numeric IDs")
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Step 3 - FAILED: ${e.message}", e)
        }
    }
    fun getPetFoodShops() : Flow<Result<List<PetFoodItem>>> = callbackFlow {
        val listener = db.collection("pet_food")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }

                val shops = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val rawRating = doc.get("rating")
                        val ratingString = when (rawRating) {
                            is Number -> rawRating.toDouble().toString()
                            is String -> rawRating.trim().ifBlank { "0.0" }
                            else -> "0.0"
                        }

                        val rawDistance = doc.get("distanceKm")
                        val distanceKm = when (rawDistance) {
                            is Number -> rawDistance.toDouble()
                            is String -> rawDistance.trim().toDoubleOrNull() ?: 0.0
                            else -> 0.0
                        }

                        val rawReviewCount = doc.get("reviewCount")
                        val reviewCount = when (rawReviewCount) {
                            is Number -> rawReviewCount.toInt()
                            is String -> rawReviewCount.trim().toIntOrNull() ?: 0
                            else -> 0
                        }

                        PetFoodItem(
                            id = doc.id,
                            placeId = doc.getString("placeId").orEmpty(),
                            name = doc.getString("name")
                                ?: doc.getString("petFoodShopName").orEmpty(),
                            address = doc.getString("address")
                                ?: doc.getString("location").orEmpty(),
                            city = doc.getString("city").orEmpty(),
                            phone = doc.getString("phone").orEmpty(),
                            imageUrl = doc.getString("imageUrl").orEmpty(),
                            rating = ratingString,
                            reviewCount = reviewCount,
                            distanceKm = distanceKm,
                            isOpen = doc.getBoolean("isOpen") ?: true,
                            timings = doc.getString("timings").orEmpty(),
                            isVerified = doc.getBoolean("isVerified") ?: false,
                            hasHomeDelivery = doc.getBoolean("hasHomeDelivery") ?: false,
                            isActive = doc.getBoolean("isActive") ?: true,
                            availabilitySummary = doc.getString("availabilitySummary")
                                ?: doc.getString("servicesSummary").orEmpty(),
                            latitude = doc.getDouble("latitude") ?: 0.0,
                            longitude = doc.getDouble("longitude") ?: 0.0
                        )
                    } catch (e: Exception) {
                        Log.e("FirestoreRepo", "Skipping malformed pharmacy doc ${doc.id}: ${e.message}")
                        null
                    }
                } ?: emptyList()

                trySend(Result.success(shops))
            }
        awaitClose { listener.remove() }
    }

}