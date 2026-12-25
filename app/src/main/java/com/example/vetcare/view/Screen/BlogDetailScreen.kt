package com.example.vetcare.view.Screen

import android.content.Intent
import android.speech.tts.TextToSpeech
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
import com.example.vetcare.R
import com.example.vetcare.data.BlogPost
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlogDetailScreen(
    post: BlogPost,
    onBackClick: () -> Unit,
    onCommentClick: (BlogPost) -> Unit = {},
    onFollowClick: (BlogPost) -> Unit = {}
) {
    val context = LocalContext.current

    var isLiked by remember(post.id) { mutableStateOf(post.isLiked) }
    var isSaved by remember(post.id) { mutableStateOf(post.isSaved) }
    var isFollowing by remember(post.id) { mutableStateOf(false) }
    var isReadingAloud by remember { mutableStateOf(false) }

    // Free built-in Android Text-to-Speech (Auto-Read)
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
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
        post.content.ifBlank {
            """
            ${post.excerpt}

            Caring for your pet requires daily consistency, balanced nutrition, and early awareness of seasonal health changes. Most veterinarians recommend observing your pet's energy levels, appetite, coat condition, and hydration habits every week.

            1. Maintain a regular feeding schedule tailored to your pet's age, breed, and activity level. Always provide fresh, clean drinking water.

            2. Never skip routine vaccinations, deworming, and parasite prevention. Preventive care keeps your dog or cat protected from serious infections year-round.

            3. Schedule a quick checkup with a trusted local vet whenever you notice sudden lethargy, loss of appetite, scratching, or digestive discomfort.
            """.trimIndent()
        }
    }

    val displayTags = remember(post) {
        post.tags.ifEmpty {
            listOfNotNull(
                post.category.takeIf { it.isNotBlank() },
                "Pet Care",
                if (post.isFeatured) "Featured" else "Vet Tips"
            )
        }
    }

    fun toggleAutoRead() {
        if (isReadingAloud) {
            tts.stop()
            isReadingAloud = false
        } else {
            val speechText = "${post.title}. By ${post.authorName}. $articleBody"
            tts.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, post.id)
            isReadingAloud = true
        }
    }

    fun sharePost() {
        val shareText = "${post.title}\n\n${post.excerpt}\n\nRead more on VetCare Pass."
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
                    IconButton(onClick = onBackClick) {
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
                        IconButton(onClick = { toggleAutoRead() }) {
                            Icon(
                                imageVector = if (isReadingAloud) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                                contentDescription = if (isReadingAloud) "Stop Reading" else "Auto Read",
                                tint = if (isReadingAloud) Color(0xFF0F766E) else Color(0xFF334155),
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
                    AsyncImage(
                        model = post.authorAvatarUrl.ifBlank { R.drawable.ic_launcher_foreground },
                        contentDescription = post.authorName,
                        placeholder = painterResource(id = R.drawable.ic_launcher_foreground),
                        error = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE2E8F0))
                    )

                    Column {
                        Text(
                            text = post.authorName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        if (post.authorSpecialty.isNotBlank()) {
                            Text(
                                text = post.authorSpecialty,
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }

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

            // 5. Italic Subtitle / Excerpt
            Text(
                text = post.excerpt,
                fontSize = 16.sp,
                fontStyle = FontStyle.Italic,
                color = Color(0xFF475569),
                lineHeight = 23.sp
            )

            // 6. Feature Cover Image
            AsyncImage(
                model = post.imageUrl.ifBlank { R.drawable.ic_launcher_foreground },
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

            // 7. Article Body Text
            articleBody.split("\n\n").forEach { paragraph ->
                Text(
                    text = paragraph.trim(),
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    color = Color(0xFF1E293B),
                    lineHeight = 26.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}