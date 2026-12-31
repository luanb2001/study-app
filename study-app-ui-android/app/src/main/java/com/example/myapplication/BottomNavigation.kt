package com.example.myapplication

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.myapplication.navigation.Routes
import com.example.myapplication.ui.design.FloatingNavBar
import com.example.myapplication.ui.design.FloatingNavItem

private data class BottomNavigationDestination(
    val route: String,
    val label: Int,
    val icon: ImageVector
)

private val bottomNavigationDestinations = listOf(
    BottomNavigationDestination(Routes.HOME, R.string.nav_home, Icons.Outlined.Home),
    BottomNavigationDestination(
        Routes.CALENDAR,
        R.string.nav_calendar,
        Icons.Outlined.CalendarMonth
    ),
    BottomNavigationDestination(
        Routes.SUBJECTS,
        R.string.nav_subjects,
        Icons.AutoMirrored.Outlined.MenuBook
    ),
    BottomNavigationDestination(Routes.PROFILE, R.string.nav_profile, Icons.Outlined.Person)
)

@Composable
fun BottomNavigation(navController: NavHostController, modifier: Modifier = Modifier) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var selectedRootRoute by rememberSaveable(navController) {
        mutableStateOf(Routes.HOME)
    }

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            Routes.HOME, Routes.CALENDAR, Routes.SUBJECTS, Routes.PROFILE -> {
                selectedRootRoute = currentRoute.orEmpty()
            }
            Routes.SUBJECT_DETAIL -> {
                selectedRootRoute = Routes.SUBJECTS
            }
        }
    }

    val selectedRoute = when (currentRoute) {
        Routes.HOME, Routes.CALENDAR, Routes.SUBJECTS, Routes.PROFILE -> currentRoute
        Routes.SUBJECT_DETAIL -> Routes.SUBJECTS
        else -> selectedRootRoute
    }
    val items = bottomNavigationDestinations.map { destination ->
        FloatingNavItem(destination.route, stringResource(destination.label), destination.icon)
    }

    FloatingNavBar(
        items = items,
        selectedKey = selectedRoute,
        modifier = modifier,
        onSelect = { item ->

            // Tapping the open tab again leaves its inner screens, like the Pomodoro or a subject.
            if (item.key == selectedRoute) {
                val returned = currentRoute != item.key && navController.popBackStack(item.key, inclusive = false)

                if (returned || currentRoute == item.key) return@FloatingNavBar
            }

            navController.navigate(item.key) {
                popUpTo(navController.graph.startDestinationId) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    )
}
