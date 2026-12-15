package com.example.vetcare.model.FirebaseRepository

import com.example.vetcare.data.BoardingFacilityItem
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.NotificationItem
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.PharmacyItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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

    fun getPetFoodItems(): Flow<Result<List<PetFoodItem>>> = callbackFlow {
        val listener = db.collection("pet_food") // Match your Firestore collection name
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PetFoodItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(Result.success(items))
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
                    doc.toObject(BoardingFacilityItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(Result.success(facilities))
            }
        awaitClose { listener.remove() }
    }

    fun getGroomingSalons(): Flow<Result<List<GroomingSalonItem>>> = callbackFlow {
        val listener = db.collection("grooming_salons")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val salons = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(GroomingSalonItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(Result.success(salons))
            }
        awaitClose { listener.remove() }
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
}