package com.example.vetcare.view.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import coil.compose.AsyncImage
import com.example.vetcare.data.FirestoreClinicItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.IntentUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClinicDetailsScreen(
    clinic: FirestoreClinicItem,
    formattedDistance: String = clinic.distance,
    onBackClick: () -> Unit,
    onBookAppointmentClick: (String) -> Unit
) {
    val context = LocalContext.current
    var resolvedImages by remember(clinic.id, clinic.galleryImages) {
        mutableStateOf(clinic.galleryImages)
    }
    var verificationDialogClinic by remember { mutableStateOf<FirestoreClinicItem?>(null) }

    LaunchedEffect(clinic.id, clinic.placeId, clinic.galleryImages) {
        if (clinic.galleryImages.isEmpty() && (clinic.placeId.isNotBlank() || clinic.hasValidCoordinates)) {
            val googlePhotos = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = clinic.placeId,
                latitude = clinic.latitude,
                longitude = clinic.longitude,
                maxPhotos = 3
            )
            if (googlePhotos.isNotEmpty()) {
                resolvedImages = googlePhotos
            }
        } else {
            resolvedImages = clinic.galleryImages
        }
    }
//
//    LaunchedEffect(clinic.id, clinic.placeId, clinic.galleryImages) {
//        if (clinic.galleryImages.isEmpty() && clinic.placeId.isNotBlank()) {
//            val googlePhotos = GooglePlacePhotoResolver.fetchLivePhotoUrls(
//                placeId = clinic.placeId,
//                maxPhotos = 3
//            )
//            if (googlePhotos.isNotEmpty()) {
//                resolvedImages = googlePhotos
//            }
//        } else {
//            resolvedImages = clinic.galleryImages
//        }
//    }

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
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkBlue
                    )
                }
                Text(
                    text = clinic.displayClinicName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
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
                    if (clinic.phone.isNotBlank()) {
                        OutlinedIconButton(
                            onClick = { IntentUtils.openDialer(context, clinic.phone) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF0F766E)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call", tint = Color(0xFF0F766E))
                        }
                    }

                    OutlinedIconButton(
                        onClick = {
//                            val target = if (clinic.hasValidCoordinates) {
//                                "${clinic.latitude},${clinic.longitude}"
//                            } else {
//                                clinic.direction.ifBlank { clinic.address }
//                            }
                            val target = listOf(clinic.displayClinicName, clinic.address)
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                                .ifBlank { "${clinic.latitude},${clinic.longitude}" }
                            IntentUtils.openGoogleMapsDirections(context, target)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBlue),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = "Directions", tint = DarkBlue)
                    }

                    Button(
                        onClick = { onBookAppointmentClick(clinic.id.ifBlank { clinic.placeId }) },
                        enabled = clinic.appointmentAvailable,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBlue),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (clinic.appointmentAvailable) "Book Appointment" else "Walk-In Only",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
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
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Horizontal Gallery Image Slider (Smart Fallback & Single-Image Handling)
            ClinicImageSlider(
                imageUrls = resolvedImages,
                fallbackImageRes = clinic.fallbackImageRes,
                contentDescription = clinic.displayClinicName
            )

            // 2. Primary Clinic & Doctor Header Card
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
                            text = clinic.displayClinicName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            modifier = Modifier.weight(1f, fill = false)
                        )
//                        if (clinic.isVerified) {
                            VerificationBadge(
                                isVerified = clinic.isVerified,
                                onClick = { verificationDialogClinic = clinic }
                            )
//                            Surface(shape = CircleShape, color = Color(0xFFE0F2F1)) {
//                                Row(
//                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
//                                    verticalAlignment = Alignment.CenterVertically,
//                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
//                                ) {
//                                    Icon(
//                                        Icons.Default.Verified,
//                                        contentDescription = null,
//                                        tint = Color(0xFF0F766E),
//                                        modifier = Modifier.size(12.dp)
//                                    )
//                                    Text(
//                                        text = "Verified",
//                                        fontSize = 10.sp,
//                                        fontWeight = FontWeight.Bold,
//                                        color = Color(0xFF0F766E)
//                                    )
//                                }
//                            }
//                        }
                    }

                    if (clinic.displayDoctorName.isNotBlank()) {
                        Text(
                            text = clinic.displayDoctorName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E)
                        )
                    }

                    val specLine = buildString {
                        append(clinic.specialty.ifBlank { "General Vet" })
                        if (clinic.experience.isNotBlank()) append(" • ${clinic.experience}")
                    }
                    Text(
                        text = specLine,
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )

                    // Metrics Strip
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
                                Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                Text(
                                    text = if (clinic.reviewCount > 0) {
                                        "${clinic.rating} (${clinic.reviewCount} Reviews)"
                                    } else {
                                        clinic.rating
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
                                text = "Fee: ${clinic.formattedFee}",
                                color = Color(0xFF0F766E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (clinic.emergencyAvailable) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.LocalHospital, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(15.dp))
                                Text(
                                    text = "24x7 Emergency Veterinary Services Available",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFB91C1C)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Timings, Address & Contact Card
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
                        text = "Timings & Location",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkBlue
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(16.dp))
                        Column {
                            Text(
                                text = "${clinic.openDays} • ${clinic.effectiveOpenHours}",
                                fontSize = 12.sp,
                                color = Color(0xFF1E293B),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (clinic.isOpen) "Currently Open" else "Currently Closed",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (clinic.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C)
                            )
                        }
                    }

                    if (clinic.address.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = DarkBlue, modifier = Modifier.size(16.dp))
                            Text(
                                text = clinic.address,
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (clinic.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(16.dp))
                            Text(
                                text = clinic.phone,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }
                }
            }

            // 4. Optional About Clinic (Hidden if blank)
            if (clinic.about.isNotBlank() && clinic.about != "-") {
                DetailTextCard(title = "About Clinic", body = clinic.about)
            }

            // 5. Optional About Doctor (Hidden if blank)
            if (clinic.aboutDoctor.isNotBlank()) {
                DetailTextCard(title = "About Doctor", body = clinic.aboutDoctor)
            }

            // 6. Optional Specialties, Services & Facilities Chips (Hidden when empty)
            if (clinic.specialties.isNotEmpty()) {
                DetailChipsCard(title = "Available Veterinary Specialties", items = clinic.specialties)
            }
            if (clinic.servicesProvided.isNotEmpty()) {
                DetailChipsCard(title = "Services Provided", items = clinic.servicesProvided)
            }
            if (clinic.facilitiesAvailable.isNotEmpty()) {
                DetailChipsCard(title = "Facilities Available", items = clinic.facilitiesAvailable)
            }

            // 7. Optional Additional Doctors Team (Hidden when empty)
            val activeDoctors = clinic.doctors.filter { it.isActive && it.doctorName.isNotBlank() }
            if (activeDoctors.isNotEmpty()) {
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
                            text = "Veterinary Team (${activeDoctors.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue
                        )

                        activeDoctors.forEach { doc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = doc.bestImageUrl.ifBlank { clinic.fallbackImageRes },
                                        contentDescription = doc.doctorName,
                                        placeholder = painterResource(id = clinic.fallbackImageRes),
                                        error = painterResource(id = clinic.fallbackImageRes),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE2E8F0))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.doctorName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DarkBlue
                                        )
                                        Text(
                                            text = listOf(doc.specialty, doc.experience)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • "),
                                            fontSize = 11.sp,
                                            color = Color(0xFF475569)
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2F1)) {
                                        Text(
                                            text = doc.formattedFee,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F766E),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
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

/**
 * Horizontal Gallery Image Slider:
 * - If multiple URLs exist (e.g., clinicImageUrl + doctorImageUrl + imageUrl), renders a snapping horizontal slider with indicator dots.
 * - If one URL is missing (e.g., clinicImageUrl blank), renders only the remaining available URL(s).
 * - If only 1 URL is available, renders a single full-width image.
 * - If 0 URLs are available, renders 1 fallback placeholder image.
 */
@Composable
fun ClinicImageSlider(
    imageUrls: List<String>,
    fallbackImageRes: Int,
    contentDescription: String
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        when {
            imageUrls.isEmpty() -> {
                AsyncImage(
                    model = fallbackImageRes,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                )
            }
            imageUrls.size == 1 -> {
                AsyncImage(
                    model = imageUrls.first(),
                    contentDescription = contentDescription,
                    placeholder = painterResource(id = fallbackImageRes),
                    error = painterResource(id = fallbackImageRes),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                )
            }
            else -> {
                Box(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(
                        state = listState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(imageUrls) { idx, url ->
                            AsyncImage(
                                model = url,
                                contentDescription = "$contentDescription photo ${idx + 1}",
                                placeholder = painterResource(id = fallbackImageRes),
                                error = painterResource(id = fallbackImageRes),
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier
                                    .fillParentMaxWidth()
                                    .height(230.dp)
                            )
                        }
                    }

                    // Counter Badge (top-right)
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${(currentIndex + 1).coerceAtMost(imageUrls.size)} / ${imageUrls.size}",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    // Pagination Dots (bottom-center)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        imageUrls.forEachIndexed { idx, _ ->
                            val isSelected = idx == currentIndex
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (isSelected) 16.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) Color.White else Color.White.copy(
                                            alpha = 0.5f
                                        )
                                    )
                                    .clickable {
                                        scope.launch { listState.animateScrollToItem(idx) }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTextCard(title: String, body: String) {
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
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkBlue
            )
            Text(
                text = body,
                fontSize = 12.sp,
                color = Color(0xFF475569),
                lineHeight = 18.sp
            )
        }
    }
}
@Composable
private fun DetailChipsCard(title: String, items: List<String>) {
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
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkBlue
            )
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