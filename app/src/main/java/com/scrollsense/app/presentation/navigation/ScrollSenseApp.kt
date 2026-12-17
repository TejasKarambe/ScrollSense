package com.scrollsense.app.presentation.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.home.HomeScreen
import com.scrollsense.app.presentation.home.HomeViewModel
import com.scrollsense.app.presentation.onboarding.OnboardingScreen
import com.scrollsense.app.presentation.onboarding.OnboardingViewModel
import com.scrollsense.app.presentation.settings.SettingsScreen
import com.scrollsense.app.presentation.settings.SettingsViewModel
import com.scrollsense.app.presentation.theme.Spacing
import com.scrollsense.app.tracking.inspector.InspectorFeatureEntry

enum class ScrollSenseDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME(
        route = "home",
        label = "Home",
        icon = Icons.Outlined.Home,
    ),
    INSPECTOR(
        route = "inspector",
        label = "Inspector",
        icon = Icons.Outlined.BugReport,
    ),
    SETTINGS(
        route = "settings",
        label = "Settings",
        icon = Icons.Outlined.Settings,
    ),
}

@Composable
fun ScrollSenseApp(
    isLoading: Boolean,
    onboardingCompleted: Boolean,
    inspectorFeatureEntry: InspectorFeatureEntry,
    onResumeRefresh: () -> Unit,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onResumeRefresh()
    }

    if (isLoading) {
        LoadingStateView(message = "Loading ScrollSense...")
        return
    }

    if (!onboardingCompleted) {
        val onboardingViewModel: OnboardingViewModel = hiltViewModel()
        val uiState by onboardingViewModel.uiState.collectAsStateWithLifecycle()
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            onboardingViewModel.refreshPermissions()
        }
        OnboardingScreen(
            uiState = uiState,
            onNextStep = onboardingViewModel::onNextStep,
            onPreviousStep = onboardingViewModel::onPreviousStep,
            onTogglePlatform = onboardingViewModel::onTogglePlatform,
            onAdjustDailyLimit = onboardingViewModel::onAdjustDailyLimit,
            onSetDailyLimit = onboardingViewModel::onSetDailyLimit,
            onDisclosureAcknowledgedChanged = onboardingViewModel::onDisclosureAcknowledgedChanged,
            onAcceptDisclosureAndOpenSettings = onboardingViewModel::onAcceptDisclosureAndOpenSettings,
            onNotNow = onboardingViewModel::onNotNow,
            onFinishOnboarding = onboardingViewModel::onFinishOnboarding,
        )
        return
    }

    val destinations = ScrollSenseDestination.entries.filter { destination ->
        destination != ScrollSenseDestination.INSPECTOR || inspectorFeatureEntry.isAvailable
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val navigateTo: (ScrollSenseDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    destinations.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true

                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTo(destination) },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(text = destination.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ScrollSenseDestination.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(ScrollSenseDestination.HOME.route) {
                val viewModel: HomeViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refresh,
                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                    onAcceptDisclosureAndOpenSettings = viewModel::acceptDisclosureAndOpenAccessibilitySettings,
                    onNavigateToSettings = { navigateTo(ScrollSenseDestination.SETTINGS) },
                )
            }
            if (inspectorFeatureEntry.isAvailable) {
                composable(ScrollSenseDestination.INSPECTOR.route) {
                    inspectorFeatureEntry.InspectorContent()
                }
            }
            composable(ScrollSenseDestination.SETTINGS.route) {
                val viewModel: SettingsViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = uiState,
                    onAdjustDailyLimit = viewModel::adjustDailyLimit,
                    onPlatformToggled = viewModel::onPlatformToggled,
                    onFloatingCounterToggled = viewModel::onFloatingCounterToggled,
                    onThemeModeSelected = viewModel::onThemeModeSelected,
                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                    onRevisitOnboarding = viewModel::onRevisitOnboarding,
                )
            }
        }
    }
}
