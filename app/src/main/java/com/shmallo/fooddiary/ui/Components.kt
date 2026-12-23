package com.shmallo.fooddiary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.stats.DayStatus
import com.shmallo.fooddiary.stats.DayTotal
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.ui.theme.LocalStatusColors
import com.shmallo.fooddiary.ui.theme.statusColor
import com.shmallo.fooddiary.util.Photos
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.kg
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun MealThumb(meal: Meal, size: Dp, modifier: Modifier = Modifier, corner: Dp = 16.dp) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(corner)
    val photo = Photos.fileOrNull(ctx, meal.photoPath)
    if (photo != null) {
        AsyncImage(
            model = photo,
            contentDescription = meal.title,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape),
        )
    } else {
        Box(
            modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(Color(0xFFFFE6DA), Color(0xFFE9E3FF)))),
            contentAlignment = Alignment.Center,
        ) { Text("🍽️", fontSize = (size.value * 0.4f).sp) }
    }
}

fun statusLabel(s: DayStatus, inProgress: Boolean = false): String = when (s) {
    DayStatus.ON_GOAL -> if (inProgress) "On track" else "On goal"
    DayStatus.UNDER_MAINTENANCE -> "Under maintenance"
    DayStatus.OVER -> "Over maintenance"
    DayStatus.TOO_LOW -> "Very low"
    DayStatus.NONE -> "Not logged"
}

/** Status shown as colored pill + icon + text (never color alone). */
@Composable
fun StatusPill(s: DayStatus, inProgress: Boolean = false) {
    val c = statusColor(s) ?: return
    val icon = when (s) {
        DayStatus.ON_GOAL -> Icons.Default.Check
        DayStatus.UNDER_MAINTENANCE -> Icons.Default.Remove
        DayStatus.TOO_LOW -> Icons.Default.ArrowDownward
        else -> Icons.Default.Close
    }
    Row(
        Modifier.clip(CircleShape).background(c).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = LocalStatusColors.current.onStatus)
        Spacer(Modifier.width(4.dp))
        Text(statusLabel(s, inProgress), style = MaterialTheme.typography.labelSmall, color = LocalStatusColors.current.onStatus)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(DayStatus.ON_GOAL, DayStatus.UNDER_MAINTENANCE, DayStatus.OVER, DayStatus.TOO_LOW).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(statusColor(s)!!))
                Spacer(Modifier.width(4.dp))
                Text(if (s == DayStatus.ON_GOAL) "⭐ On goal" else statusLabel(s), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Protein / carbs / fat as three small tinted chips. */
@Composable
fun MacroChips(protein: Double?, carbs: Double?, fat: Double?) {
    if (protein == null && carbs == null && fat == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MacroChip("P", protein ?: 0.0, Brand.Violet)
        MacroChip("C", carbs ?: 0.0, Brand.Amber)
        MacroChip("F", fat ?: 0.0, Brand.Pink)
    }
}

@Composable
private fun MacroChip(label: String, grams: Double, color: Color) {
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        Spacer(Modifier.width(3.dp))
        Text("${grams.toInt()}g", style = MaterialTheme.typography.labelSmall)
    }
}

/** Deficit summary for a period; only finished, fully-logged days count. */
@Composable
fun PeriodSummaryCard(label: String, totals: Map<LocalDate, DayTotal>, prefs: Prefs, start: LocalDate, endExclusive: LocalDate, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val to = if (endExclusive.isAfter(today)) today else endExclusive
    val s = Stats.summarize(totals, prefs, maxOf(start, prefs.startDate), to)
    GameCard(modifier.fillMaxWidth(), brush = if (s.totalDeficit > 0) Brand.fire else null) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = subtle())
        if (s.daysCounted == 0) {
            Text("No finished, fully logged days yet", style = MaterialTheme.typography.titleMedium)
            Text("Log every meal of a day to score it.", style = MaterialTheme.typography.bodySmall, color = subtle())
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    (if (s.totalDeficit >= 0) "−" else "+") + abs(s.totalDeficit).kcal(),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(" kcal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
                Spacer(Modifier.weight(1f))
                if (s.totalDeficit > 0) Text("≈ ${s.kgLost.kg()} kg fat 🔥", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "⭐ ${s.daysOnGoal} goal days · ${s.daysCounted} logged · avg ${s.avgIntake.kcal()} kcal",
                style = MaterialTheme.typography.bodySmall, color = subtle(),
            )
        }
    }
}

