package com.example.vetcare.data

data class BlogPost(
    val id: String = "",
    val title: String = "",
    val excerpt: String = "",
    val content: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    val authorName: String = "",
    val authorSpecialty: String = "",
    val authorAvatarUrl: String = "",
    val imageUrl: String = "",
    val sourceUrl: String = "",
    val publishedDate: String = "",
    val readTimeMinutes: Int = 5,
    val likeCount: String = "0",
    val commentCount: Int = 0,
    val isFeatured: Boolean = false,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false
)

val dummyBlogPosts = listOf(
    BlogPost(
        id = "blog_1",
        title = "5 Winter Care Tips Every Dog Parent Should Know",
        excerpt = "Keeping your dog warm, safe, and active during the coldest months. From paw care to adjusted winter diets...",
        category = "Pet Health",
        authorName = "Dr. Sharma",
        authorSpecialty = "Veterinary Surgeon",
        authorAvatarUrl = "https://images.unsplash.com/photo-1612349317150-e413f6a5b16d?w=200",
        imageUrl = "https://images.unsplash.com/photo-1517849845537-4d257902454a?w=400",
        publishedDate = "Dec 20",
        likeCount = "1.2K",
        commentCount = 48,
        isFeatured = true
    ),
    BlogPost(
        id = "blog_2",
        title = "Puppy Vaccination Schedule: A Complete Guide",
        excerpt = "When to start, essential shots vs optionals, and how to keep your new furry family member fully protected...",
        category = "Preventive Care",
        authorName = "Dr. Ananya",
        authorSpecialty = "Small Animal Specialist",
        authorAvatarUrl = "https://images.unsplash.com/photo-1559839734-2b71ea197ec2?w=200",
        imageUrl = "https://images.unsplash.com/photo-1548199973-03cce0bbc87b?w=400",
        publishedDate = "Dec 18",
        likeCount = "840",
        commentCount = 32,
        isFeatured = false
    )
)