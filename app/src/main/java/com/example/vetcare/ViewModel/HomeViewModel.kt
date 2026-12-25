package com.example.vetcare.ViewModel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.data.BoardingFacilityItem
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.NearbyServiceItem
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.PharmacyItem
import com.example.vetcare.data.ServiceCategory
import com.example.vetcare.data.ServiceType
import com.example.vetcare.data.VetDoctor
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.FirebaseRepository.VetRepository
import com.example.vetcare.utils.DistanceUtils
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
    // [ADDED] Unified 20 KM list across all 5 modules
    val nearbyAllWithin20Km: List<NearbyServiceItem> = emptyList(),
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

    private val maxRadiusKm = 40.0

    // Raw caches for all 5 modules
    private var rawClinics: List<FirestoreClinicItem> = emptyList()
    private var rawFoodShops: List<PetFoodItem> = emptyList()
    private var rawPharmacies: List<PharmacyItem> = emptyList()
    private var rawBoarding: List<BoardingFacilityItem> = emptyList()
    private var rawGrooming: List<GroomingSalonItem> = emptyList()

    init {
        loadDashboardData()
        observeAllFiveModules()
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
                recomputeNearbyWithin20Km()
            } else {
                _uiState.update { it.copy(locationStatus = LocationStatus.GPS_DISABLED) }
            }
        }
    }

    private fun loadDashboardData() {
        _uiState.update {
            it.copy(
                services = repository.getServices(),
                isLoading = false
            )
        }
    }

    private fun observeAllFiveModules() {
        // 1. Clinics
        viewModelScope.launch {
            firestoreRepository.observeClinics().collect { clinics ->
                rawClinics = clinics
                _uiState.update { it.copy(firestoreClinics = clinics) }
                recomputeNearbyWithin20Km()
            }
        }
        // 2. Pet Food
        viewModelScope.launch {
            firestoreRepository.getPetFoodShops().collect { result ->
                result.onSuccess { list ->
                    rawFoodShops = list.filter { it.isActive }
                    recomputeNearbyWithin20Km()
                }
            }
        }
        // 3. Pharmacy
        viewModelScope.launch {
            firestoreRepository.getPharmacyShops1().collect { result ->
                result.onSuccess { list ->
                    rawPharmacies = list.filter { it.isActive }
                    recomputeNearbyWithin20Km()
                }
            }
        }
        // 4. Boarding
        viewModelScope.launch {
            firestoreRepository.getBoardingFacilities().collect { result ->
                result.onSuccess { list ->
                    rawBoarding = list.filter { it.isActive }
                    recomputeNearbyWithin20Km()
                }
            }
        }
        // 5. Grooming
        viewModelScope.launch {
            firestoreRepository.getGroomingSalons().collect { result ->
                result.onSuccess { list ->
                    rawGrooming = list.filter { it.isActive }
                    recomputeNearbyWithin20Km()
                }
            }
        }
    }

    private fun recomputeNearbyWithin20Km() {
        val userLoc = _uiState.value.userLocation ?: return
        val uLat = userLoc.latitude
        val uLng = userLoc.longitude
        if (uLat == 0.0 && uLng == 0.0) return

        val combined = mutableListOf<NearbyServiceItem>()

        // 1. Map Clinics
        rawClinics.forEach { c ->
            val km = DistanceUtils.calculateDistanceKm(uLat, uLng, c.latitude, c.longitude)
            if (km != null && km <= maxRadiusKm) {
                combined += NearbyServiceItem(
                    id = c.placeId.ifBlank { c.id },
                    type = ServiceType.CLINIC,
                    title = c.displayClinicName,
                    subtitle = c.specialty.ifBlank { "Veterinary Clinic" },
                    address = c.address,
                    phone = c.phone,
                    rating = c.rating.ifBlank { "0.0" },
                    imageUrl = c.primaryImageUrl,
                    latitude = c.latitude,
                    longitude = c.longitude,
                    distanceKm = km,
                    formattedDistance = DistanceUtils.formatDistanceKm(km),
                    isVerified = c.isVerified,
                    isOpen = c.isOpen
                )
            }
        }

        // 2. Map Pet Food
        rawFoodShops.forEach { f ->
            val km = DistanceUtils.calculateDistanceKm(uLat, uLng, f.latitude, f.longitude)
            if (km != null && km <= maxRadiusKm) {
                combined += NearbyServiceItem(
                    id = f.placeId.ifBlank { f.id },
                    type = ServiceType.FOOD,
                    title = f.name,
                    subtitle = f.availabilitySummary.ifBlank { "Pet Food Store" },
                    address = f.address,
                    phone = f.phone,
                    rating = f.rating.toString(),
                    imageUrl = f.primaryImageUrl,
                    latitude = f.latitude,
                    longitude = f.longitude,
                    distanceKm = km,
                    formattedDistance = DistanceUtils.formatDistanceKm(km),
                    isVerified = f.isVerified,
                    isOpen = f.isOpen
                )
            }
        }

        // 3. Map Pharmacy
        rawPharmacies.forEach { p ->
            val km = DistanceUtils.calculateDistanceKm(uLat, uLng, p.latitude, p.longitude)
            if (km != null && km <= maxRadiusKm) {
                combined += NearbyServiceItem(
                    id = p.placeId.ifBlank { p.id },
                    type = ServiceType.PHARMA,
                    title = p.displayShopName,
                    subtitle = p.availabilitySummary.ifBlank { "Pet Pharmacy" },
                    address = p.displayAddress,
                    phone = p.phone,
                    rating = p.rating ?: "0.0",
                    imageUrl = p.primaryImageUrl,
                    latitude = p.latitude,
                    longitude = p.longitude,
                    distanceKm = km,
                    formattedDistance = DistanceUtils.formatDistanceKm(km),
                    isVerified = p.isVerified,
                    isOpen = p.isOpen
                )
            }
        }

        // 4. Map Boarding
        rawBoarding.forEach { b ->
            val km = DistanceUtils.calculateDistanceKm(uLat, uLng, b.latitude, b.longitude)
            if (km != null && km <= maxRadiusKm) {
                combined += NearbyServiceItem(
                    id = b.placeId.ifBlank { b.id },
                    type = ServiceType.BOARDING,
                    title = b.displayHotelName,
                    subtitle = b.displayServices.ifBlank { "Pet Boarding" },
                    address = b.displayAddress,
                    phone = b.phone,
                    rating = b.rating.ifBlank { "0.0" },
                    imageUrl = b.primaryImageUrl,
                    latitude = b.latitude,
                    longitude = b.longitude,
                    distanceKm = km,
                    formattedDistance = DistanceUtils.formatDistanceKm(km),
                    isVerified = b.isVerified,
                    isOpen = b.isOpen
                )
            }
        }

        // 5. Map Grooming
        rawGrooming.forEach { g ->
            val km = DistanceUtils.calculateDistanceKm(uLat, uLng, g.latitude, g.longitude)
            if (km != null && km <= maxRadiusKm) {
                combined += NearbyServiceItem(
                    id = g.placeId.ifBlank { g.id },
                    type = ServiceType.GROOMING,
                    title = g.displaySalonName,
                    subtitle = g.displayServices.ifBlank { "Pet Grooming" },
                    address = g.displayAddress,
                    phone = g.phone,
                    rating = g.rating.ifBlank { "0.0" },
                    imageUrl = g.primaryImageUrl,
                    latitude = g.latitude,
                    longitude = g.longitude,
                    distanceKm = km,
                    formattedDistance = DistanceUtils.formatDistanceKm(km),
                    isVerified = g.isVerified,
                    isOpen = g.isOpen
                )
            }
        }

        val sorted = combined.sortedBy { it.distanceKm }
        _uiState.update { it.copy(nearbyAllWithin20Km = sorted) }
    }

    fun saveClinicToFirestore(clinic: FirestoreClinicItem) {
        _uiState.update { it.copy(isSavingClinic = true, statusMessage = null) }
        firestoreRepository.saveClinic(
            clinic = clinic,
            onSuccess = {
                _uiState.update {
                    it.copy(isSavingClinic = false, statusMessage = "Clinic saved to Firestore")
                }
            },
            onError = { error ->
                _uiState.update {
                    it.copy(isSavingClinic = false, statusMessage = error)
                }
            }
        )
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun getClinicById(clinicId: String): FirestoreClinicItem? {
        val cleanId = clinicId.trim()
        return _uiState.value.firestoreClinics.find {
            it.id == cleanId || it.placeId == cleanId
        }
    }

    fun updateLocation(newLocation: String) {
        if (newLocation.isNotBlank()) {
            _uiState.update { it.copy(selectedLocation = newLocation.trim()) }
        }
    }
}