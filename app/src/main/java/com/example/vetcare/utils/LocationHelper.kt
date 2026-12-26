package com.example.vetcare.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import android.os.Looper
import com.google.android.gms.location.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.ConcurrentHashMap

data class UserGeoLocation(
    val latitude: Double,
    val longitude: Double,
    val city: String = "",
    val state: String = "",
    val displayLabel: String = ""
)

object LocationHelper {

    private val clinicCoordsCache = ConcurrentHashMap<String, Pair<Double, Double>>()

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isGpsEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    /**
     * Continuously emits the user's live GPS location every 1 second (1000 ms)
     * as the user moves from one place to another. 100% free (uses device GPS).
     */
    @SuppressLint("MissingPermission")
    fun observeLiveLocationEverySecond(context: Context): Flow<UserGeoLocation> = callbackFlow {
        if (!hasLocationPermission(context) || !isGpsEnabled(context)) {
            close()
            return@callbackFlow
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        // Emit cached location immediately so distance appears with 0ms delay
        fusedClient.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                trySend(UserGeoLocation(loc.latitude, loc.longitude))
            }
        }

        // Request live updates every 1000 ms (1 second)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(1f) // Emits whenever user moves >= 1 meter
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    UserGeoLocation(
                        latitude = loc.latitude,
                        longitude = loc.longitude
                    )
                )
            }
        }

        fusedClient.requestLocationUpdates(
            locationRequest,
            callback,
            Looper.getMainLooper()
        )

        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }

    /**
     * Converts a clinic's text address (e.g. "Sector 11, Panchkula") to (lat, lng)
     * using Android's free on-device Geocoder when admin didn't enter coordinates.
     */
    @Suppress("DEPRECATION")
    suspend fun resolveClinicCoordsFromAddress(
        clinicId: String,
        fullAddress: String,
        context: Context
    ): Pair<Double, Double>? {
        if (fullAddress.isBlank()) return null
        clinicCoordsCache[clinicId]?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                val geocoder = Geocoder(context, Locale.getDefault())
                val coords = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(fullAddress, 1) { list ->
                            val first = list.firstOrNull()
                            cont.resume(first?.let { Pair(it.latitude, it.longitude) })
                        }
                    }
                } else {
                    geocoder.getFromLocationName(fullAddress, 1)?.firstOrNull()
                        ?.let { Pair(it.latitude, it.longitude) }
                }
                if (coords != null) {
                    clinicCoordsCache[clinicId] = coords
                }
                coords
            } catch (_: Exception) {
                null
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): UserGeoLocation? {
        if (!hasLocationPermission(context) || !isGpsEnabled(context)) return null

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        // 1. Try cached lastLocation first (instant, zero battery/network overhead)
        val cached = suspendCancellableCoroutine { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { cont.resume(null) }
        }

        // 2. If lastLocation is null, request a single fresh reading
        val location = cached ?: suspendCancellableCoroutine { cont ->
            val cts = CancellationTokenSource()
            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { cont.resume(null) }
            cont.invokeOnCancellation { cts.cancel() }
        } ?: return null

        val city = resolveCityName(context, location.latitude, location.longitude)
        val label = if (city.isNotBlank()) city else "Current Location"

        return UserGeoLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            city = city,
            displayLabel = label
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCityName(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext ""
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                        val addr = addresses.firstOrNull()
                        val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: ""
                        cont.resume(city)
                    }
                }
            } else {
                val addr = geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: ""
            }
        } catch (_: Exception) {
            ""
        }
    }
}