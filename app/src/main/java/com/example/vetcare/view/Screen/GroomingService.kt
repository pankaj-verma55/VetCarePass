package com.example.vetcare.view.Screen

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vetcare.ViewModel.DistanceFilterOption
import com.example.vetcare.ViewModel.GroomingViewModel
import com.example.vetcare.ViewModel.SortOption
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.IntentUtils
import com.example.vetcare.utils.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroomingService(
    viewModel: GroomingViewModel = viewModel(),
    locationLabel: String = "Current Location", // [MODIFIED] Default to Current Location
    userLatitude: Double = 0.0, // [ADDED] User latitude from AppNavigation
    userLongitude: Double = 0.0, // [ADDED] User longitude from AppNavigation
    onBackClick: () -> Unit,
    onBookGroomingClick: (GroomingSalonItem, String, String, Int) -> Unit,
    onCallClick: (String) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // [ADDED] Automatically trigger Google Places grooming discovery when location is available
    LaunchedEffect(userLatitude, userLongitude) {
        if (userLatitude != 0.0 || userLongitude != 0.0) {
            viewModel.syncNearbyGroomingFromGoogle(userLatitude, userLongitude)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.startLiveLocationTracking(context)
        } else {
            viewModel.onPermissionResult(context, false)
        }
    }
    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            viewModel.startLiveLocationTracking(context)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val radiusOptions = listOf("Within 1 KM", "Within 3 KM", "Within 5 KM", "Within 10 KM", "Current City", "Full List")
    val categories = listOf("All", "Verified", "Full Grooming", "Bath & Brush", "Nail Trim", "Home Service")
    val sortOptions = listOf("Nearest First", "Top Rated", "Lowest Price")

    var selectedRadius by remember { mutableStateOf("Current City") }
    var selectedSort by remember { mutableStateOf("Nearest First") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showPreferenceDialog by remember { mutableStateOf(false) }

    // Apply distance radius filter & sorting on top of ViewModel's filtered salons
    val displayedSalons = remember(uiState.filteredSalons, selectedRadius, selectedSort) {
        val maxKm = when (selectedRadius) {
            "Within 1 KM" -> 1.0
            "Within 3 KM" -> 3.0
            "Within 5 KM" -> 5.0
            "Within 10 KM" -> 10.0
            "Within 20 KM" -> 20.0
            else -> null
        }

        val radiusFiltered = if (maxKm == null) {
            uiState.filteredSalons
        } else {
            uiState.filteredSalons.filter { salon ->
                val km = parseDistanceKm(salon.distance)
                km != null && km <= maxKm
            }
        }

        when (selectedSort) {
            "Top Rated" -> radiusFiltered.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            // [MODIFIED] Use effectiveStartingPrice so both startingPrice and basePriceMedium work
            "Lowest Price" -> radiusFiltered.sortedBy {
                if (it.effectiveStartingPrice > 0) it.effectiveStartingPrice else Int.MAX_VALUE
            }
            else -> radiusFiltered.sortedBy { parseDistanceKm(it.distance) ?: Double.MAX_VALUE }
        }
    }

    var verificationDialog by remember { mutableStateOf<GroomingSalonItem?>(null) }

//    val sortOptions = listOf(
//        "Nearest First" to SortOption.NEAREST_FIRST,
//        "Top Rated" to SortOption.TOP_RATED,
//        "Lowest Price" to SortOption.LOWEST_RATING
//    )

    Scaffold(
        modifier = Modifier.systemBarsPadding(),
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                    Text(
                        text = "Pet Grooming",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE0F2F1)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = locationLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0F766E),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Search Bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search grooming salons, bath, haircut...",
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    unfocusedBorderColor = Color(0xFFE2E8F0),
                    focusedBorderColor = Color(0xFF0F766E)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .height(48.dp)
            )

            // 2. Service Mode & Pet Size Selector Banner
//            Surface(
//                onClick = { showPreferenceDialog = true },
//                shape = RoundedCornerShape(12.dp),
//                color = Color(0xFFD9F2EC),
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(horizontal = 12.dp, vertical = 2.dp)
//            ) {
//                Row(
//                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
//                    verticalAlignment = Alignment.CenterVertically,
//                    horizontalArrangement = Arrangement.SpaceBetween
//                ) {
//                    Text(
//                        text = "${uiState.serviceMode} • ${uiState.petTypeAndSize}",
//                        fontSize = 12.sp,
//                        fontWeight = FontWeight.SemiBold,
//                        color = Color(0xFF0F172A),
//                        maxLines = 1,
//                        overflow = TextOverflow.Ellipsis,
//                        modifier = Modifier.weight(1f)
//                    )
//                    Icon(
//                        imageVector = Icons.Default.Tune,
//                        contentDescription = "Change Service Mode or Pet Size",
//                        tint = Color(0xFF0F766E),
//                        modifier = Modifier.size(18.dp)
//                    )
//                }
//            }

            // 3. Distance Radius Filter Chips (Within 1 KM, Within 3 KM, Within 5 KM, Within 10 KM)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(radiusOptions) { radius ->
                    val isSelected = selectedRadius == radius
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedRadius = radius },
                        label = {
                            Text(
                                text = radius,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DarkBlue,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = DarkBlue
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFCBD5E1)
                        )
                    )
                }

                items(DistanceFilterOption.entries) { option ->
                    val isSelected = uiState.selectedDistanceGroomingFilter == option
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (option.radiusKm != null && uiState.userLocation == null) {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                            viewModel.onDistanceFilterSelect(option)
                        },
                        label = {
                            Text(
                                text = option.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0F766E),
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF334155)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFCBD5E1)
                        )
                    )
                }
            }

            // 4. Service Category Filter Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    val isSelected = uiState.selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onCategorySelect(category) },
                        label = {
                            Text(
                                text = category,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DarkBlue,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF334155)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFF0F766E)
                        )
                    )
                }
            }

            // 5. Found Count + Total Available Count + Sort Dropdown (Matches Veterinary Clinics)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${displayedSalons.size} Salons Found",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkBlue
                    )
                    Text(
                        text = "${uiState.allSalons.size} grooming salons available in total",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }

                Box {
                    Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = null,
                                tint = DarkBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = selectedSort,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkBlue
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = Color.White
                    ) {
                        sortOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontSize = 13.sp,
                                        fontWeight = if (option == selectedSort) FontWeight.Bold else FontWeight.Normal,
                                        color = DarkBlue
                                    )
                                },
                                onClick = {
                                    selectedSort = option
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // 6. Grooming Salons List
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF0F766E))
                }
            } else if (displayedSalons.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No grooming salons found for the selected distance or filter.",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B)
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = displayedSalons,
                        key = { it.id.ifBlank { it.placeId.ifBlank { it.hashCode().toString() } } }
                    ) { salon ->
                        GroomingSalonCard(
                            salon = salon,
                            formattedDistance = salon.distance,
                            onCallClick = { onCallClick(salon.phone) },
                            onDirectionClick = {
                                // [MODIFIED] Use displayAddress so both Google Places and Firestore addresses work
                                val target = listOf(salon.displaySalonName, salon.displayAddress)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                                    .ifBlank { "${salon.latitude},${salon.longitude}" }
                                IntentUtils.openGoogleMapsDirections(context, target)
                            },
                            onViewDetailsClick = {
                                onBookGroomingClick(salon, "Full Grooming", "Salon Visit", 4)
                            },
                            onVerificationClick = { verificationDialog = salon }
                        )
                    }
                }
            }
        }
    }
    verificationDialog?.let { selected ->
        AlertDialog(
            onDismissRequest = { verificationDialog = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = if (selected.isVerified) "Verified Grooming Studio" else "Unverified Listing",
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (selected.isVerified) {
                        "This grooming studio's hygiene standards, address, and service details have been verified by the VetCare Pass team."
                    } else {
                        "This grooming salon was auto-discovered nearby and is awaiting verification by the VetCare Pass team. Please call or message ahead to confirm slot availability."
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                TextButton(onClick = { verificationDialog = null }) {
                    Text("Got it", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Pet Size & Service Mode Selector Dialog
    if (showPreferenceDialog) {
        val modes = listOf("Home Grooming", "Salon Visit")
        val petSizes = listOf("Dog (Small)", "Dog (Medium)", "Dog (Large)", "Dog (Giant)", "Cat")
        var selectedMode by remember { mutableStateOf(uiState.serviceMode) }
        var selectedPet by remember { mutableStateOf(uiState.petTypeAndSize) }

        AlertDialog(
            onDismissRequest = { showPreferenceDialog = false },
            title = { Text("Grooming Preferences", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Service Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        modes.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Pet Type & Size", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                    petSizes.chunked(2).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { pet ->
                                FilterChip(
                                    selected = selectedPet == pet,
                                    onClick = { selectedPet = pet },
                                    label = { Text(pet, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateServicePreferences(selectedMode, selectedPet)
                        showPreferenceDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F))
                ) {
                    Text("Update Prices")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPreferenceDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun parseDistanceKm(distanceText: String): Double? {
    val clean = distanceText.trim().lowercase()
    if (clean.isBlank()) return null
    val numeric = Regex("""(\d+(\.\d+)?)""").find(clean)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        ?: return null
    return if (clean.contains("m") && !clean.contains("km")) {
        numeric / 1000.0
    } else {
        numeric
    }
}