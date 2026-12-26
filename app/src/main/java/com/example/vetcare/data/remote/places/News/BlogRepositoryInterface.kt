package com.example.vetcare.data.remote.places.News

import com.example.vetcare.data.BlogPost

enum class LocationScope { CITY, STATE, COUNTRY, WORLDWIDE }

enum class BlogCategory(val label: String, val query: String) {
    ALL(
        "For you",
        "(\"pet care\" OR \"dog care\" OR \"cat care\" OR \"puppy\" OR \"kitten\" OR \"dog training\" OR \"dog food\" OR \"cat food\" OR \"dog breed\" OR \"cat breed\" OR \"veterinary\" OR \"veterinarian\")"
    ),
    DOG_CARE(
        "Dogs & Breeds",
        "(\"dog care\" OR \"puppy care\" OR \"dog breed\" OR \"dog breeds\" OR \"puppy\" OR \"golden retriever\" OR \"labrador\")"
    ),
    CAT_CARE(
        "Cats & Breeds",
        "(\"cat care\" OR \"kitten care\" OR \"cat breed\" OR \"cat breeds\" OR \"kitten\" OR \"feline health\")"
    ),
    FOOD(
        "Food & Safe Diet",
        "(\"dog food\" OR \"cat food\" OR \"pet food\" OR \"pet nutrition\" OR \"toxic to dogs\" OR \"toxic to cats\" OR \"pet diet\")"
    ),
    TRAINING(
        "Training & Manners",
        "(\"dog training\" OR \"puppy training\" OR \"dog behavior\" OR \"pet training\" OR \"obedience training\" OR \"litter box\")"
    ),
    VET_MEDICINE(
        "Vet & Medicine",
        "(\"veterinarian\" OR \"veterinary\" OR \"vet clinic\" OR \"dog vaccination\" OR \"cat vaccination\" OR \"pet medicine\" OR \"deworming\" OR \"flea and tick\")"
    ),
    GROOMING(
        "Grooming",
        "(\"dog grooming\" OR \"cat grooming\" OR \"pet grooming\" OR \"pet hygiene\" OR \"bathing a dog\")"
    )
}

data class BlogPageResult(
    val posts: List<BlogPost>,
    val activeScope: LocationScope,
    val page: Int,
    val totalPages: Int
)

interface BlogRepositoryInterface {
    suspend fun fetchBlogs(
        category: BlogCategory,
        city: String?,
        state: String?,
        countryCode: String?,
        page: Int = 1,
        pageSize: Int = 20,
        forcedScope: LocationScope? = null
    ): Result<BlogPageResult>
}