package com.example.vetcare.ViewModel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.data.BlogPost
import com.example.vetcare.data.remote.places.News.BlogCategory
import com.example.vetcare.data.remote.places.News.BlogRepositoryInterface
import com.example.vetcare.data.remote.places.News.LocationScope
import com.example.vetcare.data.repository.BlogRepositoryImpl
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BlogUiState(
    val blogs: List<BlogPost> = emptyList(),
    val selectedCategory: BlogCategory = BlogCategory.ALL,
    val activeScope: LocationScope = LocationScope.WORLDWIDE,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val errorMessage: String? = null
) {
    val hasMorePages: Boolean get() = currentPage < totalPages
}

class BlogViewModel(
    private val repository: BlogRepositoryInterface = BlogRepositoryImpl()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BlogUiState())
    val uiState: StateFlow<BlogUiState> = _uiState.asStateFlow()

    private var lastCity: String? = null
    private var lastState: String? = null
    private var lastCountryCode: String? = null
    private var hasLoadedOnce = false

    private var fetchJob: Job? = null
    private var latestRequestId = 0L
    private var lastRequestTimestampMs = 0L

    fun loadInitialIfNeeded(
        city: String? = null,
        state: String? = null,
        countryCode: String? = "IN"
    ) {
        if (hasLoadedOnce && _uiState.value.blogs.isNotEmpty()) return
        lastCity = city
        lastState = state
        lastCountryCode = countryCode
        fetchPage(page = 1, category = _uiState.value.selectedCategory, isRefresh = true)
    }

    fun onCategorySelected(category: BlogCategory) {
        if (category == _uiState.value.selectedCategory) return
        _uiState.update {
            it.copy(
                selectedCategory = category,
                blogs = emptyList(),
                currentPage = 1,
                totalPages = 1,
                isLoading = true,
                isLoadingMore = false,
                errorMessage = null
            )
        }
        fetchPage(page = 1, category = category, isRefresh = true)
    }

    fun refresh() {
        fetchPage(page = 1, category = _uiState.value.selectedCategory, isRefresh = true)
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMorePages) return
        fetchPage(
            page = state.currentPage + 1,
            category = state.selectedCategory,
            isRefresh = false,
            forcedScope = state.activeScope
        )
    }

    private fun fetchPage(
        page: Int,
        category: BlogCategory,
        isRefresh: Boolean,
        forcedScope: LocationScope? = null
    ) {
        if (isRefresh) {
            fetchJob?.cancel()
        }

        val requestId = ++latestRequestId

        fetchJob = viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isLoading = true, isLoadingMore = false, errorMessage = null)
                else it.copy(isLoadingMore = true, errorMessage = null)
            }

            // Respect NewsCatcher platform_free 1 req/sec limit on rapid pagination
            if (!isRefresh) {
                val elapsedMs = System.currentTimeMillis() - lastRequestTimestampMs
                if (elapsedMs < MIN_REQUEST_INTERVAL_MS) {
                    delay(MIN_REQUEST_INTERVAL_MS - elapsedMs)
                }
            }
            if (requestId != latestRequestId) return@launch
            lastRequestTimestampMs = System.currentTimeMillis()

            repository.fetchBlogs(
                category = category,
                city = lastCity,
                state = lastState,
                countryCode = lastCountryCode,
                page = page,
                pageSize = DEFAULT_PAGE_SIZE,
                forcedScope = forcedScope
            ).onSuccess { result ->
                // Ignore stale responses if user already switched category
                if (requestId != latestRequestId) return@onSuccess

                hasLoadedOnce = true
                _uiState.update { current ->
                    val merged = if (isRefresh) {
                        val (guides, news) = result.posts.partition {
                            it.isFeatured || it.id.startsWith("guide_")
                        }
                        guides.sortedByDescending { it.isFeatured } + news.shuffled()
                    } else {
                        (current.blogs + result.posts).distinctBy { it.id }
                    }
                    current.copy(
                        blogs = merged,
                        activeScope = result.activeScope,
                        currentPage = result.page,
                        totalPages = result.totalPages,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                if (requestId != latestRequestId) return@onFailure

                Log.e("LoadBlogsError", error.message.orEmpty())
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = error.message ?: "Unable to load blogs right now."
                    )
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_PAGE_SIZE = 30
        const val MIN_REQUEST_INTERVAL_MS = 1100L
    }
}