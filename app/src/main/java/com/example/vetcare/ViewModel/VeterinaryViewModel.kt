package com.example.vetcare.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.FirestoreClinicItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VetDiscoveryUiState(
    val isLoading: Boolean = true,
    val allClinics: List<FirestoreClinicItem> = emptyList(),
    val filteredClinics: List<FirestoreClinicItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val errorMessage: String? = null
)

class VeterinaryViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(VetDiscoveryUiState())
    val uiState: StateFlow<VetDiscoveryUiState> = _uiState.asStateFlow()

    init {
        fetchClinics()
    }

    private fun fetchClinics() {
        viewModelScope.launch {
            repository.getVeterinaryClinics().collect { result ->
                result.onSuccess { clinics ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allClinics = clinics,
                            filteredClinics = applyFilters(clinics, current.searchQuery, current.selectedCategory),
                            errorMessage = null
                        )
                    }
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to load clinics")
                    }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredClinics = applyFilters(current.allClinics, query, current.selectedCategory)
            )
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredClinics = applyFilters(current.allClinics, current.searchQuery, category)
            )
        }
    }

    private fun applyFilters(list: List<FirestoreClinicItem>, query: String, category: String): List<FirestoreClinicItem> {
        return list.filter { clinic ->
            val matchesCategory = category == "All" ||
                    clinic.specialty.contains(category, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                    clinic.name.contains(query, ignoreCase = true) ||
                    clinic.address.contains(query, ignoreCase = true) ||
                    clinic.specialty.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }
}