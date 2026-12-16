package com.dokandar.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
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
import com.dokandar.core.designsystem.theme.Dk

@Composable
fun DokandarApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination
    val onTabRoot = TopLevelDestination.entries.any { current.isOn(it) }

    Scaffold(
        containerColor = Dk.colors.background,
        bottomBar = {
            if (onTabRoot) {
                DokandarBottomBar(current) { tab -> navController.navigateToTab(tab) }
            }
        },
    ) { padding ->
        DokandarNavHost(
            navController = navController,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
        )
    }
}

@Composable
private fun DokandarBottomBar(current: NavDestination?, onSelect: (TopLevelDestination) -> Unit) {
    NavigationBar(containerColor = Dk.colors.card) {
        TopLevelDestination.entries.forEach { tab ->
            NavigationBarItem(
                selected = current.isOn(tab),
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(stringResource(tab.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Dk.colors.primaryDark,
                    selectedTextColor = Dk.colors.primaryDark,
                    indicatorColor = Dk.colors.mintLight,
                    unselectedIconColor = Dk.colors.muted,
                    unselectedTextColor = Dk.colors.muted,
                ),
            )
        }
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
