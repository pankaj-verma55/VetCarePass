package com.example.vetcare.ViewModel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.PetFoodItem
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PetFoodUiState(
    val isLoading: Boolean = true,
    val allItems: List<PetFoodItem> = emptyList(),
    val filteredItems: List<PetFoodItem> = emptyList(),
    val successMessage: String? = null, // <-- Added success field
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val cartQuantities: Map<String, Int> = emptyMap(), // itemId -> count
    val errorMessage: String? = null,
    // Reused Product Details state
    val selectedProduct: PetFoodItem? = null,
    val selectedPackSize: String = "",
    val detailQuantity: Int = 1,
    val isDescriptionExpanded: Boolean = true
) {
    val totalCartItems: Int get() = cartQuantities.values.sum()
    val currentDetailUnitPrice: Int
        get() {
            val item = selectedProduct ?: return 0
            return item.packPrices[selectedPackSize] ?: item.price
        }

    val currentDetailTotalPrice: Int
        get() = currentDetailUnitPrice * detailQuantity
}


class PetFoodViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PetFoodUiState())
    val uiState: StateFlow<PetFoodUiState> = _uiState.asStateFlow()

    init {
        fetchFoodItems()
    }

    private fun fetchFoodItems() {
        viewModelScope.launch {
            repository.getPetFoodItems().collect { result ->
                result.onSuccess { items ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allItems = items,
                            filteredItems = applyFilters(items, current.searchQuery, current.selectedCategory),
                            errorMessage = null
                        )
                    }
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to load products")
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

    private fun applyFilters(list: List<PetFoodItem>, query: String, category: String): List<PetFoodItem> {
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

    fun selectProductById(foodId: String) {
        val sourceList = _uiState.value.allItems.ifEmpty { _uiState.value.filteredItems }
        val item = sourceList.find { it.id == foodId } ?: return
        val defaultSize = item.weight.ifBlank {
            item.packPrices.keys.firstOrNull() ?: "3 kg"
        }
        _uiState.update {
            it.copy(
                selectedProduct = item,
                selectedPackSize = defaultSize,
                detailQuantity = 1,
                isDescriptionExpanded = true
            )
        }
    }

    fun onDetailPackSizeSelect(size: String) {
        _uiState.update { it.copy(selectedPackSize = size) }
    }

    fun onDetailIncrementQty() {
        _uiState.update { it.copy(detailQuantity = it.detailQuantity + 1) }
    }

    fun onDetailDecrementQty() {
        _uiState.update {
            if (it.detailQuantity > 1) it.copy(detailQuantity = it.detailQuantity - 1) else it
        }
    }

    fun onToggleDetailDescription() {
        _uiState.update { it.copy(isDescriptionExpanded = !it.isDescriptionExpanded) }
    }

    fun addDetailItemToCart() {
        val current = _uiState.value
        val item = current.selectedProduct ?: return
        val updated = current.cartQuantities.toMutableMap()
        updated[item.id] = (updated[item.id] ?: 0) + current.detailQuantity
        _uiState.update { it.copy(cartQuantities = updated) }
    }
}