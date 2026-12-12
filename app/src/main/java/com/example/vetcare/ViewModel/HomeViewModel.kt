package com.example.vetcare.ViewModel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.FirebaseRepository.VetRepository
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.ServiceCategory
import com.example.vetcare.data.VetDoctor
import com.example.vetcare.utils.LocationHelper
import com.example.vetcare.utils.UserGeoLocation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val userName: String = "Pankaj",
    val selectedLocation: String = "",
    val userLocation: UserGeoLocation? = null,
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
    val selectedTab: Int = 0,
    val services: List<ServiceCategory> = emptyList(),
    val vets: List<VetDoctor> = emptyList(),
    val firestoreClinics: List<FirestoreClinicItem> = emptyList(),
    val isSavingClinic: Boolean = false,
    val statusMessage: String? = null,
    val isLoading: Boolean = true
) {
    val activeCityName: String
        get() = selectedLocation.substringBefore(",").trim().takeIf { it.isNotBlank() }
            ?: userLocation?.city?.takeIf { it.isNotBlank() }
            ?: ""
}

class HomeViewModel(
    private val repository: VetRepository = VetRepository(),
    private val firestoreRepository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadDashboardData()
        observeFirestoreClinics()
    }
    fun detectCurrentCity(context: Context) {
        if (!LocationHelper.hasLocationPermission(context)) {
            _uiState.update { it.copy(locationStatus = LocationStatus.PERMISSION_DENIED) }
            return
        }
        if (!LocationHelper.isGpsEnabled(context)) {
            _uiState.update { it.copy(locationStatus = LocationStatus.GPS_DISABLED) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(locationStatus = LocationStatus.DETECTING) }
            val geo = LocationHelper.fetchCurrentLocation(context)
            if (geo != null) {
                _uiState.update { current ->
                    current.copy(
                        userLocation = geo,
                        selectedLocation = current.selectedLocation.ifBlank {
                            geo.displayLabel.ifBlank { geo.city }
                        },
                        locationStatus = LocationStatus.GRANTED
                    )
                }
            } else {
                _uiState.update { it.copy(locationStatus = LocationStatus.GPS_DISABLED) }
            }
        }
    }



    private fun loadDashboardData() {
        _uiState.update {
            it.copy(
                services = repository.getServices(),
//                vets = repository.getVets(),
                isLoading = false
            )
        }
    }

    private fun observeFirestoreClinics() {
        viewModelScope.launch {
            firestoreRepository.observeClinics().collect { clinics ->
                _uiState.update { it.copy(firestoreClinics = clinics) }
            }
        }
    }

    fun saveClinicToFirestore(clinic: FirestoreClinicItem) {
        _uiState.update { it.copy(isSavingClinic = true, statusMessage = null) }

        firestoreRepository.saveClinic(
            clinic = clinic,
            onSuccess = {
                _uiState.update {
                    it.copy(
                        isSavingClinic = false,
                        statusMessage = "Clinic saved to Firestore"
                    )
                }
            },
            onError = { error ->
                _uiState.update {
                    it.copy(
                        isSavingClinic = false,
                        statusMessage = error
                    )
                }
            }
        )
    }

//    fun getVetById(vetId: String): VetDoctor {
//        return firestoreRepository.getVetById(vetId) ?: _uiState.value.vets.first()
//    }

    // Goes inside HomeViewModel (updates the bottom navigation tab in _uiState)
    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    // Goes inside HomeViewModel (finds a clinic from the loaded _uiState list)
//    fun getClinicById(clinicId: String): FirestoreClinicItem? {
//        return _uiState.value.firestoreClinics.find { it.id == clinicId }
//    }
    fun getClinicById(clinicId: String): FirestoreClinicItem? {
        val cleanId = clinicId.trim()
        return _uiState.value.firestoreClinics.find {
            it.id == cleanId || it.placeId == cleanId
        }
    }
    fun updateLocation(newLocation: String) {
        if (newLocation.isNotBlank()) {
            _uiState.update { it.copy(selectedLocation = newLocation.trim()) }
            // Optional: re-fetch or filter clinics based on newLocation
        }
    }
}