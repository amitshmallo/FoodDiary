package com.shmallo.fooddiary.ui.weight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.WeightEntry
import com.shmallo.fooddiary.notify.Notifier
import com.shmallo.fooddiary.stats.GameState
import com.shmallo.fooddiary.stats.KCAL_PER_KG
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.stats.WeightStats
import com.shmallo.fooddiary.stats.Xp
import com.shmallo.fooddiary.ui.ActivityRings
import com.shmallo.fooddiary.ui.GameCard
import com.shmallo.fooddiary.ui.GameHeader
import com.shmallo.fooddiary.ui.GradientButton
import com.shmallo.fooddiary.ui.Pill
import com.shmallo.fooddiary.ui.RingSpec
import com.shmallo.fooddiary.ui.SectionTitle
import com.shmallo.fooddiary.ui.subtle
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.ui.theme.Nunito
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.kg1
import com.shmallo.fooddiary.util.kgDelta
import com.shmallo.fooddiary.util.shortDay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun String.kgOrNull(): Double? = replace(',', '.').trim().toDoubleOrNull()?.takeIf { it in 20.0..400.0 }

@Composable
fun WeightScreen(onTrophies: () -> Unit, onSettings: () -> Unit) {
    val game by Graph.game.collectAsStateWithLifecycle()
    val w = game.weight
    val today = LocalDate.now()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var dialog by remember { mutableStateOf<WeightEntry?>(null) }
    var dialogIsEdit by remember { mutableStateOf(false) }
    var goalDialog by remember { mutableStateOf(false) }

    fun openNew() {
        val todays = w.entries.firstOrNull { it.epochDay == today.toEpochDay() }
        dialogIsEdit = todays != null
        dialog = todays ?: WeightEntry(today.toEpochDay(), w.latest?.kg ?: 65.0)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            GameHeader("Weight", onTrophies, onSettings)
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { WeightHero(w, onGoal = { goalDialog = true }) }
                item {
                    val weighedToday = w.latest?.epochDay == today.toEpochDay()
                    GradientButton(
                        if (weighedToday) "Update today's weigh-in" else "Log today's weight (+${Xp.WEIGH_IN} XP)",
                        onClick = { openNew() }, leading = "⚖️", modifier = Modifier.fillMaxWidth(),
                        brush = if (weighedToday) Brand.ocean else Brand.hero,
                    )
                }
                if (w.entries.isNotEmpty()) item { JourneyChart(game) }
                if (w.entries.size >= 2 && game.summary.daysCounted > 0) item { InsightCard(game) }
                if (w.entries.isNotEmpty()) {
                    item { SectionTitle("History") { Text("${w.entries.size}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) } }
                    val desc = w.entries.reversed()
                    items(desc, key = { it.epochDay }) { e ->
                        val prev = w.entries.lastOrNull { it.epochDay < e.epochDay }
                        HistoryRow(e, prev) { dialogIsEdit = true; dialog = e }
                    }
                }
                item {
                    Text(
                        "Tip: weigh yourself once a week, same day, right after waking up. Daily weight swings 0.5–1.5 kg with water and salt, so the trend is what matters.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    dialog?.let { e ->
        WeighInDialog(
            initial = e, isEdit = dialogIsEdit,
            onDismiss = { dialog = null },
            onDelete = {
                scope.launch { Graph.db.weights().delete(e.epochDay) }
                dialog = null
            },
            onSave = { saved ->
                scope.launch {
                    if (dialogIsEdit && saved.epochDay != e.epochDay) Graph.db.weights().delete(e.epochDay)
                    Graph.db.weights().upsert(saved)
                    Notifier.checkWeight(ctx.applicationContext)
                }
                dialog = null
            },
        )
    }
    if (goalDialog) {
        GoalDialog(
            current = w.goal, latest = w.latest?.kg,
            onDismiss = { goalDialog = false },
            onSave = { g ->
                Graph.settings.update { it.copy(goalWeightKg = g ?: 0.0, goalReachedNotified = false) }
                goalDialog = false
            },
        )
    }
}

// ------------------------------------------------------------------ hero

@Composable
private fun WeightHero(w: WeightStats, onGoal: () -> Unit) {
    GameCard(Modifier.fillMaxWidth(), brush = Brand.ocean, padding = 18.dp) {
        val latest = w.latest
        if (latest == null) {
            Text("⚖️", fontSize = 44.sp)
            Text("Start your journey", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Log your first weigh-in to unlock your progress chart, scale milestones and +${Xp.WEIGH_IN} XP.",
                style = MaterialTheme.typography.bodyMedium, color = subtle(),
            )
            Spacer(Modifier.height(10.dp))
            Pill(if (w.goal == null) "🎯 Set a goal weight" else "🎯 Goal: ${w.goal.kg1()} kg", SolidColor(Color.White.copy(alpha = 0.22f)), Modifier.clickable(onClick = onGoal))
            return@GameCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CURRENT", style = MaterialTheme.typography.labelMedium, color = subtle())
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(latest.kg.kg1(), style = MaterialTheme.typography.displayMedium)
                    Text(" kg", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
                }
                Text(latest.date.format(dayTitle), style = MaterialTheme.typography.labelMedium, color = subtle())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    w.change?.let { if (w.entries.size > 1) Pill("${it.kgDelta()} kg total", SolidColor(Color.White.copy(alpha = 0.22f))) }
                    w.weekChange?.let { Pill("${it.kgDelta()} this week", SolidColor(Color.White.copy(alpha = 0.22f))) }
                }
            }
            Box(Modifier.size(112.dp).clip(CircleShape).clickable(onClick = onGoal), contentAlignment = Alignment.Center) {
                if (w.goal != null && w.progress != null) {
                    ActivityRings(listOf(RingSpec(w.progress, Brand.Mint, Brand.Aqua)), Modifier.fillMaxSize(), stroke = 12.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(w.progress * 100).roundToInt()}%", style = MaterialTheme.typography.headlineSmall)
                        Text("to goal", style = MaterialTheme.typography.labelSmall, color = subtle())
                    }
                } else {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🎯", fontSize = 30.sp)
                            Text("Set goal", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        if (w.goal != null) {
            Spacer(Modifier.height(12.dp))
            val toGo = latest.kg - w.goal
            Text(
                when {
                    (w.progress ?: 0f) >= 1f -> "🎉 Goal of ${w.goal.kg1()} kg reached! Tap the ring to set a new one."
                    else -> "🎯 Goal ${w.goal.kg1()} kg · ${abs(toGo).kg1()} kg to go"
                },
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)).padding(10.dp),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

// ------------------------------------------------------------------ chart

private enum class Span(val label: String, val days: Long?) { M1("1M", 31), M3("3M", 92), Y1("1Y", 366), ALL("All", null) }

/** Expected weight if every logged calorie deficit turned into fat loss (7,700 kcal per kg). */
private fun predicted(game: GameState): List<Pair<LocalDate, Double>> {
    val start = game.weight.start ?: return emptyList()
    val today = LocalDate.now()
    val out = mutableListOf(start.date to start.kg)
    var cum = 0.0
    var d = start.date
    while (d.isBefore(today)) {
        val t = game.totals[d]
        if (t != null && t.complete) cum += Stats.deficit(t, game.prefs)
        d = d.plusDays(1)
        out += d to (start.kg - cum / KCAL_PER_KG)
    }
    return out
}

@Composable
private fun JourneyChart(game: GameState) {
    val w = game.weight
    val today = LocalDate.now()
    var spanIdx by remember { mutableIntStateOf(Span.M3.ordinal) }
    val span = Span.entries[spanIdx]
    val first = w.entries.first().date
    val from = span.days?.let { maxOf(first, today.minusDays(it)) } ?: first
    val xStart = minOf(from, today.minusDays(6)).toEpochDay()
    val xEnd = today.toEpochDay()
    val points = w.entries.filter { it.epochDay >= xStart }
    val pred = remember(game) { predicted(game) }.filter { it.first.toEpochDay() >= xStart }
    var selected by remember(spanIdx, points.size) { mutableStateOf<Int?>(null) }

    val violet = MaterialTheme.colorScheme.primary
    val coral = Brand.Coral
    val mint = Brand.Mint
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = Nunito, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = labelColor)

    GameCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your journey", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Span.entries.forEachIndexed { i, s -> FilterChip(i == spanIdx, { spanIdx = i }, label = { Text(s.label) }) }
        }
        val sel = selected?.let { points.getOrNull(it) }
        Text(
            if (sel != null) {
                val prev = w.entries.lastOrNull { it.epochDay < sel.epochDay }
                "${sel.date.format(dayTitle)}: ${sel.kg.kg1()} kg" + (prev?.let { "  (${(sel.kg - it.kg).kgDelta()})" } ?: "")
            } else "Tap a point for details",
            style = MaterialTheme.typography.bodySmall, color = subtle(),
        )
        Spacer(Modifier.height(4.dp))

        val values = points.map { it.kg } + pred.map { it.second } + listOfNotNull(w.goal)
        val lo = (values.minOrNull() ?: 60.0) - 0.6
        val hi = (values.maxOrNull() ?: 70.0) + 0.6
        Canvas(
            Modifier.fillMaxWidth().height(210.dp).pointerInput(points, xStart) {
                detectTapGestures { pos ->
                    val left = 34.dp.toPx()
                    val wPx = size.width - left - 8.dp.toPx()
                    if (points.isEmpty()) return@detectTapGestures
                    val nearest = points.indices.minBy { i ->
                        val x = left + wPx * (points[i].epochDay - xStart).toFloat() / max(1L, xEnd - xStart)
                        abs(x - pos.x)
                    }
                    selected = nearest
                }
            },
        ) {
            val left = 34.dp.toPx()
            val top = 8.dp.toPx()
            val bottom = size.height - 20.dp.toPx()
            val wPx = size.width - left - 8.dp.toPx()
            fun x(day: Long) = left + wPx * (day - xStart).toFloat() / max(1L, xEnd - xStart)
            fun y(kg: Double) = (bottom - (bottom - top) * ((kg - lo) / (hi - lo))).toFloat()

            // recessive grid + y labels
            for (i in 0..3) {
                val v = lo + (hi - lo) * i / 3
                val yy = y(v)
                drawLine(grid, Offset(left, yy), Offset(size.width, yy), strokeWidth = 1.dp.toPx())
                drawText(measurer, v.kg1(), Offset(0f, yy - 7.sp.toPx()), labelStyle)
            }
            // x labels
            drawText(measurer, LocalDate.ofEpochDay(xStart).format(shortDay), Offset(left, bottom + 4.dp.toPx()), labelStyle)
            val endLabel = measurer.measure("Today", labelStyle)
            drawText(endLabel, topLeft = Offset(size.width - endLabel.size.width, bottom + 4.dp.toPx()))

            // goal line
            w.goal?.let { g ->
                val gy = y(g)
                drawLine(mint, Offset(left, gy), Offset(size.width, gy), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                drawText(measurer, "Goal ${g.kg1()}", Offset(left + 4.dp.toPx(), gy - 15.sp.toPx()), labelStyle.copy(color = mint))
            }
            // calorie prediction
            if (pred.size > 1) {
                val path = Path()
                pred.forEachIndexed { i, (d, kg) ->
                    val px = x(d.toEpochDay()); val py = y(kg)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, coral, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)), cap = StrokeCap.Round))
            }
            // scale weight
            if (points.size > 1) {
                val path = Path()
                points.forEachIndexed { i, e ->
                    val px = x(e.epochDay); val py = y(e.kg)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, violet, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            }
            points.forEachIndexed { i, e ->
                val c = Offset(x(e.epochDay), y(e.kg))
                val isSel = i == selected
                if (isSel) drawLine(grid, Offset(c.x, top), Offset(c.x, bottom), strokeWidth = 1.dp.toPx())
                drawCircle(surface, radius = (if (isSel) 7f else 5.5f).dp.toPx(), center = c)
                drawCircle(violet, radius = (if (isSel) 5.5f else 4f).dp.toPx(), center = c)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(violet, "Scale", dashed = false)
            if (pred.size > 1) Legend(coral, "Calories predict", dashed = true)
            if (w.goal != null) Legend(mint, "Goal", dashed = true)
        }
    }
}

@Composable
private fun Legend(color: Color, label: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(18.dp).height(8.dp)) {
            drawLine(
                color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2.5.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null, cap = StrokeCap.Round,
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun InsightCard(game: GameState) {
    val w = game.weight
    val start = w.start ?: return
    val latest = w.latest ?: return
    val pred = predicted(game).lastOrNull()?.second ?: return
    val calLoss = start.kg - pred
    val scaleLoss = start.kg - latest.kg
    GameCard(Modifier.fillMaxWidth()) {
        Text("📊 Scale vs. calories", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Text("Calories say", style = MaterialTheme.typography.labelMedium, color = subtle())
                Text("${(-calLoss).kgDelta()} kg", style = MaterialTheme.typography.titleLarge, color = Brand.Coral)
            }
            Column(Modifier.weight(1f)) {
                Text("Scale says", style = MaterialTheme.typography.labelMedium, color = subtle())
                Text("${(-scaleLoss).kgDelta()} kg", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                abs(calLoss - scaleLoss) < 0.7 -> "They agree. Your logging is accurate, nice work! 🎯"
                scaleLoss > calLoss -> "The scale is ahead of your calories, likely water. Enjoy it, but expect some bounce back."
                else -> "The scale is behind your calories. That's normal (water, salt, cycle). Keep going, it catches up."
            },
            style = MaterialTheme.typography.bodySmall, color = subtle(),
        )
    }
}

@Composable
private fun HistoryRow(e: WeightEntry, prev: WeightEntry?, onClick: () -> Unit) {
    GameCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(e.date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall)
                Text(e.date.format(java.time.format.DateTimeFormatter.ofPattern("MMM yy")).uppercase(), style = MaterialTheme.typography.labelSmall, color = subtle())
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${e.kg.kg1()} kg", style = MaterialTheme.typography.titleLarge)
                e.note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = subtle(), maxLines = 1) }
            }
            if (prev != null) {
                val d = e.kg - prev.kg
                val (bg, fg) = when {
                    d < -0.05 -> Brand.Mint.copy(alpha = 0.16f) to Brand.Mint
                    d > 0.05 -> Brand.Rose.copy(alpha = 0.14f) to Brand.Rose
                    else -> MaterialTheme.colorScheme.surfaceVariant to LocalContentColor.current
                }
                Text(
                    d.kgDelta(),
                    Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
                    color = fg, style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ dialogs

/** Big number with -1 / -0.1 / +0.1 / +1 tap buttons (and still typeable). */
@Composable
private fun KgStepper(text: String, onText: (String) -> Unit) {
    fun bump(by: Double) {
        val v = text.kgOrNull() ?: 65.0
        onText(((v + by) * 10).roundToInt().div(10.0).kg1())
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text, onValueChange = { onText(it.take(6)) },
            textStyle = MaterialTheme.typography.displaySmall.copy(textAlign = TextAlign.Center),
            suffix = { Text("kg", style = MaterialTheme.typography.titleLarge) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(220.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-1.0 to "−1", -0.1 to "−0.1", 0.1 to "+0.1", 1.0 to "+1").forEach { (by, label) ->
                OutlinedButton(onClick = { bump(by) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text(label) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeighInDialog(initial: WeightEntry, isEdit: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (WeightEntry) -> Unit) {
    var text by remember { mutableStateOf(initial.kg.kg1()) }
    var note by remember { mutableStateOf(initial.note ?: "") }
    var day by remember { mutableStateOf(initial.date) }
    var pickDate by remember { mutableStateOf(false) }
    val kg = text.kgOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit weigh-in" else "⚖️ Weigh-in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                KgStepper(text) { text = it }
                AssistChip(onClick = { pickDate = true }, label = { Text(day.format(dayTitle)) })
                OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (kg == null) Text("Enter a weight between 20 and 400 kg", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = { kg?.let { onSave(WeightEntry(day.toEpochDay(), it, note.trim().ifBlank { null })) } }, enabled = kg != null) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (isEdit) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        day = min(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay(), LocalDate.now().toEpochDay())
                            .let { LocalDate.ofEpochDay(it) }
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun GoalDialog(current: Double?, latest: Double?, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var text by remember { mutableStateOf((current ?: latest?.minus(3.0) ?: 60.0).kg1()) }
    val kg = text.kgOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎯 Goal weight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                KgStepper(text) { text = it }
                if (latest != null && kg != null) {
                    val diff = latest - kg
                    val weeks = if (diff > 0) (diff * KCAL_PER_KG / (Graph.settings.value.goalDeficit * 7.0)).roundToInt() else null
                    Text(
                        if (weeks != null) "${diff.kg1()} kg to go. At your ${Graph.settings.value.goalDeficit} kcal/day goal that's about $weeks weeks. Slow and steady wins. 🐢"
                        else "Goal is at or above your current weight.",
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(kg) }, enabled = kg != null) { Text("Save goal") } },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
