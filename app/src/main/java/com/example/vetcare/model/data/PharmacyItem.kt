package com.example.vetcare.model.data

data class PharmacyItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Flea & Tick", // e.g., "Flea & Tick", "Deworming", "Supplements", "Skin & Coat", "First Aid"
    val subtitle: String = "",              // e.g., "Tick & Flea • 1 Tablet (10–20 kg)"
    val price: Int = 0,                     // e.g., 1450
    val packSize: String = "",              // e.g., "1 Chew", "1 Unit"
    val rating: String = "4.8",
    val inStock: Boolean = true,
    val isRxRequired: Boolean = false,      // true -> "Rx Required", false -> "OTC"
    val imageUrl: String = "",
    // Optional fields for Medicine Details screen
    val weightRangePrices: Map<String, Int> = emptyMap(), // e.g., mapOf("4.5–10 kg" to 1250, "10–20 kg" to 1450, "20–40 kg" to 1750)
    val safetyHighlights: List<String> = emptyList()
)
