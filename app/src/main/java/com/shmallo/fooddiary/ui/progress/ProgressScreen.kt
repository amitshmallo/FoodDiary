package com.shmallo.fooddiary.ui.progress

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.stats.GameState
import com.shmallo.fooddiary.stats.KCAL_PER_KG
import com.shmallo.fooddiary.stats.MIN_HEALTHY_KCAL
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.stats.Xp
import com.shmallo.fooddiary.ui.CountUpText
import com.shmallo.fooddiary.ui.GameCard
import com.shmallo.fooddiary.ui.GameHeader
import com.shmallo.fooddiary.ui.GradientBar
import com.shmallo.fooddiary.ui.LevelAvatar
import com.shmallo.fooddiary.ui.Medallion
import com.shmallo.fooddiary.ui.PeriodSummaryCard
import com.shmallo.fooddiary.ui.Pill
import com.shmallo.fooddiary.ui.SectionTitle
import com.shmallo.fooddiary.ui.subtle
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.kg
import com.shmallo.fooddiary.util.shortDay
import com.shmallo.fooddiary.util.startOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

@Composable
fun ProgressScreen(onTrophies: () -> Unit, onSettings: () -> Unit) {
    val game by Graph.game.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val unlocked = game.badges.count { it.unlocked }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            GameHeader("Trophies", onTrophies, onSettings)
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { LevelCard(game) }
                item { XpRulesCard() }
                item { FatCard(game) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tile("🔥", game.streak.toString(), "day streak", Modifier.weight(1f))
                        Tile("🏆", game.bestStreak.toString(), "best streak", Modifier.weight(1f))
                        Tile("⭐", game.summary.daysOnGoal.toString(), "goal days", Modifier.weight(1f))
                    }
                }
                item { DeficitChart(game, today) }
                item { PeriodSummaryCard("This week", game.totals, game.prefs, today.startOfWeek(), today.startOfWeek().plusDays(7)) }
                item { PeriodSummaryCard("This month", game.totals, game.prefs, today.withDayOfMonth(1), today.withDayOfMonth(1).plusMonths(1)) }
                item {
                    SectionTitle("Badges") {
                        Text("$unlocked / ${game.badges.size}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                // unlocked first, then the closest to unlocking
                val sorted = game.badges.sortedWith(compareByDescending<com.shmallo.fooddiary.stats.Badge> { it.unlocked }.thenByDescending { it.fraction })
                sorted.chunked(3).forEach { row ->
                    item {
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { Medallion(it, Modifier.weight(1f)) }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelCard(game: GameState) {
    val l = game.level
    GameCard(Modifier.fillMaxWidth(), brush = Brand.hero, padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LevelAvatar(l, 76.dp)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text("LEVEL ${l.number}", style = MaterialTheme.typography.labelLarge, color = subtle())
                Text(l.title, style = MaterialTheme.typography.headlineSmall)
                CountUpText(game.xp, MaterialTheme.typography.titleMedium, suffix = " XP total")
            }
        }
        Spacer(Modifier.height(14.dp))
        GradientBar(l.fraction, height = 14.dp, track = Color.White.copy(alpha = 0.2f))
        Spacer(Modifier.height(6.dp))
        Row {
            Text("${l.xpIntoLevel} / ${l.xpForLevel} XP", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("${l.xpForLevel - l.xpIntoLevel} XP to Level ${l.number + 1}", style = MaterialTheme.typography.labelLarge, color = subtle())
        }
        if (game.xpToday > 0) {
            Spacer(Modifier.height(10.dp))
            Pill("✨ +${game.xpToday} XP earned today", Brand.xp, textColor = Color(0xFF4A2A00))
        }
    }
}

@Composable
private fun XpRulesCard() {
    var open by remember { mutableStateOf(false) }
    GameCard(Modifier.fillMaxWidth().animateContentSize(), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("💡 How to earn XP", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(if (open) "▲" else "▼", color = subtle())
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            listOf(
                "🍽️ Log a meal" to "+${Xp.MEAL}",
                "📸 …with a photo" to "+${Xp.PHOTO}",
                "✅ Each daily quest" to "+${Xp.QUEST}",
                "📒 Fully log a day" to "+${Xp.COMPLETE_DAY}",
                "⭐ Healthy goal day" to "+${Xp.GOAL_DAY}",
                "🔥 Streak bonus per day" to "up to +${Xp.STREAK_STEP * 10}",
                "⚖️ Weigh-in" to "+${Xp.WEIGH_IN}",
            ).forEach { (what, xp) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(what, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(xp, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Days under ${MIN_HEALTHY_KCAL.kcal()} kcal never count as goal days. Eating too little isn't a win.",
                style = MaterialTheme.typography.bodySmall, color = subtle(),
            )
        }
    }
}

@Composable
private fun FatCard(game: GameState) {
    val sum = game.summary
    val half = KCAL_PER_KG / 2.0
    val towardsNext = if (sum.totalDeficit > 0) sum.totalDeficit % half else 0.0
    GameCard(Modifier.fillMaxWidth(), brush = Brand.fire, padding = 20.dp) {
        Text("FAT BURNED SINCE ${game.prefs.startDate.format(shortDay).uppercase()}", style = MaterialTheme.typography.labelLarge, color = subtle())
        Row(verticalAlignment = Alignment.Bottom) {
            Text(max(0.0, sum.kgLost).kg(), style = MaterialTheme.typography.displayMedium)
            Text(" kg 🔥", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
        }
        Text(
            if (sum.totalDeficit >= 0) "${sum.totalDeficit.kcal()} kcal deficit over ${sum.daysCounted} logged days"
            else "${abs(sum.totalDeficit).kcal()} kcal surplus so far. Every day is a new chance!",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(10.dp))
        GradientBar((towardsNext / half).toFloat(), height = 12.dp, brush = Brand.gold, track = Color.White.copy(alpha = 0.25f))
        Spacer(Modifier.height(4.dp))
        Text("${(half - towardsNext).kcal()} kcal to your next ½ kg 🎉", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Tile(emoji: String, value: String, label: String, modifier: Modifier) {
    GameCard(modifier, padding = 12.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 26.sp)
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = subtle())
        }
    }
}

/**
 * Daily deficit for the last 14 finished days. Bars grow up from zero for a deficit,
 * down for a surplus; dashed line = goal. Tap a bar to read its value.
 */
@Composable
private fun DeficitChart(game: GameState, today: LocalDate) {
    val p = game.prefs
    val days = (14 downTo 1).map { today.minusDays(it.toLong()) }
    val values: List<Double?> = days.map { d -> game.totals[d]?.takeIf { it.complete }?.let { Stats.deficit(it, p) } }
    var selected by remember { mutableStateOf<Int?>(null) }
    val up = MaterialTheme.colorScheme.primary
    val down = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant
    val goalColor = Brand.Mint

    GameCard(Modifier.fillMaxWidth()) {
        Text("Daily deficit · last 14 days", style = MaterialTheme.typography.titleMedium)
        val sel = selected
        Text(
            if (sel == null) "Tap a bar · dashed line = your ${p.goalDeficit} kcal goal"
            else {
                val v = values[sel]
                "${days[sel].format(shortDay)}: " + when {
                    v == null -> "not counted (not fully logged)"
                    v >= 0 -> "${v.kcal()} kcal deficit"
                    else -> "${abs(v).kcal()} kcal surplus"
                }
            },
            style = MaterialTheme.typography.bodySmall, color = subtle(),
        )
        Spacer(Modifier.height(8.dp))
        val maxAbs = max(p.goalDeficit * 1.5, values.filterNotNull().maxOfOrNull { abs(it) } ?: 0.0).coerceAtLeast(1.0)
        Canvas(
            Modifier.fillMaxWidth().height(150.dp).pointerInput(values) {
                detectTapGestures { pos ->
                    val slot = size.width / days.size
                    selected = (pos.x / slot).toInt().coerceIn(0, days.lastIndex)
                }
            },
        ) {
            val slot = size.width / days.size
            val barW = (slot - 2.dp.toPx() * 2).coerceAtMost(16.dp.toPx())
            val zeroY = size.height / 2
            val scale = (size.height / 2 - 4.dp.toPx()) / maxAbs.toFloat()
            drawLine(grid, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())
            val goalY = zeroY - p.goalDeficit * scale
            drawLine(
                goalColor, Offset(0f, goalY), Offset(size.width, goalY), strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
            val r = CornerRadius(4.dp.toPx())
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - barW) / 2
                val alpha = if (selected == null || selected == i) 1f else 0.4f
                if (v == null) {
                    drawCircle(grid, radius = 2.5.dp.toPx(), center = Offset(x + barW / 2, zeroY))
                } else {
                    val h = (abs(v) * scale).toFloat().coerceAtLeast(2.dp.toPx())
                    val top = if (v >= 0) zeroY - h else zeroY
                    drawRoundRect(if (v >= 0) up else down, Offset(x, top), Size(barW, h), r, alpha = alpha)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(days.first().format(shortDay), style = MaterialTheme.typography.labelSmall, color = subtle(), modifier = Modifier.weight(1f))
            Text("Yesterday", style = MaterialTheme.typography.labelSmall, color = subtle())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 4.dp)) {
            Text("▲ deficit", style = MaterialTheme.typography.labelSmall)
            Text("▼ surplus", style = MaterialTheme.typography.labelSmall)
            Text("┄ goal", style = MaterialTheme.typography.labelSmall, color = goalColor)
        }
    }
}
