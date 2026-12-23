package com.example.vetcare.view.Screen

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.vetcare.ViewModel.PharmacySortOption
import com.example.vetcare.ViewModel.PharmacyViewModel
import com.example.vetcare.data.PharmacyItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.LocationHelper
import kotlin.Any

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PharmacyService(
    viewModel: PharmacyViewModel = viewModel(),
    locationLabel: String = "current Location",
    onBackClick: () -> Unit,
    onViewDetailsClick: (PharmacyItem) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(locationLabel) {
        viewModel.setLocationContext(locationLabel)
    }

    val distanceChips = listOf(
        "All", "Within 1 KM", "Within 3 KM", "Within 5 KM",
        "Within 10 KM", "Current City", "Full List"
    )
    val attributeChips = listOf(
        "All", "Verified", "Home Delivery", "24/7 Open",
        "Vet Approved", "Open Now"
    )

//    val prescriptionPicker = rememberLauncherForActivityResult(
//        contract = ActivityResultContracts.GetContent()
//    ) { uri ->
//        uri?.let { viewModel.onPrescriptionUploaded(it.toString()) }
//    }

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
    var verificationDialog by remember { mutableStateOf<PharmacyItem?>(null) }
    var selectedSort by remember { mutableStateOf("Nearest First") }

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
                    IconButton(onClick = onBackClick, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                    Text(
                        text = "Pet Pharmacy",
                        fontSize = 16.sp,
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
                            imageVector = Icons.Default.LocationOn,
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
                        text = "Search nearby pharmacies, areas, medicines...",
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear",
                                modifier = Modifier.size(16.dp)
                            )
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
//            OutlinedTextField(
//                value = uiState.searchQuery,
//                onValueChange = viewModel::onSearchQueryChange,
//                placeholder = {
//                    Text(
//                        text = "Search nearby pharmacies, areas, medicines...",
//                        fontSize = 12.sp,
//                        maxLines = 1,
//                        overflow = TextOverflow.Ellipsis
//                    )
//                },
//                leadingIcon = {
//                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
//                },
//                trailingIcon = {
//                    if (uiState.searchQuery.isNotEmpty()) {
//                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
//                            Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
//                        }
//                    } else {
//                        IconButton(onClick = { viewModel.resetAllFilters() }) {
//                            Icon(
//                                imageVector = Icons.Default.FilterAltOff,
//                                contentDescription = "Reset Filters",
//                                tint = Color(0xFF64748B),
//                                modifier = Modifier.size(18.dp)
//                            )
//                        }
//                    }
//                },
//                singleLine = true,
//                shape = RoundedCornerShape(24.dp),
//                colors = OutlinedTextFieldDefaults.colors(
//                    focusedContainerColor = Color.White,
//                    unfocusedContainerColor = Color.White,
//                    unfocusedBorderColor = Color(0xFFE2E8F0),
//                    focusedBorderColor = Color(0xFF0F766E)
//                ),
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(horizontal = 12.dp, vertical = 6.dp)
//                    .height(48.dp)
//            )

            // 2. Filter Chip Row A: All + Distance / Scope
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(distanceChips) { chip ->
                    val isSelected = uiState.selectedDistanceFilter == chip
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onDistanceFilterSelect(chip) },
                        label = {
                            Text(
                                text = chip,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1E3A5F),
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White,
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

            // 3. Filter Chip Row B: All + Attributes
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(attributeChips) { chip ->
                    val isSelected = uiState.selectedAttributeFilter == chip
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onAttributeFilterSelect(chip) },
                        label = {
                            Text(
                                text = chip,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DarkBlue,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White,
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

            // 4. Call to Order Banner
//            Surface(
//                shape = RoundedCornerShape(12.dp),
//                color = Color(0xFFD9F2EC),
//                border = BorderStroke(1.dp, Color(0xFFB2DFDB)),
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(horizontal = 12.dp, vertical = 2.dp)
//            ) {
//                Row(
//                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
//                    verticalAlignment = Alignment.CenterVertically,
//                    horizontalArrangement = Arrangement.spacedBy(8.dp)
//                ) {
//                    Icon(
//                        imageVector = Icons.Default.PhoneInTalk,
//                        contentDescription = null,
//                        tint = Color(0xFF0F766E),
//                        modifier = Modifier.size(24.dp)
//                    )
//
//                    Column(modifier = Modifier.weight(1f)) {
//                        Text(
//                            text = if (uiState.prescriptionUri != null) {
//                                "Prescription Attached"
//                            } else {
//                                "Call to Order Pet Medicines"
//                            },
//                            fontSize = 12.sp,
//                            fontWeight = FontWeight.Bold,
//                            color = Color(0xFF0F172A),
//                            maxLines = 1,
//                            overflow = TextOverflow.Ellipsis
//                        )
//                        Text(
//                            text = "Call any verified pharmacy to check stock or delivery.",
//                            fontSize = 10.sp,
//                            color = Color(0xFF334155),
//                            maxLines = 1,
//                            overflow = TextOverflow.Ellipsis
//                        )
//                    }
//
//                    Button(
//                        onClick = { prescriptionPicker.launch("image/*") },
//                        colors = ButtonDefaults.buttonColors(
//                            containerColor = Color.White,
//                            contentColor = Color(0xFF0F172A)
//                        ),
//                        shape = RoundedCornerShape(8.dp),
//                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
//                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
//                        modifier = Modifier.height(30.dp)
//                    ) {
//                        Text(
//                            text = if (uiState.prescriptionUri != null) "Change Rx" else "Upload Rx",
//                            fontSize = 11.sp,
//                            fontWeight = FontWeight.SemiBold
//                        )
//                    }
//                }
//            }

            // 5. Counts & Sort Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${uiState.filteredShops.size} Pharmacies Found",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${uiState.totalCountInCityOrApp} available in total",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1
                    )
                }

//                Box {
//                    Row(
//                        modifier = Modifier.clickable { showSortMenu = true },
//                        verticalAlignment = Alignment.CenterVertically
//                    ) {
//                        Text(
//                            text = "Sorted by ${uiState.sortOption.label}",
//                            fontSize = 11.sp,
//                            color = Color(0xFF475569)
//                        )
//                        Icon(
//                            imageVector = Icons.Default.KeyboardArrowDown,
//                            contentDescription = "Sort",
//                            tint = Color(0xFF475569),
//                            modifier = Modifier.size(16.dp)
//                        )
//                    }
//
//                    DropdownMenu(
//                        expanded = showSortMenu,
//                        onDismissRequest = { showSortMenu = false }
//                    ) {
//                        PharmacySortOption.entries.forEach { option ->
//                            DropdownMenuItem(
//                                text = { Text(option.label, fontSize = 12.sp) },
//                                onClick = {
//                                    viewModel.onSortSelect(option)
//                                    showSortMenu = false
//                                }
//                            )
//                        }
//                    }
//                }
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
                        PharmacySortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (option == uiState.sortOption) FontWeight.Bold else FontWeight.Normal,
                                        color = DarkBlue
                                    )
                                },
                                onClick = {
                                    selectedSort = option.label
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // 6. Content States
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
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "Failed to load pharmacies",
                            fontSize = 13.sp,
                            color = Color(0xFFB91C1C)
                        )
                    }
                }

                uiState.filteredShops.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No pharmacies match these filters.",
                                fontSize = 13.sp,
                                color = Color(0xFF64748B)
                            )
                            TextButton(onClick = viewModel::resetAllFilters) {
                                Text(
                                    "Show All",
                                    color = Color(0xFF0F766E),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.displayedPharmacy, key = { it.pharmacy.id }) { row ->
                            val shop = row.pharmacy
                            NearbyPharmacyShopCard(
                                shop = shop,
                                formattedDistance = row.formattedDistance,
                                onCallClick = {
                                    if (shop.phone.isNotBlank()) {
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, "tel:${shop.phone}".toUri())
                                        )
                                    }
                                },
                                verificationDialog = {verificationDialog = row.pharmacy},
                                onDirectionsClick = {
                                    val query = if (shop.latitude != 0.0 && shop.longitude != 0.0) {
                                        "google.navigation:q=${shop.latitude},${shop.longitude}"
                                    } else {
                                        "geo:0,0?q=${Uri.encode("${shop.name}, ${shop.address}")}"
                                    }
                                    context.startActivity(Intent(Intent.ACTION_VIEW, query.toUri()))
                                },
                                onViewDetailsClick = { onViewDetailsClick(shop) }
                            )
                        }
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
                    text = if (selected.isVerified) "Verified Pharmacy" else "Unverified Listing",
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (selected.isVerified) {
                        "This pharmacy's license, address, and medicine availability details have been verified by the VetCare Pass team."
                    } else {
                        "This pharmacy was auto-discovered nearby and is currently awaiting verification by the VetCare Pass team. Please call ahead to confirm medicine stock and delivery availability."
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
fun NearbyPharmacyShopCard(
    shop: PharmacyItem,
    onCallClick: () -> Unit,
    onDirectionsClick: () -> Unit,
    onViewDetailsClick: () -> Unit,
    verificationDialog: () -> Unit,
    formattedDistance: String = shop.distanceKm.toString(),
    modifier: Modifier = Modifier
) {
    var cardImageModel by remember(shop.id, shop.primaryImageUrl) {
        mutableStateOf<Any>(shop.primaryImageUrl.ifBlank { shop.fallbackImageRes })
    }
    LaunchedEffect(shop.id, shop.placeId, shop.primaryImageUrl) {
        if (shop.primaryImageUrl.isBlank() && (shop.placeId.isNotBlank() || shop.hasValidCoordinates)) {
            val liveUrl = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = shop.placeId,
                latitude = shop.latitude,
                longitude = shop.longitude,
                maxPhotos = 1,
                maxWidthPx = 400
            ).firstOrNull()
            if (!liveUrl.isNullOrBlank()) {
                cardImageModel = liveUrl
            }
        } else {
            cardImageModel = shop.primaryImageUrl.ifBlank { shop.fallbackImageRes }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onViewDetailsClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Top Section: Square Salon Image + Title, Verified Pill, Services & Address
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = cardImageModel,
                    contentDescription = shop.displayShopName,
                    placeholder = painterResource(id = shop.fallbackImageRes),
                    error = painterResource(id = shop.fallbackImageRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE0F2F1))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Row 1: Salon Name + Verified / Not Verified Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shop.displayShopName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        VerificationBadge(
                            isVerified = shop.isVerified,
                            onClick = { verificationDialog()}
                        )
                    }

                    // Row 2: Services Offered (Teal accent)
                    Text(
                        text = "Types of medicines offer",
//                            shop.displayServices,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F766E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // [MODIFIED] Single unified address row using displayAddress (prevents duplicate address lines)
                    if (shop.displayAddress.isNotBlank()) {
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
                                text = shop.displayAddress,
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
                        if (shop.reviewCount > 0) {
                            "${shop.rating} (${shop.reviewCount})"
                        } else {
                            shop.rating
                        }?.let {
                            Text(
                                text = it,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Distance Pill
                if (formattedDistance.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF1F5F9)) {
                        Text(
                            text = formattedDistance.ifBlank { "--Km" },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DarkBlue,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

//                // Starting Price Pill
//                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2F1)) {
//                    Text(
//                        text = shop.formattedStartingPrice,
//                        fontSize = 11.sp,
//                        fontWeight = FontWeight.Bold,
//                        color = Color(0xFF0F766E),
//                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
//                    )
//                }

                // Open Now / Closed Pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (shop.isOpen) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                ) {
                    Text(
                        text = if (shop.isOpen) "Open Now" else "Closed",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (shop.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // [MODIFIED] Uses salon.hasHomeService (checks both homeServiceAvailable & supportsHomeService)
            if (shop.hasHomeDelivery) {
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
                    enabled = shop.phone.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (shop.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFFCBD5E1)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = if (shop.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFF94A3B8),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Call",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (shop.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFF94A3B8)
                    )
                }

                OutlinedButton(
                    onClick = onDirectionsClick,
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
//    Surface(
//        onClick = onViewDetailsClick,
//        shape = RoundedCornerShape(14.dp),
//        color = Color.White,
//        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
//        shadowElevation = 1.dp,
//        modifier = Modifier.fillMaxWidth()
//    ) {
//        Column(
//            modifier = Modifier.padding(10.dp),
//            verticalArrangement = Arrangement.spacedBy(8.dp)
//        ) {
//            Row(
//                horizontalArrangement = Arrangement.spacedBy(10.dp),
//                verticalAlignment = Alignment.Top
//            ) {
//                Box(modifier = Modifier.size(64.dp)) {
//                    AsyncImage(
//                        model = cardImageModel,
//                        contentDescription = shop.name,
//                        contentScale = ContentScale.Crop,
//                        onError = { state ->
//                            android.util.Log.e("PharmacyImg", "Failed ${shop.id}: ${state.result.throwable.message}")
//                        },
//                        modifier = Modifier
//                            .fillMaxSize()
//                            .clip(RoundedCornerShape(10.dp))
//                            .background(Color(0xFFE0F2F1))
//                    )
//                    if (shop.isVerified) {
//                        Surface(
//                            shape = CircleShape,
//                            color = Color(0xFF16A34A),
//                            border = BorderStroke(1.5.dp, Color.White),
//                            modifier = Modifier
//                                .size(18.dp)
//                                .align(Alignment.BottomEnd)
//                        ) {
//                            Icon(
//                                imageVector = Icons.Default.Verified,
//                                contentDescription = "Verified",
//                                tint = Color.White,
//                                modifier = Modifier.padding(2.dp)
//                            )
//                        }
//                    }
//                }
//
//                Column(
//                    modifier = Modifier.weight(1f),
//                    verticalArrangement = Arrangement.spacedBy(3.dp)
//                ) {
//                    Row(
//                        verticalAlignment = Alignment.CenterVertically,
//                        horizontalArrangement = Arrangement.spacedBy(6.dp)
//                    ) {
//                        Text(
//                            text = shop.name,
//                            fontSize = 13.sp,
//                            fontWeight = FontWeight.Bold,
//                            color = Color(0xFF0F172A),
//                            maxLines = 1,
//                            overflow = TextOverflow.Ellipsis,
//                            modifier = Modifier.weight(1f)
//                        )
//                        Surface(
//                            shape = CircleShape,
//                            color = if (shop.isVerified) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
//                        ) {
//                            Text(
//                                text = if (shop.isVerified) "Verified" else "Not Verified",
//                                fontSize = 9.sp,
//                                fontWeight = FontWeight.Bold,
//                                color = if (shop.isVerified) Color(0xFF15803D) else Color(0xFF64748B),
//                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
//                                maxLines = 1
//                            )
//                        }
//                    }
//
//                    Row(verticalAlignment = Alignment.CenterVertically) {
//                        Icon(
//                            imageVector = Icons.Default.Star,
//                            contentDescription = null,
//                            tint = Color(0xFFF59E0B),
//                            modifier = Modifier.size(12.dp)
//                        )
//                        Spacer(Modifier.width(2.dp))
//                        Text(
//                            text = "${shop.rating} (${shop.reviewCount}) • ${shop.distanceKm} KM",
//                            fontSize = 10.sp,
//                            color = Color(0xFF475569),
//                            maxLines = 1,
//                            overflow = TextOverflow.Ellipsis
//                        )
//                    }
//
//                    Text(
//                        text = if (shop.isOpen) {
//                            "Open Now (${shop.timings.ifBlank { "Daily" }})"
//                        } else {
//                            "Closed • ${shop.timings.ifBlank { "Check hours" }}"
//                        },
//                        fontSize = 10.sp,
//                        fontWeight = FontWeight.SemiBold,
//                        color = if (shop.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
//                        maxLines = 1,
//                        overflow = TextOverflow.Ellipsis
//                    )
//
//                    Text(
//                        text = shop.address,
//                        fontSize = 10.sp,
//                        color = Color(0xFF475569),
//                        maxLines = 1,
//                        overflow = TextOverflow.Ellipsis
//                    )
//
//                    if (shop.availabilitySummary.isNotBlank()) {
//                        Text(
//                            text = shop.availabilitySummary,
//                            fontSize = 10.sp,
//                            color = Color(0xFF0F766E),
//                            maxLines = 1,
//                            overflow = TextOverflow.Ellipsis
//                        )
//                    }
//                }
//            }
//
//            Row(
//                modifier = Modifier.fillMaxWidth(),
//                verticalAlignment = Alignment.CenterVertically,
//                horizontalArrangement = Arrangement.spacedBy(6.dp)
//            ) {
//                Button(
//                    onClick = onCallClick,
//                    colors = ButtonDefaults.buttonColors(
//                        containerColor = Color(0xFF0F766E),
//                        contentColor = Color.White
//                    ),
//                    shape = RoundedCornerShape(8.dp),
//                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
//                    modifier = Modifier.height(32.dp)
//                ) {
//                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(13.dp))
//                    Spacer(Modifier.width(4.dp))
//                    Text("Call", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
//                }
//
//                OutlinedButton(
//                    onClick = onDirectionsClick,
//                    shape = RoundedCornerShape(8.dp),
//                    border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
//                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1E3A5F)),
//                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
//                    modifier = Modifier.height(32.dp)
//                ) {
//                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(13.dp))
//                    Spacer(Modifier.width(3.dp))
//                    Text("Directions", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
//                }
//
//                Spacer(Modifier.weight(1f))
//
//                Row(
//                    modifier = Modifier.clickable { onViewDetailsClick() },
//                    verticalAlignment = Alignment.CenterVertically
//                ) {
//                    Text(
//                        text = "View Details",
//                        fontSize = 11.sp,
//                        fontWeight = FontWeight.SemiBold,
//                        color = Color(0xFF1E3A5F),
//                        textDecoration = TextDecoration.Underline
//                    )
//                    Icon(
//                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
//                        contentDescription = null,
//                        tint = Color(0xFF1E3A5F),
//                        modifier = Modifier.size(13.dp)
//                    )
//                }
//            }
//        }
//    }
}