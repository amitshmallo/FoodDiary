package com.shmallo.fooddiary.ui.calendar

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.notify.Jobs
import com.shmallo.fooddiary.notify.Notifier
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.monthTitle
import com.shmallo.fooddiary.util.shortDay
import com.shmallo.fooddiary.util.startMillis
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

private fun title(mode: CalMode, d: LocalDate): String {
    val today = LocalDate.now()
    return when (mode) {
        CalMode.DAY -> when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            today.plusDays(1) -> "Tomorrow"
            else -> d.format(dayTitle)
        }
        CalMode.WEEK -> d.startOfWeek().let { "${it.format(shortDay)} – ${it.plusDays(6).format(shortDay)}" }
        CalMode.MONTH -> d.format(monthTitle)
        CalMode.YEAR -> d.year.toString()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(onOpenMeal: (Long) -> Unit, onNewMeal: (LocalDate) -> Unit) {
    var modeIdx by rememberSaveable { mutableIntStateOf(0) }
    var dayEpoch by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val mode = CalMode.entries[modeIdx]
    val date = LocalDate.ofEpochDay(dayEpoch)
    val (start, endEx) = range(mode, date)

    val prefs by Graph.settings.flow.collectAsStateWithLifecycle()
    val meals by remember(start, endEx) {
        Graph.db.meals().between(start.startMillis(), endEx.startMillis())
    }.collectAsStateWithLifecycle(emptyList())
    val totals = remember(meals) { Stats.dayTotals(meals) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Food Diary") },
                actions = {
                    IconButton(onClick = { dayEpoch = LocalDate.now().toEpochDay() }) {
                        Icon(Icons.Default.Today, contentDescription = "Go to today")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onNewMeal(if (mode == CalMode.DAY) date else LocalDate.now()) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Add meal") },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                CalMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = i == modeIdx,
                        onClick = { modeIdx = i },
                        shape = SegmentedButtonDefaults.itemShape(i, CalMode.entries.size),
                    ) { Text(m.label) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { dayEpoch = step(mode, date, -1).toEpochDay() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                }
                TextButton(onClick = { dayEpoch = LocalDate.now().toEpochDay() }, modifier = Modifier.weight(1f)) {
                    Text(
                        title(mode, date), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    )
                }
                IconButton(onClick = { dayEpoch = step(mode, date, 1).toEpochDay() }) {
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
                    CalMode.DAY -> DayView(date, meals, totals[date], prefs, onOpenMeal, markEaten)
                    CalMode.WEEK -> WeekView(start, meals, totals, prefs) { goTo(CalMode.DAY, it) }
                    CalMode.MONTH -> MonthView(start, totals, prefs) { goTo(CalMode.DAY, it) }
                    CalMode.YEAR -> YearView(start, totals, prefs) { goTo(CalMode.MONTH, it) }
                }
            }
        }
    }
}
