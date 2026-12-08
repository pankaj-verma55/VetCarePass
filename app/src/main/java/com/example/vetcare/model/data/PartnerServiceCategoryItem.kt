package com.example.vetcare.model.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class PartnerFieldType {
    TEXT,
    NUMBER,
    PHONE,        // Enforces max 10 digits + Number keyboard + "+91" prefix
    TIME_RANGE,   // Opens Material 3 TimePicker dialog for Open & Close times
    URL,          // Uri keyboard + https:// validation
    CHIP_SELECT,  // Tappable multi-select or single-select pills
    BOOLEAN
}

data class PartnerFormField(
    val key: String,
    val label: String,
    val placeholder: String = "",
    val type: PartnerFieldType = PartnerFieldType.TEXT,
    val options: List<String> = emptyList(), // Used for CHIP_SELECT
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
            PartnerFormField("experience", "Experience", "e.g., 5 yrs exp"),
            PartnerFormField("imageUrl", "Image Link", "Dr. Profile Image Link"),
            PartnerFormField("specialty", "Specialty", "e.g., General Vet, Surgery"),
            PartnerFormField("about", "About Doctor", "e.g., About Doctor"),
            PartnerFormField("clinicName", "Clinic / Hospital Name", "Enter clinic name"),
            PartnerFormField("consultationFee", "Consultation Fee (₹)", "Enter fee", PartnerFieldType.NUMBER),
            PartnerFormField("openDays", "Open Days", "e.g., Mon - Fri"),
            PartnerFormField("timings", "Timings", "e.g., 09:00 AM - 08:00 PM"),
//            PartnerFormField("Emergency Available", type = PartnerFieldType.BOOLEAN, required = false),
            PartnerFormField("phone", "Contact Phone", "Enter phone number", PartnerFieldType.NUMBER),
            PartnerFormField("address", "Clinic Address", "Enter sector, city"),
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

            // Dog Size Pricing
            PartnerFormField("groomsDogs", "Grooms Dogs", type = PartnerFieldType.BOOLEAN, required = false),
            PartnerFormField("priceDogSmall", "Small Dog ≤10kg (₹)", "e.g., 899", PartnerFieldType.NUMBER, required = false),
            PartnerFormField("priceDogMedium", "Medium Dog 10-25kg (₹)", "e.g., 1199", PartnerFieldType.NUMBER, required = false),
            PartnerFormField("priceDogLarge", "Large Dog 25-40kg (₹)", "e.g., 1499", PartnerFieldType.NUMBER, required = false),
            PartnerFormField("priceDogGiant", "Giant Dog 40kg+ (₹)", "e.g., 1799", PartnerFieldType.NUMBER, required = false),

            // Cat Size / Coat Pricing
            PartnerFormField("groomsCats", "Grooms Cats", type = PartnerFieldType.BOOLEAN, required = false),
            PartnerFormField("priceCatSmall", "Kitten / Small Cat (₹)", "e.g., 799", PartnerFieldType.NUMBER, required = false),
            PartnerFormField("priceCatMedium", "Short Hair / Medium Cat (₹)", "e.g., 1099", PartnerFieldType.NUMBER, required = false),
            PartnerFormField("priceCatLongHair", "Long Hair / Persian Cat (₹)", "e.g., 1399", PartnerFieldType.NUMBER, required = false),

            PartnerFormField("supportsHomeService", "Supports Home Service", type = PartnerFieldType.BOOLEAN, required = false),
            PartnerFormField("homeVisitCharge", "Home Visit Extra Charge (₹)", "e.g., 200", PartnerFieldType.NUMBER, required = false),
            PartnerFormField("phone", "Contact Phone", "Enter 10-digit number", PartnerFieldType.NUMBER),
            PartnerFormField("location", "Salon Location", "Enter area, city"),

//            PartnerFormField("basePriceMedium", "Base Price Medium Pet (₹)", "Enter starting price", PartnerFieldType.NUMBER),
//            PartnerFormField("supportsHomeService", "Supports Home Service", type = PartnerFieldType.BOOLEAN, required = false),
//            PartnerFormField("location", "Salon Location", "Enter area, city"),
//            PartnerFormField("phone", "Contact Phone", "Enter phone number", PartnerFieldType.NUMBER),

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
