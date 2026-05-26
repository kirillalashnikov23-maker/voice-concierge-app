package com.kiril.voiceconcierge.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kiril.voiceconcierge.core.ui.components.ConciergeCircleIconButton
import com.kiril.voiceconcierge.core.ui.theme.BrandNavy
import com.kiril.voiceconcierge.core.ui.theme.SurfaceSoft
import com.kiril.voiceconcierge.feature.assistant.presentation.AssistantRoute
import com.kiril.voiceconcierge.feature.history.presentation.HistoryRoute
import com.kiril.voiceconcierge.feature.settings.presentation.CapabilitiesRoute
import com.kiril.voiceconcierge.feature.settings.presentation.SettingsRoute
import com.kiril.voiceconcierge.feature.settings.presentation.TelegramLinksRoute
import com.kiril.voiceconcierge.feature.settings.presentation.TelegramGroupsRoute

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val destinations = listOf(
        AppDestination.History,
        AppDestination.Assistant,
        AppDestination.Settings
    )

    Scaffold(
        containerColor = BrandNavy,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceSoft.copy(alpha = 0.96f))
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(BrandNavy.copy(alpha = 0.18f))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentDestination = navBackStackEntry?.destination

                    destinations.forEach { destination ->
                        ConciergeCircleIconButton(
                            icon = when (destination) {
                                AppDestination.Assistant -> Icons.Outlined.Home
                                AppDestination.History -> Icons.Outlined.History
                                AppDestination.Settings -> Icons.Outlined.Settings
                                AppDestination.Capabilities -> Icons.Outlined.Settings
                                AppDestination.TelegramLinks -> Icons.Outlined.Settings
                                AppDestination.TelegramGroups -> Icons.Outlined.Settings
                            },
                            contentDescription = stringResource(destination.titleRes),
                            selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Assistant.route,
            modifier = Modifier
                .fillMaxSize()
                .background(BrandNavy)
                .padding(innerPadding)
        ) {
            composable(AppDestination.Assistant.route) { AssistantRoute() }
            composable(AppDestination.History.route) {
                HistoryRoute(onMicClick = {
                    navController.navigate(AppDestination.Assistant.route) {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                })
            }
            composable(AppDestination.Settings.route) {
                SettingsRoute(
                    onMicClick = {
                        navController.navigate(AppDestination.Assistant.route) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenCapabilities = {
                        navController.navigate(AppDestination.Capabilities.route)
                    },
                    onOpenTelegramLinks = {
                        navController.navigate(AppDestination.TelegramLinks.route)
                    },
                    onOpenTelegramGroups = {
                        navController.navigate(AppDestination.TelegramGroups.route)
                    }
                )
            }
            composable(AppDestination.Capabilities.route) {
                CapabilitiesRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.TelegramLinks.route) {
                TelegramLinksRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.TelegramGroups.route) {
                TelegramGroupsRoute(onBack = { navController.popBackStack() })
            }
        }
    }
}
