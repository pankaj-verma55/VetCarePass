package com.example.vetcare.model.data

data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val timestampLabel: String = "",      // e.g., "10m ago", "2h ago", "1d ago"
    val category: String = "Updates",     // e.g., "Updates", "Offers", "Appointments"
    val iconType: String = "delivery",    // e.g., "delivery", "appointment", "offer", "stay", "health"
    val isRead: Boolean = false,
    val dateSection: String = "Today"     // "Today", "Yesterday", "Earlier"
)
