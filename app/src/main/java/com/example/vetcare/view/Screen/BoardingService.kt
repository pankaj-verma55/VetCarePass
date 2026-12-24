package com.example.vetcare.view.Screen

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.vetcare.ViewModel.BoardingViewModel
import com.example.vetcare.ViewModel.DistanceFilterOption
import com.example.vetcare.ViewModel.SortOption
import com.example.vetcare.data.BoardingFacilityItem
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.IntentUtils
import com.example.vetcare.utils.LocationHelper
import kotlin.Any

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardingService(
    viewModel: BoardingViewModel = viewModel(),
    locationLabel: String = "Current Location",
    userLatitude: Double = 0.0,
    userLongitude: Double = 0.0,
    onBackClick: () -> Unit,
    onBookStayClick: (BoardingFacilityItem, String, String, String) -> Unit,
    onCallClick: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var verificationDialog by remember { mutableStateOf<BoardingFacilityItem?>(null) }

    // Trigger Google Places boarding discovery if coordinates are passed from AppNavigation
    LaunchedEffect(userLatitude, userLongitude) {
        if (userLatitude != 0.0 || userLongitude != 0.0) {
            viewModel.syncNearbyBoardingFromGoogle(userLatitude, userLongitude)
        }
    }
    val radiusOptions = listOf(
        "Within 1 KM", "Within 3 KM", "Within 5 KM", "Within 10 KM", "Current City", "Full List"
    )
    var selectedRadius by remember { mutableStateOf("Current City") }
    val activeUserLat = uiState.userLocation?.latitude?.takeIf { it != 0.0 } ?: userLatitude
    val activeUserLng = uiState.userLocation?.longitude?.takeIf { it != 0.0 } ?: userLongitude

    val displayedRows = remember(
        uiState.displayedBoarding, selectedRadius, activeUserLat, activeUserLng
    ) {
        val maxKm = when (selectedRadius) {
            "Within 1 KM" -> 1.0
            "Within 3 KM" -> 3.0
            "Within 5 KM" -> 5.0
            "Within 10 KM" -> 10.0
            "Within 20 KM" -> 20.0
            else -> null
        }

        if (maxKm == null) {
            uiState.displayedBoarding
        } else {
            uiState.displayedBoarding.filter { row ->
                val f = row.boarding
                val parsedKm = parseBoardingDistanceKm(f.distance)
                when {
                    parsedKm != null -> parsedKm <= maxKm
                    (f.latitude != 0.0 || f.longitude != 0.0) && (activeUserLat != 0.0 || activeUserLng != 0.0) -> {
                        val moved = FloatArray(1)
                        android.location.Location.distanceBetween(
                            activeUserLat, activeUserLng, f.latitude, f.longitude, moved
                        )
                        (moved[0] / 1000.0) <= maxKm
                    }

                    else -> false
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted =
            perms[Manifest.permission.ACCESS_FINE_LOCATION] == true || perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionResult(context, granted)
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

    // Auto-resume GPS tracking on return from Settings & stop cleanly when leaving screen
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && LocationHelper.hasLocationPermission(context) && LocationHelper.isGpsEnabled(
                    context
                )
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

    val categories = listOf(
        "All", "Verified", "Dog Hostel", "Cat Boarding", "Daycare", "Luxury Suite", "Home Boarding"
    )
    val sortOptions = listOf(
        "Nearest First" to SortOption.NEAREST_FIRST,
        "Highest Rated" to SortOption.HIGHEST_RATED,
        "Lowest Price" to SortOption.LOWEST_FEE
    )

    var showEditStayDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    // Same dynamic city pill resolution as VeterinaryService & DashBoardScreen
    val pillText = listOfNotNull(
        uiState.userLocation?.displayLabel?.takeIf { it.isNotBlank() },
        uiState.activeCityName.takeIf { it.isNotBlank() && it != "-" },
        locationLabel.takeIf {
            it.isNotBlank() && !it.startsWith("Searching", ignoreCase = true)
        }).firstOrNull() ?: "Detecting..."

    LaunchedEffect(
        uiState.allFacilities.size,
        uiState.displayedBoarding.size,
        displayedRows.size,
        selectedRadius,
        uiState.selectedCategory
    ) {
        android.util.Log.d(
            "BoardingCount",
            "all=${uiState.allFacilities.size} | displayed=${uiState.displayedBoarding.size} | afterRadius=${displayedRows.size} | selectedRadius=$selectedRadius | category=${uiState.selectedCategory}"
        )
    }

    Scaffold(
        modifier = Modifier.systemBarsPadding(), containerColor = Color(0xFFF8FAFC), topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                    Text(
                        text = "Pet Boarding",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Tappable live city pill
                Surface(
                    onClick = { viewModel.startLiveLocationTracking(context) },
                    shape = CircleShape,
                    color = Color(0xFFE0F2F1)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Refresh Location",
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = pillText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }) { innerPadding ->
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
                        text = "Search pet hostels, sitters, daycare...",
                        fontSize = 13.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    unfocusedBorderColor = Color(0xFFE2E8F0),
                    focusedBorderColor = Color(0xFF0F766E)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(50.dp)
            )

//            // 2. Check-In / Check-Out & Pet Summary Banner
//            Surface(
//                onClick = { showEditStayDialog = true },
//                shape = RoundedCornerShape(12.dp),
//                color = Color(0xFFE0F2F1),
//                border = BorderStroke(1.dp, Color(0xFF99F6E4)),
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(horizontal = 12.dp, vertical = 2.dp)
//            ) {
//                Row(
//                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
//                    verticalAlignment = Alignment.CenterVertically,
//                    horizontalArrangement = Arrangement.spacedBy(8.dp)
//                ) {
//                    Icon(
//                        imageVector = Icons.Default.CalendarToday,
//                        contentDescription = null,
//                        tint = Color(0xFF0F766E),
//                        modifier = Modifier.size(16.dp)
//                    )
//
//                    Text(
//                        text = "Check-In: ${uiState.checkInDate} → Check-Out: ${uiState.checkOutDate} • ${uiState.petSummary}",
//                        fontSize = 12.sp,
//                        fontWeight = FontWeight.SemiBold,
//                        color = Color(0xFF0F172A),
//                        maxLines = 1,
//                        overflow = TextOverflow.Ellipsis,
//                        modifier = Modifier.weight(1f)
//                    )
//
//                    Icon(
//                        imageVector = Icons.Default.EditCalendar,
//                        contentDescription = "Edit Stay Dates",
//                        tint = Color(0xFF0F766E),
//                        modifier = Modifier.size(18.dp)
//                    )
//                }
//            }

            // 3a. Distance Radius Filter Chips (Matches GroomingService)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(DistanceFilterOption.entries) { option ->
                    val isSelected = uiState.selectedDistanceBoardingFilter == option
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
                            viewModel.onDistanceFilterSelect(option) // <-- Used here
                        },
                        label = {
                            Text(
                                text = option.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0F766E),
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF334155)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = isSelected, borderColor = Color(0xFFCBD5E1)
                        )
                    )
                }
            }

            // 3. Single-Row Horizontally Scrollable Filter Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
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
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DarkBlue,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF334155)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = isSelected, borderColor = Color(0xFFCBD5E1)
                        )
                    )
                }
            }

            // 4. Count & Sort Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${displayedRows.size} Boarding Facilities Found",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "${uiState.allFacilities.size} Boarding Available in Total",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }


                val currentSortLabel = sortOptions.firstOrNull {
                    it.second == uiState.selectedSortOption
                }?.first ?: "Nearest First"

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
                                contentDescription = "Sort",
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = currentSortLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        sortOptions.forEach { (label, option) ->
                            DropdownMenuItem(text = { Text(label, fontSize = 13.sp) }, onClick = {
                                viewModel.onSortOptionSelect(option)
                                showSortMenu = false
                            })
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 5. Boarding Facilities List
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF0F766E))
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayedRows, key = { it.boarding.id }) { row ->
                        row.boarding.distance = row.formattedDistance
                        BoardingFacilityCard(
                            row = row.boarding,
                            formattedDistance = row.formattedDistance,
                            onCallClick = { onCallClick(row.boarding.phone) },
                            onDirectionClick = {
                                val destination = listOf(
                                    row.boarding.name,
                                    row.boarding.location
                                ).filter { it.isNotBlank() }.joinToString(", ")
                                IntentUtils.openGoogleMapsDirections(context, destination)
                            },
                            onViewDetailsClick = {
                                onBookStayClick(
                                    row.boarding,
                                    uiState.checkInDate,
                                    uiState.checkOutDate,
                                    uiState.petSummary
                                )
                            },
                            onVerificationClick = { verificationDialog = row.boarding })
                    }
                }
            }
        }
    }

    // Quick Stay & Pet Selector Dialog
    if (showEditStayDialog) {
        var tempCheckIn by remember { mutableStateOf(uiState.checkInDate) }
        var tempCheckOut by remember { mutableStateOf(uiState.checkOutDate) }
        var tempPet by remember { mutableStateOf(uiState.petSummary) }

        AlertDialog(
            onDismissRequest = { showEditStayDialog = false },
            containerColor = Color.White,
            title = { Text("Stay Details", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tempCheckIn,
                        onValueChange = { tempCheckIn = it },
                        label = { Text("Check-in Date") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = tempCheckOut,
                        onValueChange = { tempCheckOut = it },
                        label = { Text("Check-out Date") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = tempPet,
                        onValueChange = { tempPet = it },
                        label = { Text("Pet Type & Count") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateStayDetails(tempCheckIn, tempCheckOut, tempPet)
                        showEditStayDialog = false
                    }, colors = ButtonDefaults.buttonColors(containerColor = DarkBlue)
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditStayDialog = false }) {
                    Text("Cancel")
                }
            })
    }
    verificationDialog?.let { selected ->
        AlertDialog(
            onDismissRequest = { verificationDialog = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = if (selected.isVerified) "Verified Boarding Facility" else "Unverified Listing",
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (selected.isVerified) {
                        "This boarding facility's accommodation details, address, and safety amenities have been verified by the VetCare Pass team."
                    } else {
                        "This boarding facility was auto-discovered nearby and is currently awaiting verification by the VetCare Pass team. Please call ahead to confirm kennel availability, rates, and vaccination requirements."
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
}

@Composable
fun BoardingFacilityCard(
    row: BoardingFacilityItem,
    formattedDistance: String = row.distance,
    onCallClick: () -> Unit,
    onDirectionClick: () -> Unit,
    onViewDetailsClick: () -> Unit,
    onVerificationClick: () -> Unit
) {
//    val facility = row.boarding
    var cardImageModel by remember(row.id, row.primaryImageUrl) {
        mutableStateOf<Any>(row.primaryImageUrl.ifBlank { row.fallbackImageRes })
    }
    LaunchedEffect(row.id, row.placeId, row.primaryImageUrl) {
        if (row.primaryImageUrl.isBlank() && (row.placeId.isNotBlank() || row.hasValidCoordinates)) {
            val liveUrl = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = row.placeId,
                latitude = row.latitude,
                longitude = row.longitude,
                maxPhotos = 1,
                maxWidthPx = 400
            ).firstOrNull()
            if (!liveUrl.isNullOrBlank()) {
                cardImageModel = liveUrl
            }
        } else {
            cardImageModel = row.primaryImageUrl.ifBlank { row.fallbackImageRes }
        }
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onViewDetailsClick() }) {
        Column(
            modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Top Section: Square Salon Image + Title, Verified Pill, Services & Address
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = cardImageModel,
                    contentDescription = row.name,
                    placeholder = painterResource(id = row.fallbackImageRes),
                    error = painterResource(id = row.fallbackImageRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE2E8F0))
                )

                Column(
                    modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Row 1: Salon Name + Verified / Not Verified Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = row.displayHotelName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        VerificationBadge(
                            isVerified = row.isVerified, onClick = { onVerificationClick() })
                    }

                    // Row 2: Services Offered (Teal accent)
                    Text(
                        text = row.displayServices,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F766E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // [MODIFIED] Single unified address row using displayAddress (prevents duplicate address lines)
                    if (row.displayAddress.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = row.displayAddress,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Metrics Strip: Amber Rating | Distance | Starting Price | Open Status
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Amber Rating Badge
                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF59E0B)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = if (row.reviewCount > 0) {
                                "${row.rating} (${row.reviewCount})"
                            } else {
                                row.rating
                            }, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White
                        )
                    }
                }

                // Distance Pill
                if (formattedDistance.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF1F5F9)) {
                        Text(
                            text = formattedDistance,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DarkBlue,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                // Open Now / Closed Pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (row.isOpen) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                ) {
                    Text(
                        text = if (row.isOpen) "Open Now" else "Closed",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // [MODIFIED] Uses salon.hasHomeService (checks both homeServiceAvailable & supportsHomeService)
            if (row.hasHomeService) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF0FDFA),
                    border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Doorstep Home Grooming Service Available",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E)
                        )
                    }
                }
            }

            // 4. Bottom Action Row: Call | Direction | View Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCallClick,
                    enabled = row.phone.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp, if (row.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFFCBD5E1)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = if (row.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFF94A3B8),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Call",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.phone.isNotBlank()) Color(0xFF0F766E) else Color(
                            0xFF94A3B8
                        )
                    )
                }

                OutlinedButton(
                    onClick = onDirectionClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkBlue),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = null,
                        tint = DarkBlue,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Direction",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkBlue
                    )
                }

                Button(
                    onClick = onViewDetailsClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkBlue),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(38.dp)
                ) {
                    Text(
                        text = "View Details",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun parseBoardingDistanceKm(distanceText: String): Double? {
    val clean = distanceText.trim().lowercase()
    if (clean.isBlank()) return null
    val numeric =
        Regex("""(\d+(\.\d+)?)""").find(clean)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            ?: return null
    return if (clean.contains("m") && !clean.contains("km")) {
        numeric / 1000.0
    } else {
        numeric
    }
}
