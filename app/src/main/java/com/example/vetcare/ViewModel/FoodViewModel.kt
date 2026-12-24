package com.example.vetcare.ViewModel

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.BuildConfig
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.PharmacyItem
import com.example.vetcare.data.remote.places.DiscoverPetFoodShop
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
import kotlin.text.isNotBlank


data class PetFoodWithDistance(
    val petFood: PetFoodItem,
    val distanceKm: Double?,
    val formattedDistance: String,
    val isVerified: Boolean = false,
    val isOpen: Boolean = false
)

data class PetFoodUiState(
    val isLoading: Boolean = true,
    val allShops: List<PetFoodItem> = emptyList(),
    val filteredShops: List<PetFoodItem> = emptyList(),
    val searchQuery: String = "",
    val activeCity: String = "",
    val allActiveShops: List<PetFoodItem> = emptyList(),
    val selectedDistanceFilter: String = "All",   // All, Within 1 KM, Within 3 KM, Within 5 KM, Within 10 KM, Current City
    val selectedAttributeFilter: String = "All",  // All, Verified Only, Home Delivery, Open Now, Dog Food, Cat Food, Treats, Puppy
    val selectedShop: PetFoodItem? = null,
    val errorMessage: String? = null,
    val fallbackCity: String = "-",
    val userLocation: UserGeoLocation? = null,
    val sortOption: PharmacySortOption = PharmacySortOption.NEAREST,
    val totalCountInCityOrApp: Int = 0,
    val filteredPetShop: List<PetFoodItem> = emptyList(),
    val displayedPetShop: List<PetFoodWithDistance> = emptyList(),
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
    val isExpandedRange: Boolean = false,
    val activeSearchRadiusKm: Int = 20,

    ) {
    val activeCityName: String
        get() = userLocation?.city?.takeIf { it.isNotBlank() }
            ?: activeCity.ifBlank { fallbackCity.substringBefore(",").trim() }
}

class PetFoodViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository(),
    private val placesSource: GooglePlacesDiscoverySource = GooglePlacesDiscoverySource(BuildConfig.MAPS_API_KEY)
) : ViewModel() {

    private val _uiState = MutableStateFlow(PetFoodUiState())
    val uiState: StateFlow<PetFoodUiState> = _uiState.asStateFlow()

    private var locationTrackingJob: Job? = null
    private var hasSyncedCurrentZone = false

    private var firestoreShops: List<PetFoodItem> = emptyList()
    private var googleShops: List<PetFoodItem> = emptyList()
    private var lastFetchedCoords: Pair<Double, Double>? = null
    private var isSyncingPharmacy = false

    private var userLat: Double? = null
    private var userLng: Double? = null
    private var userCity: String = ""

    init {
        fetchFoodShops()
    }

    private fun fetchFoodShops() {
        viewModelScope.launch {
            repository.getPetFoodShops().collect { result ->
                result.onSuccess { shops ->
                    firestoreShops = shops
                        .filter { it.isActive }
                        .distinctBy { it.id.ifBlank { it.placeId } }
                        .map { attachDistance(it) }

                    mergeAndPublish(isLoading = isSyncingPharmacy && firestoreShops.isEmpty() && googleShops.isEmpty())
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Failed to load pet food shops"
                        )
                    }
                }
            }
        }
    }

    fun updateUserLocation(lat: Double, lng: Double, city: String = "") {
        if (lat == 0.0 && lng == 0.0) return
        userLat = lat
        userLng = lng
        if (city.isNotBlank()) userCity = city

        _uiState.update { current ->
            val updatedAll = current.allShops.map { attachDistance(it) }
            current.copy(
                allShops = updatedAll,
                filteredShops = applyFilters(
                    list = updatedAll,
                    query = current.searchQuery,
                    distanceFilter = current.selectedDistanceFilter,
                    attributeFilter = current.selectedAttributeFilter
                )
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        mergeAndPublish(isLoading = false)
//        _uiState.update { current ->
//            current.copy(
//                searchQuery = query,
//                filteredShops = applyFilters(
//                    list = current.allShops,
//                    query = query,
//                    distanceFilter = current.selectedDistanceFilter,
//                    attributeFilter = current.selectedAttributeFilter
//                )
//            )
//        }
    }

    fun onDistanceFilterSelect(filter: String) {
        _uiState.update { it.copy(selectedDistanceFilter = filter) }
        mergeAndPublish(isLoading = false)
    }

    fun onAttributeFilterSelect(filter: String) {
        _uiState.update { it.copy(selectedAttributeFilter = filter) }
        mergeAndPublish(isLoading = false)
    }

    fun selectShopById(shopId: String) {
        val current = _uiState.value
        val shop = current.allActiveShops.find { it.id == shopId || it.placeId == shopId }
            ?: current.filteredShops.find { it.id == shopId || it.placeId == shopId }
            ?: current.allShops.find { it.id == shopId || it.placeId == shopId }
        _uiState.update { it.copy(selectedShop = shop) }
    }

    private fun attachDistance(shop: PetFoodItem): PetFoodItem {
        val uLat = userLat ?: return shop
        val uLng = userLng ?: return shop
        if (!shop.hasValidCoordinates) return shop
        val results = FloatArray(1)
        Location.distanceBetween(uLat, uLng, shop.latitude, shop.longitude, results)
        val km = results[0] / 1000.0
        return shop.copy(
            distanceKm = km,
            distance = String.format(Locale.US, "%.1f KM", km)
        )
    }

    private fun applyFilters(
        list: List<PetFoodItem>,
        query: String,
        distanceFilter: String,
        attributeFilter: String
    ): List<PetFoodItem> {
        return list.filter { shop ->
            val matchesDistance = when (distanceFilter) {
                "All" -> true
                "Within 1 KM" -> shop.distanceKm in 0.01..1.0
                "Within 3 KM" -> shop.distanceKm in 0.01..3.0
                "Within 5 KM" -> shop.distanceKm in 0.01..5.0
                "Within 10 KM" -> shop.distanceKm in 0.01..10.0
                "Current City" -> userCity.isBlank() ||
                        shop.city.equals(userCity, ignoreCase = true) ||
                        shop.address.contains(userCity, ignoreCase = true)

                else -> true
            }

            val matchesAttribute = when (attributeFilter) {
                "All" -> true
                "Verified" -> shop.isVerified
                "Home Delivery" -> shop.hasHomeDelivery
                "Open Now" -> shop.isOpen
                else -> shop.categories.any { it.equals(attributeFilter, ignoreCase = true) } ||
                        shop.availabilitySummary.contains(attributeFilter, ignoreCase = true)
            }

            val q = query.trim()
            val matchesQuery = q.isBlank() ||
                    shop.name.contains(q, ignoreCase = true) ||
                    shop.address.contains(q, ignoreCase = true) ||
                    shop.area.contains(q, ignoreCase = true) ||
                    shop.city.contains(q, ignoreCase = true) ||
                    shop.availabilitySummary.contains(q, ignoreCase = true)

            matchesDistance && matchesAttribute && matchesQuery
        }.sortedBy { if (it.distanceKm <= 0.0) Double.MAX_VALUE else it.distanceKm }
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

    private fun mergeAndPublish(isLoading: Boolean, errorMessage: String? = null) {
        val existingPlaceIds = firestoreShops
            .mapNotNull { it.placeId.takeIf(String::isNotBlank) }
            .toSet()

        val combined = (firestoreShops + googleShops.filter { it.placeId !in existingPlaceIds })
            .filter { it.isActive }
            .distinctBy { it.id }
        Log.d(
            "PetShopDebug2",
            "firestore=${firestoreShops.size}, google=${googleShops.size}, combined=${combined.size}"
        )

        _uiState.update { current ->
            val city = current.activeCityName
            val displayed = computeDisplayedFoodShop(
                shops = combined,
                userLoc = current.userLocation,
                fallbackCity = city,
                distanceFilter = current.selectedDistanceFilter,
                attributeFilter = current.selectedAttributeFilter,
                query = current.searchQuery,
                sort = current.sortOption
            )
            Log.d(
                "PetShopDebug3",
                "distFilter=${current.selectedDistanceFilter}, attrFilter=${current.selectedAttributeFilter}, query='${current.searchQuery}', displayed=${displayed.size}"
            )
            val filtered = displayed.map { it.petFood }

            current.copy(
                isLoading = isLoading,
                allActiveShops = combined,
                totalCountInCityOrApp = combined.size,
                filteredShops = filtered,
                filteredPetShop = filtered,
                displayedPetShop = displayed,
                errorMessage = errorMessage
            )
        }
    }

    private fun computeDisplayedFoodShop(
        shops: List<PetFoodItem>,
        userLoc: UserGeoLocation?,
        fallbackCity: String,
        distanceFilter: String,
        attributeFilter: String,
        query: String,
        sort: PharmacySortOption
    ): List<PetFoodWithDistance> {
        val enriched = shops.map { shop ->
            val distKm = DistanceUtils.calculateDistanceKm(
                userLat = userLoc?.latitude ?: userLat,
                userLng = userLoc?.longitude ?: userLng,
                clinicLat = shop.latitude,
                clinicLng = shop.longitude
            ) ?: shop.distanceKm.takeIf { it > 0.0 }

            PetFoodWithDistance(
                petFood = shop,
                distanceKm = distKm,
                formattedDistance = DistanceUtils.formatDistanceKm(
                    distKm,
                    if (shop.distanceKm > 0.0) "${shop.distanceKm} KM" else "--"
                ),
                isVerified = shop.isVerified,
                isOpen = shop.isOpen
            )
        }

        val filtered = enriched.filter { item ->
            val shop = item.petFood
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
                it.petFood.rating
            }

            PharmacySortOption.OPEN_NOW -> filtered.sortedByDescending { it.isOpen }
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
            val currentShops = _uiState.value.allActiveShops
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
//                mergeAndPublish(isLoading = false)
                mergeAndPublish(
                    isLoading = isSyncingPharmacy || (firestoreShops.isEmpty() && googleShops.isEmpty())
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
        mergeAndPublish(isLoading = _uiState.value.allActiveShops.isEmpty())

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
                    .searchNearbyPetFood(latitude, longitude, primaryRadiusMeters)
                    .getOrDefault(emptyList())

                val hasLocalFirestoreShops = firestoreShops.any { shop ->
                    if (shop.latitude == 0.0 && shop.longitude == 0.0) false
                    else {
                        val d = FloatArray(1)
                        Location.distanceBetween(
                            latitude,
                            longitude,
                            shop.latitude,
                            shop.longitude,
                            d
                        )
                        d[0] <= primaryRadiusMeters
                    }
                }

                if (primaryPlaces.isNotEmpty() || hasLocalFirestoreShops) {
                    val mapped = primaryPlaces.map { it.toPetShopItem() }
                    googleShops = mapped
                    if (mapped.isNotEmpty()) {
                        Log.d("PharmacySync", "Saving ${mapped.size} pharmacies to Firestore")
                        repository.saveDiscoveredPetShop(mapped)
                    }
                    _uiState.update {
                        it.copy(
                            activeSearchRadiusKm = (primaryRadiusMeters / 1000).toInt(),
                            isExpandedRange = false
                        )
                    }
                } else {
                    val expandedPlaces = placesSource
                        .searchNearbyPetFood(latitude, longitude, maxFallbackRadiusMeters)
                        .getOrDefault(emptyList())
                    val mappedExpanded = expandedPlaces.map { it.toPetShopItem() }
                    googleShops = mappedExpanded
                    if (mappedExpanded.isNotEmpty()) {
                        Log.d(
                            "PharmacySync",
                            "Saving ${mappedExpanded.size} expanded pharmacies to Firestore"
                        )
                        repository.saveDiscoveredPetShop(mappedExpanded)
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

    private fun DiscoverPetFoodShop.toPetShopItem(): PetFoodItem {
        val computedKm = computeDistanceKm(latitude, longitude) ?: 0.0
        return PetFoodItem(
            id = placeId,
            placeId = placeId,
            name = shopName,
            address = fullAddress,
            city = city,
            phone = phone,
            rating = rating,
            reviewCount = reviewCount,
            hasHomeDelivery = hasHomeDelivery,
            distanceKm = computedKm,
            isOpen = isOpenNow,
            timings = openHours.ifBlank { "09:00 AM - 10:00 PM" },
            isVerified = false,
            isActive = true,
//            availabilitySummary = availabilitySummary,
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

    fun stopLiveLocationTracking() {
        locationTrackingJob?.cancel()
        locationTrackingJob = null
    }

    override fun onCleared() {
        stopLiveLocationTracking()
        super.onCleared()
    }
}