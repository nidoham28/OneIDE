package com.nidoham.oneide.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nidoham.oneide.fetures.console.screen.ConsoleScreen
import com.nidoham.oneide.fetures.editor.screen.EditorScreen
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
            MainScreen(
                onOpenEditor = { projectName, projectPath, language ->
                    navController.navigate(
                        Routes.Editor.create(projectName, projectPath, language),
                    )
                },
            )
        }
        composable(
            route = Routes.Editor.route,
            arguments = listOf(
                navArgument("projectName") { type = NavType.StringType },
                navArgument("projectPath") { type = NavType.StringType },
                navArgument("language") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            EditorScreen(
                projectName = requireNotNull(backStackEntry.arguments?.getString("projectName")),
                projectPath = requireNotNull(backStackEntry.arguments?.getString("projectPath")),
                language = requireNotNull(backStackEntry.arguments?.getString("language")),
                onBack = { navController.popBackStack() },
                onRun = { projectPath, language, fileName ->
                    navController.navigate(
                        Routes.Console.create(projectPath, language, fileName),
                    )
                },
            )
        }
        composable(
            route = Routes.Console.route,
            arguments = listOf(
                navArgument("projectPath") { type = NavType.StringType },
                navArgument("language") { type = NavType.StringType },
                navArgument("fileName") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            ConsoleScreen(
                projectPath = requireNotNull(backStackEntry.arguments?.getString("projectPath")),
                language = requireNotNull(backStackEntry.arguments?.getString("language")),
                fileName = requireNotNull(backStackEntry.arguments?.getString("fileName")),
            )
        }
    }
}
