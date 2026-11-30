package com.example.smartclick.app.features.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.navigation
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.smartclick.app.features.auth.LoginScreen
import com.example.smartclick.app.features.auth.AuthViewModel
import com.example.smartclick.app.features.auth.shouldShowOnboardingLogin
import com.example.smartclick.app.features.onboarding.BrandScreen
import com.example.smartclick.app.features.onboarding.DeviceFoundScreen
import com.example.smartclick.app.features.onboarding.NotFoundScreen
import com.example.smartclick.app.features.onboarding.ScanningScreen
import com.example.smartclick.app.features.devices.DevicesViewModel
import com.example.smartclick.app.features.onboarding.SplashScreen
import com.example.smartclick.app.features.onboarding.WelcomeScreen
import com.example.smartclick.app.features.onboarding.LanguageScreen
import com.example.smartclick.app.features.settings.UpdateToPremiumScreen

object NavRoutes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val LANGUAGE = "language"
    const val BRAND = "brand"
    const val SCANNING = "scanning"
    const val DEVICE_FOUND = "device_found"
    const val NOT_FOUND = "not_found"
    const val LOGIN = "login"
    const val LOGIN_WITH_RETURN = "login?returnTo={returnTo}"
    const val MAIN = "main"
    const val PREMIUM = "premium"

    fun loginRoute(returnTo: String): String = "$LOGIN?returnTo=$returnTo"
}

private enum class LoginReturnTo {
    SETTINGS, PREMIUM, ONBOARDING;

    val routeValue: String get() = name.lowercase()
}

@Composable
fun AppNavigation(
    startDestination: String = NavRoutes.WELCOME,
    onboardingCompleted: Boolean = false,
    viewModel: OnboardingStateViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = hiltViewModel()

    androidx.compose.runtime.DisposableEffect(navController, onboardingCompleted) {
        val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, _ ->
            val route = destination.route ?: ""
            val onboardingRoutes = listOf(NavRoutes.SPLASH, NavRoutes.WELCOME, NavRoutes.LANGUAGE, NavRoutes.BRAND, NavRoutes.SCANNING, NavRoutes.DEVICE_FOUND, NavRoutes.NOT_FOUND, NavRoutes.LOGIN, "scan_flow")
            com.example.smartclick.app.ads.AppOpenAdManager.isInOnboardingOrPairing = !onboardingCompleted || onboardingRoutes.any { route.contains(it) }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
        }
    }

    // Map "onboarding" string alias from MainActivity to SPLASH route
    val initialRoute = if (startDestination == "onboarding") NavRoutes.SPLASH else startDestination

    // Persist that onboarding is finished, then land on the main app.
    val goToMain: () -> Unit = {
        viewModel.markOnboardingCompleted()
        navController.navigate(NavRoutes.MAIN) {
            popUpTo(NavRoutes.WELCOME) { inclusive = true }
        }
    }
    val afterOnboardingScan: () -> Unit = {
        val authState = authViewModel.currentAuthState
        if (shouldShowOnboardingLogin(onboardingCompleted, authState, authViewModel.isAvailable)) {
            navController.navigate(NavRoutes.loginRoute(LoginReturnTo.ONBOARDING.routeValue))
        } else {
            goToMain()
        }
    }

    NavHost(
        navController = navController,
        startDestination = initialRoute
    ) {
        composable(NavRoutes.SPLASH) {
            SplashScreen(
                delayMs = if (onboardingCompleted) 1000L else 2200L,
                onNext = {
                    val next = if (onboardingCompleted) NavRoutes.MAIN else NavRoutes.WELCOME
                    navController.navigate(next) {
                        popUpTo(NavRoutes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(NavRoutes.WELCOME) {
            WelcomeScreen(
                onNext = { navController.navigate(NavRoutes.LANGUAGE) }
            )
        }
        composable(NavRoutes.LANGUAGE) {
            val settingsViewModel: com.example.smartclick.app.features.settings.SettingsViewModel = hiltViewModel()
            val uiState by settingsViewModel.uiState.collectAsState()
            val currentLang = uiState.settings?.languageTag ?: "en"

            LanguageScreen(
                currentLanguage = currentLang,
                onSelectAndNext = { lang ->
                    settingsViewModel.setLanguage(lang)
                    navController.navigate("scan_flow")
                }
            )
        }
        navigation(startDestination = NavRoutes.BRAND, route = "scan_flow") {
            composable(NavRoutes.BRAND) { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    navController.getBackStackEntry("scan_flow")
                }
                val scannerViewModel: DevicesViewModel = hiltViewModel(parentEntry)
                BrandScreen(
                    onNext = { brandName ->
                        scannerViewModel.setTargetBrand(brandName)
                        navController.navigate(NavRoutes.SCANNING)
                    }
                )
            }
            composable(NavRoutes.SCANNING) { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    navController.getBackStackEntry("scan_flow")
                }
                val scannerViewModel: DevicesViewModel = hiltViewModel(parentEntry)
                ScanningScreen(
                    viewModel = scannerViewModel,
                    onNext = { navController.navigate(NavRoutes.DEVICE_FOUND) },
                    onFail = { navController.navigate(NavRoutes.NOT_FOUND) }
                )
            }
            composable(NavRoutes.DEVICE_FOUND) { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    navController.getBackStackEntry("scan_flow")
                }
                val scannerViewModel: DevicesViewModel = hiltViewModel(parentEntry)
                DeviceFoundScreen(
                    viewModel = scannerViewModel,
                    onNext = afterOnboardingScan,
                    onClose = afterOnboardingScan,
                    onLimitExceeded = { navController.navigate(NavRoutes.PREMIUM) }
                )
            }
            composable(NavRoutes.NOT_FOUND) { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    navController.getBackStackEntry("scan_flow")
                }
                val scannerViewModel: DevicesViewModel = hiltViewModel(parentEntry)
                NotFoundScreen(
                    onRetry = { navController.popBackStack() },
                    onNext = afterOnboardingScan,
                    onSkip = afterOnboardingScan,
                    viewModel = scannerViewModel
                )
            }
        }
        composable(NavRoutes.PREMIUM) {
            UpdateToPremiumScreen(
                onBack = { navController.popBackStack() },
                onNavigateToLogin = { returnTo -> navController.navigate(NavRoutes.loginRoute(returnTo)) }
            )
        }
        composable(
            route = NavRoutes.LOGIN_WITH_RETURN,
            arguments = arrayListOf(navArgument("returnTo") { type = NavType.StringType; nullable = true })
        ) { entry ->
            val returnTo = entry.arguments?.getString("returnTo") ?: LoginReturnTo.SETTINGS.routeValue
            LoginScreen(
                onLoginSuccess = {
                    if (returnTo == LoginReturnTo.ONBOARDING.routeValue) goToMain() else navController.popBackStack()
                },
                onSkip = if (returnTo == LoginReturnTo.PREMIUM.routeValue) null else ({
                    if (returnTo == LoginReturnTo.ONBOARDING.routeValue) goToMain() else navController.popBackStack()
                }),
                onBack = {
                    if (returnTo == LoginReturnTo.ONBOARDING.routeValue) goToMain() else navController.popBackStack()
                }
            )
        }
        composable(NavRoutes.MAIN) {
            MainAppScreen(
                onNavigateToPremium = { navController.navigate(NavRoutes.PREMIUM) },
                onNavigateToLogin = { returnTo -> navController.navigate(NavRoutes.loginRoute(returnTo)) }
            )
        }
    }
}
