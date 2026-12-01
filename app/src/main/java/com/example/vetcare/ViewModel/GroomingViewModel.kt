package com.example.vetcare.ViewModel

import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.GroomingSalonItem
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val dummyGroomingSalons = listOf(
    GroomingSalonItem(
        id = "groom_1",
        name = "Pampered Paws Pet Spa",
        category = "Full Grooming",
        servicesSummary = "Bath, Haircut, Nail Trim & Ear Clean",
        location = "Sector 14, Gurugram",
        basePriceMedium = 1199,
        rating = "4.9",
        distance = "1.3 km",
        slotsAvailableToday = true,
        supportsHomeService = true,
        phone = "+919876543220",
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRhIjXtsu04S04k1o8gS5rKhfQplny-g5pr68rgYURA7A&s=10"
    ), GroomingSalonItem(
        id = "groom_2",
        name = "Fluffy Tails Mobile Grooming",
        category = "Home Service",
        servicesSummary = "Full Grooming • Home Service Available",
        location = "Sector 14, Gurugram",
        basePriceMedium = 1499,
        rating = "4.8",
        distance = "1.5 km",
        slotsAvailableToday = true,
        supportsHomeService = true,
        phone = "+919876543221",
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTVApUoG-ZPjEdOe4TFZgkbtRSb8ozOp-pXfU6tHPDimg&s=10"
    ), GroomingSalonItem(
        id = "groom_3",
        name = "Royal Fur Salon & Spa",
        category = "Bath & Brush",
        servicesSummary = "Bath & Brush • Blow Dry • Nail Trim",
        location = "Sector 15, Gurugram",
        basePriceMedium = 899,
        rating = "4.7",
        distance = "2.4 km",
        slotsAvailableToday = true,
        supportsHomeService = false,
        phone = "+919876543222",
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcSyPerLRPebHomuhQQ3ViZ36GXBoW2Rh8CGEQkCh4Ux1A&s=10"
    )
)

data class GroomingUiState(
    val isLoading: Boolean = true,
    val allSalons: List<GroomingSalonItem> = emptyList(),
    val filteredSalons: List<GroomingSalonItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val preferredSlot: String = "Dec 3, 11:00 AM",
    val serviceMode: String = "Home Grooming", // "Home Grooming" or "Salon Visit"
    val petTypeAndSize: String = "Dog (Medium)", // "Dog (Small)", "Dog (Medium)", "Dog (Large)", "Cat"
    val errorMessage: String? = null,
    // Reused Grooming Details state
    val selectedSalon: GroomingSalonItem? = null,
    val selectedPackage: String = "Full Grooming",
    val isPrepExpanded: Boolean = true
) {
    fun adjustedPrice(baseMediumPrice: Int): Int {
        return when {
            petTypeAndSize.contains("Small") || petTypeAndSize.contains("Cat") -> (baseMediumPrice * 0.85).toInt()
            petTypeAndSize.contains("Large") -> (baseMediumPrice * 1.25).toInt()
            petTypeAndSize.contains("Giant") -> (baseMediumPrice * 1.45).toInt()
            else -> baseMediumPrice
        }
    }

    val currentDetailSessionPrice: Int
        get() {
            val salon = selectedSalon ?: return 0
            val packageBasePrice =
                salon.packagePricesMedium[selectedPackage] ?: salon.basePriceMedium
            return adjustedPrice(packageBasePrice)
        }
}

class GroomingViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(GroomingUiState())
    val uiState: StateFlow<GroomingUiState> = _uiState.asStateFlow()

    init {
        fetchSalons()
    }

    private fun fetchSalons() {
        viewModelScope.launch {
            repository.getGroomingSalons().collect { result ->
                result.onSuccess { list ->
                    val displayList = list.ifEmpty { dummyGroomingSalons }
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allSalons = displayList,
                            filteredSalons = applyFilters(
                                displayList, current.searchQuery, current.selectedCategory
                            ),
                            errorMessage = null
                        )
                    }
                }.onFailure {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allSalons = dummyGroomingSalons,
                            filteredSalons = applyFilters(
                                dummyGroomingSalons, current.searchQuery, current.selectedCategory
                            ),
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredSalons = applyFilters(current.allSalons, query, current.selectedCategory)
            )
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredSalons = applyFilters(current.allSalons, current.searchQuery, category)
            )
        }
    }

    fun updateServicePreferences(mode: String, petSize: String) {
        _uiState.update {
            it.copy(serviceMode = mode, petTypeAndSize = petSize)
        }
    }

    private fun applyFilters(
        list: List<GroomingSalonItem>, query: String, category: String
    ): List<GroomingSalonItem> {
        return list.filter { item ->
            val matchesCategory = when (category) {
                "All" -> true
                "Home Service" -> item.supportsHomeService || item.category.equals(
                    "Home Service", ignoreCase = true
                )

                else -> item.category.equals(
                    category,
                    ignoreCase = true
                ) || item.servicesSummary.contains(category, ignoreCase = true)
            }
            val matchesQuery = query.isBlank() || item.name.contains(
                query,
                ignoreCase = true
            ) || item.location.contains(query, ignoreCase = true) || item.servicesSummary.contains(
                query,
                ignoreCase = true
            )
            matchesCategory && matchesQuery
        }
    }
    fun selectSalonById(salonId: String) {
        val sourceList = _uiState.value.allSalons.ifEmpty { dummyGroomingSalons }
        val salon = sourceList.find { it.id == salonId } ?: return
        val defaultPkg = if (salon.packagePricesMedium.containsKey("Full Grooming")) "Full Grooming"
        else salon.packagePricesMedium.keys.firstOrNull() ?: "Full Grooming"

        _uiState.update {
            it.copy(
                selectedSalon = salon,
                selectedPackage = defaultPkg,
                isPrepExpanded = true
            )
        }
    }

    fun onDetailPackageSelect(packageName: String) {
        _uiState.update { it.copy(selectedPackage = packageName) }
    }

    fun onTogglePrepSection() {
        _uiState.update { it.copy(isPrepExpanded = !it.isPrepExpanded) }
    }

    fun updateBookingPreferences(mode: String, petSize: String, slot: String) {
        _uiState.update {
            it.copy(
                serviceMode = mode,
                petTypeAndSize = petSize,
                preferredSlot = slot
            )
        }
    }
}