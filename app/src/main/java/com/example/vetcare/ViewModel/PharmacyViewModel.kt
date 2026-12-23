package com.example.vetcare.ViewModel

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.BuildConfig
import com.example.vetcare.data.PharmacyItem
import com.example.vetcare.data.remote.places.DiscoveredPharmacyPlaces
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

enum class PharmacySortOption(val label: String) {
    NEAREST("Nearest"),
    HIGHEST_RATED("Highest Rated"),
    OPEN_NOW("Open Now")
}

data class PharmacyWithDistance(
    val pharmacy: PharmacyItem,
    val distanceKm: Double?,
    val formattedDistance: String,
    val isVerified: Boolean = false,
    val isOpen: Boolean = false
)

data class PharmacyUiState(
    val isLoading: Boolean = true,
    val filteredShops: List<PharmacyItem> = emptyList(),
    val totalCountInCityOrApp: Int = 0,
    val searchQuery: String = "",
    val selectedDistanceFilter: String = "All",
    val selectedAttributeFilter: String = "All",
    val sortOption: PharmacySortOption = PharmacySortOption.NEAREST,
    val activeCity: String = "",
    val prescriptionUri: String? = null,
    val errorMessage: String? = null,

    val filteredPharmacy: List<PharmacyItem> = emptyList(),
    val selectedCategory: String = "All",
    val preferredSlot: String = "--",
    val serviceMode: String = "Home Pharmacy",
    val petTypeAndSize: String = "-",
    val userLocation: UserGeoLocation? = null,
    val fallbackCity: String = "-",
    val displayedPharmacy: List<PharmacyWithDistance> = emptyList(),
    val allActivePharmacy: List<PharmacyItem> = emptyList(),
    val selectedSortOption: SortOption = SortOption.NEAREST_FIRST,
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
    val selectedDistancePharmacyFilter: DistanceFilterOption = DistanceFilterOption.CURRENT_CITY,
    val selectedSalon: PharmacyItem? = null,
    val selectedPackage: String = "Full",
    val isPrepExpanded: Boolean = true,
    val activeSearchRadiusKm: Int = 20,
    val isExpandedRange: Boolean = false
) {
    val activeCityName: String
        get() = userLocation?.city?.takeIf { it.isNotBlank() }
            ?: activeCity.ifBlank { fallbackCity.substringBefore(",").trim() }

    val isRadiusFilterActive: Boolean
        get() = selectedDistancePharmacyFilter.radiusKm != null
}

class PharmacyViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository(),
    private val placesSource: GooglePlacesDiscoverySource = GooglePlacesDiscoverySource(BuildConfig.MAPS_API_KEY)
) : ViewModel() {

    private val _uiState = MutableStateFlow(PharmacyUiState())
    val uiState: StateFlow<PharmacyUiState> = _uiState.asStateFlow()

    private var locationTrackingJob: Job? = null
    private var hasSyncedCurrentZone = false

    private var firestoreShops: List<PharmacyItem> = emptyList()
    private var googleShops: List<PharmacyItem> = emptyList()
    private var userLat: Double? = null
    private var userLng: Double? = null
    private var lastFetchedCoords: Pair<Double, Double>? = null
    private var isSyncingPharmacy = false

    init {
        observePharmacyShops()
    }

    private fun observePharmacyShops() {
        viewModelScope.launch {
            repository.getPharmacyShops1().collect { result ->
                result.onSuccess { list ->
                    firestoreShops = list.filter { it.isActive }.distinctBy { it.id }
                    Log.d("PharmacyDebug1", "raw=${list.size}, active=${list.count { it.isActive }}, distinctFirestore=${firestoreShops.size}")
                    mergeAndPublish(isLoading = false, errorMessage = null)
                }.onFailure { e ->
                    mergeAndPublish(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Unable to load nearby pharmacies"
                    )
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

        viewModelScope.launch {
            val currentShops = _uiState.value.allActivePharmacy
            val enriched = currentShops.map { shop ->
                if (shop.latitude != 0.0 && shop.longitude != 0.0) {
                    shop
                } else {
                    val query = listOf(shop.address, shop.city)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    val resolved = LocationHelper.resolveClinicCoordsFromAddress(
                        clinicId = shop.id,
                        fullAddress = query,
                        context = context
                    )
                    if (resolved != null) {
                        shop.copy(latitude = resolved.first, longitude = resolved.second)
                    } else {
                        shop
                    }
                }
            }
            firestoreShops = enriched.filter { it.id.isNotBlank() }
            mergeAndPublish(isLoading = _uiState.value.isLoading)
        }

        locationTrackingJob?.cancel()
        locationTrackingJob = viewModelScope.launch {
            var resolvedCity = ""
            LocationHelper.observeLiveLocationEverySecond(context).collect { liveGeo ->
                userLat = liveGeo.latitude
                userLng = liveGeo.longitude

                if (resolvedCity.isBlank()) {
                    val initialGeo = LocationHelper.fetchCurrentLocation(context)
                    resolvedCity = initialGeo?.city.orEmpty()
                }

                if (!hasSyncedCurrentZone) {
                    hasSyncedCurrentZone = true
                    syncNearbyPharmaciesFromGoogle(
                        latitude = liveGeo.latitude,
                        longitude = liveGeo.longitude
                    )
                    Log.d("PharmacySync", "GPS received: ${liveGeo.latitude}, ${liveGeo.longitude}")
                }

                val enrichedGeo = liveGeo.copy(
                    city = resolvedCity,
                    displayLabel = resolvedCity.ifBlank { "Current Location" }
                )

                _uiState.update { current ->
                    current.copy(
                        userLocation = enrichedGeo,
                        activeCity = resolvedCity.ifBlank { current.activeCity },
                        fallbackCity = resolvedCity.ifBlank { current.fallbackCity },
                        locationStatus = LocationStatus.GRANTED
                    )
                }
                mergeAndPublish(isLoading = false)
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

    fun syncNearbyPharmaciesFromGoogle(
        latitude: Double,
        longitude: Double,
        primaryRadiusMeters: Double = 20_000.0,
        maxFallbackRadiusMeters: Double = 100_000.0
    ) {
        if (isSyncingPharmacy) return
        if (latitude == 0.0 && longitude == 0.0) return

        userLat = latitude
        userLng = longitude
        mergeAndPublish(isLoading = _uiState.value.allActivePharmacy.isEmpty())

        val prev = lastFetchedCoords
        if (prev != null) {
            val movedMeters = FloatArray(1)
            Location.distanceBetween(prev.first, prev.second, latitude, longitude, movedMeters)
            if (movedMeters[0] < 1000f && googleShops.isNotEmpty()) return
        }
        lastFetchedCoords = Pair(latitude, longitude)
        isSyncingPharmacy = true

        viewModelScope.launch {
            var syncError: String? = null
            try {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }

                val primaryPlaces = placesSource
                    .searchNearbyPharmacies(latitude, longitude, primaryRadiusMeters)
                    .getOrDefault(emptyList())

                val hasLocalFirestoreShops = firestoreShops.any { shop ->
                    if (shop.latitude == 0.0 && shop.longitude == 0.0) false
                    else {
                        val d = FloatArray(1)
                        Location.distanceBetween(latitude, longitude, shop.latitude, shop.longitude, d)
                        d[0] <= primaryRadiusMeters
                    }
                }

                if (primaryPlaces.isNotEmpty() || hasLocalFirestoreShops) {
                    val mapped = primaryPlaces.map { it.toPharmacyItem() }
                    googleShops = mapped
                    if (mapped.isNotEmpty()) {
                        Log.d("PharmacySync", "Saving ${mapped.size} pharmacies to Firestore")
                        repository.saveDiscoveredPharmacies(mapped)
                    }
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (primaryRadiusMeters / 1000).toInt(),
                            isExpandedRange = false
                        )
                    }
                } else {
                    val expandedPlaces = placesSource
                        .searchNearbyPharmacies(latitude, longitude, maxFallbackRadiusMeters)
                        .getOrDefault(emptyList())
                    val mappedExpanded = expandedPlaces.map { it.toPharmacyItem() }
                    googleShops = mappedExpanded
                    if (mappedExpanded.isNotEmpty()) {
                        Log.d("PharmacySync", "Saving ${mappedExpanded.size} expanded pharmacies to Firestore")
                        repository.saveDiscoveredPharmacies(mappedExpanded)
                    }
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (maxFallbackRadiusMeters / 1000).toInt(),
                            isExpandedRange = expandedPlaces.isNotEmpty()
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("PharmacySync", "Sync failed: ${e.message}", e)
                syncError = e.localizedMessage ?: "Failed to sync nearby pharmacies"
            } finally {
                isSyncingPharmacy = false
                mergeAndPublish(isLoading = false, errorMessage = syncError)
            }
        }
    }

    private fun mergeAndPublish(isLoading: Boolean, errorMessage: String? = null) {
        val existingPlaceIds = firestoreShops
            .mapNotNull { it.placeId.takeIf(String::isNotBlank) }
            .toSet()

        val combined = (firestoreShops + googleShops.filter { it.placeId !in existingPlaceIds })
            .filter { it.isActive }
            .distinctBy { it.id }
        Log.d("PharmacyDebug2", "firestore=${firestoreShops.size}, google=${googleShops.size}, combined=${combined.size}")

        _uiState.update { current ->
            val city = current.activeCityName
            val displayed = computeDisplayedPharmacy(
                shops = combined,
                userLoc = current.userLocation,
                fallbackCity = city,
                distanceFilter = current.selectedDistanceFilter,
                attributeFilter = current.selectedAttributeFilter,
                query = current.searchQuery,
                sort = current.sortOption
            )
            Log.d("PharmacyDebug3", "distFilter=${current.selectedDistanceFilter}, attrFilter=${current.selectedAttributeFilter}, query='${current.searchQuery}', displayed=${displayed.size}")
            val filtered = displayed.map { it.pharmacy }

            current.copy(
                isLoading = isLoading,
                allActivePharmacy = combined,
                totalCountInCityOrApp = combined.size,
                filteredShops = filtered,
                filteredPharmacy = filtered,
                displayedPharmacy = displayed,
                errorMessage = errorMessage
            )
        }
    }

    private fun computeDisplayedPharmacy(
        shops: List<PharmacyItem>,
        userLoc: UserGeoLocation?,
        fallbackCity: String,
        distanceFilter: String,
        attributeFilter: String,
        query: String,
        sort: PharmacySortOption
    ): List<PharmacyWithDistance> {
        val enriched = shops.map { shop ->
            val distKm = DistanceUtils.calculateDistanceKm(
                userLat = userLoc?.latitude ?: userLat,
                userLng = userLoc?.longitude ?: userLng,
                clinicLat = shop.latitude,
                clinicLng = shop.longitude
            ) ?: shop.distanceKm.takeIf { it > 0.0 }

            PharmacyWithDistance(
                pharmacy = shop,
                distanceKm = distKm,
                formattedDistance = DistanceUtils.formatDistanceKm(
                    distKm,
                    if (shop.distanceKm > 0.0) "${shop.distanceKm} KM" else ""
                ),
//                formattedDistance = DistanceUtils.formatDistanceKm(distKm, "${shop.distanceKm} KM"),
                isVerified = shop.isVerified,
                isOpen = shop.isOpen
            )
        }

        val filtered = enriched.filter { item ->
            val shop = item.pharmacy
            val effectiveKm = item.distanceKm ?: shop.distanceKm

            val matchesDistance = when (distanceFilter) {
                "All", "Full List" -> true
                "Within 1 KM" -> effectiveKm in 0.0..1.0
                "Within 3 KM" -> effectiveKm in 0.0..3.0
                "Within 5 KM" -> effectiveKm in 0.0..5.0
                "Within 10 KM" -> effectiveKm in 0.0..10.0
                "Current City" -> fallbackCity.isBlank() ||
                        shop.city.equals(fallbackCity, ignoreCase = true) ||
                        shop.address.contains(fallbackCity, ignoreCase = true)
                else -> true
            }

            val matchesAttribute = when (attributeFilter) {
                "All" -> true
                "Verified" -> shop.isVerified
                "Home Delivery" -> shop.hasHomeDelivery
                "24/7 Open" -> shop.isOpen24x7
                "Vet Approved" -> shop.isVetApproved
                "Open Now" -> shop.isOpen
                else -> true
            }

            val matchesQuery = query.isBlank() ||
                    shop.name.contains(query, ignoreCase = true) ||
                    shop.address.contains(query, ignoreCase = true) ||
                    shop.city.contains(query, ignoreCase = true) ||
                    shop.availabilitySummary.contains(query, ignoreCase = true)

            matchesDistance && matchesAttribute && matchesQuery
        }

        return when (sort) {
            PharmacySortOption.NEAREST -> filtered.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            PharmacySortOption.HIGHEST_RATED -> filtered.sortedByDescending {
                it.pharmacy.rating?.toDoubleOrNull() ?: 0.0
            }
            PharmacySortOption.OPEN_NOW -> filtered.sortedByDescending { it.isOpen }
        }
    }

    private fun DiscoveredPharmacyPlaces.toPharmacyItem(): PharmacyItem {
        val computedKm = computeDistanceKm(latitude, longitude) ?: 0.0
        return PharmacyItem(
            id = placeId,
            placeId = placeId,
            name = shopName,
            address = fullAddress,
            city = city,
            phone = phone,
            rating = rating,
            reviewCount = reviewCount,
            distanceKm = computedKm,
            isOpen = isOpenNow,
            timings = openHours.ifBlank { "09:00 AM - 10:00 PM" },
            isVerified = false,
            isActive = true,
            availabilitySummary = availabilitySummary,
            latitude = latitude,
            longitude = longitude
        )
    }

    private fun computeDistanceKm(lat: Double, lng: Double): Double? {
        val uLat = userLat ?: return null
        val uLng = userLng ?: return null
        if (lat == 0.0 && lng == 0.0) return null
        val results = FloatArray(1)
        Location.distanceBetween(uLat, uLng, lat, lng, results)
        return (results[0] / 1000.0).let {
            String.format(Locale.US, "%.1f", it).toDouble()
        }
    }

    fun setLocationContext(locationLabel: String) {
        val city = locationLabel.substringBefore(",").trim()
        _uiState.update { current ->
            current.copy(
                activeCity = city,
                fallbackCity = city.ifBlank { current.fallbackCity }
            )
        }
        mergeAndPublish(isLoading = _uiState.value.isLoading)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        mergeAndPublish(isLoading = _uiState.value.isLoading)
    }

    fun onDistanceFilterSelect(filter: String) {
        _uiState.update { it.copy(selectedDistanceFilter = filter) }
        mergeAndPublish(isLoading = _uiState.value.isLoading)
    }

    fun onAttributeFilterSelect(filter: String) {
        _uiState.update { it.copy(selectedAttributeFilter = filter) }
        mergeAndPublish(isLoading = _uiState.value.isLoading)
    }

    fun resetAllFilters() {
        _uiState.update {
            it.copy(
                selectedDistanceFilter = "All",
                selectedAttributeFilter = "All",
                searchQuery = ""
            )
        }
        mergeAndPublish(isLoading = _uiState.value.isLoading)
    }

    fun onSortSelect(sortOption: PharmacySortOption) {
        _uiState.update { it.copy(sortOption = sortOption) }
        mergeAndPublish(isLoading = _uiState.value.isLoading)
    }

    fun onPrescriptionUploaded(uri: String) {
        _uiState.update { it.copy(prescriptionUri = uri) }
    }

    override fun onCleared() {
        super.onCleared()
        locationTrackingJob?.cancel()
    }
}