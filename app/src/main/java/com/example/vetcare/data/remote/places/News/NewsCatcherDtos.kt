package com.example.vetcare.data.remote.places.News

import com.google.gson.annotations.SerializedName

data class ArticlesRequest(
    val q: String,
    val countries: List<String>? = null,
    @SerializedName("search_in") val searchIn: List<String>? = null,
    val page: Int = 1,
    @SerializedName("page_size") val pageSize: Int = 30,
    @SerializedName("to_date") val toDate: String? = null
)

data class NewsCatcherResponse(
    val query: String? = null,
    @SerializedName("search_in") val searchIn: List<String>? = null,
    @SerializedName("sort_by") val sortBy: String? = null,
    @SerializedName("took_ms") val tookMs: Int = 0,
    val window: SearchWindowDto? = null,
    val page: Int = 1,
    @SerializedName("page_size") val pageSize: Int = 30,
    @SerializedName("total_hits") val totalHits: Int = 0,
    @SerializedName("total_pages") val totalPages: Int = 1,
    val count: Int = 0,
    val results: List<NewsCatcherArticleDto> = emptyList()
)

data class SearchWindowDto(
    val from: String? = null,
    val to: String? = null
)

data class SourceDto(
    val domain: String? = null,
    val name: String? = null
)

data class NewsCatcherArticleDto(
    val id: String? = null,
    val title: String? = null,
    val url: String? = null,
    val source: SourceDto? = null,
    @SerializedName("published_at") val publishedAt: String? = null,
    val author: String? = null,
    val language: String? = null,
    val country: String? = null,
    val rank: Int? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    val snippet: String? = null,
    @SerializedName("word_count") val wordCount: Int? = null,
    val score: Double? = null
)