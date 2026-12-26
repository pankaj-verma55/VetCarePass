package com.example.vetcare.view.Screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.vetcare.R
import com.example.vetcare.ViewModel.BlogViewModel
import com.example.vetcare.data.BlogPost
import com.example.vetcare.data.remote.places.News.BlogCategory

@Composable
fun BlogScreen(
    modifier: Modifier = Modifier,
    viewModel: BlogViewModel = viewModel(),
    city: String? = null,
    state: String? = null,
    countryCode: String? = "IN",
    onNotificationClick: () -> Unit = {},
    onPostClick: (BlogPost) -> Unit = {},
    onWriteClick: () -> Unit = {},
    onLikeClick: (BlogPost) -> Unit = {},
    onCommentClick: (BlogPost) -> Unit = {},
    onSaveClick: (BlogPost) -> Unit = {},
    onMoreClick: (BlogPost) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // Fetch once on first open (cached in memory so switching tabs uses 0 extra API credits)
    LaunchedEffect(city, state, countryCode) {
        viewModel.loadInitialIfNeeded(
            city = city,
            state = state,
            countryCode = countryCode
        )
    }

    // Reset scroll position to top when user switches category chips
    LaunchedEffect(uiState.selectedCategory) {
        listState.scrollToItem(0)
    }

    // Trigger next page when user scrolls near the bottom
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisible >= totalItems - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !uiState.isLoading && !uiState.isLoadingMore && uiState.hasMorePages) {
            viewModel.loadNextPage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "VetCare Blog",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
                IconButton(onClick = onNotificationClick) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        tint = Color(0xFF1E293B),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Category Filter Chips (For you, Dogs & Breeds, Cats & Breeds, Food & Safe Diet, Training & Manners, Vet & Medicine, Grooming)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BlogCategory.entries) { category ->
                    val isSelected = uiState.selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onCategorySelected(category) },
                        label = {
                            Text(
                                text = category.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0F766E),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFFF1F5F9),
                            labelColor = Color(0xFF334155)
                        ),
                        border = null
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

            // Loading / Error / Empty / List States
            when {
                uiState.isLoading && uiState.blogs.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF0F766E))
                    }
                }

                uiState.errorMessage != null && uiState.blogs.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            fontSize = 14.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.refresh() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                        ) {
                            Text("Retry")
                        }
                    }
                }

                uiState.blogs.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Pets,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No pet articles found for \"${uiState.selectedCategory.label}\" right now.",
                            fontSize = 14.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.refresh() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                        ) {
                            Text("Refresh")
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        items(
                            items = uiState.blogs,
                            key = { it.id },
                            contentType = { "blog_card" }
                        ) { post ->
                            BlogPostCard(
                                post = post,
                                onClick = { onPostClick(post) },
                                onLikeClick = { onLikeClick(post) },
                                onCommentClick = { onCommentClick(post) },
                                onSaveClick = { onSaveClick(post) },
                                onMoreClick = { onMoreClick(post) }
                            )
                            HorizontalDivider(
                                color = Color(0xFFE2E8F0),
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }

                        // Bottom pagination loader or retry row
                        if (uiState.isLoadingMore) {
                            item(key = "loading_more_footer") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = Color(0xFF0F766E),
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                        } else if (uiState.errorMessage != null && uiState.hasMorePages) {
                            item(key = "pagination_error_footer") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Couldn't load more articles.",
                                        fontSize = 13.sp,
                                        color = Color(0xFF64748B)
                                    )
                                    TextButton(onClick = { viewModel.loadNextPage() }) {
                                        Text("Retry", color = Color(0xFF0F766E), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlogPostCard(
    post: BlogPost,
    onClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onSaveClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val context = LocalContext.current

    val thumbnailRequest = remember(post.imageUrl) {
        ImageRequest.Builder(context)
            .data(post.imageUrl.ifBlank { R.drawable.ic_launcher_foreground })
            .crossfade(true)
            .size(250, 250)
            .build()
    }

    val avatarRequest = remember(post.authorAvatarUrl) {
        if (post.authorAvatarUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(post.authorAvatarUrl)
                .crossfade(true)
                .size(96, 96)
                .build()
        } else {
            null
        }
    }

    val authorLabel = remember(post.authorName, post.authorSpecialty) {
        if (post.authorSpecialty.isNotBlank() &&
            !post.authorSpecialty.equals(post.authorName, ignoreCase = true)
        ) {
            "${post.authorName} · ${post.authorSpecialty}"
        } else {
            post.authorName
        }
    }

    Surface(
        onClick = onClick,
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Author + Publisher + Date Row (date stays visible even if author name is long)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (avatarRequest != null) {
                    AsyncImage(
                        model = avatarRequest,
                        contentDescription = post.authorName,
                        placeholder = painterResource(id = R.drawable.ic_launcher_foreground),
                        error = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE2E8F0))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE0F2F1)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = post.authorName.firstOrNull()?.uppercase() ?: "V",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E)
                        )
                    }
                }

                Text(
                    text = authorLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF334155),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Text(
                    text = "• ${post.publishedDate}",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    maxLines = 1
                )
            }

            // 2. Title + Snippet (Left) & Square Thumbnail (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = post.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        lineHeight = 22.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (post.excerpt.isNotBlank()) {
                        Text(
                            text = post.excerpt,
                            fontSize = 13.sp,
                            color = Color(0xFF64748B),
                            lineHeight = 18.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AsyncImage(
                    model = thumbnailRequest,
                    contentDescription = post.title,
                    placeholder = painterResource(id = R.drawable.ic_launcher_foreground),
                    error = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE2E8F0))
                )
            }

            // 3. Bottom Row: Guide badge / Read Time (Left) & Save / More (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (post.isFeatured) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "VetCare Guide",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Guide",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFB45309),
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = "${post.readTimeMinutes} min read",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1
                    )

//                    Row(
//                        verticalAlignment = Alignment.CenterVertically,
//                        horizontalArrangement = Arrangement.spacedBy(4.dp),
//                        modifier = Modifier.clickable { onLikeClick() }
//                    ) {
//                        Icon(
//                            imageVector = if (post.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
//                            contentDescription = "Like",
//                            tint = if (post.isLiked) Color(0xFF0F766E) else Color(0xFF64748B),
//                            modifier = Modifier.size(16.dp)
//                        )
//                        Text(
//                            text = post.likeCount,
//                            fontSize = 12.sp,
//                            color = if (post.isLiked) Color(0xFF0F766E) else Color(0xFF64748B)
//                        )
//                    }
//
//                    Row(
//                        verticalAlignment = Alignment.CenterVertically,
//                        horizontalArrangement = Arrangement.spacedBy(4.dp),
//                        modifier = Modifier.clickable { onCommentClick() }
//                    ) {
//                        Icon(
//                            imageVector = Icons.Outlined.ChatBubbleOutline,
//                            contentDescription = "Comments",
//                            tint = Color(0xFF64748B),
//                            modifier = Modifier.size(16.dp)
//                        )
//                        Text(
//                            text = post.commentCount.toString(),
//                            fontSize = 12.sp,
//                            color = Color(0xFF64748B)
//                        )
//                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save",
                        tint = if (post.isSaved) Color(0xFF0F766E) else Color(0xFF64748B),
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { onSaveClick() }
                    )

                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More",
                        tint = Color(0xFF64748B),
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { onMoreClick() }
                    )
                }
            }
        }
    }
}