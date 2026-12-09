package io.github.yashkasera.alohomora.presentation.ui

import io.github.yashkasera.alohomora.presentation.ui.screens.deeplinks.DeepLinksScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.yashkasera.alohomora.plugin.PluginRegistry
import io.github.yashkasera.alohomora.presentation.navigation.DestinationRequest
import io.github.yashkasera.alohomora.presentation.navigation.Routes
import io.github.yashkasera.alohomora.presentation.ui.screens.cache.CacheScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.config.ConfigScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.database.DatabaseScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.error.detail.ErrorDetailsScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.error.list.ErrorScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.events.EventsScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.featureflags.FeatureFlagsScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.githistory.GitHistoryScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.overview.OverviewScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.traces.detail.TraceDetailsScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.traces.list.TracesScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.traffic.detail.TrafficDetailsScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.traffic.list.TrafficScreen
import io.github.yashkasera.alohomora.presentation.ui.screens.traffic.replay.ReplayScreen
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.Icons

@Composable
internal fun AlohomoraNavHost(
    destination: DestinationRequest = DestinationRequest.Root,
    onClose: (() -> Unit)? = null,
) {
    val navController = rememberNavController()

    // Keyed on the request, not its route, so a repeat of the same request still navigates (see
    // DestinationRequest). Popping to Overview first gives every request the same back stack — Back
    // from the target lands on the root — whether the console was cold or already deep in a screen.
    LaunchedEffect(destination) {
        val route = destination.route
        if (route != Routes.Overview) {
            navController.navigate(route) {
                popUpTo(Routes.Overview)
                launchSingleTop = true
            }
        }
    }

    NavHost(navController = navController, startDestination = Routes.Overview) {
        composable<Routes.Overview> {
            OverviewScreen(onNavigate = navController::navigate, onClose = onClose)
        }

        composable<Routes.Traffic> {
            TrafficScreen(
                onTrafficClick = { id -> navController.navigate(Routes.TrafficDetails(id)) },
                onBackClick = navController::navigateUp,
            )
        }

        composable<Routes.Events> {
            EventsScreen(onBackClick = navController::navigateUp)
        }

        composable<Routes.TrafficDetails> { backStackEntry ->
            val route: Routes.TrafficDetails = backStackEntry.toRoute()
            TrafficDetailsScreen(
                trafficId = route.trafficId,
                onBackClick = navController::navigateUp,
                onOpenTraffic = { id -> navController.navigate(Routes.TrafficDetails(id)) },
                onReplay = { id -> navController.navigate(Routes.Replay(id)) },
            )
        }

        composable<Routes.Replay> { backStackEntry ->
            val route: Routes.Replay = backStackEntry.toRoute()
            ReplayScreen(
                trafficId = route.trafficId,
                onBackClick = navController::navigateUp,
                onOpenResult = { resultId ->
                    // Replace the replay destination with the result, so Back from the result lands
                    // on the source detail rather than re-opening the editor.
                    navController.navigate(Routes.TrafficDetails(resultId)) {
                        popUpTo(Routes.Replay(route.trafficId)) { inclusive = true }
                    }
                },
            )
        }

        composable<Routes.Cache> {
            CacheScreen(onBackClick = navController::navigateUp)
        }

        composable<Routes.FeatureFlags> {
            FeatureFlagsScreen(onBackClick = navController::navigateUp)
        }

        composable<Routes.DeepLinks> {
            DeepLinksScreen(onBackClick = navController::navigateUp)
        }

        composable<Routes.Config> {
            ConfigScreen(
                onBackClick = navController::navigateUp,
            )
        }

        composable<Routes.Database> {
            DatabaseScreen(onBackClick = navController::navigateUp)
        }

        composable<Routes.Error> {
            ErrorScreen(
                onBackClick = navController::navigateUp,
                onNavigateToError = {
                    navController.navigate(Routes.ErrorDetails(it))
                },
            )
        }
        composable<Routes.ErrorDetails> { backStackEntry ->
            val route: Routes.ErrorDetails = backStackEntry.toRoute()
            ErrorDetailsScreen(
                errorId = route.errorId,
                onBackClick = navController::navigateUp,
            )
        }

        composable<Routes.Traces> {
            TracesScreen(
                onBackClick = navController::navigateUp,
                onNavigateToTrace = {
                    navController.navigate(Routes.TraceDetails(it))
                },
            )
        }
        composable<Routes.TraceDetails> { backStackEntry ->
            val route: Routes.TraceDetails = backStackEntry.toRoute()
            TraceDetailsScreen(
                traceId = route.traceId,
                onBackClick = navController::navigateUp,
            )
        }

        composable<Routes.GitHistory> {
            GitHistoryScreen(
                onBackClick = navController::navigateUp,
            )
        }

        composable<Routes.Extension> { backStackEntry ->
            val route: Routes.Extension = backStackEntry.toRoute()
            val plugin = PluginRegistry.getPlugin(route.extensionId)

            if (plugin != null) {
                Scaffold(
                    topBar = {
                        AlohomoraTopBar(
                            title = plugin.title,
                            subtitle = plugin.description,
                            navigationIcon = {
                                AlohomoraIconButton(onClick = navController::navigateUp) {
                                    Icon(Icons.ArrowLeft, contentDescription = "back")
                                }
                            },
                        )
                    },
                ) {
                    Box(modifier = Modifier.padding(it)) {
                        plugin.Content()
                    }
                }
            } else {
                // Fallback if plugin not found - navigate back
                navController.navigateUp()
            }
        }
    }
}
