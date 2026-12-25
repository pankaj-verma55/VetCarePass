package com.example.vetcare.utils

sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object Dashboard : Screen("dashboard")
    data object VeterinaryNearYou : Screen("veterinary_near_you")
    data object ProvidesServices : Screen("provides_services")
    data object Appointment : Screen("appointment/{vetId}") {
        fun createRoute(vetId: String) = "appointment/$vetId"
    }
    data object AddClinic : Screen("add_clinic")
    data object VetService : Screen("vet_service")
    data object FoodService : Screen("food_service")
    data object PharmacyService : Screen("pharmacy_service")
    data object BoardingService : Screen("boarding_service")
    data object GroomingService : Screen("grooming_service")
    data object Notification : Screen("notifications_Screen")
    object FoodItemDetail : Screen("food_item_detail/{foodId}") {
        fun createRoute(foodId: String): String = "food_item_detail/$foodId"
    }
    object PharmacyIemDetail : Screen("pharmacy_item_detail/{pharmacyId}") {
        fun createRoute(pharmacyId: String): String = "pharmacy_item_detail/$pharmacyId"
    }

    object BoardingDetail : Screen("boarding_detail/{facilityId}") {
        fun createRoute(facilityId: String): String = "boarding_detail/$facilityId"
    }
    // In your Screen sealed class:
    object GroomingDetail : Screen("grooming_detail/{salonId}") {
        fun createRoute(salonId: String): String = "grooming_detail/$salonId"
    }
    object ServicesCardScreen: Screen("services_card_screen")

    object ClinicDetails : Screen("clinic_details/{clinicId}") {
        fun createRoute(clinicId: String) = "clinic_details/$clinicId"
    }
    object BlogDetail : Screen("blog_detail/{blogId}") {
        fun createRoute(blogId: String) = "blog_detail/$blogId"
    }
}