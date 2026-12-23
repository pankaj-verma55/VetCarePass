package com.example.vetcare.ViewModel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.BuildConfig
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.remote.places.GooglePlacesDiscoverySource
import com.example.vetcare.data.repository.ClinicSyncRepository
import com.example.vetcare.data.repository.FirebaseClinicSyncRepository
import com.example.vetcare.utils.DistanceUtils
import com.example.vetcare.utils.LocationHelper
import com.example.vetcare.utils.UserGeoLocation
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DistanceFilterOption(val label: String, val radiusKm: Double?) {
    WITHIN_1_KM("Within 1 KM", 1.0),
    WITHIN_3_KM("Within 3 KM", 3.0),
    WITHIN_5_KM("Within 5 KM", 5.0),
    WITHIN_10_KM("Within 10 KM", 10.0),
    WITHIN_20_KM("Within 20 KM", 20.0),
    CURRENT_CITY("Current City", null),
    FULL_LIST("Full List", null)
}

enum class SortOption(val label: String) {
    NEAREST_FIRST("Nearest First"),
    HIGHEST_RATED("Highest Rated"),
    MOST_EXPERIENCED("Most Experienced"),
    LOWEST_FEE("Lowest Consultation Fee"),
    HIGHEST_FEE("Highest Consultation Fee")
}

data class ClinicWithDistance(
    val clinic: FirestoreClinicItem,
    val distanceKm: Double?, // null if user GPS or clinic coordinates unavailable
    val formattedDistance: String,
    val isVerified: Boolean = false,
    val isOpen: Boolean = false
)

enum class LocationStatus {
    UNKNOWN,
    DETECTING,
    GRANTED,
    PERMISSION_DENIED,
    GPS_DISABLED
}


data class VeterinaryUiState(
    val isLoading: Boolean = true,
    val allActiveClinics: List<FirestoreClinicItem> = emptyList(),
    val filteredClinics: List<FirestoreClinicItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val errorMessage: String? = null,
    val displayedClinics: List<ClinicWithDistance> = emptyList(),
    val selectedSpecialty: String = "All",
    val selectedDistanceFilter: DistanceFilterOption = DistanceFilterOption.CURRENT_CITY,
    val selectedSortOption: SortOption = SortOption.NEAREST_FIRST,
    val userLocation: UserGeoLocation? = null,
    val fallbackCity: String = "-",
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
) {
    val filteredCount: Int get() = displayedClinics.size
    val totalAvailableCount: Int get() = allActiveClinics.size

    val activeCityName: String
        get() = userLocation?.city?.takeIf { it.isNotBlank() }
            ?: fallbackCity.substringBefore(",").trim()

    val isRadiusFilterActive: Boolean
        get() = selectedDistanceFilter.radiusKm != null

    val needsLocationBanner: Boolean
        get() = isRadiusFilterActive && userLocation == null &&
                (locationStatus == LocationStatus.PERMISSION_DENIED || locationStatus == LocationStatus.GPS_DISABLED)
}

class VeterinaryViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository(),
    private val syncRepository: ClinicSyncRepository = FirebaseClinicSyncRepository(
        discoverySource = GooglePlacesDiscoverySource(apiKey = BuildConfig.MAPS_API_KEY)
    )
) : ViewModel() {

    private val _uiState = MutableStateFlow(VeterinaryUiState())
    val uiState: StateFlow<VeterinaryUiState> = _uiState.asStateFlow()
    // Inside VeterinaryViewModel.kt:
    private var locationTrackingJob: Job? = null

    private var hasSyncedCurrentZone = false

    init {
        observeClinics()
    }



    private fun observeClinics() {
        viewModelScope.launch {
            repository.getVeterinaryClinics().collect { result ->
                result.onSuccess { rawClinics ->
                    // Only show active listings and deduplicate by document ID
                    val activeClinics = rawClinics
                        .filter { it.isActive }
                        .distinctBy { it.id }

                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allActiveClinics = activeClinics,
                            displayedClinics = computeDisplayedList(
                                clinics = activeClinics,
                                userLoc = current.userLocation,
                                fallbackCity = current.activeCityName,
                                distanceFilter = current.selectedDistanceFilter,
                                specialty = current.selectedSpecialty,
                                query = current.searchQuery,
                                sortOption = current.selectedSortOption
                            ),
                            errorMessage = null
                        )
                    }
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Unable to load veterinary clinics"
                        )
                    }
                }
            }
        }
    }

    // Inside VeterinaryViewModel.kt:

    fun startLiveLocationTracking(context: Context) {
        if (!LocationHelper.hasLocationPermission(context)) {
            _uiState.update { it.copy(locationStatus = LocationStatus.PERMISSION_DENIED) }
            return
        }
        if (!LocationHelper.isGpsEnabled(context)) {
            _uiState.update { it.copy(locationStatus = LocationStatus.GPS_DISABLED) }
            return
        }

        // Resolve coordinates on-device for any clinic saved with address-only
        viewModelScope.launch {
            val currentClinics = _uiState.value.allActiveClinics
            val enriched = currentClinics.map { clinic ->
                if (clinic.hasValidCoordinates) {
                    clinic
                } else {
                    val query = listOf(clinic.address, clinic.area, clinic.city)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    val resolved = LocationHelper.resolveClinicCoordsFromAddress(
                        clinicId = clinic.id,
                        fullAddress = query,
                        context = context
                    )
                    if (resolved != null) {
                        clinic.copy(latitude = resolved.first, longitude = resolved.second)
                    } else {
                        clinic
                    }
                }
            }
            _uiState.update { it.copy(allActiveClinics = enriched) }
        }

        // Collect user's GPS position every 1 second
        locationTrackingJob?.cancel()
        locationTrackingJob = viewModelScope.launch {
            var resolvedCity = ""
            LocationHelper.observeLiveLocationEverySecond(context).collect { liveGeo ->
                // Resolve city name once when first coordinate arrives (0 extra calls on subsequent seconds)
                if (resolvedCity.isBlank()) {
                    val initialGeo = LocationHelper.fetchCurrentLocation(context)
                    resolvedCity = initialGeo?.city.orEmpty()
                }

                // PASTE HERE: Syncs nearby 20 km clinics to Firestore once per session
                if (!hasSyncedCurrentZone) {
                    hasSyncedCurrentZone = true
                    viewModelScope.launch {
                        syncRepository.syncNearbyClinicsIfNeeded(
                            latitude = liveGeo.latitude,
                            longitude = liveGeo.longitude,
                            radiusKm = 20.0
                        )
                        Log.d("ClinicSync", "GPS received: ${liveGeo.latitude}, ${liveGeo.longitude}")
                    }
                }

                val enrichedGeo = liveGeo.copy(
                    city = resolvedCity,
                    displayLabel = resolvedCity.ifBlank { "Current Location" }
                )

                _uiState.update { current ->
                    val updated = current.copy(
                        userLocation = enrichedGeo,
                        fallbackCity = resolvedCity.ifBlank { current.fallbackCity },
                        locationStatus = LocationStatus.GRANTED
                    )
                    updated.copy(
                        displayedClinics = computeDisplayedList(
                            clinics = updated.allActiveClinics,
                            userLoc = enrichedGeo,
                            fallbackCity = updated.activeCityName,
                            distanceFilter = updated.selectedDistanceFilter,
                            specialty = updated.selectedSpecialty,
                            query = updated.searchQuery,
                            sortOption = updated.selectedSortOption
                        )
                    )
                }
            }
        }
    }

    fun stopLiveLocationTracking() {
        locationTrackingJob?.cancel()
        locationTrackingJob = null
    }

    override fun onCleared() {
        stopLiveLocationTracking()
        super.onCleared()
    }

    fun setFallbackLocationLabel(locationLabel: String) {
        val city = locationLabel.substringBefore(",").trim()
        if (city.isBlank()) return
        _uiState.update { current ->
            val updated = current.copy(fallbackCity = city)
            updated.copy(
                displayedClinics = computeDisplayedList(
                    clinics = updated.allActiveClinics,
                    userLoc = updated.userLocation,
                    fallbackCity = updated.activeCityName,
                    distanceFilter = updated.selectedDistanceFilter,
                    specialty = updated.selectedSpecialty,
                    query = updated.searchQuery,
                    sortOption = updated.selectedSortOption
                )
            )
        }
    }

    fun refreshUserLocation(context: Context, autoSwitchToRadius: Boolean = false) {
        viewModelScope.launch {
            if (!LocationHelper.hasLocationPermission(context)) {
                _uiState.update { it.copy(locationStatus = LocationStatus.PERMISSION_DENIED) }
                return@launch
            }
            if (!LocationHelper.isGpsEnabled(context)) {
                _uiState.update { it.copy(locationStatus = LocationStatus.GPS_DISABLED) }
                return@launch
            }

            _uiState.update { it.copy(locationStatus = LocationStatus.DETECTING) }
            val geo = LocationHelper.fetchCurrentLocation(context)

            _uiState.update { current ->
                val newFilter = if (geo != null && autoSwitchToRadius &&
                    current.selectedDistanceFilter == DistanceFilterOption.FULL_LIST
                ) {
                    DistanceFilterOption.WITHIN_5_KM
                } else {
                    current.selectedDistanceFilter
                }

                val updated = current.copy(
                    userLocation = geo ?: current.userLocation,
                    locationStatus = if (geo != null) LocationStatus.GRANTED else LocationStatus.GPS_DISABLED,
                    selectedDistanceFilter = newFilter
                )
                updated.copy(
                    displayedClinics = computeDisplayedList(
                        clinics = updated.allActiveClinics,
                        userLoc = updated.userLocation,
                        fallbackCity = updated.activeCityName,
                        distanceFilter = updated.selectedDistanceFilter,
                        specialty = updated.selectedSpecialty,
                        query = updated.searchQuery,
                        sortOption = updated.selectedSortOption
                    )
                )
            }
        }
    }

    fun onPermissionResult(context: Context, isGranted: Boolean) {
        if (isGranted) {
            startLiveLocationTracking(context)
        } else {
            _uiState.update { it.copy(locationStatus = LocationStatus.PERMISSION_DENIED) }
        }
    }

    fun onDistanceFilterSelect(option: DistanceFilterOption) {
        _uiState.update { current ->
            val updated = current.copy(selectedDistanceFilter = option)
            updated.copy(
                displayedClinics = computeDisplayedList(
                    clinics = updated.allActiveClinics,
                    userLoc = updated.userLocation,
                    fallbackCity = updated.activeCityName,
                    distanceFilter = option,
                    specialty = updated.selectedSpecialty,
                    query = updated.searchQuery,
                    sortOption = updated.selectedSortOption
                )
            )
        }
    }

    fun onSortOptionSelect(option: SortOption) {
        _uiState.update { current ->
            val updated = current.copy(selectedSortOption = option)
            updated.copy(
                displayedClinics = computeDisplayedList(
                    clinics = updated.allActiveClinics,
                    userLoc = updated.userLocation,
                    fallbackCity = updated.activeCityName,
                    distanceFilter = updated.selectedDistanceFilter,
                    specialty = updated.selectedSpecialty,
                    query = updated.searchQuery,
                    sortOption = option
                )
            )
        }
    }

    fun onSpecialtySelect(specialty: String) {
        _uiState.update { current ->
            val updated = current.copy(selectedSpecialty = specialty)
            updated.copy(
                displayedClinics = computeDisplayedList(
                    clinics = updated.allActiveClinics,
                    userLoc = updated.userLocation,
                    fallbackCity = updated.activeCityName,
                    distanceFilter = updated.selectedDistanceFilter,
                    specialty = specialty,
                    query = updated.searchQuery,
                    sortOption = updated.selectedSortOption
                )
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            val updated = current.copy(searchQuery = query)
            updated.copy(
                displayedClinics = computeDisplayedList(
                    clinics = updated.allActiveClinics,
                    userLoc = updated.userLocation,
                    fallbackCity = updated.activeCityName,
                    distanceFilter = updated.selectedDistanceFilter,
                    specialty = updated.selectedSpecialty,
                    query = query,
                    sortOption = updated.selectedSortOption
                )
            )
        }
    }

    private fun computeDisplayedList(
        clinics: List<FirestoreClinicItem>,
        userLoc: UserGeoLocation?,
        fallbackCity: String,
        distanceFilter: DistanceFilterOption,
        specialty: String,
        query: String,
        sortOption: SortOption
    ): List<ClinicWithDistance> {
        val enriched = clinics.map { clinic ->
            val distKm = DistanceUtils.calculateDistanceKm(
                userLat = userLoc?.latitude,
                userLng = userLoc?.longitude,
                clinicLat = clinic.latitude,
                clinicLng = clinic.longitude
            )
            ClinicWithDistance(
                clinic = clinic,
                distanceKm = distKm,
                formattedDistance = DistanceUtils.formatDistanceKm(distKm, clinic.distance),
                isVerified = clinic.isVerified,
                isOpen = clinic.isOpen
            )
        }

        val filtered = enriched.filter { item ->
            val c = item.clinic

            // 1. Distance / City / Full List Filter
            val matchesLocation = when (distanceFilter) {
                DistanceFilterOption.FULL_LIST -> true
                DistanceFilterOption.CURRENT_CITY -> {
                    val targetCity = fallbackCity.trim()
                    targetCity.isBlank() ||
                            c.city.equals(targetCity, ignoreCase = true) ||
                            c.address.contains(targetCity, ignoreCase = true)
                }
                else -> {
                    val maxRadius = distanceFilter.radiusKm ?: Double.MAX_VALUE
                    if (userLoc == null) {
                        // Graceful fallback if GPS unavailable: show city matches instead of empty screen
                        fallbackCity.isBlank() ||
                                c.city.equals(fallbackCity, ignoreCase = true) ||
                                c.address.contains(fallbackCity, ignoreCase = true)
                    } else {
                        item.distanceKm != null && item.distanceKm <= maxRadius
                    }
                }
            }

            // 2. Specialty & Verified Filter
            val matchesSpecialty = when {
                specialty.equals("All", ignoreCase = true) -> true
                specialty.equals("Verified", ignoreCase = true) -> c.isVerified
                else -> c.specialty.contains(specialty, ignoreCase = true) ||
                        c.specialties.any { it.contains(specialty, ignoreCase = true) } ||
                        c.doctors.any { it.isActive && it.specialty.contains(specialty, ignoreCase = true) }
            }

            // 3. Search Query (Clinic name, Doctor name, Specialty, City, Area/Locality)
            val trimmedQuery = query.trim()
            val matchesQuery = trimmedQuery.isBlank() ||
                    c.displayClinicName.contains(trimmedQuery, ignoreCase = true) ||
                    c.displayDoctorName.contains(trimmedQuery, ignoreCase = true) ||
                    c.specialty.contains(trimmedQuery, ignoreCase = true) ||
                    c.city.contains(trimmedQuery, ignoreCase = true) ||
                    c.area.contains(trimmedQuery, ignoreCase = true) ||
                    c.address.contains(trimmedQuery, ignoreCase = true) ||
                    c.doctors.any {
                        it.isActive && (
                                it.doctorName.contains(trimmedQuery, ignoreCase = true) ||
                                        it.specialty.contains(trimmedQuery, ignoreCase = true)
                                )
                    }

            matchesLocation && matchesSpecialty && matchesQuery
        }

        // 4. Sorting (works together with active distance & search filters)
        return when (sortOption) {
            SortOption.NEAREST_FIRST -> filtered.sortedWith(
                compareBy<ClinicWithDistance> { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.clinic.parsedRating }
            )
            SortOption.HIGHEST_RATED -> filtered.sortedWith(
                compareByDescending<ClinicWithDistance> { it.clinic.parsedRating }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.MOST_EXPERIENCED -> filtered.sortedWith(
                compareByDescending<ClinicWithDistance> { it.clinic.parsedExperienceNumber }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.LOWEST_FEE -> filtered.sortedWith(
                compareBy<ClinicWithDistance> {
                    if (it.clinic.consultationFee <= 0) 0 else it.clinic.consultationFee
                }.thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.HIGHEST_FEE -> filtered.sortedWith(
                compareByDescending<ClinicWithDistance> { it.clinic.consultationFee }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
        }
    }
}