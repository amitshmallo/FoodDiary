package com.shmallo.fooddiary.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.stats.DayTotal
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.ui.MacroLine
import com.shmallo.fooddiary.ui.MealThumb
import com.shmallo.fooddiary.ui.PeriodSummaryCard
import com.shmallo.fooddiary.ui.StatusLegend
import com.shmallo.fooddiary.ui.StatusPill
import com.shmallo.fooddiary.ui.theme.statusColor
import com.shmallo.fooddiary.util.firstDayOfWeek
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.timeFmt
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

private val listPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)

// ---------------------------------------------------------------- Day

@Composable
fun DayView(
    date: LocalDate,
    meals: List<Meal>,
    total: DayTotal?,
    prefs: Prefs,
    onOpen: (Long) -> Unit,
    onMarkEaten: (Meal) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { DaySummaryCard(date, total, prefs) }
        if (meals.isEmpty()) {
            item {
                Text(
                    if (date.isAfter(LocalDate.now())) "Nothing planned yet. Tap + to plan a meal."
                    else "No meals yet. Tap + to log what you ate.",
                    Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(meals, key = { it.id }) { m -> MealCard(m, { onOpen(m.id) }, { onMarkEaten(m) }) }
    }
}

@Composable
private fun DaySummaryCard(date: LocalDate, t: DayTotal?, p: Prefs) {
    val kcal = t?.kcal ?: 0.0
    val status = Stats.status(t, p)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(kcal.kcal(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(" / ${p.target.kcal()} kcal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 3.dp))
                Spacer(Modifier.weight(1f))
                StatusPill(status, inProgress = date == LocalDate.now())
            }
            LinearProgressIndicator(
                progress = { (kcal / p.target).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = statusColor(status) ?: MaterialTheme.colorScheme.primary,
                drawStopIndicator = {},
            )
            val left = p.target - kcal
            Text(
                if (left >= 0) "${left.kcal()} kcal left to hit your goal" else "${abs(left).kcal()} kcal over your goal target",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (t != null) {
                MacroLine(t.protein, t.carbs, t.fat)
                if (t.unknown > 0) {
                    Text(
                        "${t.unknown} meal(s) still need calories, so this day isn't counted yet.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    )
                }
                if (t.planned > 0) {
                    Text("${t.planned} planned meal(s), not counted until eaten.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (date == LocalDate.now()) {
                Text(
                    "Maintenance ${p.tdee.kcal()} · goal −${p.goalDeficit} kcal/day",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MealCard(m: Meal, onClick: () -> Unit, onMarkEaten: () -> Unit) {
    val content: @Composable () -> Unit = {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            MealThumb(m, 76.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.dateTime.format(timeFmt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (m.planned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.EventNote, null, Modifier.size(14.dp))
                        Text(" Planned", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(m.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                when {
                    m.calories != null -> {
                        Text("${m.calories.kcal()} kcal" + (m.weightGrams?.let { " · ${it.toInt()}g" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        MacroLine(m.protein, m.carbs, m.fat)
                    }
                    m.aiState == AiState.PENDING -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text("  AI is estimating…", style = MaterialTheme.typography.bodySmall)
                    }
                    m.aiState == AiState.ERROR -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ErrorOutline, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                        Text(" AI failed, tap to retry or enter manually", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    else -> Text("No calories yet, tap to add", style = MaterialTheme.typography.bodySmall)
                }
                if (m.planned) TextButton(onClick = onMarkEaten, contentPadding = PaddingValues(0.dp)) { Text("Mark as eaten") }
            }
        }
    }
    if (m.planned) {
        OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
    } else {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
    }
}

// ---------------------------------------------------------------- Week

@Composable
fun WeekView(start: LocalDate, meals: List<Meal>, totals: Map<LocalDate, DayTotal>, prefs: Prefs, onDay: (LocalDate) -> Unit) {
    val byDay = meals.groupBy { it.date }
    val today = LocalDate.now()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items((0L until 7L).map { start.plusDays(it) }) { d ->
            val t = totals[d]
            val status = Stats.status(t, prefs)
            Card(
                onClick = { onDay(d) },
                modifier = Modifier.fillMaxWidth(),
                border = if (d == today) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()), style = MaterialTheme.typography.titleSmall)
                            Text("${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (t != null && t.meals > 0) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${t.kcal.kcal()} kcal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(status, inProgress = d == today)
                            }
                        } else if (t != null && t.planned > 0) {
                            Text("${t.planned} planned", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    val list = byDay[d].orEmpty()
                    if (list.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            list.take(5).forEach { MealThumb(it, 48.dp) }
                            if (list.size > 5) {
                                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Text("+${list.size - 5}") }
                            }
                        }
                    }
                }
            }
        }
        item { PeriodSummaryCard("This week", totals, prefs, start, start.plusDays(7)) }
    }
}

// ---------------------------------------------------------------- Month

@Composable
fun MonthView(first: LocalDate, totals: Map<LocalDate, DayTotal>, prefs: Prefs, onDay: (LocalDate) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WeekdayHeader(small = false)
        MonthGrid(first) { d ->
            if (d == null) {
                Spacer(Modifier.aspectRatio(0.78f))
            } else {
                DayCell(d, totals[d], prefs) { onDay(d) }
            }
        }
        StatusLegend()
        PeriodSummaryCard("This month", totals, prefs, first, first.plusMonths(1))
    }
}

@Composable
private fun WeekdayHeader(small: Boolean) {
    Row(Modifier.fillMaxWidth()) {
        (0L until 7L).forEach { i ->
            val dow = firstDayOfWeek().plus(i)
            Text(
                dow.getDisplayName(if (small) TextStyle.NARROW else TextStyle.SHORT, Locale.getDefault()),
                Modifier.weight(1f), textAlign = TextAlign.Center,
                style = if (small) MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp) else MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Lays out a month as weeks of 7 cells; null = padding cell outside the month. */
@Composable
private fun MonthGrid(first: LocalDate, gap: androidx.compose.ui.unit.Dp = 4.dp, cell: @Composable (LocalDate?) -> Unit) {
    val offset = ((first.dayOfWeek.value - firstDayOfWeek().value) + 7) % 7
    val days = first.lengthOfMonth()
    val rows = (offset + days + 6) / 7
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c - offset
                    Box(Modifier.weight(1f)) { cell(if (idx in 0 until days) first.plusDays(idx.toLong()) else null) }
                }
            }
        }
    }
}

@Composable
private fun DayCell(d: LocalDate, t: DayTotal?, p: Prefs, onClick: () -> Unit) {
    val status = Stats.status(t, p)
    val color = statusColor(status)
    val isToday = d == LocalDate.now()
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clip(shape)
            .background(color?.copy(alpha = 0.22f) ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .then(if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = if (isToday) FontWeight.Bold else null)
        Spacer(Modifier.weight(1f))
        if (t != null && t.meals > 0) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color ?: MaterialTheme.colorScheme.outline))
            Text(t.kcal.kcal(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), maxLines = 1)
        } else if (t != null && t.planned > 0) {
            Icon(Icons.Default.EventNote, contentDescription = "planned", Modifier.size(14.dp))
        }
    }
}

// ---------------------------------------------------------------- Year

@Composable
fun YearView(first: LocalDate, totals: Map<LocalDate, DayTotal>, prefs: Prefs, onMonth: (LocalDate) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (row in 0 until 4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0 until 3) {
                    val month = first.plusMonths((row * 3 + col).toLong())
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { onMonth(month) }.padding(4.dp),
                    ) {
                        Text(
                            month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (month.month == LocalDate.now().month && month.year == LocalDate.now().year)
                                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        WeekdayHeader(small = true)
                        MonthGrid(month, gap = 2.dp) { d ->
                            val c = d?.let { statusColor(Stats.status(totals[it], prefs)) }
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(
                                    when {
                                        d == null -> androidx.compose.ui.graphics.Color.Transparent
                                        c != null -> c
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
        StatusLegend()
        PeriodSummaryCard("This year", totals, prefs, first, first.plusYears(1))
    }
}
