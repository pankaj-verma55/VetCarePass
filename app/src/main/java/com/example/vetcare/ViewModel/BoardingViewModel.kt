package com.example.vetcare.ViewModel

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.BuildConfig
import com.example.vetcare.data.BoardingFacilityItem
import com.example.vetcare.data.remote.places.DiscoverBoardingPlaces
import com.example.vetcare.data.remote.places.GooglePlacesDiscoverySource
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.utils.DistanceUtils
import com.example.vetcare.utils.LocationHelper
import com.example.vetcare.utils.UserGeoLocation
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.text.equals

data class BoardingWithDistance(
    val boarding: BoardingFacilityItem,
    val distanceKm: Double?,
    val formattedDistance: String,
    val isVerified: Boolean = false,
    val isOpen: Boolean = false
)

data class BoardingUiState(
    val isLoading: Boolean = true,
    val allFacilities: List<BoardingFacilityItem> = emptyList(),
    val displayedBoarding: List<BoardingWithDistance> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val selectedDistanceBoardingFilter: DistanceFilterOption = DistanceFilterOption.FULL_LIST,
    val selectedSortOption: SortOption = SortOption.NEAREST_FIRST,
    val userLocation: UserGeoLocation? = null,
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
    val fallbackCity: String = "-",
    val checkInDate: String = "Dec 2",
    val checkOutDate: String = "Dec 5",
    val petSummary: String = "Dog • 1 Pet",
    val nightsCount: Int = 3,
    val activeSearchRadiusKm: Int = 20,
    val isExpandedRange: Boolean = false,
    val errorMessage: String? = null,
    // Boarding Details state
    val selectedFacility: BoardingFacilityItem? = null,
    val selectedStayType: String = "AC Suite",
    val isRulesExpanded: Boolean = true
) {
    val currentNightlyRate: Int
        get() {
            val facility = selectedFacility ?: return 0
            return facility.stayTypePrices[selectedStayType] ?: facility.pricePerNight
        }

    val activeCityName: String
        get() = userLocation?.city?.takeIf { it.isNotBlank() }
            ?: fallbackCity.substringBefore(",").trim()

    val totalStayPrice: Int
        get() = currentNightlyRate * nightsCount.coerceAtLeast(1)
}

class BoardingViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository(),
    private val placesSource: GooglePlacesDiscoverySource = GooglePlacesDiscoverySource(BuildConfig.MAPS_API_KEY)
) : ViewModel() {

    private val _uiState = MutableStateFlow(BoardingUiState())
    val uiState: StateFlow<BoardingUiState> = _uiState.asStateFlow()

    private var firestoreFacilities: List<BoardingFacilityItem> = emptyList()
    private var googleFacilities: List<BoardingFacilityItem> = emptyList()
    private var lastFetchedCoords: Pair<Double, Double>? = null
    private var isSyncingBoarding = false
    private var locationTrackingJob: Job? = null
    private var hasSyncedCurrentZone = false

    init {
        fetchFacilities()
    }

    private fun fetchFacilities() {
        viewModelScope.launch {
            repository.getBoardingFacilities().collect { result ->
                result.onSuccess { list ->
                    firestoreFacilities = list
                    mergeAndPublish(isLoading = false)
                }.onFailure {
                    mergeAndPublish(isLoading = false)
                }
            }
        }
    }

    fun startLiveLocationTracking(context: Context) {
        if (!LocationHelper.hasLocationPermission(context)) {
            _uiState.update { it.copy(locationStatus = LocationStatus.PERMISSION_DENIED) }
            return
        }
        if (!LocationHelper.isGpsEnabled(context)) {
            _uiState.update { it.copy(locationStatus = LocationStatus.GPS_DISABLED) }
            return
        }

        locationTrackingJob?.cancel()
        locationTrackingJob = viewModelScope.launch {
            var resolvedCity = ""
            LocationHelper.observeLiveLocationEverySecond(context).collect { liveGeo ->
                if (resolvedCity.isBlank()) {
                    val initialGeo = LocationHelper.fetchCurrentLocation(context)
                    resolvedCity = initialGeo?.city.orEmpty()
                }

                if (!hasSyncedCurrentZone) {
                    hasSyncedCurrentZone = true
                    syncNearbyBoardingFromGoogle(liveGeo.latitude, liveGeo.longitude)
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
                    updated.copy(displayedBoarding = computeDisplayedListBoarding(updated))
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

    fun syncNearbyBoardingFromGoogle(
        latitude: Double,
        longitude: Double,
        primaryRadiusMeters: Double = 20_000.0,
        maxFallbackRadiusMeters: Double = 100_000.0
    ) {
        if (isSyncingBoarding || (latitude == 0.0 && longitude == 0.0)) return

        val prev = lastFetchedCoords
        if (prev != null) {
            val movedMeters = FloatArray(1)
            Location.distanceBetween(prev.first, prev.second, latitude, longitude, movedMeters)
            if (movedMeters[0] < 1000f && googleFacilities.isNotEmpty()) return
        }

        lastFetchedCoords = Pair(latitude, longitude)
        isSyncingBoarding = true

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                val primaryPlaces = placesSource
                    .searchNearbyBoarding(latitude, longitude, primaryRadiusMeters)
                    .getOrDefault(emptyList())

                val hasLocalFirestore = firestoreFacilities.any { item ->
                    if (!item.hasValidCoordinates) false
                    else {
                        val d = FloatArray(1)
                        Location.distanceBetween(latitude, longitude, item.latitude, item.longitude, d)
                        d[0] <= primaryRadiusMeters
                    }
                }

                if (primaryPlaces.isNotEmpty() || hasLocalFirestore) {
                    val mapped = primaryPlaces.map { it.toBoardingFacilityItem() }
                    googleFacilities = mapped
                    if (mapped.isNotEmpty()) repository.saveDiscoveredBoardingHotels(mapped)
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (primaryRadiusMeters / 1000).toInt(),
                            isExpandedRange = false
                        )
                    }
                } else {
                    val expandedPlaces = placesSource
                        .searchNearbyBoarding(latitude, longitude, maxFallbackRadiusMeters)
                        .getOrDefault(emptyList())
                    val mappedExpanded = expandedPlaces.map { it.toBoardingFacilityItem() }
                    googleFacilities = mappedExpanded
                    if (mappedExpanded.isNotEmpty()) repository.saveDiscoveredBoardingHotels(mappedExpanded)
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (maxFallbackRadiusMeters / 1000).toInt(),
                            isExpandedRange = expandedPlaces.isNotEmpty()
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("GooglePlaces", "Boarding sync failed: ${e.message}", e)
            } finally {
                isSyncingBoarding = false
                mergeAndPublish(isLoading = false)
            }
        }
    }

    private fun mergeAndPublish(isLoading: Boolean) {
        val existingPlaceIds = firestoreFacilities
            .mapNotNull { it.placeId.takeIf(String::isNotBlank) }
            .toSet()

        val combined = (firestoreFacilities + googleFacilities.filter { it.placeId !in existingPlaceIds })
            .filter { it.isActive }

        _uiState.update { current ->
            val updated = current.copy(
                isLoading = isLoading,
                allFacilities = combined,
                errorMessage = null
            )
            updated.copy(displayedBoarding = computeDisplayedListBoarding(updated))
        }
    }

    private fun computeDisplayedListBoarding(state: BoardingUiState): List<BoardingWithDistance> {
        val userLoc = state.userLocation
        val fallbackCity = state.activeCityName.trim()
        val trimmedQuery = state.searchQuery.trim()
        val selectedCategory = state.selectedCategory

        val enriched = state.allFacilities.map { item ->
            val distKm = DistanceUtils.calculateDistanceKm(
                userLat = userLoc?.latitude,
                userLng = userLoc?.longitude,
                clinicLat = item.latitude,
                clinicLng = item.longitude
            )
            BoardingWithDistance(
                boarding = item,
                distanceKm = distKm,
                formattedDistance = DistanceUtils.formatDistanceKm(distKm, item.distance),
                isVerified = item.isVerified,
                isOpen = item.isOpen
            )
        }

        val filtered = enriched.filter { row ->
            val b = row.boarding

            val matchesLocation = when (state.selectedDistanceBoardingFilter) {
                DistanceFilterOption.FULL_LIST -> true
                DistanceFilterOption.CURRENT_CITY ->
                    fallbackCity.isBlank() ||
                            b.city.equals(fallbackCity, ignoreCase = true) ||
                            b.location.contains(fallbackCity, ignoreCase = true)
                else -> {
                    val maxRadius = state.selectedDistanceBoardingFilter.radiusKm ?: Double.MAX_VALUE
                    if (userLoc == null) {
                        fallbackCity.isBlank() ||
                                b.city.equals(fallbackCity, ignoreCase = true) ||
                                b.location.contains(fallbackCity, ignoreCase = true)
                    } else {
                        row.distanceKm != null && row.distanceKm <= maxRadius
                    }
                }
            }

            val matchesCategory = when {
                selectedCategory.equals("All", ignoreCase = true) -> true
                selectedCategory.equals("Verified", ignoreCase = true) -> b.isVerified

                else -> b.category.equals(selectedCategory, ignoreCase = true) ||
                        b.amenities.contains(selectedCategory, ignoreCase = true)
            }

            val matchesQuery = trimmedQuery.isBlank() ||
                    b.name.contains(trimmedQuery, ignoreCase = true) ||
                    b.amenities.contains(trimmedQuery, ignoreCase = true) ||
                    b.city.contains(trimmedQuery, ignoreCase = true) ||
                    b.location.contains(trimmedQuery, ignoreCase = true)

            matchesLocation && matchesCategory && matchesQuery
        }

        return when (state.selectedSortOption) {
            SortOption.NEAREST_FIRST -> filtered.sortedWith(
                compareBy<BoardingWithDistance> { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.boarding.rating.toDoubleOrNull() ?: 0.0 }
            )
            SortOption.HIGHEST_RATED -> filtered.sortedWith(
                compareByDescending<BoardingWithDistance> { it.boarding.rating.toDoubleOrNull() ?: 0.0 }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.LOWEST_FEE -> filtered.sortedWith(
                compareBy<BoardingWithDistance> {
                    if (it.boarding.pricePerNight <= 0) Int.MAX_VALUE else it.boarding.pricePerNight
                }.thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.HIGHEST_FEE -> filtered.sortedWith(
                compareByDescending<BoardingWithDistance> { it.boarding.pricePerNight }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            else -> filtered
        }
    }

    private fun DiscoverBoardingPlaces.toBoardingFacilityItem() = BoardingFacilityItem(
        id = placeId,
        placeId = placeId,
        name = salonName,
        category = "Dog Hostel",
        amenities = amenitiesSummary,
        location = fullAddress,
        city = city,
        pricePerNight = 0,
        phone = phone,
        rating = rating,
        reviewCount = reviewCount,
        latitude = latitude,
        longitude = longitude,
        openHours = openHours.ifBlank { "24 Hours Open" },
        isAvailable = true,
        isOpen = isOpenNow,
        isVerified = false,
        isActive = true,
        dataSource = "google_places"
    )

    fun onPermissionResult(context: Context, isGranted: Boolean) {
        if (isGranted) startLiveLocationTracking(context)
        else _uiState.update { it.copy(locationStatus = LocationStatus.PERMISSION_DENIED) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            val updated = current.copy(searchQuery = query)
            updated.copy(displayedBoarding = computeDisplayedListBoarding(updated))
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            val updated = current.copy(selectedCategory = category)
            updated.copy(displayedBoarding = computeDisplayedListBoarding(updated))
        }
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

    fun selectFacilityById(facilityId: String) {
        val facility = _uiState.value.allFacilities.find {
            it.id == facilityId || it.placeId == facilityId
        } ?: return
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
    fun onSortOptionSelect(option: SortOption) {
        _uiState.update { current ->
            val updated = current.copy(selectedSortOption = option)
            updated.copy(displayedBoarding = computeDisplayedListBoarding(updated))
        }
    }
    fun onDistanceFilterSelect(option: DistanceFilterOption) {
        _uiState.update { current ->
            val updated = current.copy(selectedDistanceBoardingFilter = option)
            updated.copy(displayedBoarding = computeDisplayedListBoarding(updated))
        }
    }
}