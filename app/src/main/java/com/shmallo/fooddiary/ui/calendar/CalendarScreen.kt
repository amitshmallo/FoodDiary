package com.shmallo.fooddiary.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.notify.Jobs
import com.shmallo.fooddiary.notify.Notifier
import com.shmallo.fooddiary.ui.GameHeader
import com.shmallo.fooddiary.ui.GradientButton
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.monthTitle
import com.shmallo.fooddiary.util.shortDay
import com.shmallo.fooddiary.util.startOfWeek
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

enum class CalMode(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month"), YEAR("Year") }

private fun range(mode: CalMode, d: LocalDate): Pair<LocalDate, LocalDate> = when (mode) {
    CalMode.DAY -> d to d.plusDays(1)
    CalMode.WEEK -> d.startOfWeek().let { it to it.plusDays(7) }
    CalMode.MONTH -> d.withDayOfMonth(1).let { it to it.plusMonths(1) }
    CalMode.YEAR -> d.withDayOfYear(1).let { it to it.plusYears(1) }
}

private fun step(mode: CalMode, d: LocalDate, dir: Long): LocalDate = when (mode) {
    CalMode.DAY -> d.plusDays(dir)
    CalMode.WEEK -> d.plusWeeks(dir)
    CalMode.MONTH -> d.plusMonths(dir)
    CalMode.YEAR -> d.plusYears(dir)
}

private fun title(mode: CalMode, d: LocalDate): Pair<String, String?> {
    val today = LocalDate.now()
    return when (mode) {
        CalMode.DAY -> when (d) {
            today -> "Today" to d.format(dayTitle)
            today.minusDays(1) -> "Yesterday" to d.format(dayTitle)
            today.plusDays(1) -> "Tomorrow" to d.format(dayTitle)
            else -> d.format(dayTitle) to null
        }
        CalMode.WEEK -> d.startOfWeek().let { "${it.format(shortDay)} – ${it.plusDays(6).format(shortDay)}" to null }
        CalMode.MONTH -> d.format(monthTitle) to null
        CalMode.YEAR -> d.year.toString() to null
    }
}

@Composable
fun CalendarScreen(
    onOpenMeal: (Long) -> Unit,
    onNewMeal: (LocalDate) -> Unit,
    onOpenTraining: (Long) -> Unit,
    onNewTraining: (LocalDate) -> Unit,
    onSettings: () -> Unit,
) {
    var modeIdx by rememberSaveable { mutableIntStateOf(0) }
    var dayEpoch by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val mode = CalMode.entries[modeIdx]
    val date = LocalDate.ofEpochDay(dayEpoch)
    val (start, endEx) = range(mode, date)

    val game by Graph.game.collectAsStateWithLifecycle()
    val meals = remember(game.meals, start, endEx) {
        game.meals.filter { !it.date.isBefore(start) && it.date.isBefore(endEx) }
    }
    val trainings = remember(game.trainings, start, endEx) {
        game.trainings.filter { !it.date.isBefore(start) && it.date.isBefore(endEx) }
    }

    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val markEaten: (Meal) -> Unit = { m ->
        scope.launch {
            val needsAi = m.calories == null && Graph.settings.value.apiKey.isNotBlank() &&
                (m.photoPath != null || m.description.isNotBlank())
            Graph.db.meals().update(m.copy(planned = false, aiState = if (needsAi) AiState.PENDING else m.aiState))
            if (needsAi) Jobs.analyze(ctx, m.id)
            Notifier.checkMilestones(ctx)
        }
    }
    fun goTo(m: CalMode, d: LocalDate) {
        modeIdx = m.ordinal; dayEpoch = d.toEpochDay()
    }
    val addDate = if (mode == CalMode.DAY) date else LocalDate.now()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            val future = addDate.isAfter(LocalDate.now())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GradientButton(
                    if (future) "Plan meal" else "Meal",
                    onClick = { onNewMeal(addDate) },
                    leading = "🍽️",
                    modifier = Modifier.widthIn(min = 150.dp),
                )
                GradientButton(
                    "Training",
                    onClick = { onNewTraining(addDate) },
                    leading = "💪",
                    brush = Brand.ocean,
                    modifier = Modifier.widthIn(min = 150.dp),
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            GameHeader("Food Diary", onSettings)
            ModeTabs(modeIdx) { modeIdx = it }
            val (t1, t2) = title(mode, date)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { dayEpoch = step(mode, date, -1).toEpochDay() }, colors = arrowColors()) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                }
                Column(
                    Modifier.weight(1f).clip(CircleShape).clickable { dayEpoch = LocalDate.now().toEpochDay() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(t1, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    if (t2 != null) Text(t2, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalIconButton(onClick = { dayEpoch = step(mode, date, 1).toEpochDay() }, colors = arrowColors()) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                }
            }

            // swipe left/right to move between days/weeks/months/years
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(modeIdx, dayEpoch) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = {
                            if (abs(drag) > 120) dayEpoch = step(mode, date, if (drag < 0) 1 else -1).toEpochDay()
                        },
                        onHorizontalDrag = { _, amount -> drag += amount },
                    )
                },
            ) {
                when (mode) {
                    CalMode.DAY -> DayView(date, meals, trainings, game, onOpenMeal, onOpenTraining, markEaten)
                    CalMode.WEEK -> WeekView(start, meals, game) { goTo(CalMode.DAY, it) }
                    CalMode.MONTH -> MonthView(start, game) { goTo(CalMode.DAY, it) }
                    CalMode.YEAR -> YearView(start, game) { goTo(CalMode.MONTH, it) }
                }
            }
        }
    }
}

@Composable
private fun arrowColors() = IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

@Composable
private fun ModeTabs(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
    ) {
        CalMode.entries.forEachIndexed { i, m ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(CircleShape)
                    .then(if (sel) Modifier.background(Brand.hero) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    m.label, style = MaterialTheme.typography.labelLarge,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

