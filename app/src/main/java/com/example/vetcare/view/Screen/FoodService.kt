package com.example.vetcare.view.Screen

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.vetcare.ViewModel.PetFoodViewModel
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.LocationHelper
import kotlin.Any

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetFoodScreen(
    viewModel: PetFoodViewModel,
    locationLabel: String = "current Location",
    onBackClick: () -> Unit,
    onViewDetailsClick: (PetFoodItem) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val distanceFilters = listOf("All", "Within 1 KM", "Within 3 KM", "Within 5 KM", "Within 10 KM", "Current City")
    val attributeFilters = listOf("All", "Verified Only", "Home Delivery", "Open Now", "Dog Food", "Cat Food", "Treats", "Puppy")
    val sortOptions = listOf("Nearest First", "Top Rated")

    var selectedSort by remember { mutableStateOf("Nearest First") }
    var showSortMenu by remember { mutableStateOf(false) }

    val displayedShops = remember(uiState.filteredShops, selectedSort) {
        when (selectedSort) {
            "Top Rated" -> uiState.filteredShops.sortedByDescending { it.rating }
            else -> uiState.filteredShops.sortedBy {
                if (it.distanceKm <= 0.0) Double.MAX_VALUE else it.distanceKm
            }
        }
    }

    LaunchedEffect(locationLabel) {
        viewModel.setLocationContext(locationLabel)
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


    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            Log.e("PetFoodShops--->>", msg)
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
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
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkBlue
                        )
                    }
                    Column {
                        Text(
                            text = "Pet Food Shops",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Nearby stores for dog & cat food",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Location Pill (Cart icon removed)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE0F2F1)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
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
                        text = "Search pet food shops, areas, brands...",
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
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(48.dp)
            )

            // 2. Distance Filter Row (Starts with All)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(distanceFilters) { filter ->
                    val isSelected = uiState.selectedDistanceFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onDistanceFilterSelect(filter) },
                        label = {
                            Text(
                                text = filter,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1E3A5F),
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF1E3A5F)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFCBD5E1)
                        )
                    )
                }
            }

            // 3. Attribute & Category Filter Row (Starts with All)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(attributeFilters) { filter ->
                    val isSelected = uiState.selectedAttributeFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onAttributeFilterSelect(filter) },
                        label = {
                            Text(
                                text = filter,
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
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFF0F766E)
                        )
                    )
                }
            }

            // 4. Dual Result Counter + Sort Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${displayedShops.size} Shops Found",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkBlue
                    )
                    Text(
                        text = "${uiState.totalCountInCityOrApp} pet food shops available in total",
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

            // 5. Shop List States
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
                            text = uiState.errorMessage ?: "Error",
                            color = Color(0xFFDC2626),
                            fontSize = 13.sp
                        )
                    }
                }
                displayedShops.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No nearby pet food shops found.",
                            color = Color(0xFF64748B),
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = displayedShops,
                            key = { it.id.ifBlank { it.placeId.ifBlank { it.hashCode().toString() } } }
                        ) { shop ->
                            PetFoodShopCard(
                                shop = shop,
                                onCallClick = {
                                    if (shop.phone.isNotBlank()) {
                                        val dialIntent = Intent(Intent.ACTION_DIAL, "tel:${shop.phone}".toUri())
                                        context.startActivity(dialIntent)
                                    } else {
                                        Toast.makeText(context, "Phone number not available", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onDirectionsClick = {
                                    val query = if (shop.hasValidCoordinates) {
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
}

@Composable
fun PetFoodShopCard(
    shop: PetFoodItem,
    onCallClick: () -> Unit,
    onDirectionsClick: () -> Unit,
    onViewDetailsClick: () -> Unit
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
        onClick = onViewDetailsClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Shop Photo + Verified Corner Badge
                Box(modifier = Modifier.size(72.dp)) {
                    AsyncImage(
                        model = cardImageModel,
                        contentDescription = shop.name,
                        contentScale = ContentScale.Crop,
                        onError = { state ->
                            Log.e("PharmacyImg", "Failed ${shop.id}: ${state.result.throwable.message}")
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE0F2F1))
                    )
                    if (shop.isVerified) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0F766E),
                            border = BorderStroke(1.5.dp, Color.White),
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomEnd)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified",
                                tint = Color.White,
                                modifier = Modifier.padding(2.dp)
                            )
                        }
                    }
                }

                // Shop Info Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shop.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (shop.isVerified) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFDCFCE7)
                            ) {
                                Text(
                                    text = "Verified",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF15803D),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Rating • Review Count • Distance
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(13.dp)
                        )
                        val distanceText = if (shop.distance.isNotBlank()) " • ${shop.distance}" else ""
                        Text(
                            text = "${shop.rating} (${shop.reviewCount})$distanceText",
                            fontSize = 11.sp,
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Open Now / Closed & Timings
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (shop.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (shop.isOpen) {
                                if (shop.timings.isNotBlank()) "Open Now (${shop.timings})" else "Open Now"
                            } else {
                                if (shop.timings.isNotBlank()) "Closed • ${shop.timings}" else "Closed"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (shop.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Address
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = shop.address,
                            fontSize = 11.sp,
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Availability Summary
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pets,
                            contentDescription = null,
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = shop.availabilitySummary,
                            fontSize = 11.sp,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bottom Action Row: Call Shop | Directions | View Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCallClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0F766E),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("Call Shop", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onDirectionsClick,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1E3A5F)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Directions", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.weight(1f))

                Row(
                    modifier = Modifier.clickable { onViewDetailsClick() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "View Details",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkBlue,
                        textDecoration = TextDecoration.Underline
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = DarkBlue,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}