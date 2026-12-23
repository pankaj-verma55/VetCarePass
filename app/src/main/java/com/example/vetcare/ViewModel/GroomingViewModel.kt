package com.example.vetcare.ViewModel

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.BuildConfig
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.remote.places.DiscoveredGroomingPlaces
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
import java.util.Locale

data class GroomingUiState(
    val isLoading: Boolean = true,
    val allSalons: List<GroomingSalonItem> = emptyList(),
    val filteredSalons: List<GroomingSalonItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val preferredSlot: String = "Dec 3, 11:00 AM",
    val serviceMode: String = "Home Grooming",
    val petTypeAndSize: String = "Dog (Medium)",
    val errorMessage: String? = null,
    val userLocation: UserGeoLocation? = null,
    val fallbackCity: String = "-",
    val displayedGrooming: List<GroomingWithDistance> = emptyList(),
    val allActiveGrooming: List<GroomingSalonItem> = emptyList(),
    val selectedSortOption: SortOption = SortOption.NEAREST_FIRST,
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
    val selectedDistanceGroomingFilter: DistanceFilterOption = DistanceFilterOption.CURRENT_CITY,
    val selectedSalon: GroomingSalonItem? = null,
    val selectedPackage: String = "Full Grooming",
    val isPrepExpanded: Boolean = true,
    val activeSearchRadiusKm: Int = 20,
    val isExpandedRange: Boolean = false
) {
    fun adjustedPrice(baseMediumPrice: Int): Int {
        return when {
            petTypeAndSize.contains("Small") || petTypeAndSize.contains("Cat") -> (baseMediumPrice * 0.85).toInt()
            petTypeAndSize.contains("Large") -> (baseMediumPrice * 1.25).toInt()
            petTypeAndSize.contains("Giant") -> (baseMediumPrice * 1.45).toInt()
            else -> baseMediumPrice
        }
    }

    val activeCityName: String
        get() = userLocation?.city?.takeIf { it.isNotBlank() }
            ?: fallbackCity.substringBefore(",").trim()

    val isRadiusFilterActive: Boolean
        get() = selectedDistanceGroomingFilter.radiusKm != null

    val currentDetailSessionPrice: Int
        get() {
            val salon = selectedSalon ?: return 0
            val packageBasePrice =
                salon.packagePricesMedium[selectedPackage] ?: salon.basePriceMedium
            return adjustedPrice(packageBasePrice)
        }
}

data class GroomingWithDistance(
    val grooming: GroomingSalonItem,
    val distanceKm: Double?,
    val formattedDistance: String,
    val isVerified: Boolean = false,
    val isOpen: Boolean = false
)

class GroomingViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository(),
    private val placesSource: GooglePlacesDiscoverySource = GooglePlacesDiscoverySource(BuildConfig.MAPS_API_KEY)
) : ViewModel() {

    private val _uiState = MutableStateFlow(GroomingUiState())
    val uiState: StateFlow<GroomingUiState> = _uiState.asStateFlow()

    private var locationTrackingJob: Job? = null
    private var hasSyncedCurrentZone = false

    private var firestoreSalons: List<GroomingSalonItem> = emptyList()
    private var googleSalons: List<GroomingSalonItem> = emptyList()
    private var userLat: Double? = null
    private var userLng: Double? = null
    private var lastFetchedCoords: Pair<Double, Double>? = null

    private var isSyncingGrooming = false

    init {
        fetchSalons()
    }

    fun syncNearbyGroomingFromGoogle(
        latitude: Double,
        longitude: Double,
        primaryRadiusMeters: Double = 20_000.0,
        maxFallbackRadiusMeters: Double = 100_000.0
    ) {
        if (isSyncingGrooming) return
        if (latitude == 0.0 && longitude == 0.0) return
        userLat = latitude
        userLng = longitude

        mergeAndPublish(isLoading = _uiState.value.allSalons.isEmpty())

        val prev = lastFetchedCoords
        if (prev != null) {
            val movedMeters = FloatArray(1)
            Location.distanceBetween(prev.first, prev.second, latitude, longitude, movedMeters)
            if (movedMeters[0] < 1000f && googleSalons.isNotEmpty()) return
        }
        lastFetchedCoords = Pair(latitude, longitude)
        isSyncingGrooming = true

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                // 1. Check strict 20 km radius first
                val primarySalons = placesSource
                    .searchNearbyGrooming(latitude, longitude, primaryRadiusMeters)
                    .getOrDefault(emptyList())

                val hasLocalFirestoreSalons = firestoreSalons.any { salon ->
                    if (salon.latitude == 0.0 && salon.longitude == 0.0) false
                    else {
                        val d = FloatArray(1)
                        Location.distanceBetween(latitude, longitude, salon.latitude, salon.longitude, d)
                        d[0] <= primaryRadiusMeters
                    }
                }

                if (primarySalons.isNotEmpty() || hasLocalFirestoreSalons) {
                    val mapped = primarySalons.map { it.toGroomingSalonItem() }
                    googleSalons = mapped
                    if (mapped.isNotEmpty()) {
                        Log.d("GooglePlaces", "Step 2 - Calling Firestore save for ${mapped.size} salons")
                        repository.saveDiscoveredGroomingSalons(mapped)
                    }
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (primaryRadiusMeters / 1000).toInt(),
                            isExpandedRange = false
                        )
                    }
                    mergeAndPublish(isLoading = false)
                } else {
                    // 2. Auto-expand to max 100 km range if nothing exists inside 20 km
                    val expandedSalons = placesSource
                        .searchNearbyGrooming(latitude, longitude, maxFallbackRadiusMeters)
                        .getOrDefault(emptyList())
                    val mappedExpanded = expandedSalons.map { it.toGroomingSalonItem() }
                    googleSalons = mappedExpanded
                    if (mappedExpanded.isNotEmpty()) {
                        Log.d("GooglePlaces", "Step 2 - Calling Firestore save for ${mappedExpanded.size} expanded salons")
                        repository.saveDiscoveredGroomingSalons(mappedExpanded)
                    }
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (maxFallbackRadiusMeters / 1000).toInt(),
                            isExpandedRange = expandedSalons.isNotEmpty()
                        )
                    }
                    mergeAndPublish(isLoading = false)
                }
            } finally {
                // Always reset the guard, even if an exception occurs
                isSyncingGrooming = false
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

        // Resolve coordinates on-device for any salon saved with address-only
        viewModelScope.launch {
            val currentSalons = _uiState.value.allActiveGrooming
            val enriched = currentSalons.map { salon ->
                if (salon.hasValidCoordinates) {
                    salon
                } else {
                    val query = listOf(salon.displayAddress, salon.area, salon.city)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    val resolved = LocationHelper.resolveClinicCoordsFromAddress(
                        clinicId = salon.id,
                        fullAddress = query,
                        context = context
                    )
                    if (resolved != null) {
                        salon.copy(latitude = resolved.first, longitude = resolved.second)
                    } else {
                        salon
                    }
                }
            }
            _uiState.update { it.copy(allActiveGrooming = enriched) }
        }

        locationTrackingJob?.cancel()
        locationTrackingJob = viewModelScope.launch {
            var resolvedCity = ""
            LocationHelper.observeLiveLocationEverySecond(context).collect { liveGeo ->
                if (resolvedCity.isBlank()) {
                    val initialGeo = LocationHelper.fetchCurrentLocation(context)
                    resolvedCity = initialGeo?.city.orEmpty()
                }

                // Syncs nearby 20 km grooming salons once per session
                if (!hasSyncedCurrentZone) {
                    hasSyncedCurrentZone = true
                    syncNearbyGroomingFromGoogle(
                        latitude = liveGeo.latitude,
                        longitude = liveGeo.longitude
                    )
                    Log.d("GooglePlaces", "GPS received: ${liveGeo.latitude}, ${liveGeo.longitude}")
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
                        displayedGrooming = computeDisplayedListGrooming(
                            grooming = updated.allActiveGrooming,
                            userLoc = enrichedGeo,
                            fallbackCity = updated.activeCityName,
                            distanceFilter = updated.selectedDistanceGroomingFilter,
                            category = updated.selectedCategory,
                            query = updated.searchQuery,
                            sortOption = updated.selectedSortOption
                        )
                    )
                }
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
            val updated = current.copy(selectedDistanceGroomingFilter = option)
            updated.copy(
                displayedGrooming = computeDisplayedListGrooming(
                    grooming = updated.allActiveGrooming,
                    userLoc = updated.userLocation,
                    fallbackCity = updated.activeCityName,
                    distanceFilter = option,
                    category = updated.selectedCategory,
                    query = updated.searchQuery,
                    sortOption = updated.selectedSortOption
                )
            )
        }
    }

    private fun computeDisplayedListGrooming(
        grooming: List<GroomingSalonItem>,
        userLoc: UserGeoLocation?,
        fallbackCity: String,
        distanceFilter: DistanceFilterOption,
        category: String,
        query: String,
        sortOption: SortOption
    ): List<GroomingWithDistance> {
        val enriched = grooming.map { groom ->
            val distKm = DistanceUtils.calculateDistanceKm(
                userLat = userLoc?.latitude,
                userLng = userLoc?.longitude,
                clinicLat = groom.latitude,
                clinicLng = groom.longitude
            )
            GroomingWithDistance(
                grooming = groom,
                distanceKm = distKm,
                formattedDistance = DistanceUtils.formatDistanceKm(distKm, groom.distance),
                isVerified = groom.isVerified,
                isOpen = groom.isOpen
            )
        }

        val filtered = enriched.filter { item ->
            val g = item.grooming

            // 1. Distance / City / Full List Filter
            val matchesLocation = when (distanceFilter) {
                DistanceFilterOption.FULL_LIST -> true
                DistanceFilterOption.CURRENT_CITY -> {
                    val targetCity = fallbackCity.trim()
                    targetCity.isBlank() ||
                            g.city.equals(targetCity, ignoreCase = true) ||
                            g.displayAddress.contains(targetCity, ignoreCase = true)
                }
                else -> {
                    val maxRadius = distanceFilter.radiusKm ?: Double.MAX_VALUE
                    if (userLoc == null) {
                        fallbackCity.isBlank() ||
                                g.city.equals(fallbackCity, ignoreCase = true) ||
                                g.displayAddress.contains(fallbackCity, ignoreCase = true)
                    } else {
                        item.distanceKm != null && item.distanceKm <= maxRadius
                    }
                }
            }

            // 2. Grooming Service Category Filter (replaces medical specialty)
//            val matchesCategory = when {
//                category.equals("All", ignoreCase = true) -> true
//                category.equals("Verified", ignoreCase = true) -> g.isVerified
//                else -> g.category.equals(category, ignoreCase = true) ||
//                            g.displayServices.contains(category, ignoreCase = true) ||
//                            (category == "Home Service" && g.hasHomeService)
//            }
            val matchesCategory = when {
                category.equals("All", ignoreCase = true) -> true
                category.equals("Verified", ignoreCase = true) -> item.isVerified
                category.equals("Home Service", ignoreCase = true) ->
                    g.hasHomeService || g.category.equals("Home Service", ignoreCase = true)
                else -> g.category.equals(category, ignoreCase = true) ||
                        g.displayServices.contains(category, ignoreCase = true)
            }

            // 3. Search Query (Salon name, Grooming service, City, Area, Address)
            val trimmedQuery = query.trim()
            val matchesQuery = trimmedQuery.isBlank() ||
                    g.displaySalonName.contains(trimmedQuery, ignoreCase = true) ||
                    g.displayServices.contains(trimmedQuery, ignoreCase = true) ||
                    g.city.contains(trimmedQuery, ignoreCase = true) ||
                    g.area.contains(trimmedQuery, ignoreCase = true) ||
                    g.displayAddress.contains(trimmedQuery, ignoreCase = true)

            matchesLocation && matchesCategory && matchesQuery
        }

        // 4. Sorting (uses grooming rating & starting price instead of doctor experience/fee)
        return when (sortOption) {
            SortOption.NEAREST_FIRST -> filtered.sortedWith(
                compareBy<GroomingWithDistance> { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.grooming.parsedRating }
            )
            SortOption.HIGHEST_RATED,
            SortOption.MOST_EXPERIENCED -> filtered.sortedWith(
                compareByDescending<GroomingWithDistance> { it.grooming.parsedRating }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.LOWEST_FEE -> filtered.sortedWith(
                compareBy<GroomingWithDistance> {
                    if (it.grooming.effectiveStartingPrice <= 0) Int.MAX_VALUE else it.grooming.effectiveStartingPrice
                }.thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            SortOption.HIGHEST_FEE -> filtered.sortedWith(
                compareByDescending<GroomingWithDistance> { it.grooming.effectiveStartingPrice }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
        }
    }

    private fun fetchSalons() {
        viewModelScope.launch {
            repository.getGroomingSalons().collect { result ->
                result.onSuccess { list ->
                    firestoreSalons = list
                    mergeAndPublish(isLoading = false)
                }.onFailure {
                    mergeAndPublish(isLoading = false)
                }
            }
        }
    }

    private fun mergeAndPublish(isLoading: Boolean) {
        val existingPlaceIds = firestoreSalons
            .mapNotNull { it.placeId.takeIf(String::isNotBlank) }
            .toSet()

        val combined = (firestoreSalons + googleSalons.filter { it.placeId !in existingPlaceIds })
            .map { salon ->
                val computedDist = computeDistanceLabel(salon.latitude, salon.longitude)
                if (computedDist.isNotBlank()) salon.copy(distance = computedDist) else salon
            }

        _uiState.update { current ->
            current.copy(
                isLoading = isLoading,
                allSalons = combined,
                allActiveGrooming = combined,
                filteredSalons = applyFilters(combined, current.searchQuery, current.selectedCategory),
                displayedGrooming = computeDisplayedListGrooming(
                    grooming = combined,
                    userLoc = current.userLocation,
                    fallbackCity = current.activeCityName,
                    distanceFilter = current.selectedDistanceGroomingFilter,
                    category = current.selectedCategory,
                    query = current.searchQuery,
                    sortOption = current.selectedSortOption
                ),
                errorMessage = null
            )
        }
    }

    private fun computeDistanceLabel(lat: Double, lng: Double): String {
        val uLat = userLat ?: return ""
        val uLng = userLng ?: return ""
        if (lat == 0.0 && lng == 0.0) return ""
        val results = FloatArray(1)
        Location.distanceBetween(uLat, uLng, lat, lng, results)
        val km = results[0] / 1000.0
        return String.format(Locale.US, "%.1f KM", km)
    }

    private fun DiscoveredGroomingPlaces.toGroomingSalonItem(): GroomingSalonItem {
        return GroomingSalonItem(
            id = placeId,
            placeId = placeId,
            salonName = salonName,
            name = salonName,
            category = "Full Grooming",
            servicesSummary = "Bath, Haircut, Nail Trim & Pet Spa",
            address = fullAddress,
            location = fullAddress,
            city = city,
            phone = phone,
            rating = rating,
            reviewCount = reviewCount,
            latitude = latitude,
            longitude = longitude,
            openHours = openHours.ifBlank { "09:30 AM - 07:30 PM" },
            isOpen = true,
            isVerified = false,
            isActive = true,
            dataSource = "google_places"
        )
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredSalons = applyFilters(current.allSalons, query, current.selectedCategory),
                displayedGrooming = computeDisplayedListGrooming(
                    grooming = current.allActiveGrooming,
                    userLoc = current.userLocation,
                    fallbackCity = current.activeCityName,
                    distanceFilter = current.selectedDistanceGroomingFilter,
                    category = current.selectedCategory,
                    query = query,
                    sortOption = current.selectedSortOption
                )
            )
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredSalons = applyFilters(current.allSalons, current.searchQuery, category),
                displayedGrooming = computeDisplayedListGrooming(
                    grooming = current.allActiveGrooming,
                    userLoc = current.userLocation,
                    fallbackCity = current.activeCityName,
                    distanceFilter = current.selectedDistanceGroomingFilter,
                    category = category,
                    query = current.searchQuery,
                    sortOption = current.selectedSortOption
                )
            )
        }
    }

    fun updateServicePreferences(mode: String, petSize: String) {
        _uiState.update {
            it.copy(serviceMode = mode, petTypeAndSize = petSize)
        }
    }

    private fun applyFilters(
        list: List<GroomingSalonItem>, query: String, category: String
    ): List<GroomingSalonItem> {
        return list.filter { item ->
            val matchesCategory = when {
                category.equals("All", ignoreCase = true) -> true
                category.equals("Verified", ignoreCase = true) -> item.isVerified
                category.equals("Home Service", ignoreCase = true) ->
                    item.hasHomeService || item.category.equals("Home Service", ignoreCase = true)
                else -> item.category.equals(category, ignoreCase = true) ||
                        item.displayServices.contains(category, ignoreCase = true)
            }
            val matchesQuery = query.isBlank() ||
                    item.displaySalonName.contains(query, ignoreCase = true) ||
                    item.displayAddress.contains(query, ignoreCase = true) ||
                    item.displayServices.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    fun selectSalonById(salonId: String) {
        val sourceList = _uiState.value.allSalons
        val salon = sourceList.find { it.id == salonId || it.placeId == salonId } ?: return
        val defaultPkg = if (salon.packagePricesMedium.containsKey("Full Grooming")) "Full Grooming"
        else salon.packagePricesMedium.keys.firstOrNull() ?: "Full Grooming"

        _uiState.update {
            it.copy(
                selectedSalon = salon,
                selectedPackage = defaultPkg,
                isPrepExpanded = true
            )
        }
    }

    fun onDetailPackageSelect(packageName: String) {
        _uiState.update { it.copy(selectedPackage = packageName) }
    }

    fun onTogglePrepSection() {
        _uiState.update { it.copy(isPrepExpanded = !it.isPrepExpanded) }
    }

    fun updateBookingPreferences(mode: String, petSize: String, slot: String) {
        _uiState.update {
            it.copy(
                serviceMode = mode,
                petTypeAndSize = petSize,
                preferredSlot = slot
            )
        }
    }

    fun getSalonById(salonId: String): GroomingSalonItem? {
        return _uiState.value.allSalons.firstOrNull {
            it.id == salonId || it.placeId == salonId
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationTrackingJob?.cancel()
    }
}