package com.shmallo.fooddiary.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shmallo.fooddiary.ui.calendar.CalendarScreen
import com.shmallo.fooddiary.ui.gallery.GalleryScreen
import com.shmallo.fooddiary.ui.meal.MealEditScreen
import com.shmallo.fooddiary.ui.progress.ProgressScreen
import com.shmallo.fooddiary.ui.settings.SettingsScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("calendar", "Calendar", Icons.Default.CalendarMonth),
    Tab("gallery", "Gallery", Icons.Default.PhotoLibrary),
    Tab("progress", "Progress", Icons.Default.EmojiEvents),
    Tab("settings", "Settings", Icons.Default.Settings),
)

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun openMeal(id: Long, epochDay: Long = 0) = nav.navigate("meal/$id?day=$epochDay")

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = {
                                nav.navigate(t.route) {
                                    popUpTo("calendar") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = "calendar",
            modifier = Modifier.padding(inner).consumeWindowInsets(inner),
        ) {
            composable("calendar") {
                CalendarScreen(onOpenMeal = { openMeal(it) }, onNewMeal = { day -> openMeal(0, day.toEpochDay()) })
            }
            composable("gallery") { GalleryScreen(onOpenMeal = { openMeal(it) }) }
            composable("progress") { ProgressScreen() }
            composable("settings") { SettingsScreen() }
            composable(
                "meal/{id}?day={day}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("day") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entry ->
                MealEditScreen(
                    mealId = entry.arguments?.getLong("id") ?: 0L,
                    epochDay = entry.arguments?.getLong("day") ?: 0L,
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }
}
