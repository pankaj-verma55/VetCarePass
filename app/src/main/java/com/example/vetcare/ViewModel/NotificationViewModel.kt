package com.example.vetcare.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vetcare.model.FirebaseRepository.FirestoreClinicRepository
import com.example.vetcare.model.data.NotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val dummyNotifications = listOf(
    NotificationItem(
        id = "notif_1",
        title = "Order Out for Delivery",
        description = "Your medicine order for Bravecto and Himalaya Digyton has been dispatched and is on its way.",
        timestampLabel = "10m ago",
        category = "Updates",
        iconType = "delivery",
        isRead = false,
        dateSection = "Today"
    ),
    NotificationItem(
        id = "notif_2",
        title = "Appointment Reminder",
        description = "Your upcoming check-up for Dr. Modi at DMC Hospital is scheduled for tomorrow, Dec 3 at 10:00 AM.",
        timestampLabel = "2h ago",
        category = "Appointments",
        iconType = "appointment",
        isRead = false,
        dateSection = "Today"
    ),
    NotificationItem(
        id = "notif_3",
        title = "Mega Grooming Offer! 🐾",
        description = "Get 20% off on your next Full Grooming session. Valid till Dec 5. Book now!",
        timestampLabel = "5h ago",
        category = "Offers",
        iconType = "offer",
        isRead = true,
        dateSection = "Today"
    ),
    NotificationItem(
        id = "notif_4",
        title = "Stay Completed!",
        description = "Max's boarding stay at Paws & Stay Pet Hostel has ended. Read his stay report now.",
        timestampLabel = "1d ago",
        category = "Updates",
        iconType = "stay",
        isRead = true,
        dateSection = "Yesterday"
    ),
    NotificationItem(
        id = "notif_5",
        title = "How is Max doing?",
        description = "Dr. Dav shared follow-up care tips for Max's recent treatment. Tap to view.",
        timestampLabel = "1d ago",
        category = "Appointments",
        iconType = "health",
        isRead = true,
        dateSection = "Yesterday"
    )
)

data class NotificationUiState(
    val isLoading: Boolean = true,
    val allNotifications: List<NotificationItem> = emptyList(),
    val filteredNotifications: List<NotificationItem> = emptyList(),
    val selectedCategory: String = "All",
    val errorMessage: String? = null
)

class NotificationViewModel(
    private val repository: FirestoreClinicRepository = FirestoreClinicRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    init {
        fetchNotifications()
    }

    private fun fetchNotifications() {
        viewModelScope.launch {
            repository.getNotifications().collect { result ->
                result.onSuccess { list ->
                    val displayList = list.ifEmpty { dummyNotifications }
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allNotifications = displayList,
                            filteredNotifications = applyCategoryFilter(displayList, current.selectedCategory),
                            errorMessage = null
                        )
                    }
                }.onFailure {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            allNotifications = dummyNotifications,
                            filteredNotifications = applyCategoryFilter(dummyNotifications, current.selectedCategory),
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredNotifications = applyCategoryFilter(current.allNotifications, category)
            )
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            // Update local state immediately for visual snappiness
            _uiState.update { current ->
                val readList = current.allNotifications.map { it.copy(isRead = true) }
                current.copy(
                    allNotifications = readList,
                    filteredNotifications = applyCategoryFilter(readList, current.selectedCategory)
                )
            }
            repository.markAllAsRead()
        }
    }

    private fun applyCategoryFilter(list: List<NotificationItem>, category: String): List<NotificationItem> {
        return if (category == "All") list else list.filter { it.category.equals(category, ignoreCase = true) }
    }
}