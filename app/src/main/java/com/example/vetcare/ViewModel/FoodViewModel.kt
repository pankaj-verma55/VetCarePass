package com.example.vetcare.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.PetFoodItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PetFoodUiState(
    val isLoading: Boolean = true,
    val allItems: List<PetFoodItem> = emptyList(),
    val filteredItems: List<PetFoodItem> = emptyList(),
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

val dummyPetFoodItems = listOf(
    PetFoodItem(
        id = "food_1",
        name = "Pedigree Adult Dog Food",
        category = "Dog Food",
        subtitle = "Dry Food • Chicken & Vegetables",
        price = 650,
        weight = "3kg",
        rating = "4.6",
        inStock = true,
        imageUrl = "https://www.google.com/aclk?sa=L&ai=DChsSEwjdso2ijK-YAxXdpGYCHTLwNvgYACICCAEQARoCc20&co=1&ase=2&gclid=CjwKCAiAt6_YBhA7EiwAeGntHFE8fLO5fLUhtnn71d-ehTmAEeaewz6g4hL1sI9tBpIPVbzKNOtTyBoCDp8QAvD_BwE&cid=CAAS9QHkaNnw8igGgF5XxHKWjlM1XTErouGtvv_XG5w-j5hiTpcljLWMwiS5jJo3beUb6puYAN5u2_i1wFMLAgwGf7D_lQf1iQfXCEAm0IcKa9uShOw70jKMQvJuZnm6efBrsAYmDCE7rWwbPFgOSh_hoFxVZpIy2qLpx7mjoqcXwYRNth-VGNrJtII2t_kuhYkG3oza555NtntAWBXpT6dKN3zdY_Y8za8LoH3YXe9YyT_GhPID66fU4XWIy_DbE0Qrkbae-RcpYdemz7HFAkS2VsNInRJjPQNfgP_Y5384qQkxrWDHibd281hT0DfWADWDLUY0aAz5sA&cce=2&category=acrcp_v1_33&sig=AOD64_1fdWSLT8EWgrkSZ4F9wMswFVOsGg&ctype=5&q=&nis=4&ved=2ahUKEwjq8IiijK-YAxVnxzgGHY7PM7sQ5bgDKAB6BAgJEAs&adurl="
    ),
    PetFoodItem(
        id = "food_2",
        name = "Whiskas Adult Dry Cat Food (Mackerel)",
        category = "Cat Food",
        subtitle = "Cat Food • Ocean Fish & Seafood",
        price = 450,
        weight = "1.2kg",
        rating = "4.7",
        inStock = true,
        imageUrl = "https://encrypted-tbn1.gstatic.com/shopping?q=tbn:ANd9GcRO_mzwWYI4wB0x7RtJU8TDJJhtJSLE658n98V4LUBOjcfAW2fUNxweqAqeGEhoDDuOx1jVVYFTnTUSTeqau1x37dRDTJTopTyNlSyLZNacQMptrxcwVnN009QOe2FovxAw_SoHRmo&usqp=CAc"
    )
)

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
                    val displayList = items.ifEmpty { dummyPetFoodItems }
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allItems = displayList,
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
        val sourceList = _uiState.value.allItems.ifEmpty { dummyPetFoodItems }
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