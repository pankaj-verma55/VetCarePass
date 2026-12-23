package com.example.vetcare.data

import androidx.compose.ui.graphics.Color
import com.example.vetcare.R
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

data class ClinicDoctor(
    val doctorId: String = "",
    val doctorName: String = "",
    val specialty: String = "General Vet",
    val experience: String = "",
    val consultationFee: Int = 0,
    val aboutDoctor: String = "",
    val doctorImageUrl: String = "",
    val imageUrl: String = "",
    val isVerified: Boolean = false,
    val isActive: Boolean = true
) {
    @get:Exclude
    val parsedExperienceNumber: Int
        get() = Regex("""\d+""").find(experience)?.value?.toIntOrNull() ?: 0

    @get:Exclude
    val formattedFee: String
        get() = if (consultationFee <= 0) "Free" else "₹$consultationFee"

    @get:Exclude
    val bestImageUrl: String
        get() = doctorImageUrl.ifBlank { imageUrl }
}

data class FirestoreClinicItem(
    val id: String = "",
    val placeId: String = "",
    val name: String = "",
    val clinicName: String = "",
    val doctorName: String = "",
    val specialty: String = "Veterinary Clinic",
    val address: String = "",
    val location: String = "",
    val city: String = "",
    val area: String = "",
    val phone: String = "",
    val rating: String = "4.5",
    val reviewCount: Int = 0,
    val distance: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val createdAt: Long = 0L,
    val direction: String = "",
    val avatarBgHex: String = "#DDE7F0",
    val imageUrl: String = "",
    val clinicImageUrl: String = "",
    val doctorImageUrl: String = "",
    @get:PropertyName("isOpen")
    val isOpen: Boolean = false,
    val experience: String = "",
    val consultationFee: Int = 0,
    val emergencyAvailable: Boolean = false,
    val about: String = "",
    val aboutDoctor: String = "",
    val openDays: String = "Monday - Saturday",
    val openHours: String = "09:30 AM - 07:30 PM",
    val timings: String = "",
    val specialties: List<String> = emptyList(),
    val servicesProvided: List<String> = emptyList(),
    val facilitiesAvailable: List<String> = emptyList(),
    val appointmentAvailable: Boolean = true,
    @get:PropertyName("isVerified")
//    @set:PropertyName("isVerified")
    val isVerified: Boolean = false,
    @get:PropertyName("isActive")
//    @set:PropertyName("isActive")
    val isActive: Boolean = false,
    val dataSource: String = "admin",
    val doctors: List<ClinicDoctor> = emptyList()
) {
    @get:Exclude
    val displayClinicName: String
        get() = clinicName.ifBlank { "Veterinary Clinic" }

    @get:Exclude
    val displayDoctorName: String
        get() = doctorName.ifBlank {
            doctors.firstOrNull { it.isActive }?.doctorName.orEmpty()
        }

    /**
     * Ordered list of valid, distinct image URLs for the horizontal slider.
     * - If clinicImageUrl is missing, only doctorImageUrl / imageUrl are returned.
     * - If only 1 URL is present, returns a 1-item list (no empty slides).
     * - If none are present, returns emptyList() so UI shows 1 fallback placeholder.
     */
//    @get:Exclude
//    val galleryImages: List<String>
//        get() = buildList {
//            if (clinicImageUrl.isNotBlank()) add(clinicImageUrl.trim())
//            if (doctorImageUrl.isNotBlank()) add(doctorImageUrl.trim())
//            if (imageUrl.isNotBlank()) add(imageUrl.trim())
//            doctors.filter { it.isActive }.forEach { doc ->
//                if (doc.doctorImageUrl.isNotBlank()) add(doc.doctorImageUrl.trim())
//                if (doc.imageUrl.isNotBlank()) add(doc.imageUrl.trim())
//            }
//        }.distinct()
    @get:Exclude
    val galleryImages: List<String>
        get() = listOf(clinicImageUrl, doctorImageUrl, imageUrl)
            .map { it.trim() }
            .filter { it.isNotBlank() && (it.startsWith("http://") || it.startsWith("https://")) }
            .distinct()

    @get:Exclude
    val primaryImageUrl: String
        get() = galleryImages.firstOrNull().orEmpty()

    @get:Exclude
    val parsedExperienceNumber: Int
        get() = Regex("""\d+""").find(experience)?.value?.toIntOrNull()
            ?: doctors.maxOfOrNull { it.parsedExperienceNumber }
            ?: 0

    @get:Exclude
    val parsedRating: Double
        get() = rating.toDoubleOrNull() ?: 0.0

    @get:Exclude
    val displayAddress: String
        get() = address.ifBlank { location }

    @get:Exclude
    val effectiveOpenHours: String
        get() = openHours.ifBlank { timings.ifBlank { "09:30 AM - 07:30 PM" } }

    @get:Exclude
    val formattedFee: String
        get() = if (consultationFee <= 0) "Free" else "Fee: ₹$consultationFee"

    @get:Exclude
    val hasValidCoordinates: Boolean
        get() = latitude != 0.0 && longitude != 0.0

    @get:Exclude
    val avatarBg: Color
        get() = try {
            Color(android.graphics.Color.parseColor(avatarBgHex))
        } catch (e: Exception) {
            Color(0xFFDDE7F0)
        }

    @Exclude
    val fallbackImageRes: Int = when (id) {
        else -> R.drawable.placeholder
    }
}