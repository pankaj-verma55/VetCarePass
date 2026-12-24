package com.example.vetcare.view.Screen

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.vetcare.ViewModel.PharmacyViewModel
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.PharmacyItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.utils.DistanceUtils
import com.example.vetcare.utils.IntentUtils
import com.example.vetcare.utils.openWhatsAppChat
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PharmacyDetailsScreen(
    shop: PharmacyItem,
    shopId: String,
    formattedDistance: String = shop.distance,
    viewModel: PharmacyViewModel = viewModel(),
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val shop: PharmacyItem? = remember(uiState.allActivePharmacy, shopId) {
        uiState.allActivePharmacy.find { it.id == shopId || it.placeId == shopId }
    }

    var isSafetyExpanded by remember { mutableStateOf(true) }
//    var showVerifyDialog by remember { mutableStateOf(false) }

    val prescriptionPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.onPrescriptionUploaded(it.toString()) }
    }

    fun callShop(phone: String) {
        if (phone.isNotBlank()) {
            context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$phone".toUri()))
        }
    }

    fun openDirections(target: PharmacyItem) {
        val query = if (target.latitude != 0.0 && target.longitude != 0.0) {
            "google.navigation:q=${target.latitude},${target.longitude}"
        } else {
            "geo:0,0?q=${Uri.encode("${target.name}, ${target.address}")}"
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, query.toUri()))
    }

    val cleanDigits = shop?.phone?.replace(Regex("[^0-9]"), "")
    val hasPhone = cleanDigits?.length!! >= 10

    var resolvedImages by remember(shop.id, shop.galleryImages) {
        mutableStateOf(shop.galleryImages)
    }

    var verificationDialog by remember { mutableStateOf<PharmacyItem?>(null) }

    LaunchedEffect(shop.id, shop.placeId, shop.galleryImages) {
        if (shop.galleryImages.isEmpty() && (shop.placeId.isNotBlank() || shop.hasValidCoordinates)) {
            val googlePhotos = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = shop.placeId,
                latitude = shop.latitude,
                longitude = shop.longitude,
                maxPhotos = 3
            )
            if (googlePhotos.isNotEmpty()) {
                resolvedImages = googlePhotos
            }
        } else {
            resolvedImages = shop.galleryImages
        }
    }
    val liveDistance = DistanceUtils.calculateDistanceKm(
        userLat = uiState.userLocation?.latitude,
        userLng = uiState.userLocation?.longitude,
        clinicLat = shop.latitude,
        clinicLng = shop.longitude
    ) ?: shop.distanceKm.takeIf { it > 0.0 }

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
                            tint = Color(0xFF1E3A5F)
                        )
                    }
                    Text(
                        text = "Pharmacy Details",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A5F),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = {
                    val shareText = buildString {
                        append("Check out ${shop?.displayShopName} on VetCare Pass")
                        if (shop?.displayAddress?.isNotBlank() == true) append("\nAddress: ${shop.displayAddress}")
                        if (shop?.phone?.isNotBlank() == true) append("\nPhone: ${shop.phone}")
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(
                        Intent.createChooser(
                            sendIntent,
                            "Share Pharmacy Details"
                        )
                    )
                }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "Share",
                        tint = Color(0xFF1E3A5F)
                    )
                }
            }
        },
        bottomBar = {
            if (shop != null) {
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
                                onClick = { IntentUtils.openDialer(context, shop.phone) },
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
                                val target = listOf(shop.displayShopName, shop.displayAddress)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                                    .ifBlank { "${shop.latitude},${shop.longitude}" }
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
                                "Hii, I found ${shop.displayShopName} on VetCare Pass and would like to inquire about pet grooming services."

                            Button(
                                onClick = {
                                    openWhatsAppChat(
                                        context = context,
                                        phoneNumber = shop.phone,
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
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF0F766E))
                }
            }

            shop == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pharmacy details not found.",
                        color = Color(0xFF64748B),
                        fontSize = 14.sp
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Image Slider Section
                    ClinicImageSlider(
                        imageUrls = resolvedImages,
                        fallbackImageRes = shop.fallbackImageRes,
                        contentDescription = shop.displayShopName
                    )
//                    PharmacyImageSlider(
//                        shop = shop,
//                        isVerified = shop.isVerified,
//                        isOpen = shop.isOpen,
//                        timings = shop.timings
//                    )

                    // 2. Primary Shop Info Card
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = shop.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (shop.isVerified) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                                    border = BorderStroke(
                                        1.dp,
                                        if (shop.isVerified) Color(0xFF16A34A) else Color(0xFFCBD5E1)
                                    ),
                                    modifier = Modifier.clickable { verificationDialog = shop }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (shop.isVerified) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF16A34A),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = if (shop.isVerified) "Verified" else "Not Verified",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (shop.isVerified) Color(0xFF15803D) else Color(
                                                0xFF64748B
                                            )
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Types of medicines offer",
//                            shop.displayServices,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF0F766E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFF59E0B)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = 6.dp,
                                            vertical = 3.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "${shop.rating} (${shop.reviewCount})",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (liveDistance != null && liveDistance > 0.0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF1F5F9)
                                    ) {
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.1f KM", liveDistance),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF334155),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
//                                Surface(
//                                    shape = RoundedCornerShape(6.dp),
//                                    color = Color(0xFFF1F5F9)
//                                ) {
//                                    Text(
//                                        text = formattedDistance.ifBlank { "--KM Away" },
//                                        color = Color(0xFF1E3A5F),
//                                        fontSize = 10.sp,
//                                        fontWeight = FontWeight.SemiBold,
//                                        modifier = Modifier.padding(
//                                            horizontal = 6.dp,
//                                            vertical = 3.dp
//                                        )
//                                    )
//                                }

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (shop.isOpen) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                ) {
                                    Text(
                                        text = if (shop.isOpen) "Open • Closes ${shop.timings}" else "Closed",
                                        color = if (shop.isOpen) Color(0xFF15803D) else Color(
                                            0xFFB91C1C
                                        ),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(
                                            horizontal = 6.dp,
                                            vertical = 3.dp
                                        )
                                    )
                                }
                            }

//                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
//                                Button(
//                                    onClick = { callShop(shop.phone) },
//                                    colors = ButtonDefaults.buttonColors(
//                                        containerColor = Color(
//                                            0xFF0F766E
//                                        )
//                                    ),
//                                    shape = RoundedCornerShape(8.dp),
//                                    modifier = Modifier
//                                        .weight(1f)
//                                        .height(38.dp)
//                                ) {
//                                    Icon(
//                                        Icons.Default.Call,
//                                        contentDescription = null,
//                                        modifier = Modifier.size(15.dp)
//                                    )
//                                    Spacer(Modifier.width(5.dp))
//                                    Text(
//                                        "Call Pharmacy",
//                                        fontSize = 12.sp,
//                                        fontWeight = FontWeight.SemiBold
//                                    )
//                                }
//
//                                OutlinedButton(
//                                    onClick = { openDirections(shop) },
//                                    border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
//                                    colors = ButtonDefaults.outlinedButtonColors(
//                                        contentColor = Color(
//                                            0xFF1E3A5F
//                                        )
//                                    ),
//                                    shape = RoundedCornerShape(8.dp),
//                                    modifier = Modifier
//                                        .weight(1f)
//                                        .height(38.dp)
//                                ) {
//                                    Icon(
//                                        Icons.Default.Directions,
//                                        contentDescription = null,
//                                        modifier = Modifier.size(15.dp)
//                                    )
//                                    Spacer(Modifier.width(5.dp))
//                                    Text(
//                                        "Get Directions",
//                                        fontSize = 12.sp,
//                                        fontWeight = FontWeight.SemiBold
//                                    )
//                                }
//                            }
                        }
                    }

//                    // 3. Call-to-Order Banner
//                    Surface(
//                        shape = RoundedCornerShape(12.dp),
//                        color = Color(0xFFD9F2EC),
//                        border = BorderStroke(1.dp, Color(0xFFB2DFDB)),
//                        modifier = Modifier.fillMaxWidth()
//                    ) {
//                        Row(
//                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
//                            verticalAlignment = Alignment.CenterVertically,
//                            horizontalArrangement = Arrangement.spacedBy(10.dp)
//                        ) {
//                            Icon(
//                                imageVector = Icons.Default.PhoneInTalk,
//                                contentDescription = null,
//                                tint = Color(0xFF0F766E),
//                                modifier = Modifier.size(26.dp)
//                            )
//
//                            Column(modifier = Modifier.weight(1f)) {
//                                Text(
//                                    text = "Call Directly to Order Pet Medicines",
//                                    fontSize = 12.sp,
//                                    fontWeight = FontWeight.Bold,
//                                    color = Color(0xFF0F172A)
//                                )
//                                Text(
//                                    text = "Call the pharmacist to check stock, ask for pet medicine pricing, or arrange fast home delivery.",
//                                    fontSize = 10.sp,
//                                    lineHeight = 14.sp,
//                                    color = Color(0xFF334155)
//                                )
//                            }
//
//                            Button(
//                                onClick = { prescriptionPicker.launch("image/*") },
//                                colors = ButtonDefaults.buttonColors(
//                                    containerColor = Color.White,
//                                    contentColor = Color(0xFF0F172A)
//                                ),
//                                shape = RoundedCornerShape(8.dp),
//                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
//                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
//                                modifier = Modifier.height(32.dp)
//                            ) {
//                                Text(
//                                    text = if (uiState.prescriptionUri != null) "Change Rx" else "Upload Rx",
//                                    fontSize = 11.sp,
//                                    fontWeight = FontWeight.SemiBold
//                                )
//                            }
//                        }
//                    }

                    // 4. Address & Location Card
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
                                "Address & Location",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E3A5F)
                            )
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(shop.address, fontSize = 12.sp, color = Color(0xFF475569))
//                                    Spacer(Modifier.height(4.dp))
//                                    Text(
//                                        text = "View on Google Maps →",
//                                        fontSize = 11.sp,
//                                        fontWeight = FontWeight.SemiBold,
//                                        color = Color(0xFF0F766E),
//                                        textDecoration = TextDecoration.Underline,
//                                        modifier = Modifier.clickable { openDirections(shop) }
//                                    )
                                }
                            }
                            if (shop.phone.isNotBlank()) {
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
                                        text = shop.phone,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E293B)
                                    )
                                }
                            }
                        }
                    }

                    // 5. Medicines & Supplies Available Card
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
                                "Medicines & Supplies Available",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E3A5F)
                            )

                            val items = listOf(
                                "Prescription Vet Meds, Antibiotics & Dewormers",
                                "Flea, Tick & Heartworm Prevention (Bravecto, NexGard)",
                                "Puppy & Kitten Vaccines & Essential Supplements",
                                "Chronic Care & Specialized Animal Treatments"
                            )

                            items.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF0F766E),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(item, fontSize = 11.sp, color = Color(0xFF475569))
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val tags = listOf(
                                    "Home Delivery",
                                    "Vet Rx Accepted",
                                    "Pet Specialists",
                                    "24/7 Phone Support"
                                )
                                items(tags) { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = BorderStroke(0.5.dp, Color(0xFFCBD5E1))
                                    ) {
                                        Text(
                                            text = tag,
                                            fontSize = 10.sp,
                                            color = Color(0xFF334155),
                                            modifier = Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 4.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6. Opening Hours Card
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
                                "Opening Hours",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E3A5F)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Monday - Sunday: 9:00 AM - 9:30 PM",
                                    fontSize = 12.sp,
                                    color = Color(0xFF475569)
                                )
                            }
                            Text(
                                text = "Home delivery available between 10:00 AM and 8:00 PM",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                    // 7. Ordering Information Notes Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isSafetyExpanded = !isSafetyExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Ordering Information",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E3A5F)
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
                                    Text(
                                        "• For prescription drugs (Rx), keep your veterinarian's prescription ready to share over call/WhatsApp.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF475569)
                                    )
                                    Text(
                                        "• Confirm your pet's exact weight with the pharmacist for accurate dosage.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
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
                    text = if (selected.isVerified) "Verified Grooming Studio" else "Unverified Listing",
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
//    if (showVerifyDialog && shop != null) {
//        AlertDialog(
//            onDismissRequest = { showVerifyDialog = false },
//            containerColor = Color.White,
//            title = {
//                Text(
//                    text = if (shop.isVerified) "Verified Partner" else "Awaiting Verification",
//                    fontWeight = FontWeight.Bold,
//                    color = Color(0xFF1E3A5F)
//                )
//            },
//            text = {
//                Text(
//                    text = if (shop.isVerified) {
//                        "${shop.name} has been verified as a trusted veterinary pharmacy by VetCare Pass."
//                    } else {
//                        "${shop.name} was discovered nearby and is awaiting official verification. Confirm stock and Rx rules over the call."
//                    },
//                    fontSize = 13.sp,
//                    color = Color(0xFF475569)
//                )
//            },
//            confirmButton = {
//                TextButton(onClick = { showVerifyDialog = false }) {
//                    Text("Got It", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold)
//                }
//            }
//        )
//    }
}

@Composable
fun PharmacyImageSlider(
    shop: PharmacyItem,
    isVerified: Boolean,
    isOpen: Boolean,
    timings: String,
    modifier: Modifier = Modifier
) {
    val initialImages = remember(shop.id, shop.galleryImages, shop.imageUrl) {
        shop.galleryImages.ifEmpty {
            listOfNotNull(shop.imageUrl.trim().takeIf { it.isNotBlank() })
        }
    }

    var resolvedImages by remember(shop.id, initialImages) {
        mutableStateOf(initialImages)
    }

    LaunchedEffect(shop.id, shop.placeId, initialImages) {
        if (initialImages.isEmpty() && (shop.placeId.isNotBlank() || shop.hasValidCoordinates)) {
            val googlePhotos = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = shop.placeId,
                latitude = shop.latitude,
                longitude = shop.longitude,
                maxPhotos = 3
            )
            if (googlePhotos.isNotEmpty()) {
                resolvedImages = googlePhotos
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        ClinicImageSlider(
            imageUrls = resolvedImages,
            fallbackImageRes = shop.fallbackImageRes,
            contentDescription = shop.displayShopName
        )

        // Overlay Badges (bottom-start)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isVerified) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF16A34A),
                    border = BorderStroke(1.dp, Color.White)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Verified",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
                border = BorderStroke(1.dp, Color.White)
            ) {
                Text(
                    text = if (isOpen) "Open Now • $timings" else "Closed",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}