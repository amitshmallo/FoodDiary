package com.shmallo.fooddiary.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.Training
import com.shmallo.fooddiary.stats.KCAL_PER_KG
import com.shmallo.fooddiary.ui.CountUpText
import com.shmallo.fooddiary.ui.GameCard
import com.shmallo.fooddiary.ui.GameHeader
import com.shmallo.fooddiary.ui.GradientButton
import com.shmallo.fooddiary.ui.Pill
import com.shmallo.fooddiary.ui.SectionTitle
import com.shmallo.fooddiary.ui.subtle
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.util.Photos
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.monthTitle
import com.shmallo.fooddiary.util.startOfWeek
import com.shmallo.fooddiary.util.timeFmt
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TrainingScreen(onOpen: (Long) -> Unit, onNew: () -> Unit, onSettings: () -> Unit) {
    val game by Graph.game.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val all = game.trainings
    val done = remember(all) { all.filter { !it.date.isAfter(today) } }
    val weekStart = today.startOfWeek()
    val thisWeek = done.filter { !it.date.isBefore(weekStart) }
    val byMonth = remember(all) { all.sortedByDescending { it.timestamp }.groupBy { YearMonth.from(it.date) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { GradientButton("Add training", onClick = onNew, leading = "💪", brush = Brand.ocean) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            GameHeader("Training", onSettings)
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { WeekHero(thisWeek, weekStart, today) }
                if (done.isNotEmpty()) item { TotalsRow(done) }
                if (all.isEmpty()) {
                    item {
                        GameCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("🏃‍♀️", fontSize = 48.sp)
                                Text("No workouts yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Log a training with the calories from your watch. They add to that day's food budget.",
                                    style = MaterialTheme.typography.bodyMedium, color = subtle(), textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                byMonth.forEach { (month, list) ->
                    item(key = "m$month") {
                        SectionTitle(month.atDay(1).format(monthTitle)) {
                            Text(
                                "${list.size} · 🔥 ${list.sumOf { it.caloriesBurned ?: 0.0 }.kcal()}",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    items(list, key = { it.id }) { t -> TrainingCard(t) { onOpen(t.id) } }
                }
            }
        }
    }
}

/** This week at a glance: kcal burned and a dot for each day she trained. */
@Composable
private fun WeekHero(week: List<Training>, weekStart: LocalDate, today: LocalDate) {
    val burned = week.sumOf { it.caloriesBurned ?: 0.0 }
    val minutes = week.sumOf { it.durationMin ?: 0 }
    val days = week.map { it.date }.toSet()
    GameCard(Modifier.fillMaxWidth(), brush = Brand.ocean, padding = 18.dp) {
        Text("This week", style = MaterialTheme.typography.titleMedium, color = subtle())
        Row(verticalAlignment = Alignment.Bottom) {
            CountUpText(burned.toInt(), MaterialTheme.typography.displaySmall)
            Text(" kcal burned", style = MaterialTheme.typography.titleSmall, color = subtle(), modifier = Modifier.padding(bottom = 8.dp))
        }
        Text(
            buildString {
                append("${week.size} workout"); if (week.size != 1) append("s")
                if (minutes > 0) append(" · ${minutes / 60}h ${minutes % 60}m")
            },
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (0L until 7L).forEach { i ->
                val d = weekStart.plusDays(i)
                val trained = d in days
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(if (trained) SolidColor(Color.White) else SolidColor(Color.White.copy(alpha = if (d == today) 0.32f else 0.16f))),
                        contentAlignment = Alignment.Center,
                    ) { if (trained) Text("💪", fontSize = 16.sp) }
                    Spacer(Modifier.height(4.dp))
                    Text(d.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall, color = subtle())
                }
            }
        }
    }
}

@Composable
private fun TotalsRow(done: List<Training>) {
    val burned = done.sumOf { it.caloriesBurned ?: 0.0 }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("💪", done.size.toString(), "workouts", Modifier.weight(1f))
        StatTile("🔥", burned.kcal(), "kcal total", Modifier.weight(1f))
        StatTile("⚖️", "%.1f".format(burned / KCAL_PER_KG), "kg of fat", Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(emoji: String, value: String, label: String, modifier: Modifier) {
    GameCard(modifier, padding = 12.dp) {
        Text(emoji, fontSize = 20.sp)
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = subtle(), maxLines = 1)
    }
}

/** One workout row, used on the Training tab and on a calendar day. */
@Composable
fun TrainingCard(t: Training, showDate: Boolean = true, showTime: Boolean = true, onClick: () -> Unit) {
    val ctx = LocalContext.current
    GameCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrainingThumb(t, 72.dp) { name -> Photos.fileOrNull(ctx, name) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (showDate || showTime) {
                    Text(
                        if (showDate) "${t.date.format(dayTitle)} · ${t.dateTime.format(timeFmt)}" else t.dateTime.format(timeFmt),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1,
                    )
                }
                Text(t.type, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    t.caloriesBurned?.let { Pill("🔥 ${it.kcal()} kcal", Brand.fire, style = MaterialTheme.typography.labelSmall) }
                    t.durationMin?.let {
                        Pill(
                            "⏱️ $it min", SolidColor(MaterialTheme.colorScheme.secondaryContainer),
                            textColor = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                if (t.note.isNotBlank()) {
                    Text(t.note, style = MaterialTheme.typography.bodySmall, color = subtle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun TrainingThumb(t: Training, size: Dp, file: (String) -> java.io.File?) {
    val shape = RoundedCornerShape(18.dp)
    val photo = t.photoPath?.let(file)
    if (photo != null) {
        AsyncImage(
            model = photo, contentDescription = t.type, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(shape),
        )
    } else {
        Box(Modifier.size(size).clip(shape).background(Brand.ocean), contentAlignment = Alignment.Center) {
            Text(t.emoji, fontSize = (size.value * 0.45f).sp)
        }
    }
}
