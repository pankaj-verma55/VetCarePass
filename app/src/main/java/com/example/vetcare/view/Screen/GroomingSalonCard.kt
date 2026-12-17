package com.example.vetcare.view.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.vetcare.data.GroomingSalonItem
import com.example.vetcare.data.remote.places.GooglePlacePhotoResolver
import com.example.vetcare.ui.theme.DarkBlue

@Composable
fun GroomingSalonCard(
    salon: GroomingSalonItem,
    formattedDistance: String = salon.distance,
    onCallClick: () -> Unit,
    onDirectionClick: () -> Unit,
    onViewDetailsClick: () -> Unit,
    onVerificationClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var cardImageModel by remember(salon.id, salon.primaryImageUrl) {
        mutableStateOf<Any>(salon.primaryImageUrl.ifBlank { salon.fallbackImageRes })
    }
    LaunchedEffect(salon.id, salon.placeId, salon.primaryImageUrl) {
        if (salon.primaryImageUrl.isBlank() && (salon.placeId.isNotBlank() || salon.hasValidCoordinates)) {
            val liveUrl = GooglePlacePhotoResolver.fetchLivePhotoUrls(
                placeId = salon.placeId,
                latitude = salon.latitude,
                longitude = salon.longitude,
                maxPhotos = 1,
                maxWidthPx = 400
            ).firstOrNull()
            if (!liveUrl.isNullOrBlank()) {
                cardImageModel = liveUrl
            }
        } else {
            cardImageModel = salon.primaryImageUrl.ifBlank { salon.fallbackImageRes }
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
                    contentDescription = salon.displaySalonName,
                    placeholder = painterResource(id = salon.fallbackImageRes),
                    error = painterResource(id = salon.fallbackImageRes),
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
                            text = salon.displaySalonName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        GroomingVerificationBadge(
                            isVerified = salon.isVerified,
                            onClick = onVerificationClick
                        )
                    }

                    // Row 2: Services Offered (Teal accent)
                    Text(
                        text = salon.displayServices,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F766E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // [MODIFIED] Single unified address row using displayAddress (prevents duplicate address lines)
                    if (salon.displayAddress.isNotBlank()) {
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
                                text = salon.displayAddress,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Row 3: Address
                    if (salon.address.isNotBlank()) {
                        Text(
                            text = salon.address,
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                            text = if (salon.reviewCount > 0) {
                                "${salon.rating} (${salon.reviewCount})"
                            } else {
                                salon.rating
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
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

                // Starting Price Pill
                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2F1)) {
                    Text(
                        text = salon.formattedStartingPrice,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F766E),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }

                // Open Now / Closed Pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (salon.isOpen) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                ) {
                    Text(
                        text = if (salon.isOpen) "Open Now" else "Closed",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (salon.isOpen) Color(0xFF15803D) else Color(0xFFB91C1C),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // [MODIFIED] Uses salon.hasHomeService (checks both homeServiceAvailable & supportsHomeService)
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
                    enabled = salon.phone.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (salon.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFFCBD5E1)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = if (salon.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFF94A3B8),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Call",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (salon.phone.isNotBlank()) Color(0xFF0F766E) else Color(0xFF94A3B8)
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

@Composable
private fun GroomingVerificationBadge(
    isVerified: Boolean,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = CircleShape,
        color = if (isVerified) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
        border = BorderStroke(
            1.dp,
            if (isVerified) Color(0xFF16A34A) else Color(0xFFCBD5E1)
        ),
        modifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isVerified) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = if (isVerified) "Verified" else "Not Verified",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isVerified) Color(0xFF15803D) else Color(0xFF64748B)
            )
        }
    }
}

@Preview
@Composable
fun PreviewGroomingVerificationBadge() {

}