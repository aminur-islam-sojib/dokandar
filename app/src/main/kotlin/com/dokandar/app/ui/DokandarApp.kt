package com.dokandar.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dokandar.app.navigation.DokandarNavHost
import com.dokandar.app.navigation.TopLevelDestination
import com.dokandar.core.designsystem.component.DkNavBar
import com.dokandar.core.designsystem.component.DkNavItem
import com.dokandar.core.designsystem.theme.Dk

@Composable
fun DokandarApp(
    modifier: Modifier = Modifier,
    startWithOnboarding: Boolean = false,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination
    val onTabRoot = TopLevelDestination.entries.any { current.isOn(it) }

    Scaffold(
        modifier = modifier,
        containerColor = Dk.colors.background,
        bottomBar = {
            if (onTabRoot) {
                DkNavBar(
                    TopLevelDestination.entries.map { tab ->
                        DkNavItem(
                            label = stringResource(tab.label),
                            icon = tab.icon,
                            selected = current.isOn(tab),
                            onClick = { navController.navigateToTab(tab) },
                        )
                    },
                )
            }
        },
    ) { padding ->
        DokandarNavHost(
            navController = navController,
            startWithOnboarding = startWithOnboarding,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
        )
    }
}

private fun NavDestination?.isOn(tab: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true

private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
