package com.example.vetcare.view.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.vetcare.ViewModel.VeterinaryViewModel
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.ui.theme.DarkBlue
import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.vetcare.ViewModel.*
import com.example.vetcare.utils.IntentUtils
import com.example.vetcare.utils.LocationHelper
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VeterinaryService(
    viewModel: VeterinaryViewModel = viewModel(),
    locationLabel: String = "Searching..",
    onBackClick: () -> Unit,
    onViewDetailsClick: (FirestoreClinicItem) -> Unit,
    onCallClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val specialties = listOf("All", "Verified", "General Vet", "Vaccination", "Surgery", "Dental")
    var showSortMenu by remember { mutableStateOf(false) }

    var verificationDialogClinic by remember { mutableStateOf<FirestoreClinicItem?>(null) }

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

    LaunchedEffect(locationLabel) {
        if (locationLabel.isNotBlank() && !locationLabel.startsWith("Searching", ignoreCase = true)) {
            viewModel.setFallbackLocationLabel(locationLabel)
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME &&
                LocationHelper.hasLocationPermission(context) &&
                LocationHelper.isGpsEnabled(context)
            ) {
                viewModel.startLiveLocationTracking(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopLiveLocationTracking()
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
    // ADD THIS right after LaunchedEffect(Unit) { ... }:
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopLiveLocationTracking()
        }
    }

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
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBackClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkBlue
                        )
                    }
                    Text(
                        text = "Veterinary Clinics",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Active Location Pill (tappable to refresh GPS)
                Surface(
                    onClick = { viewModel.startLiveLocationTracking(context) },
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE0F2F1)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.MyLocation,
                            contentDescription = "Refresh Location",
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(13.dp)
                        )
                        val pillText = listOfNotNull(
                            uiState.userLocation?.displayLabel?.takeIf { it.isNotBlank() },
                            uiState.activeCityName.takeIf { it.isNotBlank() && it != "-" },
                            locationLabel.takeIf { it.isNotBlank() && !it.startsWith("Searching", ignoreCase = true) }
                        ).firstOrNull() ?: "Detecting..."
                        Text(
                            text = pillText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0F766E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
            // 1. Search Bar (Clinic, Doctor, Specialty, City, Area)
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = {
                    Text(
                        "Search clinic, doctor, specialty, city...",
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

            // 2. Distance / City / Full List Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 2.dp)
            ) {
                items(DistanceFilterOption.entries) { option ->
                    val isSelected = uiState.selectedDistanceFilter == option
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

            // 3. Specialty Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                items(specialties) { specialty ->
                    val isSelected = uiState.selectedSpecialty == specialty
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onSpecialtySelect(specialty) },
                        label = {
                            Text(
                                text = specialty,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1E3A5F),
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

            // 4. Dual Result Counter + Sort Dropdown Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${uiState.filteredCount} Clinics Found",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${uiState.totalAvailableCount} clinics available in total",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1
                    )
                }

                Box {
                    Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort",
                                tint = DarkBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = uiState.selectedSortOption.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkBlue,
                                maxLines = 1
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = Color.White
                    ) {
                        SortOption.entries.forEach { sortOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sortOption.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (uiState.selectedSortOption == sortOption) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        color = if (uiState.selectedSortOption == sortOption) {
                                            Color(0xFF0F766E)
                                        } else {
                                            Color(0xFF1E293B)
                                        }
                                    )
                                },
                                onClick = {
                                    viewModel.onSortOptionSelect(sortOption)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // 5. Location Fallback Banner (when Permission Denied or GPS Off during radius filter)
            if (uiState.needsLocationBanner) {
                Surface(
                    color = Color(0xFFFEF3C7),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (uiState.locationStatus == LocationStatus.GPS_DISABLED) {
                                "GPS is off. Showing ${uiState.activeCityName} clinics."
                            } else {
                                "Location permission needed for KM distance."
                            },
                            fontSize = 11.sp,
                            color = Color(0xFF92400E),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (uiState.locationStatus == LocationStatus.GPS_DISABLED) {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (uiState.locationStatus == LocationStatus.GPS_DISABLED) "Turn On" else "Allow",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F766E)
                            )
                        }
                    }
                }
            }

            // 6. Listing Content
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF0F766E))
                    }
                }
                uiState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "Unable to load clinics",
                            color = Color(0xFFDC2626),
                            fontSize = 13.sp
                        )
                    }
                }
                uiState.displayedClinics.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No clinics match your current filter.",
                                color = Color(0xFF475569),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (uiState.selectedDistanceFilter != DistanceFilterOption.FULL_LIST) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.onDistanceFilterSelect(DistanceFilterOption.FULL_LIST)
                                    }
                                ) {
                                    Text("Show Full List (${uiState.totalAvailableCount})", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.displayedClinics,
                            key = { it.clinic.id }
                        ) { item ->
                            DiscoveryVetCard(
                                item = item,
                                onViewDetailsClick = { onViewDetailsClick(item.clinic) },
                                onVerificationBadgeClick = { verificationDialogClinic = item.clinic },
                                onCallClick = {
                                    if (item.clinic.phone.isNotBlank()) {
                                        IntentUtils.openDialer(context, item.clinic.phone)
                                        onCallClick(item.clinic.phone)
                                    }
                                },
                                onDirectionClick = {
//                                    val target = if (item.clinic.hasValidCoordinates) {
//                                        "${item.clinic.latitude},${item.clinic.longitude}"
//                                    } else {
//                                        item.clinic.direction.ifBlank { item.clinic.address }
//                                    }
                                    val target = listOf(item.clinic.displayClinicName, item.clinic.address)
                                        .filter { it.isNotBlank() }
                                        .joinToString(", ")
                                        .ifBlank { "${item.clinic.latitude},${item.clinic.longitude}" }
                                    IntentUtils.openGoogleMapsDirections(context, target)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    verificationDialogClinic?.let { selected ->
        AlertDialog(
            onDismissRequest = { verificationDialogClinic = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = if (selected.isVerified) "Verified Veterinary Hospital" else "Unverified Listing",
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (selected.isVerified) {
                        "This hospital's doctor credentials, address, and consultation details have been verified by the VetCare Pass team."
                    } else {
                        "This hospital was auto-discovered nearby and is currently awaiting verification by the VetCare Pass team. Please call ahead to confirm availability."
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                TextButton(onClick = { verificationDialogClinic = null }) {
                    Text("Got it", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun DiscoveryVetCard(
    item: ClinicWithDistance,
    onViewDetailsClick: () -> Unit,
    onVerificationBadgeClick: () -> Unit,
    onCallClick: () -> Unit,
    onDirectionClick: () -> Unit
) {
    val clinic = item.clinic
    var cardImageUrl by remember(clinic.id, clinic.clinicImageUrl) {
        mutableStateOf(clinic.clinicImageUrl)
    }

    LaunchedEffect(clinic.id, clinic.placeId, clinic.clinicImageUrl) {
        if (clinic.clinicImageUrl.isBlank() && (clinic.placeId.isNotBlank() || clinic.hasValidCoordinates)) {
            val liveUrl = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = clinic.placeId,
                latitude = clinic.latitude,
                longitude = clinic.longitude,
                maxPhotos = 1,
                maxWidthPx = 400
            ).firstOrNull()
            if (!liveUrl.isNullOrBlank()) {
                cardImageUrl = liveUrl
            }
        } else {
            cardImageUrl = clinic.clinicImageUrl
        }
    }

    Surface(
        onClick = onViewDetailsClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AsyncImage(
                    model = cardImageUrl.ifBlank { clinic.fallbackImageRes },
                    contentDescription = clinic.displayClinicName,
                    placeholder = painterResource(id = clinic.fallbackImageRes),
                    error = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(clinic.avatarBg)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Clinic Name + Verified Tick
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = clinic.displayClinicName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerificationBadge(
                            isVerified = clinic.isVerified,
                            onClick = onVerificationBadgeClick
                        )
                        if (clinic.isVerified) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified",
                                tint = Color(0xFF0F766E),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    // Doctor Name (if available)
                    if (clinic.displayDoctorName.isNotBlank()) {
                        Text(
                            text = clinic.displayDoctorName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Specialty & Experience
                    val subtitle = buildString {
                        append(clinic.specialty.ifBlank { "General Vet" })
                        if (clinic.experience.isNotBlank()) append(" • ${clinic.experience}")
                    }
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Address
                    if (clinic.address.isNotBlank()) {
                        Text(
                            text = clinic.address,
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Status & Metrics Badges Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Golden Rating + Review Count Pill
                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF59E0B)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        val ratingText = if (clinic.reviewCount > 0) {
                            "${clinic.rating.ifBlank { "4.5" }} (${clinic.reviewCount})"
                        } else {
                            clinic.rating.ifBlank { "4.5" }
                        }
                        Text(
                            text = ratingText,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Distance Pill
                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF1F5F9)) {
                    Text(
                        text = item.formattedDistance,
                        color = DarkBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // Consultation Fee Pill
                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2F1)) {
                    Text(
                        text = clinic.formattedFee,
                        color = Color(0xFF0F766E),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // Open / Closed Pill
                val statusBg = if (clinic.isOpen) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                val statusText = if (clinic.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C)
                Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                    Text(
                        text = if (clinic.isOpen) "Open Now" else "Closed",
                        color = statusText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            // Emergency Badge (when available)
            if (clinic.emergencyAvailable) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.LocalHospital,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "24x7 Emergency Service Available",
                            color = Color(0xFFB91C1C),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFF1F5F9))

            // 3 Action Buttons: Call | Direction | View Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCallClick,
                    enabled = clinic.phone.isNotBlank(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF0F766E)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    Icon(
                        Icons.Default.Call,
                        contentDescription = "Call",
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Call", fontSize = 11.sp, color = Color(0xFF0F766E), fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onDirectionClick,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DarkBlue),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(34.dp)
                ) {
                    Icon(
                        Icons.Default.Directions,
                        contentDescription = "Direction",
                        tint = DarkBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Direction", fontSize = 11.sp, color = DarkBlue, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onViewDetailsClick,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkBlue),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(34.dp)
                ) {
                    Text(
                        text = "View Details",
                        fontSize = 11.sp,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun VerificationBadge(
    isVerified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isVerified) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
    val borderColor = if (isVerified) Color(0xFF16A34A) else Color(0xFFCBD5E1)
    val contentColor = if (isVerified) Color(0xFF15803D) else Color(0xFF64748B)

    Surface(
        color = bgColor,
        shape = CircleShape,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isVerified) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = "Verified Hospital",
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = if (isVerified) "Verified" else "Not Verified",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}