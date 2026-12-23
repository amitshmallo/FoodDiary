package com.shmallo.fooddiary.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.stats.Badge
import com.shmallo.fooddiary.stats.Badges
import com.shmallo.fooddiary.stats.DayTotal
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.ui.PeriodSummaryCard
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.kg
import com.shmallo.fooddiary.util.shortDay
import com.shmallo.fooddiary.util.startOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen() {
    val prefs by Graph.settings.flow.collectAsStateWithLifecycle()
    val meals by remember { Graph.db.meals().allFlow() }.collectAsStateWithLifecycle(emptyList())
    val totals = remember(meals) { Stats.dayTotals(meals) }
    val today = LocalDate.now()
    val sum = Stats.summarize(totals, prefs, prefs.startDate, today)
    val streak = Stats.currentStreak(totals, prefs, today)
    val best = Stats.bestStreak(totals, prefs, today)
    val eaten = meals.filter { !it.planned }
    val badges = Badges.all(eaten.size, eaten.count { it.photoPath != null }, best, sum.kgLost, sum.daysOnGoal)

    Scaffold(topBar = { TopAppBar(title = { Text("Progress") }) }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { HeroCard(sum, prefs) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile("🔥", streak.toString(), "day streak", Modifier.weight(1f))
                    Tile("🏆", best.toString(), "best streak", Modifier.weight(1f))
                    Tile("🎯", sum.daysOnGoal.toString(), "days on goal", Modifier.weight(1f))
                }
            }
            item { DeficitChart(totals, prefs, today) }
            item { PeriodSummaryCard("This week", totals, prefs, today.startOfWeek(), today.startOfWeek().plusDays(7)) }
            item { PeriodSummaryCard("This month", totals, prefs, today.withDayOfMonth(1), today.withDayOfMonth(1).plusMonths(1)) }
            item { PeriodSummaryCard("This year", totals, prefs, today.withDayOfYear(1), today.withDayOfYear(1).plusYears(1)) }
            item { Text("Badges", style = MaterialTheme.typography.titleMedium) }
            badges.chunked(3).forEach { row ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { BadgeTile(it, Modifier.weight(1f)) }
                        repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            item {
                Text(
                    "Only finished days where every eaten meal has calories are counted. " +
                        "Deficit = maintenance (${prefs.tdee.kcal()}) − eaten. ${prefs.kcalPerKg.kcal()} kcal ≈ 1 kg of fat.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeroCard(sum: Stats.Summary, p: Prefs) {
    val half = p.kcalPerKg / 2.0
    val towardsNext = if (sum.totalDeficit > 0) (sum.totalDeficit % half) else 0.0
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Fat burned since ${p.startDate.format(shortDay)}", style = MaterialTheme.typography.titleSmall)
            Text(
                "${max(0.0, sum.kgLost).kg()} kg",
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
            )
            Text(
                if (sum.totalDeficit >= 0) "${sum.totalDeficit.kcal()} kcal total deficit over ${sum.daysCounted} days"
                else "${abs(sum.totalDeficit).kcal()} kcal surplus so far. Every day is a new chance!",
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { (towardsNext / half).toFloat() },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                drawStopIndicator = {},
            )
            Text("${(half - towardsNext).kcal()} kcal to your next ½ kg 🎉", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Tile(emoji: String, value: String, label: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun BadgeTile(b: Badge, modifier: Modifier) {
    Card(modifier.alpha(if (b.unlocked) 1f else 0.4f)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (b.unlocked) b.emoji else "🔒", style = MaterialTheme.typography.headlineSmall)
            Text(b.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            Text(b.detail, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Daily deficit for the last 14 finished days. Bars grow up from zero for a deficit,
 * down for a surplus; dashed line = goal. Tap a bar to read its value.
 */
@Composable
private fun DeficitChart(totals: Map<LocalDate, DayTotal>, p: Prefs, today: LocalDate) {
    val days = (14 downTo 1).map { today.minusDays(it.toLong()) }
    val values: List<Double?> = days.map { d -> totals[d]?.takeIf { it.complete }?.let { Stats.deficit(it, p) } }
    var selected by remember { mutableStateOf<Int?>(null) }
    val up = MaterialTheme.colorScheme.primary
    val down = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Daily deficit, last 14 days", style = MaterialTheme.typography.titleSmall)
            val sel = selected
            Text(
                if (sel == null) "Tap a bar for details · dashed line = goal (${p.goalDeficit})"
                else {
                    val v = values[sel]
                    "${days[sel].format(shortDay)}: " + when {
                        v == null -> "not counted (not fully logged)"
                        v >= 0 -> "${v.kcal()} kcal deficit"
                        else -> "${abs(v).kcal()} kcal surplus"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
            )
            val maxAbs = max(p.goalDeficit * 1.5, values.filterNotNull().maxOfOrNull { abs(it) } ?: 0.0).coerceAtLeast(1.0)
            Canvas(
                Modifier.fillMaxWidth().height(160.dp).pointerInput(values) {
                    detectTapGestures { pos ->
                        val slot = size.width / days.size
                        selected = (pos.x / slot).toInt().coerceIn(0, days.lastIndex)
                    }
                },
            ) {
                val slot = size.width / days.size
                val barW = (slot - 2.dp.toPx() * 2).coerceAtMost(18.dp.toPx())
                val zeroY = size.height / 2
                val scale = (size.height / 2 - 4.dp.toPx()) / maxAbs.toFloat()
                // zero baseline (recessive)
                drawLine(grid, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())
                // goal line
                val goalY = zeroY - p.goalDeficit * scale
                drawLine(
                    goalColor, Offset(0f, goalY), Offset(size.width, goalY), strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
                val r = CornerRadius(4.dp.toPx())
                values.forEachIndexed { i, v ->
                    val x = i * slot + (slot - barW) / 2
                    val alpha = if (selected == null || selected == i) 1f else 0.45f
                    if (v == null) {
                        drawCircle(grid, radius = 2.dp.toPx(), center = Offset(x + barW / 2, zeroY))
                    } else {
                        val h = (abs(v) * scale).toFloat().coerceAtLeast(2.dp.toPx())
                        val top = if (v >= 0) zeroY - h else zeroY
                        drawRoundRect(
                            color = if (v >= 0) up else down, topLeft = Offset(x, top), size = Size(barW, h),
                            cornerRadius = r, alpha = alpha,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Text(days.first().format(shortDay), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Text("Yesterday", style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("▲ deficit (up)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("▼ surplus (down)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
