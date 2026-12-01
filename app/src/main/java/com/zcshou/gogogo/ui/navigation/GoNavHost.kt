package com.zcshou.gogogo.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zcshou.gogogo.core.model.Bd09Point
import com.zcshou.gogogo.ui.history.HistoryScreen
import com.zcshou.gogogo.ui.map.MapScreen
import com.zcshou.gogogo.ui.map.MapViewModel
import com.zcshou.gogogo.ui.settings.SettingsScreen
import com.zcshou.gogogo.ui.welcome.WelcomeScreen

@Composable
fun GoNavHost(startAtMap: Boolean) {
    val navController = rememberNavController()
    val startDestination: Any = if (startAtMap) MapRoute else WelcomeRoute

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable<WelcomeRoute> {
            WelcomeScreen(
                onEnterApp = {
                    navController.navigate(MapRoute) {
                        popUpTo<WelcomeRoute> { inclusive = true }
                    }
                }
            )
        }

        composable<MapRoute> { backStackEntry ->
            val mapViewModel: MapViewModel = hiltViewModel(backStackEntry)
            val savedStateHandle = backStackEntry.savedStateHandle

            val selectedLng = savedStateHandle.get<Double>(NavResultKeys.SELECTED_BD09_LNG)
            val selectedLat = savedStateHandle.get<Double>(NavResultKeys.SELECTED_BD09_LAT)
            val selectedName = savedStateHandle.get<String>(NavResultKeys.SELECTED_NAME)
            val offsetMsg = savedStateHandle.get<String>(NavResultKeys.SELECTED_OFFSET_MSG)

            LaunchedEffect(selectedLng, selectedLat, selectedName, offsetMsg) {
                if (selectedLng != null && selectedLat != null) {
                    mapViewModel.applyHistorySelection(
                        name = selectedName.orEmpty(),
                        bd09 = Bd09Point(longitude = selectedLng, latitude = selectedLat),
                        offsetMessage = offsetMsg
                    )
                    savedStateHandle.remove<Double>(NavResultKeys.SELECTED_BD09_LNG)
                    savedStateHandle.remove<Double>(NavResultKeys.SELECTED_BD09_LAT)
                    savedStateHandle.remove<String>(NavResultKeys.SELECTED_NAME)
                    savedStateHandle.remove<String>(NavResultKeys.SELECTED_OFFSET_MSG)
                }
            }

            MapScreen(
                onOpenHistory = { navController.navigate(HistoryRoute) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                viewModel = mapViewModel
            )
        }

        composable<HistoryRoute> {
            HistoryScreen(
                onBack = { navController.popBackStack() },
                onSelectLocation = { selected ->
                    navController.previousBackStackEntry?.savedStateHandle?.apply {
                        set(NavResultKeys.SELECTED_NAME, selected.name)
                        set(NavResultKeys.SELECTED_BD09_LNG, selected.bd09.longitude)
                        set(NavResultKeys.SELECTED_BD09_LAT, selected.bd09.latitude)
                        set(NavResultKeys.SELECTED_OFFSET_MSG, selected.offsetMessage)
                    }
                    navController.popBackStack()
                }
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
