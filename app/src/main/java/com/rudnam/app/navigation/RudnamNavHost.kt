package com.rudnam.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rudnam.app.AppContainer
import com.rudnam.app.feature.wakeping.ui.WakePingScreen
import com.rudnam.app.home.HomeScreen

@Composable
fun RudnamNavHost(
    appContainer: AppContainer,
    onStartPlayUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = RudnamDestination.Home.route,
        modifier = modifier
    ) {
        composable(RudnamDestination.Home.route) {
            HomeScreen(
                wakePingRepository = appContainer.wakePingRepository,
                appUpdateRepository = appContainer.appUpdateRepository,
                onStartPlayUpdate = onStartPlayUpdate,
                onOpenWakePing = {
                    navController.navigate(RudnamDestination.WakePing.route)
                }
            )
        }
        composable(RudnamDestination.WakePing.route) {
            WakePingScreen(
                appContainer = appContainer,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
