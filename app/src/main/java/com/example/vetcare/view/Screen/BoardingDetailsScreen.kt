package com.example.vetcare.view.Screen

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vetcare.ViewModel.BoardingViewModel
import com.example.vetcare.data.BoardingFacilityItem
import com.example.vetcare.data.DoctorReview
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.data.remote.places.GooglePlaceReviewResolver
import com.example.vetcare.data.remote.places.PlaceReviewSummary
import com.example.vetcare.ui.theme.AppDivider
import com.example.vetcare.ui.theme.AppIconBoxBg
import com.example.vetcare.ui.theme.AppNavy
import com.example.vetcare.ui.theme.AppSubGray
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.IntentUtils
import com.example.vetcare.utils.openWhatsAppChat

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardingDetailsScreen(
    boarding: BoardingFacilityItem,
    facilityId: String,
    viewModel: BoardingViewModel = viewModel(),
    onBackClick: () -> Unit,
    onShareClick: (BoardingFacilityItem) -> Unit = {}
) {
    var isSafetyExpanded by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditStayDialog by remember { mutableStateOf(false) }

    var resolvedImages by remember(boarding.id, boarding.galleryImages) {
        mutableStateOf(boarding.galleryImages)
    }
    var liveDetails by remember(boarding.id, boarding.placeId) {
        mutableStateOf(
            PlaceReviewSummary(
                averageRating = boarding.rating,
                totalReviewCount = boarding.reviewCount
            )
        )
    }

    // Single combined LaunchedEffect: fetches live photos + live Google rating/reviews
    LaunchedEffect(boarding.id, boarding.placeId, boarding.galleryImages) {
        if (boarding.galleryImages.isEmpty() && (boarding.placeId.isNotBlank() || boarding.hasValidCoordinates)) {
            val liveUrls = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = boarding.placeId,
                latitude = boarding.latitude,
                longitude = boarding.longitude,
                maxPhotos = 5,
                maxWidthPx = 800
            )
            if (liveUrls.isNotEmpty()) {
                resolvedImages = liveUrls
            }
        } else {
            resolvedImages = boarding.galleryImages
        }

        if (boarding.placeId.isNotBlank()) {
            val fetched = GooglePlaceReviewResolver.fetchLiveDetails(
                placeId = boarding.placeId,
                maxReviews = 3
            )
            liveDetails = fetched.copy(
                averageRating = fetched.averageRating.ifBlank { boarding.rating },
                totalReviewCount = if (fetched.totalReviewCount > 0) fetched.totalReviewCount else boarding.reviewCount
            )
        }
    }

    LaunchedEffect(facilityId) {
        viewModel.selectFacilityById(facilityId)
    }

    val facility = uiState.selectedFacility

    var verificationDialog by remember { mutableStateOf<BoardingFacilityItem?>(null) }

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
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                    Text(
                        text = facility?.name?.ifBlank { "Boarding Details" } ?: "Boarding Details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { facility?.let(onShareClick) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = Color(0xFF1E3A5F),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        bottomBar = {
            if (facility != null) {
                val cleanDigits = facility.phone.replace(Regex("[^0-9]"), "")
                val hasPhone = cleanDigits.length >= 10

                Surface(
                    color = Color.White,
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Call Button
                        if (hasPhone) {
                            OutlinedButton(
                                onClick = { IntentUtils.openDialer(context, facility.phone) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFF0F766E)),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = "Call",
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Call",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F766E),
                                    maxLines = 1
                                )
                            }
                        }

                        // Direction Button
                        OutlinedButton(
                            onClick = {
                                val target = listOf(facility.name, facility.location)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                                IntentUtils.openGoogleMapsDirections(context, target)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .then(if (!hasPhone) Modifier.weight(1f) else Modifier)
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Directions,
                                contentDescription = "Direction",
                                tint = Color(0xFF1E3A5F),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Direction",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E3A5F),
                                maxLines = 1
                            )
                        }

                        // Chat on WhatsApp Button
                        if (hasPhone) {
                            val message = buildString {
                                append("Hii, I found ${facility.name} on VetCare Pass ")
                                append("and would like to inquire about ${uiState.selectedStayType} ")
                                append("(${uiState.checkInDate} → ${uiState.checkOutDate}, ${uiState.petSummary}).")
                            }
                            Button(
                                onClick = {
                                    openWhatsAppChat(
                                        context = context,
                                        phoneNumber = facility.phone,
                                        message = message
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "WhatsApp",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Chat on WhatsApp",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (facility == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF0F766E))
            }
        } else {
            val displayRating = liveDetails.averageRating.ifBlank { facility.rating.ifBlank { "4.5" } }
            val displayReviewCount =
                if (liveDetails.totalReviewCount > 0) liveDetails.totalReviewCount else facility.reviewCount

            val stayTypesMap = facility.stayTypePrices.ifEmpty {
                mapOf(
                    "Standard Kennel" to 750,
                    "AC Suite" to (facility.pricePerNight.takeIf { it > 0 } ?: 0),
                    "Private Cabin" to 1299
                )
            }

            val amenityTags = remember(facility.amenities) {
                facility.amenities
                    .split("•", ",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .ifEmpty {
                        listOf(
                            "AC Kennels",
                            "24/7 Vet on Call",
                            "Live CCTV",
                            "Indoor Play Area",
                            "Daily Meals Inc.",
                            "24/7 Caretakers"
                        )
                    }
            }

            val rulesList = facility.houseRules.ifEmpty {
                listOf(
                    "Up-to-date vaccination records required at check-in.",
                    "Pre-boarding check and health screening.",
                    "Daily playtime and customized exercise schedule.",
                    "Emergency vet on-site 24/7."
                )
            }

            val subtitleText = buildString {
                append(facility.category.ifBlank { "Dog Hostel & Daycare" })
                if (amenityTags.isNotEmpty()) {
                    append(" • ")
                    append(amenityTags.take(3).joinToString(" • "))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Hero Image Slider with Floating Badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFE2E8F0))
                ) {
                    ClinicImageSlider(
                        imageUrls = resolvedImages,
                        fallbackImageRes = boarding.fallbackImageRes,
                        contentDescription = boarding.displayHotelName
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (resolvedImages.isNotEmpty()) "${resolvedImages.size} Photos" else "1/1",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // 2. Main Info Card (Matches Grooming Details layout)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Title + Verification Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = facility.name,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Surface(
                                modifier = Modifier.clickable{
                                    verificationDialog = facility
                                },
                                shape = CircleShape,
                                color = if (facility.isVerified) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (facility.isVerified) Color(0xFF86EFAC) else Color(0xFFCBD5E1)
                                )
                            ) {
                                Text(
                                    text = if (facility.isVerified) "Verified" else "Not Verified",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (facility.isVerified) Color(0xFF15803D) else Color(0xFF64748B),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Teal Category + Amenities Subtitle
                        Text(
                            text = subtitleText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E)
                        )

                        // Address Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = facility.location,
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 3 Badges Row: Rating (Reviews) | Distance | Price/night
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF59E0B)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$displayRating ($displayReviewCount Reviews)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            if (facility.distance.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF1F5F9)
                                ) {
                                    Text(
                                        text = facility.distance,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF334155),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFE0F2F1)
                            ) {
                                Text(
                                    text = if (uiState.currentNightlyRate > 0) "₹${uiState.currentNightlyRate} / night" else "Inquire",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F766E),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // Light Teal Stay Banner (Clickable to Edit Stay Details)
                        Surface(
                            onClick = { showEditStayDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF0FDFA),
                            border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${uiState.checkInDate} → ${uiState.checkOutDate} (${uiState.nightsCount} Nights) • ${uiState.petSummary} • Edit",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F766E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 3. Timings & Location Card (Matches Grooming Details layout)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isSafetyExpanded = !isSafetyExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Timings & Location",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkBlue
                            )
                            Icon(
                                imageVector = if (isSafetyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = Color(0xFF475569)
                            )
                        }
                        AnimatedVisibility(visible = isSafetyExpanded) {
                            Column {


                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFF0F766E),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .padding(top = 2.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Monday - Sunday • 24/7 Care",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = if (facility.isAvailable) "Currently Open • Available for Boarding" else "Currently Full",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (facility.isAvailable) Color(0xFF15803D) else Color(
                                                0xFFB91C1C
                                            )
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.clickable {
                                        val target = listOf(facility.name, facility.location)
                                            .filter { it.isNotBlank() }
                                            .joinToString(", ")
                                        IntentUtils.openGoogleMapsDirections(context, target)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFF0F172A),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .padding(top = 2.dp)
                                    )
                                    Text(
                                        text = facility.location,
                                        fontSize = 12.sp,
                                        color = Color(0xFF334155),
                                        lineHeight = 18.sp
                                    )
                                }

                                if (facility.phone.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.clickable {
                                            IntentUtils.openDialer(context, facility.phone)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Call,
                                            contentDescription = null,
                                            tint = Color(0xFF0F766E),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = facility.phone,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF0F172A)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Stay Accommodations Card
//                Surface(
//                    shape = RoundedCornerShape(16.dp),
//                    color = Color.White,
//                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
//                    modifier = Modifier.fillMaxWidth()
//                ) {
//                    Column(
//                        modifier = Modifier.padding(14.dp),
//                        verticalArrangement = Arrangement.spacedBy(10.dp)
//                    ) {
//                        Text(
//                            text = "Stay Accommodations",
//                            fontSize = 15.sp,
//                            fontWeight = FontWeight.Bold,
//                            color = Color(0xFF0F172A)
//                        )
//
//                        Row(
//                            modifier = Modifier.fillMaxWidth(),
//                            horizontalArrangement = Arrangement.spacedBy(8.dp)
//                        ) {
//                            stayTypesMap.entries.take(3).forEach { (stayType, price) ->
//                                val isSelected = uiState.selectedStayType == stayType
//                                Surface(
//                                    onClick = { viewModel.onStayTypeSelect(stayType) },
//                                    shape = RoundedCornerShape(12.dp),
//                                    color = if (isSelected) Color(0xFF1E3A5F) else Color(0xFFF8FAFC),
//                                    border = BorderStroke(
//                                        width = if (isSelected) 1.5.dp else 1.dp,
//                                        color = if (isSelected) Color(0xFF1E3A5F) else Color(0xFFCBD5E1)
//                                    ),
//                                    modifier = Modifier.weight(1f)
//                                ) {
//                                    Column(
//                                        modifier = Modifier.padding(10.dp),
//                                        verticalArrangement = Arrangement.spacedBy(4.dp)
//                                    ) {
//                                        Text(
//                                            text = stayType,
//                                            fontSize = 11.sp,
//                                            fontWeight = FontWeight.Bold,
//                                            color = if (isSelected) Color.White else Color(0xFF0F172A),
//                                            maxLines = 1,
//                                            overflow = TextOverflow.Ellipsis
//                                        )
//                                        Text(
//                                            text = "₹$price/night",
//                                            fontSize = 11.sp,
//                                            color = if (isSelected) Color(0xFFE2E8F0) else Color(0xFF64748B)
//                                        )
//                                    }
//                                }
//                            }
//                        }
//                    }
//                }

                // 5. Amenities & Highlights Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Amenities & Highlights",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )

                        amenityTags.chunked(2).forEach { rowTags ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowTags.forEach { tag ->
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = amenityIconFor(tag),
                                                contentDescription = null,
                                                tint = Color(0xFF1E3A5F),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = tag,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF0F172A),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (rowTags.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // 6. Collapsible House Rules & Check-in Info Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.onToggleHouseRules() }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "House Rules & Check-in Info",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Icon(
                                imageVector = if (uiState.isRulesExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle Rules",
                                tint = Color(0xFF0F172A)
                            )
                        }

                        AnimatedVisibility(visible = uiState.isRulesExpanded) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                rulesList.forEach { rule ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "•",
                                            fontSize = 14.sp,
                                            color = Color(0xFF0F172A),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = rule,
                                            fontSize = 12.sp,
                                            color = Color(0xFF334155),
                                            lineHeight = 18.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // 7. Customer Reviews Card (Bottom) — uses liveDetails.topReviews
                if (displayReviewCount > 0 || liveDetails.topReviews.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Customer Reviews ($displayReviewCount total)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkBlue
                                )
                                if (displayRating.isNotBlank()) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF59E0B)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = displayRating,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (liveDetails.topReviews.isEmpty()) {
                                Text(
                                    text = "No written Google reviews available yet.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            } else {
                                liveDetails.topReviews.forEach { review ->
                                    BoardingReviewCard(review = review)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Stay Edit Dialog
    if (showEditStayDialog) {
        var tempCheckIn by remember { mutableStateOf(uiState.checkInDate) }
        var tempCheckOut by remember { mutableStateOf(uiState.checkOutDate) }
        var tempNights by remember { mutableStateOf(uiState.nightsCount.toString()) }
        var tempPet by remember { mutableStateOf(uiState.petSummary) }

        AlertDialog(
            onDismissRequest = { showEditStayDialog = false },
            containerColor = Color.White,
            title = { Text("Update Stay Details", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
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
                        value = tempNights,
                        onValueChange = { tempNights = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Number of Nights") },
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
                        viewModel.updateStayDetails(
                            checkIn = tempCheckIn,
                            checkOut = tempCheckOut,
                            petSummary = tempPet,
                            nights = tempNights.toIntOrNull() ?: 1
                        )
                        showEditStayDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F))
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditStayDialog = false }) {
                    Text("Cancel")
                }
            }
        )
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

private fun amenityIconFor(tag: String): ImageVector {
    val lower = tag.lowercase()
    return when {
        "ac" in lower || "climate" in lower -> Icons.Default.AcUnit
        "vet" in lower || "medical" in lower -> Icons.Default.MedicalServices
        "cctv" in lower || "cam" in lower -> Icons.Default.Videocam
        "play" in lower || "turf" in lower || "lawn" in lower -> Icons.Default.Pets
        "meal" in lower || "food" in lower -> Icons.Default.Restaurant
        "care" in lower || "staff" in lower -> Icons.Default.SupportAgent
        else -> Icons.Default.CheckCircleOutline
    }
}

@Composable
private fun BoardingReviewCard(review: DoctorReview) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFAFAFC),
        border = BorderStroke(1.dp, AppDivider)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(AppIconBoxBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = review.reviewerName.firstOrNull()?.uppercase() ?: "G",
                            color = AppNavy,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = review.reviewerName,
                            color = AppNavy,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${review.petType} • ${review.date}",
                            color = AppSubGray,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFF6C23E),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = review.rating,
                        color = Color(0xFFF6C23E),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = review.comment,
                color = AppSubGray,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}