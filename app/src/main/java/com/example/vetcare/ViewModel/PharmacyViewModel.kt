package com.example.vetcare.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.PharmacyItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val dummyPharmacyItems = listOf(
    PharmacyItem(
        id = "med_1",
        name = "Bravecto Chewable Tablet",
        category = "Flea & Tick",
        subtitle = "Tick & Flea • 1 Tablet (10–20 kg)",
        price = 1450,
        packSize = "1 Chew",
        rating = "4.8",
        inStock = true,
        isRxRequired = true,
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcShg_1SJ-LDBHpdvINrHJHLAwng4OrG-X8slemPFsogog&s=10"
    ),
    PharmacyItem(
        id = "med_2",
        name = "Himalaya Digyton Drops",
        category = "Supplements",
        subtitle = "Digestive Care • 100ml",
        price = 180,
        packSize = "1 Unit",
        rating = "4.7",
        inStock = true,
        isRxRequired = false,
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTD6Peq6wdRC4tJfTCfWGvwVddxbDaNSgU-xDkinh9nGA&s=10"
    ),
    PharmacyItem(
        id = "med_3",
        name = "Shed No More Syrup",
        category = "Skin & Coat",
        subtitle = "Skin & Coat • 200ml",
        price = 380,
        packSize = "1 Unit",
        rating = "4.5",
        inStock = false,
        isRxRequired = false,
        imageUrl = "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQl4MpdLpYmNCSnKIzKpHjMDzYq_hfTL17tu3TuuCZofQ&s=10"
    )
)

data class PharmacyUiState(
    val isLoading: Boolean = true,
    val allItems: List<PharmacyItem> = emptyList(),
    val filteredItems: List<PharmacyItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val cartQuantities: Map<String, Int> = emptyMap(),
    val prescriptionUri: String? = null,
    val errorMessage: String? = null,
    // Reused Medicine Details state
    val selectedMedicine: PharmacyItem? = null,
    val selectedWeightRange: String = "",
    val detailQuantity: Int = 1,
    val isDosageExpanded: Boolean = true
) {
    val totalCartItems: Int get() = cartQuantities.values.sum()

    val currentDetailUnitPrice: Int
        get() {
            val item = selectedMedicine ?: return 0
            return item.weightRangePrices[selectedWeightRange] ?: item.price
        }

    val currentDetailTotalPrice: Int
        get() = currentDetailUnitPrice * detailQuantity
}

class PharmacyViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PharmacyUiState())
    val uiState: StateFlow<PharmacyUiState> = _uiState.asStateFlow()

    init {
        fetchPharmacyItems()
    }

    private fun fetchPharmacyItems() {
        viewModelScope.launch {
            repository.getPharmacyItems().collect { result ->
                result.onSuccess { items ->
                    val displayList = items.ifEmpty { dummyPharmacyItems }
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allItems = displayList,
                            filteredItems = applyFilters(displayList, current.searchQuery, current.selectedCategory),
                            errorMessage = null
                        )
                    }
                }.onFailure {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allItems = dummyPharmacyItems,
                            filteredItems = applyFilters(dummyPharmacyItems, current.searchQuery, current.selectedCategory),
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
                filteredItems = applyFilters(current.allItems, query, current.selectedCategory)
            )
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredItems = applyFilters(current.allItems, current.searchQuery, category)
            )
        }
    }

    fun addToCart(itemId: String) {
        _uiState.update { current ->
            val updated = current.cartQuantities.toMutableMap()
            updated[itemId] = (updated[itemId] ?: 0) + 1
            current.copy(cartQuantities = updated)
        }
    }

    fun onPrescriptionUploaded(uri: String) {
        _uiState.update { it.copy(prescriptionUri = uri) }
    }

    private fun applyFilters(list: List<PharmacyItem>, query: String, category: String): List<PharmacyItem> {
        return list.filter { item ->
            val matchesCategory = category == "All" ||
                    item.category.equals(category, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                    item.name.contains(query, ignoreCase = true) ||
                    item.subtitle.contains(query, ignoreCase = true) ||
                    item.category.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }
    fun selectMedicineById(medicineId: String) {
        val sourceList = _uiState.value.allItems.ifEmpty { dummyPharmacyItems }
        val item = sourceList.find { it.id == medicineId } ?: return
        val defaultWeight = if (item.weightRangePrices.containsKey("10–20 kg")) "10–20 kg"
        else item.weightRangePrices.keys.firstOrNull() ?: item.packSize.ifBlank { "Standard" }

        _uiState.update {
            it.copy(
                selectedMedicine = item,
                selectedWeightRange = defaultWeight,
                detailQuantity = 1,
                isDosageExpanded = true
            )
        }
    }

    fun onDetailWeightSelect(weightRange: String) {
        _uiState.update { it.copy(selectedWeightRange = weightRange) }
    }

    fun onDetailIncrementQty() {
        _uiState.update { it.copy(detailQuantity = it.detailQuantity + 1) }
    }

    fun onDetailDecrementQty() {
        _uiState.update {
            if (it.detailQuantity > 1) it.copy(detailQuantity = it.detailQuantity - 1) else it
        }
    }

    fun onToggleDosageSection() {
        _uiState.update { it.copy(isDosageExpanded = !it.isDosageExpanded) }
    }

    fun addDetailMedicineToCart() {
        val current = _uiState.value
        val item = current.selectedMedicine ?: return
        val updated = current.cartQuantities.toMutableMap()
        updated[item.id] = (updated[item.id] ?: 0) + current.detailQuantity
        _uiState.update { it.copy(cartQuantities = updated) }
    }
}