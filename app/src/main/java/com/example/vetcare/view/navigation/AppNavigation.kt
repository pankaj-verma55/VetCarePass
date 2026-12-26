package com.example.vetcare.view.navigation

import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi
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
import com.example.vetcare.view.Screen.BoardingService
import com.example.vetcare.view.Screen.GroomingService
import com.example.vetcare.view.Screen.PharmacyService
import com.example.vetcare.view.Screen.VeterinaryService
import androidx.core.net.toUri
import com.example.vetcare.ViewModel.BoardingViewModel
import com.example.vetcare.ViewModel.GroomingViewModel
import com.example.vetcare.ViewModel.PetFoodViewModel
import com.example.vetcare.ViewModel.PharmacyViewModel
import com.example.vetcare.ViewModel.ProfileViewModel
import com.example.vetcare.view.Screen.BoardingDetailsScreen
import com.example.vetcare.view.Screen.FoodDetailsScreen
import com.example.vetcare.view.Screen.PharmacyDetailsScreen
import com.example.vetcare.view.Screen.NotificationScreen
import com.example.vetcare.view.Screen.ServicesCardScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vetcare.ViewModel.BlogViewModel
import com.example.vetcare.ViewModel.ClinicWithDistance
import com.example.vetcare.ViewModel.VeterinaryViewModel
import com.example.vetcare.data.ServiceType
import com.example.vetcare.data.dummyBlogPosts
import com.example.vetcare.ui.theme.DarkBlue
import com.example.vetcare.view.Screen.BlogDetailScreen
import com.example.vetcare.view.Screen.ClinicDetailsScreen
import com.example.vetcare.view.Screen.GroomingDetailsScreen1
import com.example.vetcare.view.Screen.PetFoodScreen


@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AppNavigation(
    homeViewModel: HomeViewModel = viewModel(),
    profileViewModel: ProfileViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val uiState by homeViewModel.uiState.collectAsState()
    val petFoodViewModel: PetFoodViewModel = viewModel()
    val groomingViewModel: GroomingViewModel = viewModel()
    val pharmacyViewModel: PharmacyViewModel = viewModel()
    val pharmaUiState by pharmacyViewModel.uiState.collectAsState()
    val petfoodUiState by petFoodViewModel.uiState.collectAsState()
    val boardingViewModel: BoardingViewModel = viewModel()
    val veterinaryViewModel: VeterinaryViewModel = viewModel()
    val blogViewModel: BlogViewModel = viewModel()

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
//                onDoctorClick = { selectedVet ->
//                    navController.navigate(Screen.Appointment.createRoute(selectedVet.id))
//                },
                onDoctorClick = {

//                    val targetId = selectedVet.id.ifBlank { selectedVet.placeId }
//                    if (targetId.isNotBlank()) {
//                        navController.navigate(Screen.ClinicDetails.createRoute(targetId))
//                    }
                },
                blogViewModel = blogViewModel,

                onBlogClick = { post ->
                    if (post.id.isNotBlank()) {
                        navController.navigate(Screen.BlogDetail.createRoute(post.id))
                    }
                },
                onAddDoctor = {
                    navController.navigate(Screen.AddClinic.route)
                },
                onServicesCardClick = {
                    navController.navigate(Screen.ServicesCardScreen.route)
                },
                onVetService = {
                    navController.navigate(Screen.VetService.route)
                },
                onFoodService = {
                    navController.navigate(Screen.FoodService.route)
                },
                onPharmacyService = {
                    navController.navigate(Screen.PharmacyService.route)
                },
                onBoardingService = {
                    navController.navigate(Screen.BoardingService.route)
                },
                onGroomingService = {
                    navController.navigate(Screen.GroomingService.route)
                },
                onNotification = {
                    navController.navigate(Screen.Notification.route)
                },
                onNearbyItemClick = { item ->
                    val targetId = item.id.trim()
                    if (targetId.isBlank()) return@DashBoardScreen
                    when (item.type) {
                        ServiceType.CLINIC -> navController.navigate(
                            Screen.ClinicDetails.createRoute(
                                targetId
                            )
                        )

                        ServiceType.FOOD -> {
                            petFoodViewModel.selectShopById(targetId)
                            navController.navigate(Screen.FoodItemDetail.createRoute(targetId))
                        }

                        ServiceType.PHARMA -> navController.navigate(
                            Screen.PharmacyIemDetail.createRoute(
                                targetId
                            )
                        )

                        ServiceType.BOARDING -> navController.navigate(
                            Screen.BoardingDetail.createRoute(
                                targetId
                            )
                        )

                        ServiceType.GROOMING -> navController.navigate(
                            Screen.GroomingDetail.createRoute(
                                targetId
                            )
                        )
                    }
                }

            )
        }

        composable(route = Screen.ProvidesServices.route) {
            ProvidesServices(
                servicesList = uiState.services,
                onBackClick = { navController.popBackStack() },
                onVetService = {
                    navController.navigate(Screen.VetService.route)
                },
                onFoodService = {
                    navController.navigate(Screen.FoodService.route)
                },
                onPharmacyService = {
                    navController.navigate(Screen.PharmacyService.route)
                },
                onBoardingService = {
                    navController.navigate(Screen.BoardingService.route)
                },
                onGroomingService = {
                    navController.navigate(Screen.GroomingService.route)
                },
            )
        }

        composable(route = Screen.PharmacyService.route) {
            val context = LocalContext.current
            PharmacyService(
                viewModel = pharmacyViewModel,
                locationLabel = pharmaUiState.userLocation?.city?.ifBlank { "Current Location" }
                    ?: "",
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = { medicineItem ->
                    navController.navigate(Screen.PharmacyIemDetail.createRoute(medicineItem.id))
                },
//                onRxRequiredPrompt = { item ->
//                    Toast.makeText(
//                        context,
//                        "Please upload a vet prescription first to order ${item.name}",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
            )
        }

        composable(route = Screen.BoardingService.route) {
            val context = LocalContext.current
            BoardingService(
                viewModel = boardingViewModel,
                onBackClick = { navController.popBackStack() },
                onBookStayClick = { facility, _, _, _ ->
                    navController.navigate(Screen.BoardingDetail.createRoute(facility.id))
                },
                onCallClick = { phone ->
                    if (phone.isNotBlank()) {
                        val intent = Intent(Intent.ACTION_DIAL, "tel:$phone".toUri())
                        context.startActivity(intent)
                    }
                }
            )
        }
        composable(
            route = Screen.BoardingDetail.route,
            arguments = listOf(navArgument("facilityId") { type = NavType.StringType })
        ) { backStackEntry ->
            val facilityId = backStackEntry.arguments?.getString("facilityId") ?: ""
            val boardingState by boardingViewModel.uiState.collectAsStateWithLifecycle()
            val boarding = remember(boardingState.allFacilities, facilityId) {
                boardingState.allFacilities.firstOrNull {
                    it.id == facilityId || it.placeId == facilityId
                }
            }
            if (boarding != null) {
                BoardingDetailsScreen(
                    boarding = boarding,
                    viewModel = boardingViewModel,
                    facilityId = facilityId,
                    onBackClick = { navController.popBackStack() },
                    onShareClick = {

                    }
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = DarkBlue)
                }
            }


        }

        // [MODIFIED] Pass userLatitude, userLongitude & locationLabel so Google Places fetches nearby grooming salons
        composable(route = Screen.GroomingService.route) {
            val context = LocalContext.current
            GroomingService(
                viewModel = groomingViewModel,
                locationLabel = uiState.userLocation?.city?.ifBlank { "Current Location" }
                    ?: "", // [ADDED]
                userLatitude = uiState.userLocation?.latitude ?: 0.0, // [ADDED]
                userLongitude = uiState.userLocation?.longitude ?: 0.0, // [ADDED]
                onBackClick = { navController.popBackStack() },
                onBookGroomingClick = { salon, _, _, _ ->
                    val targetId = salon.id.ifBlank { salon.placeId }
                    if (targetId.isNotBlank()) {
                        navController.navigate(Screen.GroomingDetail.createRoute(targetId))
                    }
                },
                onCallClick = { phone ->
                    if (phone.isNotBlank()) {
                        val intent = Intent(Intent.ACTION_DIAL, "tel:$phone".toUri())
                        context.startActivity(intent)
                    }
                }
            )
        }

//        composable(route = Screen.GroomingService.route) {
//            val context = LocalContext.current
//            GroomingService(
//                viewModel = groomingViewModel,
//                onBackClick = { navController.popBackStack() },
//                onBookGroomingClick = { salon, _, _, _ ->
//                    val targetId = salon.id.ifBlank { salon.placeId }
//                    if (targetId.isNotBlank()) {
//                        navController.navigate(Screen.GroomingDetail.createRoute(targetId))
//                    }
//                },
//                onCallClick = { phone ->
//                    if (phone.isNotBlank()) {
//                        val intent = Intent(Intent.ACTION_DIAL, "tel:$phone".toUri())
//                        context.startActivity(intent)
//                    }
//                }
//            )
//        }

        composable(
            route = Screen.GroomingDetail.route,
            arguments = listOf(navArgument("salonId") { type = NavType.StringType })
        ) { backStackEntry ->
            val salonId = backStackEntry.arguments?.getString("salonId").orEmpty()
            val groomingState by groomingViewModel.uiState.collectAsStateWithLifecycle()
            val salon = remember(groomingState.allSalons, salonId) {
                groomingState.allSalons.firstOrNull {
                    it.id == salonId || it.placeId == salonId
                }
            }

            if (salon != null) {
                GroomingDetailsScreen1(
                    salon = salon,
                    formattedDistance = salon.distance,
                    onBackClick = { navController.popBackStack() }
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = DarkBlue)
                }
            }
        }

        composable(route = Screen.VetService.route) {
            val context = LocalContext.current
            VeterinaryService(
                viewModel = veterinaryViewModel,
                locationLabel = uiState.userLocation.toString(),
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = { clinic ->
                    val targetId = clinic.id.ifBlank { clinic.placeId }
                    if (targetId.isNotBlank()) {
                        navController.navigate(Screen.ClinicDetails.createRoute(targetId))
                    }
                },
                onCallClick = { phone ->
                    if (phone.isNotBlank()) {
                        val intent = Intent(Intent.ACTION_DIAL, "tel:$phone".toUri())
                        context.startActivity(intent)
                    }
                }
            )
        }

        composable(route = Screen.FoodService.route) {
            val homeCity = uiState.activeCityName
                .ifBlank { uiState.selectedLocation }
                .ifBlank { "Current Location" }
            PetFoodScreen(
                onBackClick = { navController.popBackStack() },
                locationLabel = petfoodUiState.userLocation?.city?.ifBlank { "Current Location" }
                    ?: homeCity,
                viewModel = petFoodViewModel,
                onViewDetailsClick = { foodItem ->
                    petFoodViewModel.selectShopById(foodItem.id)
                    navController.navigate(Screen.FoodItemDetail.createRoute(foodItem.id))
                }
            )
        }
        composable(
            route = Screen.FoodItemDetail.route,
            arguments = listOf(navArgument("foodId") { type = NavType.StringType })
        ) { backStackEntry ->
            val shopId = backStackEntry.arguments?.getString("foodId").orEmpty()
            FoodDetailsScreen(
                shopId = shopId,
                viewModel = petFoodViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }
        composable(
            route = Screen.PharmacyIemDetail.route,
            arguments = listOf(navArgument("pharmacyId") { type = NavType.StringType })
        ) { backStackEntry ->
            val context = LocalContext.current

            val medicineId = backStackEntry.arguments?.getString("pharmacyId").orEmpty()
            val pharmaState by pharmacyViewModel.uiState.collectAsStateWithLifecycle()
            val shop = remember(pharmaState.allActivePharmacy, medicineId) {
                pharmaState.allActivePharmacy.firstOrNull {
                    it.id == medicineId || it.placeId == medicineId
                }
            }
            shop?.let {
                PharmacyDetailsScreen(
                    viewModel = pharmacyViewModel,
                    shopId = medicineId,
                    onBackClick = {
                        navController.popBackStack()
                    },
                    shop = it
                    //                onOpenCartClick = { /* Navigate to cart */ },
                    //                onRxRequiredPrompt = { item ->
                    //                    Toast.makeText(
                    //                        context,
                    //                        "Please upload a vet prescription first to order ${item.name}",
                    //                        Toast.LENGTH_SHORT
                    //                    ).show()
                    //                },
                    //                onBuyNowClick = { medicine, weightRange, qty, total ->
                    //                    // Navigate to checkout screen
                    //                }
                )
            }
        }

        composable(route = Screen.Notification.route) {
            NotificationScreen(
                onBackClick = { navController.popBackStack() },
                onNotificationClick = { notif ->
                    // Route users dynamically according to payload types,
                    // e.g. onAppointmentClick for screen transition or detail review modal
                }
            )
        }

        composable(route = Screen.VeterinaryNearYou.route) {
            VeterinaryNearYou(
                viewModel = homeViewModel,
                onBackClick = { navController.popBackStack() },
                onNearbyItemClick = { item ->
                    val targetId = item.id.trim()
                    if (targetId.isBlank()) return@VeterinaryNearYou
                    when (item.type) {
                        ServiceType.CLINIC -> navController.navigate(
                            Screen.ClinicDetails.createRoute(
                                targetId
                            )
                        )

                        ServiceType.FOOD -> {
                            petFoodViewModel.selectShopById(targetId)
                            navController.navigate(Screen.FoodItemDetail.createRoute(targetId))
                        }

                        ServiceType.PHARMA -> navController.navigate(
                            Screen.PharmacyIemDetail.createRoute(
                                targetId
                            )
                        )

                        ServiceType.BOARDING -> navController.navigate(
                            Screen.BoardingDetail.createRoute(
                                targetId
                            )
                        )

                        ServiceType.GROOMING -> navController.navigate(
                            Screen.GroomingDetail.createRoute(
                                targetId
                            )
                        )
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

        composable(route = Screen.ServicesCardScreen.route) {
            ServicesCardScreen()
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

        composable(
            route = Screen.ClinicDetails.route,
            arguments = listOf(navArgument("clinicId") { type = NavType.StringType })
        ) { backStackEntry ->
            val clinicId = backStackEntry.arguments?.getString("clinicId") ?: ""
            val vetUiState by veterinaryViewModel.uiState.collectAsStateWithLifecycle()

            val matchedItem = vetUiState.displayedClinics.find {
                it.clinic.id == clinicId || it.clinic.placeId == clinicId
            } ?: vetUiState.allActiveClinics.find {
                it.id == clinicId || it.placeId == clinicId
            }?.let {
                ClinicWithDistance(clinic = it, distanceKm = null, formattedDistance = it.distance)
            }

            if (matchedItem != null) {
                ClinicDetailsScreen(
                    clinic = matchedItem.clinic,
                    formattedDistance = matchedItem.formattedDistance,
                    onBackClick = { navController.popBackStack() },
                    onBookAppointmentClick = { vetId ->
                        navController.navigate(Screen.Appointment.createRoute(vetId))
                    }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF0F766E))
                }
            }
        }
        composable(
            route = Screen.BlogDetail.route,
            arguments = listOf(navArgument("blogId") { type = NavType.StringType })
        ) { backStackEntry ->
            val blogId = backStackEntry.arguments?.getString("blogId").orEmpty()
            val blogState by blogViewModel.uiState.collectAsStateWithLifecycle()
            val post = remember(blogState.blogs, blogId) {
                blogState.blogs.firstOrNull { it.id == blogId }
            }

            if (post != null) {
                BlogDetailScreen(
                    post = post,
                    onBackClick = { navController.popBackStack() }
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF0F766E))
                }
            }
        }

    }
}