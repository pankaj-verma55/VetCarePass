package com.example.vetcare.data.repository

import com.example.vetcare.BuildConfig
import com.example.vetcare.data.BlogPost
import com.example.vetcare.data.remote.places.News.ArticlesRequest
import com.example.vetcare.data.remote.places.News.BlogCategory
import com.example.vetcare.data.remote.places.News.BlogPageResult
import com.example.vetcare.data.remote.places.News.BlogRepositoryInterface
import com.example.vetcare.data.remote.places.News.LocationScope
import com.example.vetcare.data.remote.places.News.NewsCatcherApiService
import com.example.vetcare.data.remote.places.News.NewsCatcherArticleDto
import com.example.vetcare.data.remote.places.News.NewsCatcherClient
import com.example.vetcare.data.remote.places.News.NewsCatcherResponse
import com.example.vetcare.data.remote.places.News.PetArticleFilter
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume

class BlogRepositoryImpl(
    private val api: NewsCatcherApiService = NewsCatcherClient.api,
    private val apiToken: String = BuildConfig.NEWS_API_KEY,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : BlogRepositoryInterface {

    // Stores window.to from page 1 so page 2+ scrolls a stable snapshot
    private var lastWindowTo: String? = null

    override suspend fun fetchBlogs(
        category: BlogCategory,
        city: String?,
        state: String?,
        countryCode: String?,
        page: Int,
        pageSize: Int,
        forcedScope: LocationScope?
    ): Result<BlogPageResult> = withContext(Dispatchers.IO) {
        // Keep the same request page_size across page 1 and page 2+ so offsets stay aligned
        // (/articles costs 5 credits per request up to 100 articles on platform_free)
        val effectivePageSize = pageSize.coerceIn(30, 50)

        try {
            // 1. Load timeless evergreen guides from Firestore on Page 1 (0 API credits)
            val evergreenGuides = if (page == 1) fetchFirestoreGuides(category) else emptyList()

            if (apiToken.isBlank()) {
                return@withContext if (evergreenGuides.isNotEmpty()) {
                    Result.success(
                        BlogPageResult(
                            posts = evergreenGuides,
                            activeScope = LocationScope.WORLDWIDE,
                            page = 1,
                            totalPages = 1
                        )
                    )
                } else {
                    Result.failure(IllegalStateException("NEWS_API_KEY is missing"))
                }
            }

            // 2. Page 2+: reuse winning scope, locked to_date, and strict pet filter
            if (forcedScope != null) {
                val response = callForScope(
                    scope = forcedScope,
                    category = category,
                    countryCode = countryCode,
                    page = page,
                    pageSize = effectivePageSize,
                    toDate = lastWindowTo
                )
                val filteredPosts = response.results
                    .filter { PetArticleFilter.isStrictlyPetArticle(it) }
                    .mapNotNull { it.toBlogPost(category.label) }

                return@withContext Result.success(
                    BlogPageResult(
                        posts = filteredPosts,
                        activeScope = forcedScope,
                        page = response.page,
                        totalPages = response.totalPages.coerceAtMost(MAX_FREE_PLAN_PAGES)
                    )
                )
            }

            // 3. Page 1: skip CITY/STATE to avoid local general/government news
            lastWindowTo = null
            val scopesToTry = buildList {
                if (!countryCode.isNullOrBlank()) add(LocationScope.COUNTRY)
                add(LocationScope.WORLDWIDE)
            }

            var finalNewsPosts = emptyList<BlogPost>()
            var winningScope = LocationScope.WORLDWIDE
            var winningPage = 1
            var winningTotalPages = 1

            for ((index, scope) in scopesToTry.withIndex()) {
                if (index > 0) delay(1100L) // Respect platform_free 1 req/sec rate limit
                val response = callForScope(
                    scope = scope,
                    category = category,
                    countryCode = countryCode,
                    page = page,
                    pageSize = effectivePageSize,
                    toDate = null
                )
                val cleaned = response.results
                    .filter { PetArticleFilter.isStrictlyPetArticle(it) }
                    .mapNotNull { it.toBlogPost(category.label) }

                if (cleaned.isNotEmpty()) {
                    lastWindowTo = response.window?.to
                    finalNewsPosts = cleaned
                    winningScope = scope
                    winningPage = response.page
                    winningTotalPages = response.totalPages.coerceAtMost(MAX_FREE_PLAN_PAGES)
                    break
                }
            }

            // Evergreen VetCare guides first + strictly filtered pet news below
            val merged = (evergreenGuides + finalNewsPosts).distinctBy { it.id }

            Result.success(
                BlogPageResult(
                    posts = merged,
                    activeScope = winningScope,
                    page = winningPage,
                    totalPages = winningTotalPages
                )
            )
        } catch (e: Exception) {
            // Fall back gracefully to Firestore evergreen guides if the network/API fails
            val fallbackGuides = if (page == 1) fetchFirestoreGuides(category) else emptyList()
            if (fallbackGuides.isNotEmpty()) {
                Result.success(
                    BlogPageResult(
                        posts = fallbackGuides,
                        activeScope = LocationScope.WORLDWIDE,
                        page = 1,
                        totalPages = 1
                    )
                )
            } else {
                Result.failure(e)
            }
        }
    }

    private suspend fun fetchFirestoreGuides(category: BlogCategory): List<BlogPost> =
        suspendCancellableCoroutine { continuation ->
            val baseRef = firestore.collection("blogs")
                .whereEqualTo("isActive", true)

            val query = if (category == BlogCategory.ALL) {
                baseRef
            } else {
                baseRef.whereEqualTo("category", category.label)
            }

            query.get()
                .addOnSuccessListener { snapshot ->
                    val posts = snapshot.documents.mapNotNull { doc ->
                        val title = doc.getString("title")?.trim().orEmpty()
                        if (title.isBlank()) return@mapNotNull null

                        BlogPost(
                            id = "guide_${doc.id}",
                            title = title,
                            excerpt = doc.getString("excerpt").orEmpty().trim(),
                            content = doc.getString("content").orEmpty().trim(),
                            category = doc.getString("category").orEmpty().ifBlank { category.label },
                            authorName = doc.getString("authorName").orEmpty().ifBlank { "VetCare Editorial" },
                            authorSpecialty = doc.getString("authorSpecialty").orEmpty().ifBlank { "Pet Care Guide" },
                            authorAvatarUrl = doc.getString("authorAvatarUrl").orEmpty(),
                            imageUrl = doc.getString("imageUrl").orEmpty().trim(),
                            publishedDate = doc.getString("publishedDate").orEmpty().ifBlank { "Guide" },
                            readTimeMinutes = (doc.getLong("readTimeMinutes") ?: 4L).toInt(),
                            likeCount = "0",
                            commentCount = 0,
                            isFeatured = doc.getBoolean("isFeatured") ?: true
                        )
                    }
                    if (continuation.isActive) continuation.resume(posts)
                }
                .addOnFailureListener {
                    if (continuation.isActive) continuation.resume(emptyList())
                }
        }

    private suspend fun callForScope(
        scope: LocationScope,
        category: BlogCategory,
        countryCode: String?,
        page: Int,
        pageSize: Int,
        toDate: String?
    ): NewsCatcherResponse {
        val countries = if (scope == LocationScope.COUNTRY) {
            countryCode?.let { listOf(it) }
        } else {
            null
        }

        return api.searchArticles(
            apiKey = apiToken,
            request = ArticlesRequest(
                q = category.query,
                countries = countries,
                searchIn = listOf("title"),
                page = page,
                pageSize = pageSize,
                toDate = toDate
            )
        )
    }

    private fun NewsCatcherArticleDto.toBlogPost(fallbackCategory: String): BlogPost? {
        val safeTitle = title?.trim().orEmpty()
        if (safeTitle.isBlank()) return null

        val publisherName = source?.name?.takeIf { it.isNotBlank() }
            ?: source?.domain?.takeIf { it.isNotBlank() }
                .orEmpty()
        val safeId = id?.takeIf { it.isNotBlank() } ?: url.orEmpty().hashCode().toString()
        val safeAuthor = author?.takeIf { it.isNotBlank() }
            ?: publisherName.takeIf { it.isNotBlank() }
            ?: "Pet Care Desk"
        val estimatedReadMinutes = ((wordCount ?: 0) / 200).coerceAtLeast(1)

        return BlogPost(
            id = safeId,
            title = safeTitle,
            excerpt = snippet.orEmpty().trim(),
            content = snippet.orEmpty().trim(),
            category = fallbackCategory,
            authorName = safeAuthor,
            authorSpecialty = publisherName,
            authorAvatarUrl = "",
            imageUrl = imageUrl.orEmpty().trim(),
            sourceUrl = url.orEmpty().trim(),
            publishedDate = formatDate(publishedAt),
            readTimeMinutes = estimatedReadMinutes,
            likeCount = "0",
            commentCount = 0,
            isFeatured = false
        )
    }

    private fun formatDate(raw: String?): String {
        if (raw.isNullOrBlank()) return "Recent"
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(raw) ?: continue
                return SimpleDateFormat("MMM d", Locale.US).format(parsed)
            } catch (_: Exception) {
                // Try next format
            }
        }
        return raw.take(10)
    }

    private companion object {
        const val MAX_FREE_PLAN_PAGES = 10
    }
}