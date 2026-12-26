package com.example.vetcare.view.Screen

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ThumbUp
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.vetcare.R
import com.example.vetcare.data.BlogPost
import java.util.Locale
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material.icons.automirrored.filled.ArrowForward

@Composable
fun BlogDetailScreen(
    post: BlogPost,
    onBackClick: () -> Unit,
    onCommentClick: (BlogPost) -> Unit = {},
    onFollowClick: (BlogPost) -> Unit = {}
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var isLiked by remember(post.id) { mutableStateOf(post.isLiked) }
    var isSaved by remember(post.id) { mutableStateOf(post.isSaved) }
    var isFollowing by remember(post.id) { mutableStateOf(false) }
    var isReadingAloud by remember(post.id) { mutableStateOf(false) }
    var isTtsReady by remember { mutableStateOf(false) }

    // Built-in Android Text-to-Speech with auto-reset when playback finishes
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post { isReadingAloud = false }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { isReadingAloud = false }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        mainHandler.post { isReadingAloud = false }
                    }
                })
                mainHandler.post { isTtsReady = true }
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val articleBody = remember(post) {
        post.content.trim().ifBlank { post.excerpt.trim() }
    }

    // Avoid showing the same snippet twice when excerpt == content (e.g., NewsCatcher results)
    val showSubtitle = remember(post.excerpt, articleBody) {
        post.excerpt.isNotBlank() && post.excerpt.trim() != articleBody
    }

    val displayTags = remember(post) {
        post.tags.ifEmpty {
            listOfNotNull(
                post.category.takeIf { it.isNotBlank() },
                "Pet Care",
                if (post.isFeatured) "VetCare Guide" else "Pet News"
            )
        }
    }

    val coverImageRequest = remember(post.imageUrl) {
        if (post.imageUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(post.imageUrl)
                .crossfade(true)
                .build()
        } else {
            null
        }
    }

    val avatarRequest = remember(post.authorAvatarUrl) {
        if (post.authorAvatarUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(post.authorAvatarUrl)
                .crossfade(true)
                .size(120, 120)
                .build()
        } else {
            null
        }
    }

    fun toggleAutoRead() {
        if (!isTtsReady) return
        if (isReadingAloud) {
            tts.stop()
            isReadingAloud = false
        } else {
            val speechText = buildString {
                append(post.title)
                append(". By ")
                append(post.authorName)
                append(". ")
                if (articleBody.isNotBlank()) append(articleBody)
            }
            tts.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, post.id)
            isReadingAloud = true
        }
    }

    fun openFullArticle() {
        val safeUrl = post.sourceUrl.trim()
        if (!safeUrl.startsWith("http://") && !safeUrl.startsWith("https://")) return
        val uri = Uri.parse(safeUrl)
        try {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(context, uri)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: Exception) {
                Toast.makeText(context, "No browser found to open this article.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun sharePost() {
        val shareText = buildString {
            append(post.title)
            if (post.excerpt.isNotBlank()) {
                append("\n\n")
                append(post.excerpt)
            }
            if (post.sourceUrl.isNotBlank()) {
                append("\n\n")
                append(post.sourceUrl)
            }
            append("\n\nShared via VetCare Pass")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share Article"))
    }

    Scaffold(
        modifier = Modifier.systemBarsPadding(),
        containerColor = Color.White,
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            tts.stop()
                            isReadingAloud = false
                            onBackClick()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }

                    Text(
                        text = post.category.ifBlank { "Pet Health" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A5F),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { toggleAutoRead() },
                            enabled = isTtsReady
                        ) {
                            Icon(
                                imageVector = if (isReadingAloud) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                                contentDescription = if (isReadingAloud) "Stop Reading" else "Auto Read",
                                tint = when {
                                    isReadingAloud -> Color(0xFF0F766E)
                                    isTtsReady -> Color(0xFF334155)
                                    else -> Color(0xFFCBD5E1)
                                },
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(onClick = { sharePost() }) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share",
                                tint = Color(0xFF334155),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.clickable { isLiked = !isLiked }
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "Like",
                                tint = if (isLiked) Color(0xFF0F766E) else Color(0xFF475569),
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = post.likeCount,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isLiked) Color(0xFF0F766E) else Color(0xFF475569)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.clickable { onCommentClick(post) }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = post.commentCount.toString(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save",
                            tint = if (isSaved) Color(0xFF0F766E) else Color(0xFF475569),
                            modifier = Modifier
                                .size(23.dp)
                                .clickable { isSaved = !isSaved }
                        )
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share",
                            tint = Color(0xFF475569),
                            modifier = Modifier
                                .size(21.dp)
                                .clickable { sharePost() }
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Pill Tags
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(displayTags) { tag ->
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Text(
                            text = tag,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1E3A5F),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // 2. Editorial Headline
            Text(
                text = post.title,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Serif,
                color = Color(0xFF0F172A),
                lineHeight = 33.sp
            )

            // 3. Read Time + Published Date
            Text(
                text = "${post.readTimeMinutes} min read • ${post.publishedDate}",
                fontSize = 13.sp,
                color = Color(0xFF64748B)
            )

            // 4. Author Row + Follow Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (avatarRequest != null) {
                        AsyncImage(
                            model = avatarRequest,
                            contentDescription = post.authorName,
                            placeholder = painterResource(id = R.drawable.ic_launcher_foreground),
                            error = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE2E8F0))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE0F2F1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = post.authorName.firstOrNull()?.uppercase() ?: "V",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F766E)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = post.authorName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (post.authorSpecialty.isNotBlank()) {
                            Text(
                                text = post.authorSpecialty,
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = {
                        isFollowing = !isFollowing
                        onFollowClick(post)
                    },
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (isFollowing) Color(0xFF0F766E) else Color(0xFF1E3A5F)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isFollowing) Color(0xFF0F766E) else Color.Transparent,
                        contentColor = if (isFollowing) Color.White else Color(0xFF1E3A5F)
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = if (isFollowing) "Following" else "Follow",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 5. Italic Subtitle / Excerpt (hidden when identical to article body)
            if (showSubtitle) {
                Text(
                    text = post.excerpt,
                    fontSize = 16.sp,
                    fontStyle = FontStyle.Italic,
                    color = Color(0xFF475569),
                    lineHeight = 23.sp
                )
            }

            // 6. Feature Cover Image (shown only when a URL is present)
            if (coverImageRequest != null) {
                AsyncImage(
                    model = coverImageRequest,
                    contentDescription = post.title,
                    placeholder = painterResource(id = R.drawable.ic_launcher_foreground),
                    error = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFE2E8F0))
                )
            }

            // 7. Article Body Text
            if (articleBody.isNotBlank()) {
                articleBody.split("\n\n").forEach { paragraph ->
                    val trimmed = paragraph.trim()
                    if (trimmed.isNotEmpty()) {
                        Text(
                            text = trimmed,
                            fontSize = 16.sp,
                            fontFamily = FontFamily.Serif,
                            color = Color(0xFF1E293B),
                            lineHeight = 26.sp
                        )
                    }
                }
            } else {
                Text(
                    text = "A preview snippet was not provided by the publisher for this article.",
                    fontSize = 14.sp,
                    fontStyle = FontStyle.Italic,
                    color = Color(0xFF64748B)
                )
            }

            // 8. Publisher Attribution Footer (external NewsCatcher summaries)
            if (!post.isFeatured && post.authorSpecialty.isNotBlank()) {
                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                Text(
                    text = "Source: ${post.authorSpecialty}. Summaries are sourced from public pet care publications; all rights belong to their respective publishers.",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    lineHeight = 18.sp
                )
            }

            // Open full external article on the publisher's site
            if (post.sourceUrl.startsWith("http://") || post.sourceUrl.startsWith("https://")) {
                val sourceLabel = post.authorSpecialty.ifBlank { "Publisher" }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { openFullArticle() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0F766E),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Read Full Article on $sourceLabel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}