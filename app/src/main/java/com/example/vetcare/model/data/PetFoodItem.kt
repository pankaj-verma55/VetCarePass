package com.example.vetcare.model.data

data class PetFoodItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Dog Food", // e.g., "Dog Food", "Cat Food", "Treats", "Puppy", "Kitten"
    val subtitle: String = "",           // e.g., "Dry Food • Chicken & Vegetables"
    val price: Int = 0,                  // e.g., 650
    val weight: String = "",             // e.g., "3kg"
    val rating: String = "4.6",
    val inStock: Boolean = true,
    val imageUrl: String = "",
    // Optional fields for Product Details screen
    val packPrices: Map<String, Int> = emptyMap(), // e.g., mapOf("1.2 kg" to 280, "3 kg" to 650, "10 kg" to 1950)
    val highlights: List<String> = emptyList()
)
