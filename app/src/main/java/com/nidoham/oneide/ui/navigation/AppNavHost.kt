package com.nidoham.oneide.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nidoham.oneide.fetures.main.screen.MainScreen
import com.nidoham.oneide.fetures.splash.screen.SplashScreen

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(
        navController = navController,
        startDestination = Routes.Splash.route,
    ) {
        composable(Routes.Splash.route) {
            SplashScreen(
                onFinished = {
                    navController.navigate(Routes.Main.route) {
                        popUpTo(Routes.Splash.route) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.Main.route) {
            MainScreen()
        }
    }
}
