package com.example.vetcare.data.remote.places.News

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface NewsCatcherApiService {

    @POST("articles")
    suspend fun searchArticles(
        @Header("x-api-key") apiKey: String,
        @Body request: ArticlesRequest
    ): NewsCatcherResponse
}