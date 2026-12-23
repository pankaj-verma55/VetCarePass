package com.example.vetcare.view.Screen

import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vetcare.data.DoctorReview
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.data.remote.places.GooglePlaceReviewResolver
import com.example.vetcare.data.remote.places.PlaceReviewSummary
import com.example.vetcare.ui.theme.AppDivider
import com.example.vetcare.ui.theme.AppIconBoxBg
import com.example.vetcare.ui.theme.AppNavy
import com.example.vetcare.ui.theme.AppSubGray
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.ui.theme.green
import com.example.vetcare.ui.theme.red
import com.example.vetcare.utils.IntentUtils
import com.example.vetcare.utils.calculateTotalOpenDays
import com.example.vetcare.utils.openWhatsAppChat

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun GroomingDetailsScreen1(
    salon: GroomingSalonItem,
    formattedDistance: String = salon.distance,
    onBackClick: () -> Unit
) {
    var isSafetyExpanded by remember { mutableStateOf(true) }
    val context = LocalContext.current
    var resolvedImages by remember(salon.id, salon.galleryImages) {
        mutableStateOf(salon.galleryImages)
    }
    var verificationDialogSalon by remember { mutableStateOf<GroomingSalonItem?>(null) }

    // 1. Live Google Places details (Timings, Open Status, Weekly Schedule & Top 3 Reviews)
    var liveDetails by remember(salon.id, salon.placeId) {
        mutableStateOf(
            PlaceReviewSummary(
                averageRating = salon.rating,
                totalReviewCount = salon.reviewCount
            )
        )
    }

    LaunchedEffect(salon.id, salon.placeId) {
        if (salon.placeId.isNotBlank()) {
            val fetched = GooglePlaceReviewResolver.fetchLiveDetails(
                placeId = salon.placeId,
                maxReviews = 3
            )
            liveDetails = fetched.copy(
                averageRating = fetched.averageRating.ifBlank { salon.rating },
                totalReviewCount = if (fetched.totalReviewCount > 0) fetched.totalReviewCount else salon.reviewCount
            )
        }
    }

    // 2. Live Google Place Photos fallback
    LaunchedEffect(salon.id, salon.placeId, salon.galleryImages) {
        if (salon.galleryImages.isEmpty() && (salon.placeId.isNotBlank() || salon.hasValidCoordinates)) {
            val googlePhotos = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = salon.placeId,
                latitude = salon.latitude,
                longitude = salon.longitude,
                maxPhotos = 3
            )
            if (googlePhotos.isNotEmpty()) {
                resolvedImages = googlePhotos
            }
        } else {
            resolvedImages = salon.galleryImages
        }
    }

    // 3. Derived Open/Closed & Weekly Open Days status
    val totalOpenDays = remember(liveDetails.weekdaySchedule, salon.openDays) {
        calculateTotalOpenDays(liveDetails.weekdaySchedule, salon.openDays)
    }
    val isSalonOpen = liveDetails.isOpenNow ?: salon.isOpen
    val isPermanentlyOrTempClosed =
        liveDetails.businessStatus == "CLOSED_PERMANENTLY" ||
                liveDetails.businessStatus == "CLOSED_TEMPORARILY"

    val statusLine = remember(
        liveDetails.businessStatus,
        isSalonOpen,
        liveDetails.nextCloseText,
        liveDetails.nextOpenText,
        totalOpenDays
    ) {
        when (liveDetails.businessStatus) {
            "CLOSED_PERMANENTLY" -> "Permanently Closed"
            "CLOSED_TEMPORARILY" -> "Temporarily Closed"
            else -> buildString {
                append(if (isSalonOpen) "Currently Open" else "Currently Closed")
                val nextTime =
                    if (isSalonOpen) liveDetails.nextCloseText else liveDetails.nextOpenText
                if (nextTime.isNotBlank()) append(" • $nextTime")
                if (totalOpenDays > 0) append(" • Open $totalOpenDays days/week")
            }
        }
    }

    val cleanDigits = salon.phone.replace(Regex("[^0-9]"), "")
    val hasPhone = cleanDigits.length >= 10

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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkBlue
                    )
                }
                Text(
                    text = salon.displaySalonName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val shareText = buildString {
                            append("Check out ${salon.displaySalonName} on VetCare Pass")
                            // [MODIFIED] Use displayAddress so Google Places & Firestore addresses both share cleanly
                            if (salon.displayAddress.isNotBlank()) append("\nAddress: ${salon.displayAddress}")
                            if (salon.phone.isNotBlank()) append("\nPhone: ${salon.phone}")
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                sendIntent,
                                "Share Grooming Salon"
                            )
                        )
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = DarkBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPhone) {
                        OutlinedButton(
                            onClick = { IntentUtils.openDialer(context, salon.phone) },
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
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Call",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F766E)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            // [MODIFIED] Use displayAddress so directions work for both Google Places & Firestore salons
                            val target = listOf(salon.displaySalonName, salon.displayAddress)
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                                .ifBlank { "${salon.latitude},${salon.longitude}" }
                            IntentUtils.openGoogleMapsDirections(context, target)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBlue),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = if (hasPhone) {
                            Modifier.height(44.dp)
                        } else {
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Directions,
                            contentDescription = "Direction",
                            tint = DarkBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (hasPhone) "Direction" else "Get Directions",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DarkBlue
                        )
                    }

                    if (hasPhone) {
                        val defaultMessage =
                            "Hii, I found ${salon.displaySalonName} on VetCare Pass and would like to inquire about pet grooming services."

                        Button(
                            onClick = {
                                openWhatsAppChat(
                                    context = context,
                                    phoneNumber = salon.phone,
                                    message = defaultMessage
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "Chat on WhatsApp",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Chat on WhatsApp",
                                fontSize = 13.sp,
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Horizontal Gallery Image Slider (Reuses ClinicImageSlider)
            ClinicImageSlider(
                imageUrls = resolvedImages,
                fallbackImageRes = salon.fallbackImageRes,
                contentDescription = salon.displaySalonName
            )

            // 2. Primary Grooming Salon Header Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = salon.displaySalonName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Surface(
                            shape = CircleShape,
                            color = if (salon.isVerified) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                            border = BorderStroke(
                                1.dp,
                                if (salon.isVerified) Color(0xFF16A34A) else Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier.clickable { verificationDialogSalon = salon }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (salon.isVerified) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF16A34A),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = if (salon.isVerified) "Verified" else "Not Verified",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (salon.isVerified) Color(0xFF15803D) else Color(
                                        0xFF64748B
                                    )
                                )
                            }
                        }
                    }

                    Text(
                        text = salon.displayServices,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F766E)
                    )
//                    // [MODIFIED] Guard with if (salon.displayAddress.isNotBlank()) so empty address doesn't show a stray pin
//                    if (salon.displayAddress.isNotBlank()) {
//                        Row(
//                            verticalAlignment = Alignment.CenterVertically,
//                            horizontalArrangement = Arrangement.spacedBy(3.dp)
//                        ) {
//                            Icon(
//                                imageVector = Icons.Default.LocationOn,
//                                contentDescription = null,
//                                tint = Color(0xFF64748B),
//                                modifier = Modifier.size(13.dp)
//                            )
//                            Text(
//                                text = salon.displayAddress,
//                                fontSize = 12.sp,
//                                color = Color(0xFF64748B),
//                                maxLines = 1,
//                                overflow = TextOverflow.Ellipsis
//                            )
//                        }
//                    }

                    // Metrics Strip: Rating | Distance | Starting Price
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (liveDetails.totalReviewCount > 0) {
                                        "${liveDetails.averageRating} (${liveDetails.totalReviewCount} Reviews)"
                                    } else {
                                        liveDetails.averageRating.ifBlank { salon.rating }
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (formattedDistance.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF1F5F9)) {
                                Text(
                                    text = formattedDistance,
                                    color = DarkBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2F1)) {
                            Text(
                                text = salon.formattedStartingPrice,
                                color = Color(0xFF0F766E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // [MODIFIED] Uses salon.hasHomeService
                    if (salon.hasHomeService) {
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
                                    modifier = Modifier.size(15.dp)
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
                }
            }

            // 3. Timings, Live Open Status, Weekly Schedule & Location Card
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
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {

                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "${salon.openDays} • ${salon.effectiveOpenHours}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF1E293B),
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = statusLine,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (!isPermanentlyOrTempClosed && isSalonOpen) green else red
                                    )
                                    if (liveDetails.weekdaySchedule.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        liveDetails.weekdaySchedule.forEach { dayLine ->
                                            Text(
                                                text = dayLine,
                                                fontSize = 11.sp,
                                                color = Color(0xFF475569)
                                            )
                                        }
                                    }
                                }
                            }

                            // [MODIFIED] Uses salon.displayAddress
                            if (salon.displayAddress.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = DarkBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = salon.displayAddress,
                                        fontSize = 12.sp,
                                        color = Color(0xFF475569),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (salon.phone.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = null,
                                        tint = Color(0xFF0F766E),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = salon.phone,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E293B)
                                    )
                                }
                            }

                        }
                    }
                }
            }

            // 4. Optional About Grooming Salon
            if (salon.about.isNotBlank() && salon.about != "-") {
                GroomingDetailTextCard(title = "About Grooming Studio", body = salon.about)
            }

            // 5. Optional Grooming Services & Facilities Chips
            if (salon.servicesProvided.isNotEmpty()) {
                GroomingDetailChipsCard(
                    title = "Grooming Services Offered",
                    items = salon.servicesProvided
                )
            }
            if (salon.facilitiesAvailable.isNotEmpty()) {
                GroomingDetailChipsCard(
                    title = "Studio Facilities",
                    items = salon.facilitiesAvailable
                )
            }

            // 6. Live Google Maps Customer Reviews (Total Count + Top 3 Reviews)
            if (liveDetails.totalReviewCount > 0 || liveDetails.topReviews.isNotEmpty()) {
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
                                text = "Customer Reviews (${liveDetails.totalReviewCount} total)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkBlue
                            )
                            if (liveDetails.averageRating.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFF59E0B)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = 7.dp,
                                            vertical = 3.dp
                                        ),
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
                                            text = liveDetails.averageRating,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        liveDetails.topReviews.forEach { review ->
                            GroomingReviewCard(review = review)
                        }
                    }
                }
            }
        }
    }

    verificationDialogSalon?.let { selected ->
        AlertDialog(
            onDismissRequest = { verificationDialogSalon = null },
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
                TextButton(onClick = { verificationDialogSalon = null }) {
                    Text("Got it", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun GroomingReviewCard(review: DoctorReview) {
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

@Composable
private fun GroomingDetailTextCard(title: String, body: String) {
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
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DarkBlue)
            Text(text = body, fontSize = 12.sp, color = Color(0xFF475569), lineHeight = 18.sp)
        }
    }
}

@Composable
private fun GroomingDetailChipsCard(title: String, items: List<String>) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DarkBlue)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.chunked(2).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { label ->
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFE0F2F1),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF0F766E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}