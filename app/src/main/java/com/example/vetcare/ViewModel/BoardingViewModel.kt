package com.example.vetcare.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.BoardingFacilityItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val dummyBoardingFacilities = listOf(
    BoardingFacilityItem(
        id = "board_1",
        name = "Paws & Stay Pet Hostel",
        category = "Dog Hostel",
        amenities = "AC Kennels • 24/7 Vet on Call • CCTV",
        location = "Sector 14, Gurugram",
        pricePerNight = 899,
        rating = "4.9",
        distance = "1.5 km",
        isAvailable = true,
        phone = "+919876543210",
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTcVjw5ycWgrnIMrKZfurme9XBky5LcZTGrMeU2vXsMmg&s=10"
    ),
    BoardingFacilityItem(
        id = "board_2",
        name = "Cozy Tails Cat Boarding",
        category = "Cat Boarding",
        amenities = "CCTV • Indoor Play • Individual Cabin",
        location = "Sector 14, Gurugram",
        pricePerNight = 1200,
        rating = "4.8",
        distance = "1.5 km",
        isAvailable = true,
        phone = "+919876543211",
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcSgJUSXk1Zdn61rIqfEgKtk0FFG1F-1YjwljRBVmYIfhA&s=10"
    ),
    BoardingFacilityItem(
        id = "board_3",
        name = "Happy Bark Daycare & Stay",
        category = "Daycare",
        amenities = "Huge Play Area • Behaviorist On-Site",
        location = "Sector 15, Gurugram",
        pricePerNight = 750,
        rating = "4.7",
        distance = "2.3 km",
        isAvailable = true,
        phone = "+919876543212",
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQ02h77bRlLvzIIOCVeUgLEJ7HWtplpp3fDaGj6txgcJA&s=10"
    )
)

data class BoardingUiState(
    val isLoading: Boolean = true,
    val allFacilities: List<BoardingFacilityItem> = emptyList(),
    val filteredFacilities: List<BoardingFacilityItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val checkInDate: String = "Dec 2",
    val checkOutDate: String = "Dec 5",
    val petSummary: String = "Dog • 1 Pet",
    val nightsCount: Int = 3,
    val errorMessage: String? = null,
    // Reused Boarding Details state
    val selectedFacility: BoardingFacilityItem? = null,
    val selectedStayType: String = "AC Suite",
    val isRulesExpanded: Boolean = true
) {
    val currentNightlyRate: Int
        get() {
            val facility = selectedFacility ?: return 0
            return facility.stayTypePrices[selectedStayType] ?: facility.pricePerNight
        }

    val totalStayPrice: Int
        get() = currentNightlyRate * nightsCount.coerceAtLeast(1)
}

class BoardingViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BoardingUiState())
    val uiState: StateFlow<BoardingUiState> = _uiState.asStateFlow()

    init {
        fetchFacilities()
    }

    private fun fetchFacilities() {
        viewModelScope.launch {
            repository.getBoardingFacilities().collect { result ->
                result.onSuccess { list ->
                    val displayList = list.ifEmpty { dummyBoardingFacilities }
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allFacilities = displayList,
                            filteredFacilities = applyFilters(displayList, current.searchQuery, current.selectedCategory),
                            errorMessage = null
                        )
                    }
                }.onFailure {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allFacilities = dummyBoardingFacilities,
                            filteredFacilities = applyFilters(dummyBoardingFacilities, current.searchQuery, current.selectedCategory),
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
                filteredFacilities = applyFilters(current.allFacilities, query, current.selectedCategory)
            )
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredFacilities = applyFilters(current.allFacilities, current.searchQuery, category)
            )
        }
    }

    fun updateStayDetails(checkIn: String, checkOut: String, petSummary: String) {
        _uiState.update {
            it.copy(checkInDate = checkIn, checkOutDate = checkOut, petSummary = petSummary)
        }
    }

    private fun applyFilters(list: List<BoardingFacilityItem>, query: String, category: String): List<BoardingFacilityItem> {
        return list.filter { item ->
            val matchesCategory = category == "All" ||
                    item.category.equals(category, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                    item.name.contains(query, ignoreCase = true) ||
                    item.location.contains(query, ignoreCase = true) ||
                    item.amenities.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    fun selectFacilityById(facilityId: String) {
        val sourceList = _uiState.value.allFacilities.ifEmpty { dummyBoardingFacilities }
        val facility = sourceList.find { it.id == facilityId } ?: return
        val defaultStayType = if (facility.stayTypePrices.containsKey("AC Suite")) "AC Suite"
        else facility.stayTypePrices.keys.firstOrNull() ?: "Standard Kennel"

        _uiState.update {
            it.copy(
                selectedFacility = facility,
                selectedStayType = defaultStayType,
                isRulesExpanded = true
            )
        }
    }

    fun onStayTypeSelect(stayType: String) {
        _uiState.update { it.copy(selectedStayType = stayType) }
    }

    fun onToggleHouseRules() {
        _uiState.update { it.copy(isRulesExpanded = !it.isRulesExpanded) }
    }

    fun updateStayDetails(checkIn: String, checkOut: String, petSummary: String, nights: Int = 3) {
        _uiState.update {
            it.copy(
                checkInDate = checkIn,
                checkOutDate = checkOut,
                petSummary = petSummary,
                nightsCount = nights.coerceAtLeast(1)
            )
        }
    }
}