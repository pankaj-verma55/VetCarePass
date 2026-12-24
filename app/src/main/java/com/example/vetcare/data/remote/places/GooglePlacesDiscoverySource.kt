package com.example.vetcare.data.remote.places

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Keywords that identify veterinary hospitals (add or remove words as needed)
val hospitalKeywords = listOf(
    "hospital",
    "medical center",
    "medical centre",
    "polyclinic",
    "multi-specialty",
    "multispecialty",
    "animal health",
    "vet care center"
)

// Must match BOTH a pet subject word AND a grooming service word, while avoiding human salons
private val petSubjectKeywords = listOf(
    "pet", "pets", "dog", "dogs", "cat", "cats",
    "puppy", "puppies", "kitten", "paw", "paws",
    "fur", "furry", "tail", "tails", "canine", "feline",
    "woof", "bark", "meow", "vet"
)

private val groomingServiceKeywords = listOf(
    "groom", "grooming", "spa", "salon", "saloon",
    "parlour", "parlor", "bath", "wash", "styling",
    "trim", "clip", "studio", "kennel", "care"
)

private val humanSalonBlocklist = listOf(
    "gents", "ladies", "bridal", "makeup", "makeover",
    "unisex", "men's", "mens", "women's", "womens",
    "barber", "tattoo", "facial", "beauty parlour", "beauty parlor"
)

// Add these right below humanSalonBlocklist in GooglePlacesDiscoverySource.kt:
private val boardingServiceKeywords = listOf(
    "boarding", "hostel", "daycare", "day care", "kennel",
    "kennels", "resort", "creche", "sitter", "home stay",
    "homestay", "pet stay", "pet hotel", "cattery", "lodge"
)

private val humanHotelBlocklist = listOf(
    "oyorooms", "oyo", "treebo", "fabhotel", "banquet",
    "guest house", "pg for", "boys hostel", "girls hostel",
    "wedding", "restaurant", "cafe", "dhaba"
)

private val pharmacyKeywords = listOf(
    "pharmacy", "pharma", "medico", "medicos", "medical",
    "chemist", "drug", "druggist", "dispensary", "vet meds",
    "pet medicine", "veterinary pharmacy"
)

private val humanPharmacyBlocklist = listOf(
    "ayurvedic", "homeopathy", "jan aushadhi", "apollo human",
    "optical", "eyewear", "dental clinic"
)

private val petFoodKeywords = listOf(
    "food", "feed", "feeds", "nutrition", "diet", "treats",
    "supplies", "store", "shop", "mart", "world", "zone",
    "house", "hub", "emporium", "bazaar", "corner", "accessories"
)

private val humanFoodBlocklist = listOf(
    "grocery", "supermarket", "kirana", "restaurant", "cafe",
    "bakery", "sweets", "dhaba", "hotel", "meat shop",
    "butcher", "dairy", "vegetable", "fruit"
)

fun isPetBoardingPlace(placeName: String): Boolean {
    val hasPetWord = petSubjectKeywords.any { placeName.contains(it, ignoreCase = true) }
    val hasBoardingWord = boardingServiceKeywords.any { placeName.contains(it, ignoreCase = true) }
    val isHumanHotel = humanHotelBlocklist.any { placeName.contains(it, ignoreCase = true) }
    return hasPetWord && hasBoardingWord && !isHumanHotel
}

fun isPetGroomingShop(placeName: String): Boolean {
    val hasPetWord = petSubjectKeywords.any { placeName.contains(it, ignoreCase = true) }
    val hasGroomingWord = groomingServiceKeywords.any { placeName.contains(it, ignoreCase = true) }
    val isHumanSalon = humanSalonBlocklist.any { placeName.contains(it, ignoreCase = true) }
    return hasPetWord && hasGroomingWord && !isHumanSalon
}

fun isPetPharmacyShop(placeName: String): Boolean {
    val hasPharmacyWord = pharmacyKeywords.any { placeName.contains(it, ignoreCase = true) }
    val hasPetWord = petSubjectKeywords.any { placeName.contains(it, ignoreCase = true) }
    val isExcluded = humanPharmacyBlocklist.any { placeName.contains(it, ignoreCase = true) }
    return hasPharmacyWord && hasPetWord && !isExcluded
}

fun isPetFoodShop(placeName: String): Boolean {
    val hasPetWord = petSubjectKeywords.any { placeName.contains(it, ignoreCase = true) }
    val hasFoodOrStoreWord = petFoodKeywords.any { placeName.contains(it, ignoreCase = true) }
    val isHumanFoodStore = humanFoodBlocklist.any { placeName.contains(it, ignoreCase = true) }
    return hasPetWord && hasFoodOrStoreWord && !isHumanFoodStore
}
class GooglePlacesDiscoverySource(
    private val apiKey: String
) : DiscoverySource {

    override suspend fun searchNearbyClinics(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double
    ): Result<List<DiscoveredClinicDto>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            Log.e("GooglePlaces", "MAPS_API_KEY is blank! Check local.properties and rebuild.")
            return@withContext Result.success(emptyList())
        }

        val url = URL("https://places.googleapis.com/v1/places:searchNearby")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress," +
                        "places.addressComponents,places.location,places.internationalPhoneNumber," +
                        "places.rating,places.userRatingCount,places.regularOpeningHours"
            )
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
        }

        try {
            val body = JSONObject().apply {
                // 1. Restrict to places whose PRIMARY type is veterinary_care
                put("includedPrimaryTypes", JSONArray().put("veterinary_care"))
                put("maxResultCount", 20)
                put("locationRestriction", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", radiusMeters)
                    })
                })
            }

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                val errorBody = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("GooglePlaces", "HTTP $responseCode: $errorBody")
                return@withContext Result.failure(Exception("Places API ($responseCode): $errorBody"))
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val places = root.optJSONArray("places") ?: JSONArray()
            val results = mutableListOf<DiscoveredClinicDto>()

            for (i in 0 until places.length()) {
                val p = places.optJSONObject(i) ?: continue
                val placeId = p.optString("id", "")
                if (placeId.isBlank()) continue

                val clinicName = p.optJSONObject("displayName")?.optString("text", "").orEmpty()

                // 2. Keep ONLY veterinary hospitals; skip general clinics/shops
                val isHospital = hospitalKeywords.any { keyword ->
                    clinicName.contains(keyword, ignoreCase = true)
                }
                if (!isHospital) {
                    Log.d("GooglePlaces", "Skipped non-hospital entry: $clinicName")
                    continue
                }

                val (city, countryCode) = parseLocalityAndCountry(p.optJSONArray("addressComponents"))
                val loc = p.optJSONObject("location")

                results.add(
                    DiscoveredClinicDto(
                        placeId = placeId,
                        clinicName = clinicName,
                        fullAddress = p.optString("formattedAddress", ""),
                        city = city,
                        countryCode = countryCode,
                        latitude = loc?.optDouble("latitude") ?: 0.0,
                        longitude = loc?.optDouble("longitude") ?: 0.0,
                        phone = p.optString("internationalPhoneNumber", ""),
                        rating = p.optDouble("rating", 4.5).toString(),
                        reviewCount = p.optInt("userRatingCount", 0),
                        openHours = p.optJSONObject("regularOpeningHours")
                            ?.optJSONArray("weekdayDescriptions")?.optString(0, "").orEmpty()
                    )
                )
            }

            Log.d("GooglePlaces", "Fetched ${results.size} nearby clinics from Google Places API")
            Result.success(results)
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Network/Parsing error: ${e.message}", e)
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun searchNearbyGrooming(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double
    ): Result<List<DiscoveredGroomingPlaces>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            Log.e("GooglePlaces", "MAPS_API_KEY is blank! Check local.properties and rebuild.")
            return@withContext Result.success(emptyList())
        }

        val url = URL("https://places.googleapis.com/v1/places:searchText")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress," +
                        "places.addressComponents,places.location,places.internationalPhoneNumber," +
                        "places.rating,places.userRatingCount,places.regularOpeningHours"
            )
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
        }

        try {
            val body = JSONObject().apply {
                put("textQuery", "pet grooming salon")
                put("maxResultCount", 20)
                put("locationBias", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", radiusMeters)
                    })
                })
            }

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                val errorBody = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("GooglePlaces", "Grooming HTTP $responseCode: $errorBody")
                return@withContext Result.failure(Exception("Places API ($responseCode): $errorBody"))
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val places = root.optJSONArray("places") ?: JSONArray()
            val results = mutableListOf<DiscoveredGroomingPlaces>()

            for (i in 0 until places.length()) {
                val p = places.optJSONObject(i) ?: continue
                val placeId = p.optString("id", "")
                if (placeId.isBlank()) continue

                val salonName = p.optJSONObject("displayName")?.optString("text", "").orEmpty()
                if (!isPetGroomingShop(salonName)) {
                    Log.d("GooglePlaces", "Skipped non-pet-grooming entry: $salonName")
                    continue
                }

                val (city, countryCode) = parseLocalityAndCountry(p.optJSONArray("addressComponents"))
                val loc = p.optJSONObject("location")

                results.add(
                    DiscoveredGroomingPlaces(
                        placeId = placeId,
                        salonName = salonName,
                        fullAddress = p.optString("formattedAddress", ""),
                        city = city,
                        countryCode = countryCode,
                        latitude = loc?.optDouble("latitude") ?: 0.0,
                        longitude = loc?.optDouble("longitude") ?: 0.0,
                        phone = p.optString("internationalPhoneNumber", ""),
                        rating = p.optDouble("rating", 4.5).toString(),
                        reviewCount = p.optInt("userRatingCount", 0),
                        openHours = p.optJSONObject("regularOpeningHours")
                            ?.optJSONArray("weekdayDescriptions")?.optString(0, "").orEmpty()
                    )
                )
            }

            Log.d("GooglePlaces", "Step 1 - API returned ${results.size} nearby pet grooming shops")
            Result.success(results)
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Grooming network/parsing error: ${e.message}", e)
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun searchNearbyBoarding(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double
    ): Result<List<DiscoverBoardingPlaces>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            Log.e("GooglePlaces", "MAPS_API_KEY is blank! Check local.properties and rebuild.")
            return@withContext Result.success(emptyList())
        }

        val url = URL("https://places.googleapis.com/v1/places:searchText")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress," +
                        "places.addressComponents,places.location,places.internationalPhoneNumber," +
                        "places.rating,places.userRatingCount,places.regularOpeningHours"
            )
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
        }

        try {
            val body = JSONObject().apply {
                put("textQuery", "pet boarding hostel daycare kennel")
                put("maxResultCount", 20)
                put("locationBias", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", radiusMeters)
                    })
                })
            }

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                val errorBody = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("GooglePlaces", "Boarding HTTP $responseCode: $errorBody")
                return@withContext Result.failure(Exception("Places API ($responseCode): $errorBody"))
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val places = root.optJSONArray("places") ?: JSONArray()
            val results = mutableListOf<DiscoverBoardingPlaces>()


            for (i in 0 until places.length()) {
                val p = places.optJSONObject(i) ?: continue
                val placeId = p.optString("id", "")
                if (placeId.isBlank()) continue

                val boardingName = p.optJSONObject("displayName")?.optString("text", "").orEmpty()
                if (!isPetBoardingPlace(boardingName)) {
                    Log.d("GooglePlaces", "Skipped non-pet-boarding entry: $boardingName")
                    continue
                }

                val (city, countryCode) = parseLocalityAndCountry(p.optJSONArray("addressComponents"))
                val loc = p.optJSONObject("location")

                results.add(
                    DiscoverBoardingPlaces(
                        placeId = placeId,
                        salonName = boardingName,
                        fullAddress = p.optString("formattedAddress", ""),
                        city = city,
                        countryCode = countryCode,
                        latitude = loc?.optDouble("latitude") ?: 0.0,
                        longitude = loc?.optDouble("longitude") ?: 0.0,
                        phone = p.optString("internationalPhoneNumber", ""),
                        rating = p.optDouble("rating", 4.5).toString(),
                        reviewCount = p.optInt("userRatingCount", 0),
                        openHours = p.optJSONObject("regularOpeningHours")
                            ?.optJSONArray("weekdayDescriptions")?.optString(0, "").orEmpty()
                    )
                )
            }

            Log.d("GooglePlaces", "Boarding Step 1 - API returned ${results.size} nearby pet boarding places")
            Result.success(results)
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Boarding network/parsing error: ${e.message}", e)
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun searchNearbyPharmacies(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double
    ): Result<List<DiscoveredPharmacyPlaces>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            Log.e("GooglePlaces", "MAPS_API_KEY is blank! Check local.properties and rebuild.")
            return@withContext Result.success(emptyList())
        }

        val url = URL("https://places.googleapis.com/v1/places:searchText")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress," +
                        "places.addressComponents,places.location,places.internationalPhoneNumber," +
                        "places.rating,places.userRatingCount,places.regularOpeningHours," +
                        "places.currentOpeningHours.openNow"
            )
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
        }

        try {
            val body = JSONObject().apply {
                put("textQuery", "veterinary pharmacy pet medicine store")
                put("maxResultCount", 20)
                put("locationBias", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", radiusMeters.coerceIn(1_000.0, 50_000.0))
                    })
                })
            }

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                val errorBody = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("GooglePlaces", "Pharmacy HTTP $responseCode: $errorBody")
                return@withContext Result.failure(Exception("Places API ($responseCode): $errorBody"))
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val places = root.optJSONArray("places") ?: JSONArray()
            val results = mutableListOf<DiscoveredPharmacyPlaces>()

            for (i in 0 until places.length()) {
                val p = places.optJSONObject(i) ?: continue
                val placeId = p.optString("id", "")
                if (placeId.isBlank()) continue

                val shopName = p.optJSONObject("displayName")?.optString("text", "").orEmpty()
                if (!isPetPharmacyShop(shopName)) {
                    Log.d("GooglePlaces", "Skipped non-pet-pharmacy entry: $shopName")
                    continue
                }

                val (city, countryCode) = parseLocalityAndCountry(p.optJSONArray("addressComponents"))
                val loc = p.optJSONObject("location")
                val currentHours = p.optJSONObject("currentOpeningHours")
                val openNow = if (currentHours != null && currentHours.has("openNow")) {
                    currentHours.optBoolean("openNow")
                } else {
                    true
                }

                results.add(
                    DiscoveredPharmacyPlaces(
                        placeId = placeId,
                        shopName = shopName,
                        fullAddress = p.optString("formattedAddress", ""),
                        city = city,
                        countryCode = countryCode,
                        latitude = loc?.optDouble("latitude") ?: 0.0,
                        longitude = loc?.optDouble("longitude") ?: 0.0,
                        phone = p.optString("internationalPhoneNumber", ""),
                        rating = p.optDouble("rating", 4.5).toString(),
                        reviewCount = p.optInt("userRatingCount", 0),
                        openHours = p.optJSONObject("regularOpeningHours")
                            ?.optJSONArray("weekdayDescriptions")?.optString(0, "").orEmpty(),
                        isOpenNow = openNow
                    )
                )
            }

            Log.d("GooglePlaces", "Pharmacy - API returned ${results.size} nearby pet pharmacies")
            Result.success(results)
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Pharmacy network/parsing error: ${e.message}", e)
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun searchNearbyPetFood(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double
    ): Result<List<DiscoverPetFoodShop>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            Log.e("GooglePlaces", "MAPS_API_KEY is blank! Check local.properties and rebuild.")
            return@withContext Result.success(emptyList())
        }

        val url = URL("https://places.googleapis.com/v1/places:searchText")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress," +
                        "places.addressComponents,places.location,places.internationalPhoneNumber," +
                        "places.rating,places.userRatingCount,places.regularOpeningHours," +
                        "places.currentOpeningHours.openNow"
            )
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
        }

        try {
            val body = JSONObject().apply {
                put("textQuery", "veterinary pharmacy pet medicine store")
                put("maxResultCount", 20)
                put("locationBias", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", radiusMeters.coerceIn(1_000.0, 50_000.0))
                    })
                })
            }

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                val errorBody = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                Log.e("GooglePlaces", "Pharmacy HTTP $responseCode: $errorBody")
                return@withContext Result.failure(Exception("Places API ($responseCode): $errorBody"))
            }

            val root = JSONObject(conn.inputStream.bufferedReader().readText())
            val places = root.optJSONArray("places") ?: JSONArray()
            val results = mutableListOf<DiscoverPetFoodShop>()

            for (i in 0 until places.length()) {
                val p = places.optJSONObject(i) ?: continue
                val placeId = p.optString("id", "")
                if (placeId.isBlank()) continue

                val shopName = p.optJSONObject("displayName")?.optString("text", "").orEmpty()
                if (!isPetFoodShop(shopName)) {
                    Log.d("GooglePlaces", "Skipped non-pet-pharmacy entry: $shopName")
                    continue
                }

                val (city, countryCode) = parseLocalityAndCountry(p.optJSONArray("addressComponents"))
                val loc = p.optJSONObject("location")
                val currentHours = p.optJSONObject("currentOpeningHours")
                val openNow = if (currentHours != null && currentHours.has("openNow")) {
                    currentHours.optBoolean("openNow")
                } else {
                    true
                }

                results.add(
                    DiscoverPetFoodShop(
                        placeId = placeId,
                        shopName = shopName,
                        fullAddress = p.optString("formattedAddress", ""),
                        city = city,
                        countryCode = countryCode,
                        latitude = loc?.optDouble("latitude") ?: 0.0,
                        longitude = loc?.optDouble("longitude") ?: 0.0,
                        phone = p.optString("internationalPhoneNumber", ""),
                        rating = p.optDouble("rating", 4.5).toString(),
                        hasHomeDelivery = p.optBoolean("hasHomeDelivery", false),
                        reviewCount = p.optInt("userRatingCount", 0),
                        openHours = p.optJSONObject("regularOpeningHours")
                            ?.optJSONArray("weekdayDescriptions")?.optString(0, "").orEmpty(),
                        isOpenNow = openNow
                    )
                )
            }

            Log.d("GooglePlaces", "Pharmacy - API returned ${results.size} nearby pet pharmacies")
            Result.success(results)
        } catch (e: Exception) {
            Log.e("GooglePlaces", "Pharmacy network/parsing error: ${e.message}", e)
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseLocalityAndCountry(components: JSONArray?): Pair<String, String> {
        if (components == null) return Pair("", "")
        var city = ""
        var country = ""
        for (i in 0 until components.length()) {
            val comp = components.optJSONObject(i) ?: continue
            val types = comp.optJSONArray("types") ?: continue
            val typeList = (0 until types.length()).map { types.optString(it) }
            if ("locality" in typeList && city.isBlank()) {
                city = comp.optString("longText", "")
            } else if ("administrative_area_level_2" in typeList && city.isBlank()) {
                city = comp.optString("longText", "")
            }
            if ("country" in typeList) {
                country = comp.optString("shortText", "")
            }
        }
        return Pair(city, country)
    }

//    override suspend fun searchNearbyGrooming(
//        latitude: Double,
//        longitude: Double,
//        radiusMeters: Double
//    ): Result<List<DiscoveredGroomingPlaces>> {
//        TODO("Not yet implemented")
//    }

}