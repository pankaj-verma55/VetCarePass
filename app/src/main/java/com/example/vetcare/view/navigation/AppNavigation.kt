package com.example.vetcare.view.navigation

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.vetcare.view.Screen.AppointmentScreen
import com.example.vetcare.view.Screen.NavigationScreen
import com.example.vetcare.view.Screen.DashBoardScreen
import com.example.vetcare.view.Screen.ProvidesServices
import com.example.vetcare.view.Screen.VeterinaryNearYou
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.vetcare.ViewModel.HomeViewModel
import com.example.vetcare.utils.Screen
import com.example.vetcare.view.Screen.AddDoctorClinicScreen
import com.example.vetcare.view.Screen.PetFoodScreen
import com.example.vetcare.view.Screen.VeterinaryService


@Composable
fun AppNavigation(
    homeViewModel: HomeViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by homeViewModel.uiState.collectAsState()

    NavHost(
        navController = navController,
        startDestination = Screen.Onboarding.route
    ) {
        composable(route = Screen.Onboarding.route) {
            NavigationScreen(
                onGetStartedClick = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

//        composable(route = Screen.Dashboard.route) {
//            DashBoardScreen(
//                viewModel = homeViewModel,
//                onSeeAllServicesClick = {
//                    navController.navigate(Screen.ProvidesServices.route)
//                },
//                onSeeAllVeterinaryClick = {
//                    navController.navigate(Screen.VeterinaryNearYou.route)
//                },
//                onDoctorClick = { selectedVet ->
//                    navController.navigate(Screen.Appointment.createRoute(selectedVet.id))
//                },
//                onAddDoctor = {
//                    navController.navigate(Screen.AddClinic.route)
//                }
//            )
//        }
        composable(route = Screen.Dashboard.route) {
            DashBoardScreen(
                viewModel = homeViewModel,
                onSeeAllServicesClick = {
                    navController.navigate(Screen.ProvidesServices.route)
                },
                onSeeAllVeterinaryClick = {
                    navController.navigate(Screen.VeterinaryNearYou.route)
                },
                onDoctorClick = { selectedVet ->
                    navController.navigate(Screen.Appointment.createRoute(selectedVet.id))
                },
                onAddDoctor = {
                    navController.navigate(Screen.AddClinic.route)
                },
                onVetService = {
                    navController.navigate(Screen.VetService.route)
                },
                onFoodService = {
                    navController.navigate(Screen.FoodService.route)
                }
            )
        }

        composable(route = Screen.ProvidesServices.route) {
            ProvidesServices(
                servicesList = uiState.services,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(route = Screen.VetService.route) {
            val context = LocalContext.current
            VeterinaryService(
                onBackClick = { navController.popBackStack() },
                onBookClick = { vetId ->
                    navController.navigate(Screen.Appointment.createRoute(vetId))
                },
                onCallClick = { phone ->
                    if (phone.isNotBlank()) {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                        context.startActivity(intent)
                    }
                }
            )
        }

        composable(route = Screen.FoodService.route) {
            PetFoodScreen(
                onBackClick = { navController.popBackStack() },
                onBuyNowClick = { foodItem ->
                    // Navigate to checkout or product detail screen with foodItem.id
                },
                onOpenCartClick = {
                    // Navigate to cart screen
                }
            )
        }

        composable(route = Screen.VeterinaryNearYou.route) {
            VeterinaryNearYou(
                viewModel = homeViewModel,
                onBackClick = { navController.popBackStack() },
                onDoctorClick = { selectedVet ->
                    val targetId = selectedVet.id.ifBlank { selectedVet.placeId }
                    if (targetId.isNotBlank()) {
                        navController.navigate(Screen.Appointment.createRoute(targetId))
                    }
                }
            )
        }

        composable(route = Screen.AddClinic.route) {
            AddDoctorClinicScreen(
                homeViewModel = homeViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

//        composable(
//            route = Screen.Appointment.route,
//            arguments = listOf(navArgument("vetId") { type = NavType.StringType })
//        ) { backStackEntry ->
//            val vetId = backStackEntry.arguments?.getString("vetId") ?: ""
//            val vet = homeViewModel.getClinicById(vetId)
//
//            AppointmentScreen(
//                vet = vet,
//                onBackClick = { navController.popBackStack() },
//                onBookNowSuccess = { navController.popBackStack() }
//            )
//        }

        composable(
            route = Screen.Appointment.route,
            arguments = listOf(navArgument("vetId") { type = NavType.StringType })
        ) { backStackEntry ->
            val vetId = backStackEntry.arguments?.getString("vetId") ?: ""
            val vet = uiState.firestoreClinics.find {
                it.id == vetId || it.placeId == vetId
            }

            AppointmentScreen(
                vet = vet,
                onBackClick = { navController.popBackStack() },
                onBookNowSuccess = { navController.popBackStack() }
            )
        }
    }
}