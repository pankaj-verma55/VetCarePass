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
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allSalons = list,
                            filteredSalons = applyFilters(
                                list, current.searchQuery, current.selectedCategory
                            ),
                            errorMessage = null
                        )
                    }
                }.onFailure {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allSalons = current.allSalons,
                            filteredSalons = applyFilters(
                                current.allSalons, current.searchQuery, current.selectedCategory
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
                    category, ignoreCase = true
                ) || item.servicesSummary.contains(category, ignoreCase = true)
            }
            val matchesQuery = query.isBlank() || item.name.contains(
                query, ignoreCase = true
            ) || item.location.contains(query, ignoreCase = true) || item.servicesSummary.contains(
                query, ignoreCase = true
            )
            matchesCategory && matchesQuery
        }
    }

    fun selectSalonById(salonId: String) {
        val sourceList = _uiState.value.allSalons
        val salon = sourceList.find { it.id == salonId } ?: return
        val defaultPkg = if (salon.packagePricesMedium.containsKey("Full Grooming")) "Full Grooming"
        else salon.packagePricesMedium.keys.firstOrNull() ?: "Full Grooming"

        _uiState.update {
            it.copy(
                selectedSalon = salon, selectedPackage = defaultPkg, isPrepExpanded = true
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
                serviceMode = mode, petTypeAndSize = petSize, preferredSlot = slot
            )
        }
    }
}