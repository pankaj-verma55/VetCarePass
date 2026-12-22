package com.example.vetcare.view.Screen

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.vetcare.ViewModel.PetFoodViewModel
import com.example.vetcare.data.PetFoodItem
import com.example.vetcare.data.PharmacyItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import kotlin.collections.ifEmpty

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoodDetailsScreen(
    shopId: String,
    viewModel: PetFoodViewModel,
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(shopId) {
        viewModel.selectShopById(shopId)
    }

//    val shop: PetFoodItem? = uiState.selectedShop
//        ?: uiState.allShops.find { it.id == shopId || it.placeId == shopId }
    val shop: PetFoodItem? = remember(
        uiState.selectedShop,
        uiState.allActiveShops,
        uiState.allShops,
        shopId
    ) {
        uiState.selectedShop?.takeIf { it.id == shopId || it.placeId == shopId }
            ?: uiState.allActiveShops.find { it.id == shopId || it.placeId == shopId }
            ?: uiState.allShops.find { it.id == shopId || it.placeId == shopId }
    }

    var isWeeklyTimingsExpanded by remember { mutableStateOf(false) }
    var isBookmarked by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf(false) }

    fun dialShop(phone: String) {
        if (phone.isNotBlank()) {
            context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$phone".toUri()))
        } else {
            Toast.makeText(context, "Phone number not available", Toast.LENGTH_SHORT).show()
        }
    }

    fun openDirections(target: PetFoodItem) {
        val query = if (target.hasValidCoordinates) {
            "google.navigation:q=${target.latitude},${target.longitude}"
        } else {
            "geo:0,0?q=${Uri.encode("${target.name}, ${target.address}")}"
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, query.toUri()))
    }

    fun openWhatsApp(target: PetFoodItem) {
        val cleanDigits = target.phone.replace(Regex("[^0-9]"), "")
        if (cleanDigits.length < 10) {
            Toast.makeText(context, "WhatsApp number not available", Toast.LENGTH_SHORT).show()
            return
        }
        val formattedNumber = if (cleanDigits.length == 10) "91$cleanDigits" else cleanDigits
        val message =
            "Hii, I found ${target.name} on VetCare Pass and would like to inquire about pet food availability."
        val url = "https://wa.me/$formattedNumber?text=${Uri.encode(message)}"
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }

    fun shareShop(target: PetFoodItem) {
        val shareText = buildString {
            append(target.name)
            if (target.address.isNotBlank()) append("\n${target.address}")
            if (target.phone.isNotBlank()) append("\nPhone: ${target.phone}")
            append("\nFound on VetCare Pass")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share Pet Food Shop"))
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
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                    Column {
                        Text(
                            text = "Shop Details",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pet Food & Supplies",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { shop?.let { shareShop(it) } },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = Color(0xFF1E3A5F),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            isBookmarked = !isBookmarked
                            Toast.makeText(
                                context,
                                if (isBookmarked) "Shop saved" else "Removed from saved",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) Color(0xFF0F766E) else Color(0xFF1E3A5F),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (shop != null) {
                val cleanDigits = shop.phone.replace(Regex("[^0-9]"), "")
                val hasPhone = cleanDigits.length >= 10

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
                                onClick = { dialShop(shop.phone) },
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
                            onClick = { openDirections(shop) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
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
                                tint = Color(0xFF1E3A5F),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (hasPhone) "Direction" else "Get Directions",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E3A5F)
                            )
                        }

                        if (hasPhone) {
                            Button(
                                onClick = { openWhatsApp(shop) },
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
                        text = "Pet food shop details not found.",
                        color = Color(0xFF64748B),
                        fontSize = 14.sp
                    )
                }
            }
            else -> {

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


                val serviceTags = buildList {
                    if (shop.hasHomeDelivery) add("Home Delivery")
                    add("In-Store Pickup")
                    if (shop.categories.isNotEmpty()) {
                        addAll(shop.categories)
                    } else {
                        addAll(listOf("Dog Food", "Cat Food", "Puppy Nutrition", "Pet Treats", "Accessories"))
                    }
                }.distinct()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Hero Store Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFE0F2F1))
                            ) {
                                ClinicImageSlider(
                                    imageUrls = resolvedImages,
                                    fallbackImageRes = shop.fallbackImageRes,
                                    contentDescription = shop.name
                                )

                                if (shop.isVerified) {
                                    Surface(
                                        onClick = { showVerifyDialog = true },
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.White.copy(alpha = 0.95f),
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
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = null,
                                                tint = Color(0xFF0F766E),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Verified by VetCare Pass",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0F172A)
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = shop.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )

                            // Rating, Verified, Distance, Open Status Badges
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFFEF3C7)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFF59E0B),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${shop.rating} (${shop.reviewCount} Reviews)",
                                                color = Color(0xFFB45309),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                item {
                                    Surface(
                                        onClick = { showVerifyDialog = true },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (shop.isVerified) Color(0xFFE0F2F1) else Color(0xFFF1F5F9)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = null,
                                                tint = if (shop.isVerified) Color(0xFF0F766E) else Color(0xFF64748B),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = if (shop.isVerified) "Verified Partner" else "Not Verified",
                                                color = if (shop.isVerified) Color(0xFF0F766E) else Color(0xFF475569),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                if (shop.distance.isNotBlank()) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFF1F5F9)
                                        ) {
                                            Text(
                                                text = "${shop.distance} Away",
                                                color = Color(0xFF1E3A5F),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                item {
                                    val openBg = if (shop.isOpen) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                    val openText = if (shop.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C)
                                    val label = if (shop.isOpen) {
                                        if (shop.timings.isNotBlank()) "Open Now • ${shop.timings}" else "Open Now"
                                    } else {
                                        "Closed"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = openBg
                                    ) {
                                        Text(
                                            text = label,
                                            color = openText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Services & Availability Card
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
                                text = "Services & Availability",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                serviceTags.chunked(2).forEach { rowTags ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        rowTags.forEach { tag ->
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFFF8FAFC),
                                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF334155),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                        if (rowTags.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            Text(
                                text = shop.availabilitySummary.ifBlank {
                                    "Stocking dog food, cat food, treats, prescription diets, and pet accessories."
                                },
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                lineHeight = 17.sp
                            )
                        }
                    }

                    // 3. Location & Hours Card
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
                                text = "Location & Hours",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )

                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Color(0xFF1E3A5F),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = shop.address.ifBlank { shop.city },
                                    fontSize = 12.sp,
                                    color = Color(0xFF334155),
                                    lineHeight = 17.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isWeeklyTimingsExpanded = !isWeeklyTimingsExpanded },
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFF1E3A5F),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (shop.timings.isNotBlank()) {
                                                "Open Today: ${shop.timings}"
                                            } else {
                                                "Confirm timings on call"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = if (shop.timings.isNotBlank()) "Mon - Sun: ${shop.timings}" else "Hours vary by day",
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Weekly Timings",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E3A5F)
                                    )
                                    Icon(
                                        imageVector = if (isWeeklyTimingsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = Color(0xFF1E3A5F),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isWeeklyTimingsExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 24.dp, top = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(day, fontSize = 11.sp, color = Color(0xFF64748B))
                                            Text(
                                                shop.timings.ifBlank { "Call to confirm" },
                                                fontSize = 11.sp,
                                                color = Color(0xFF334155)
                                            )
                                        }
                                    }
                                }
                            }

                            if (shop.phone.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.clickable { dialShop(shop.phone) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = null,
                                        tint = Color(0xFF1E3A5F),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = shop.phone,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF0F172A)
                                    )
                                }
                            }
                        }
                    }

                    // 4. About Store Card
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
                                text = "About Store",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "Providing pet food, treats, nutrition, and daily pet supplies in ${shop.city.ifBlank { "your area" }}. Call or message on WhatsApp to confirm specific brands and pack sizes in stock.",
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                lineHeight = 17.sp
                            )
                        }
                    }

                    // 5. Customer Reviews Summary Card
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
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Customer Reviews (${shop.reviewCount})",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    repeat(5) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFF59E0B),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Rated ${shop.rating} out of 5 across ${shop.reviewCount} reviews.",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVerifyDialog && shop != null) {
        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = if (shop.isVerified) "Verified Partner" else "Not Yet Verified",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E3A5F)
                )
            },
            text = {
                Text(
                    text = if (shop.isVerified) {
                        "${shop.name} has been verified by VetCare Pass."
                    } else {
                        "${shop.name} was discovered nearby and is awaiting VetCare Pass verification. Confirm stock and pricing directly on call."
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                TextButton(onClick = { showVerifyDialog = false }) {
                    Text("Got It", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}