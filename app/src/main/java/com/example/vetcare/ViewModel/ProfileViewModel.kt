package com.example.vetcare.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.PartnerFieldType
import com.example.vetcare.model.data.ServiceCategoryItem
import com.example.vetcare.model.data.vetCareServiceCategories
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PartnerScreenStep { CATEGORY_LIST, DETAIL_FORM, SUBMITTED }

data class PartnerListingUiState(
    val categories: List<ServiceCategoryItem> = vetCareServiceCategories,
    val step: PartnerScreenStep = PartnerScreenStep.CATEGORY_LIST,
    val selectedCategory: ServiceCategoryItem? = null,
    val textValues: Map<String, String> = emptyMap(),
    val boolValues: Map<String, Boolean> = emptyMap(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
) {
    //    val isFormValid: Boolean
//        get() {
//            val category = selectedCategory ?: return false
//            return category.fields.all { field ->
//                !field.required || field.type == PartnerFieldType.BOOLEAN || !textValues[field.key].isNullOrBlank()
//            }
//        }
    val isFormValid: Boolean
        get() {
            val category = selectedCategory ?: return false
            return category.fields.all { field ->
                val raw = textValues[field.key].orEmpty().trim()
                when {
                    field.type == PartnerFieldType.BOOLEAN -> true
                    !field.required && raw.isBlank() -> true
                    field.type == PartnerFieldType.PHONE -> raw.length == 10
                    field.type == PartnerFieldType.URL -> raw.startsWith("http://") || raw.startsWith(
                        "https://"
                    )

                    else -> raw.isNotBlank()
                }
            }
        }
}

class ProfileViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PartnerListingUiState())
    val uiState: StateFlow<PartnerListingUiState> = _uiState.asStateFlow()

    fun onCategoryClick(category: ServiceCategoryItem) {
        val initialText = mutableMapOf<String, String>()
        val initialBool = mutableMapOf<String, Boolean>()
        category.fields.forEach { field ->
            if (field.type == PartnerFieldType.BOOLEAN) {
                initialBool[field.key] = false
            } else {
                initialText[field.key] = ""
            }
        }
        _uiState.update {
            it.copy(
                step = PartnerScreenStep.DETAIL_FORM,
                selectedCategory = category,
                textValues = initialText,
                boolValues = initialBool,
                errorMessage = null
            )
        }
    }

    fun onBackToCategories() {
        _uiState.update {
            it.copy(
                step = PartnerScreenStep.CATEGORY_LIST, selectedCategory = null, errorMessage = null
            )
        }
    }

    fun onTextChange(key: String, value: String) {
        _uiState.update { current ->
            current.copy(textValues = current.textValues + (key to value))
        }
    }

    fun onBooleanChange(key: String, value: Boolean) {
        _uiState.update { current ->
            current.copy(boolValues = current.boolValues + (key to value))
        }
    }

    fun submitListing() {
        val current = _uiState.value
        val category = current.selectedCategory ?: return
        if (!current.isFormValid || current.isSubmitting) return

        val payload = mutableMapOf<String, Any>()
        category.fields.forEach { field ->
            when (field.type) {
                PartnerFieldType.BOOLEAN -> payload[field.key] =
                    current.boolValues[field.key] ?: false

                PartnerFieldType.NUMBER -> {
                    val raw = current.textValues[field.key].orEmpty().trim()
                    payload[field.key] = raw.toLongOrNull() ?: raw
                }

                PartnerFieldType.TEXT -> payload[field.key] =
                    current.textValues[field.key].orEmpty().trim()

                else -> {}
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            repository.submitPartnerListing(category.collectionTag, payload).onSuccess {
                _uiState.update {
                    it.copy(isSubmitting = false, step = PartnerScreenStep.SUBMITTED)
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Failed to submit listing"
                    )
                }
            }
        }
    }

    fun onTextChange(key: String, value: String, type: PartnerFieldType = PartnerFieldType.TEXT) {
        val sanitized = when (type) {
            PartnerFieldType.PHONE -> value.filter { it.isDigit() }
                .take(10) // Hard cap at 10 digits
            PartnerFieldType.NUMBER -> value.filter { it.isDigit() }
            else -> value
        }
        _uiState.update { current ->
            current.copy(textValues = current.textValues + (key to sanitized))
        }
    }
}