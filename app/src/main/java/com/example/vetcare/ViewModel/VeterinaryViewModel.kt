package com.example.vetcare.ViewModel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.FirestoreClinicItem
import com.example.vetcare.utils.DistanceUtils
import com.example.vetcare.utils.LocationHelper
import com.example.vetcare.utils.UserGeoLocation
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

enum class ClinicSortOption(val label: String) {
    NEAREST_FIRST("Nearest First"),
    HIGHEST_RATED("Highest Rated"),
    MOST_EXPERIENCED("Most Experienced"),
    LOWEST_FEE("Lowest Consultation Fee"),
    HIGHEST_FEE("Highest Consultation Fee")
}

data class ClinicWithDistance(
    val clinic: FirestoreClinicItem,
    val distanceKm: Double?, // null if user GPS or clinic coordinates unavailable
    val formattedDistance: String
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
    val selectedDistanceFilter: DistanceFilterOption = DistanceFilterOption.FULL_LIST,
    val selectedSortOption: ClinicSortOption = ClinicSortOption.NEAREST_FIRST,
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
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(VeterinaryUiState())
    val uiState: StateFlow<VeterinaryUiState> = _uiState.asStateFlow()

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
            refreshUserLocation(context, autoSwitchToRadius = true)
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

    fun onSortOptionSelect(option: ClinicSortOption) {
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
        sortOption: ClinicSortOption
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
                formattedDistance = DistanceUtils.formatDistanceKm(distKm, clinic.distance)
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

            // 2. Specialty Filter
            val matchesSpecialty = specialty.equals("All", ignoreCase = true) ||
                    c.specialty.contains(specialty, ignoreCase = true) ||
                    c.specialties.any { it.contains(specialty, ignoreCase = true) } ||
                    c.doctors.any { it.isActive && it.specialty.contains(specialty, ignoreCase = true) }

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
            ClinicSortOption.NEAREST_FIRST -> filtered.sortedWith(
                compareBy<ClinicWithDistance> { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.clinic.parsedRating }
            )
            ClinicSortOption.HIGHEST_RATED -> filtered.sortedWith(
                compareByDescending<ClinicWithDistance> { it.clinic.parsedRating }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            ClinicSortOption.MOST_EXPERIENCED -> filtered.sortedWith(
                compareByDescending<ClinicWithDistance> { it.clinic.parsedExperienceNumber }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            ClinicSortOption.LOWEST_FEE -> filtered.sortedWith(
                compareBy<ClinicWithDistance> {
                    if (it.clinic.consultationFee <= 0) 0 else it.clinic.consultationFee
                }.thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            ClinicSortOption.HIGHEST_FEE -> filtered.sortedWith(
                compareByDescending<ClinicWithDistance> { it.clinic.consultationFee }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
        }
    }
}