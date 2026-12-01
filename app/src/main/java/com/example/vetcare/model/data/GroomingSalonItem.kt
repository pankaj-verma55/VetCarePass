package com.example.vetcare.model.data

data class GroomingSalonItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Full Grooming", // e.g., "Full Grooming", "Bath & Brush", "Nail Trim", "Home Service"
    val servicesSummary: String = "",       // e.g., "Bath, Haircut, Nail Trim & Ear Clean"
    val location: String = "",              // e.g., "Sector 14, Gurugram"
    val basePriceMedium: Int = 1199,        // Base price for Medium pet; scales by pet size
    val rating: String = "4.9",
    val distance: String = "1.3 km",
    val slotsAvailableToday: Boolean = true,
    val supportsHomeService: Boolean = true,
    val phone: String = "",
    val imageUrl: String = "",
    // Optional fields for Grooming Details screen
    val packagePricesMedium: Map<String, Int> = emptyMap(), // e.g., mapOf("Bath & Brush" to 899, "Full Grooming" to 1199, "Spa & Haircut" to 1499)
    val prepHighlights: List<String> = emptyList()
)