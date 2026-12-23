package com.shmallo.fooddiary.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.ui.calendar.CalendarScreen
import com.shmallo.fooddiary.ui.gallery.GalleryScreen
import com.shmallo.fooddiary.ui.meal.MealEditScreen
import com.shmallo.fooddiary.ui.progress.ProgressScreen
import com.shmallo.fooddiary.ui.settings.SettingsScreen
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.ui.weight.WeightScreen
import kotlinx.coroutines.delay
import kotlin.math.max

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("diary", "Diary", Icons.Default.CalendarMonth),
    Tab("gallery", "Gallery", Icons.Default.PhotoLibrary),
    Tab("weight", "Weight", Icons.Default.MonitorWeight),
    Tab("trophies", "Trophies", Icons.Default.EmojiEvents),
)

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val game by Graph.game.collectAsStateWithLifecycle()

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // ---- "+N XP" popup whenever XP goes up
    var lastXp by remember { mutableStateOf<Int?>(null) }
    var gain by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    LaunchedEffect(game.xp, game.loaded) {
        if (!game.loaded) return@LaunchedEffect
        val prev = lastXp
        lastXp = game.xp
        if (prev != null && game.xp > prev) gain = (game.xp - prev) to System.nanoTime()
    }
    LaunchedEffect(gain) {
        if (gain != null) { delay(2200); gain = null }
    }

    // ---- level-ups and new badges → confetti
    var celebration by remember { mutableStateOf<Celebration?>(null) }
    LaunchedEffect(game) {
        if (!game.loaded || celebration != null) return@LaunchedEffect
        val p = Graph.settings.value
        val newBadges = game.badges.filter { it.unlocked && it.id !in p.seenBadges }
        val levelUp = game.level.number > p.seenLevel
        if (newBadges.isNotEmpty() || levelUp) {
            delay(400) // let the screen settle first
            celebration = Celebration(if (levelUp) game.level else null, newBadges)
        }
    }

    fun openMeal(id: Long, epochDay: Long = 0, camera: Boolean = false) = nav.navigate("meal/$id?day=$epochDay&camera=$camera")
    fun goTab(r: String) = nav.navigate(r) {
        popUpTo("diary") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    val openSettings = { nav.navigate("settings") }
    val openTrophies = { goTab("trophies") }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (tabs.any { it.route == route }) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = { goTab(t.route) },
                                icon = { Icon(t.icon, contentDescription = null) },
                                label = { Text(t.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                }
            },
        ) { inner ->
            NavHost(
                navController = nav,
                startDestination = "diary",
                modifier = Modifier.padding(inner).consumeWindowInsets(inner),
            ) {
                composable("diary") {
                    CalendarScreen(
                        onOpenMeal = { openMeal(it) },
                        onNewMeal = { day, camera -> openMeal(0, day.toEpochDay(), camera) },
                        onTrophies = openTrophies, onSettings = openSettings,
                    )
                }
                composable("gallery") { GalleryScreen(onOpenMeal = { openMeal(it) }, onTrophies = openTrophies, onSettings = openSettings) }
                composable("weight") { WeightScreen(onTrophies = openTrophies, onSettings = openSettings) }
                composable("trophies") { ProgressScreen(onTrophies = openTrophies, onSettings = openSettings) }
                composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
                composable(
                    "meal/{id}?day={day}&camera={camera}",
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType },
                        navArgument("day") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("camera") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    MealEditScreen(
                        mealId = entry.arguments?.getLong("id") ?: 0L,
                        epochDay = entry.arguments?.getLong("day") ?: 0L,
                        autoCamera = entry.arguments?.getBoolean("camera") ?: false,
                        onDone = { nav.popBackStack() },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = gain != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
            enter = slideInVertically(spring(Spring.DampingRatioMediumBouncy)) { -it } + scaleIn(spring(Spring.DampingRatioMediumBouncy)),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            val amount = gain?.first ?: 0
            Pill("✨ +$amount XP", Brand.xp, textColor = Color(0xFF4A2A00), style = MaterialTheme.typography.titleMedium)
        }
    }

    celebration?.let { c ->
        CelebrationDialog(c) {
            val g = Graph.game.value
            Graph.settings.update { p ->
                p.copy(
                    seenLevel = max(p.seenLevel, g.level.number),
                    seenBadges = p.seenBadges + g.badges.filter { it.unlocked }.map { it.id },
                )
            }
            celebration = null
        }
    }
}
