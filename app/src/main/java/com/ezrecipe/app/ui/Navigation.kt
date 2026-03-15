package com.ezrecipe.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.ezrecipe.app.viewmodel.RecipeViewModel

object Routes {
    const val HOME = "home"
    const val PHOTO = "photo"
    // URL screen — optional initialUrl query parameter
    const val URL = "url?initialUrl={initialUrl}"
    const val URL_BASE = "url"
    const val REVIEW = "review"
    const val SETTINGS = "settings"

    /** Build a URL screen route with an encoded URL argument */
    fun urlWithArg(encodedUrl: String) = "url?initialUrl=$encodedUrl"
}

@Composable
fun EzRecipeNavHost(
    navController: NavHostController,
    viewModel: RecipeViewModel,
    sharedUrl: String? = null
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                navController = navController,
                viewModel = viewModel,
                sharedUrl = sharedUrl
            )
        }

        composable(Routes.PHOTO) {
            PhotoScreen(
                navController = navController,
                viewModel = viewModel
            )
        }

        // Single URL route — initialUrl is optional (null by default)
        composable(
            route = Routes.URL,
            arguments = listOf(
                navArgument("initialUrl") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            UrlScreen(
                navController = navController,
                viewModel = viewModel,
                initialUrl = backStackEntry.arguments?.getString("initialUrl")
            )
        }

        composable(Routes.REVIEW) {
            ReviewScreen(
                navController = navController,
                viewModel = viewModel
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                navController = navController,
                viewModel = viewModel
            )
        }
    }
}
