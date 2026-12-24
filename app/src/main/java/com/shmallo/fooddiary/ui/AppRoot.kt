package com.shmallo.fooddiary.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import com.shmallo.fooddiary.ui.training.TrainingEditScreen
import com.shmallo.fooddiary.ui.training.TrainingScreen
import com.shmallo.fooddiary.ui.weight.WeightScreen
import kotlinx.coroutines.delay

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private const val HOME = "calendar"

// Left to right. The middle one (Calendar) is drawn as the big raised button.
private val tabs = listOf(
    Tab("gallery", "Gallery", Icons.Default.PhotoLibrary),
    Tab("training", "Training", Icons.Default.FitnessCenter),
    Tab(HOME, "Calendar", Icons.Default.CalendarMonth),
    Tab("weight", "Weight", Icons.Default.MonitorWeight),
    Tab("progress", "Progress", Icons.Default.TrendingUp),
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

    // ---- new badges → confetti
    var celebration by remember { mutableStateOf<Celebration?>(null) }
    LaunchedEffect(game) {
        if (!game.loaded || celebration != null) return@LaunchedEffect
        val p = Graph.settings.value
        val newBadges = game.badges.filter { it.unlocked && it.id !in p.seenBadges }
        if (newBadges.isNotEmpty()) {
            delay(400) // let the screen settle first
            celebration = Celebration(newBadges)
        }
    }

    fun openMeal(id: Long, epochDay: Long = 0, camera: Boolean = false) = nav.navigate("meal/$id?day=$epochDay&camera=$camera")
    fun openTraining(id: Long, epochDay: Long = 0) = nav.navigate("training/$id?day=$epochDay")
    fun goTab(r: String) = nav.navigate(r) {
        popUpTo(HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    val openSettings = { nav.navigate("settings") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == route }) BottomBar(route) { goTab(it) }
        },
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = HOME,
            modifier = Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner),
        ) {
            composable("gallery") {
                GalleryScreen(
                    onOpenMeal = { openMeal(it) },
                    onNewMeal = { camera -> openMeal(0, 0, camera) },
                    onSettings = openSettings,
                )
            }
            composable("training") {
                TrainingScreen(onOpen = { openTraining(it) }, onNew = { openTraining(0) }, onSettings = openSettings)
            }
            composable(HOME) {
                CalendarScreen(
                    onOpenMeal = { openMeal(it) },
                    onNewMeal = { day -> openMeal(0, day.toEpochDay()) },
                    onOpenTraining = { openTraining(it) },
                    onNewTraining = { day -> openTraining(0, day.toEpochDay()) },
                    onSettings = openSettings,
                )
            }
            composable("weight") { WeightScreen(onSettings = openSettings) }
            composable("progress") { ProgressScreen(onSettings = openSettings) }
            composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
            composable(
                "meal/{id}?day={day}&camera={camera}&copy={copy}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("day") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("camera") { type = NavType.BoolType; defaultValue = false },
                    navArgument("copy") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entry ->
                MealEditScreen(
                    mealId = entry.arguments?.getLong("id") ?: 0L,
                    epochDay = entry.arguments?.getLong("day") ?: 0L,
                    autoCamera = entry.arguments?.getBoolean("camera") ?: false,
                    copyFromId = entry.arguments?.getLong("copy") ?: 0L,
                    // the duplicate replaces the meal being viewed, so Save/Back returns to where she came from
                    onDuplicate = { id -> nav.popBackStack(); nav.navigate("meal/0?copy=$id") },
                    onDone = { nav.popBackStack() },
                )
            }
            composable(
                "training/{id}?day={day}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("day") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entry ->
                TrainingEditScreen(
                    trainingId = entry.arguments?.getLong("id") ?: 0L,
                    epochDay = entry.arguments?.getLong("day") ?: 0L,
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }

    celebration?.let { c ->
        CelebrationDialog(c) {
            val g = Graph.game.value
            Graph.settings.update { p -> p.copy(seenBadges = p.seenBadges + g.badges.filter { it.unlocked }.map { it.id }) }
            celebration = null
        }
    }
}

/** Five tabs; the Calendar (home) sits in the middle as a big raised gradient button. */
@Composable
private fun BottomBar(route: String?, onSelect: (String) -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 12.dp,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { t ->
                    if (t.route == HOME) {
                        // label under the raised button
                        Column(Modifier.weight(1.3f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(34.dp))
                            Text(
                                t.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold,
                                color = if (route == HOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        SideTab(t, route == t.route, Modifier.weight(1f)) { onSelect(t.route) }
                    }
                }
            }
        }
        val selected = route == HOME
        val pop by animateFloatAsState(if (selected) 1f else 0.92f, spring(Spring.DampingRatioMediumBouncy), label = "home")
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = 0.dp).size(70.dp).scale(pop)
                .shadow(14.dp, CircleShape, spotColor = Brand.Violet, ambientColor = Brand.Violet)
                .clip(CircleShape)
                .background(Brand.hero)
                .border(4.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                .clickable { onSelect(HOME) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.CalendarMonth, "Calendar", tint = Color.White, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
private fun SideTab(t: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) { Icon(t.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(2.dp))
        Text(
            t.label, style = MaterialTheme.typography.labelSmall, color = color,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, maxLines = 1,
        )
    }
}
