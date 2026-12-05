package com.example.vetcare.model.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class PartnerFieldType { TEXT, NUMBER, BOOLEAN }

data class PartnerFormField(
    val key: String,
    val label: String,
    val placeholder: String = "",
    val type: PartnerFieldType = PartnerFieldType.TEXT,
    val required: Boolean = true
)

data class ServiceCategoryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val collectionTag: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val fields: List<PartnerFormField>
)

val vetCareServiceCategories = listOf(
    ServiceCategoryItem(
        id = "vet",
        title = "Veterinary Doctor & Clinic",
        subtitle = "List doctor profile, specialty, fee &...",
        collectionTag = "clinics",
        icon = Icons.Default.MedicalServices,
        iconTint = Color(0xFF0F766E),
        iconBg = Color(0xFFD9F2EC),
        fields = listOf(
            PartnerFormField("doctorName", "Doctor Name", "Enter doctor's full name"),
            PartnerFormField("clinicName", "Clinic / Hospital Name", "Enter clinic name"),
            PartnerFormField("specialty", "Specialty", "e.g., General Vet, Surgery"),
            PartnerFormField("experience", "Experience", "e.g., 5 yrs exp"),
            PartnerFormField("qualification", "Qualification", "e.g., BVSc & AH"),
            PartnerFormField("consultationFee", "Consultation Fee (₹)", "Enter fee", PartnerFieldType.NUMBER),
            PartnerFormField("address", "Clinic Address", "Enter sector, city"),
            PartnerFormField("timings", "Timings", "e.g., 09:00 AM - 08:00 PM"),
            PartnerFormField("phone", "Contact Phone", "Enter phone number", PartnerFieldType.NUMBER)
        )
    ),
    ServiceCategoryItem(
        id = "grooming",
        title = "Grooming Salon & Spa",
        subtitle = "List grooming packages, salon or...",
        collectionTag = "grooming_salons",
        icon = Icons.Outlined.ContentCut,
        iconTint = Color(0xFF1E3A5F),
        iconBg = Color(0xFFEFF6FF),
        fields = listOf(
            PartnerFormField("name", "Salon / Spa Name", "Enter salon name"),
            PartnerFormField("category", "Category", "e.g., Full Grooming, Bath & Brush"),
            PartnerFormField("servicesSummary", "Services Included", "e.g., Bath, Haircut, Nail Trim"),
            PartnerFormField("basePriceMedium", "Base Price Medium Pet (₹)", "Enter starting price", PartnerFieldType.NUMBER),
            PartnerFormField("supportsHomeService", "Supports Home Service", type = PartnerFieldType.BOOLEAN, required = false),
            PartnerFormField("location", "Salon Location", "Enter area, city"),
            PartnerFormField("phone", "Contact Phone", "Enter phone number", PartnerFieldType.NUMBER)
        )
    ),
    ServiceCategoryItem(
        id = "pharmacy",
        title = "Medical Shop / Pharmacy",
        subtitle = "List medicines, supplements &...",
        collectionTag = "pharmacy_items",
        icon = Icons.Default.LocalPharmacy,
        iconTint = Color(0xFF92400E),
        iconBg = Color(0xFFFEF3C7),
        fields = listOf(
            PartnerFormField("name", "Medicine / Item Name", "Enter medicine name"),
            PartnerFormField("shopName", "Pharmacy Name", "Enter medical shop name"),
            PartnerFormField("category", "Category", "e.g., Flea & Tick, Supplements"),
            PartnerFormField("subtitle", "Dosage / Pack Size", "e.g., 1 Tablet / 100ml"),
            PartnerFormField("price", "Price (₹)", "Enter price", PartnerFieldType.NUMBER),
            PartnerFormField("isRxRequired", "Rx Required (Prescription Needed)", type = PartnerFieldType.BOOLEAN, required = false),
            PartnerFormField("phone", "Pharmacy Phone", "Enter phone number", PartnerFieldType.NUMBER)
        )
    ),
    ServiceCategoryItem(
        id = "pet_food",
        title = "Pet Food & Products",
        subtitle = "List dog/cat food, treats & accessories...",
        collectionTag = "pet_food",
        icon = Icons.Default.Pets,
        iconTint = Color(0xFF047857),
        iconBg = Color(0xFFD1FAE5),
        fields = listOf(
            PartnerFormField("name", "Product Name", "Enter product name"),
            PartnerFormField("shopName", "Pet Store Name", "Enter shop name"),
            PartnerFormField("brand", "Brand", "Enter brand name"),
            PartnerFormField("category", "Category", "e.g., Dog Food, Cat Food, Treats"),
            PartnerFormField("weight", "Weight / Pack Size", "e.g., 1.2 kg, 3 kg"),
            PartnerFormField("price", "Price (₹)", "Enter price", PartnerFieldType.NUMBER),
            PartnerFormField("phone", "Store Phone", "Enter phone number", PartnerFieldType.NUMBER)
        )
    ),
    ServiceCategoryItem(
        id = "boarding",
        title = "Boarding & Pet Hotel",
        subtitle = "List hostel, daycare, AC kennels &...",
        collectionTag = "boarding_facilities",
        icon = Icons.Default.Home,
        iconTint = Color(0xFF0F766E),
        iconBg = Color(0xFFE0F2F1),
        fields = listOf(
            PartnerFormField("name", "Hostel / Hotel Name", "Enter boarding facility name"),
            PartnerFormField("category", "Category", "e.g., Dog Hostel, Cat Boarding, Daycare"),
            PartnerFormField("amenities", "Amenities", "e.g., AC Kennels, CCTV, Play Area"),
            PartnerFormField("pricePerNight", "Price Per Night (₹)", "Enter nightly rate", PartnerFieldType.NUMBER),
            PartnerFormField("location", "Location / Sector", "Enter sector, city"),
            PartnerFormField("phone", "Contact Phone", "Enter phone number", PartnerFieldType.NUMBER)
        )
    )
)
