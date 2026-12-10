package com.example.vetcare.model.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.vetcare.R
import com.google.firebase.firestore.Exclude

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
    val isOpen: Boolean = true,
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
    val isVerified: Boolean = false,
    val isActive: Boolean = true,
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
    @get:Exclude
    val galleryImages: List<String>
        get() = buildList {
            if (clinicImageUrl.isNotBlank()) add(clinicImageUrl.trim())
            if (doctorImageUrl.isNotBlank()) add(doctorImageUrl.trim())
            if (imageUrl.isNotBlank()) add(imageUrl.trim())
            doctors.filter { it.isActive }.forEach { doc ->
                if (doc.doctorImageUrl.isNotBlank()) add(doc.doctorImageUrl.trim())
                if (doc.imageUrl.isNotBlank()) add(doc.imageUrl.trim())
            }
        }.distinct()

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
    val effectiveOpenHours: String
        get() = openHours.ifBlank { timings.ifBlank { "09:30 AM - 07:30 PM" } }

    @get:Exclude
    val formattedFee: String
        get() = if (consultationFee <= 0) "Free" else "₹$consultationFee"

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

    @get:Exclude
    @get:DrawableRes
    val fallbackImageRes: Int
        get() = when (id) {
            "vet_1", "vet_7" -> R.drawable.img_doctor
            "vet_2", "vet_8" -> R.drawable.img_doctor1
            "vet_3", "vet_9" -> R.drawable.img_doctor2
            "vet_4", "vet_10" -> R.drawable.img_doctor3
            "vet_5" -> R.drawable.img_doctor4
            else -> R.drawable.img_doctor5
        }
}