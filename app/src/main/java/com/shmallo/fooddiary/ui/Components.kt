package com.shmallo.fooddiary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.stats.DayStatus
import com.shmallo.fooddiary.stats.DayTotal
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.ui.theme.LocalStatusColors
import com.shmallo.fooddiary.ui.theme.statusColor
import com.shmallo.fooddiary.util.Photos
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.kg
import java.time.LocalDate

@Composable
fun MealThumb(meal: Meal, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    if (meal.photoPath != null) {
        AsyncImage(
            model = Photos.file(ctx, meal.photoPath),
            contentDescription = meal.title,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(shape),
        )
    } else {
        Box(
            modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Restaurant, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

fun statusLabel(s: DayStatus, inProgress: Boolean = false): String = when (s) {
    DayStatus.ON_GOAL -> if (inProgress) "On track" else "On goal"
    DayStatus.UNDER_MAINTENANCE -> "Under maintenance"
    DayStatus.OVER -> "Over maintenance"
    DayStatus.NONE -> "Not logged"
}

/** Status shown as colored pill + icon + text (never color alone). */
@Composable
fun StatusPill(s: DayStatus, inProgress: Boolean = false) {
    val c = statusColor(s) ?: return
    val icon = when (s) {
        DayStatus.ON_GOAL -> Icons.Default.Check
        DayStatus.UNDER_MAINTENANCE -> Icons.Default.Remove
        else -> Icons.Default.Close
    }
    Row(
        Modifier.clip(CircleShape).background(c).padding(horizontal = 8.dp, vertical = 2.dp),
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
        listOf(DayStatus.ON_GOAL, DayStatus.UNDER_MAINTENANCE, DayStatus.OVER).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(statusColor(s)!!))
                Spacer(Modifier.width(4.dp))
                Text(statusLabel(s), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun MacroLine(protein: Double?, carbs: Double?, fat: Double?) {
    if (protein == null && carbs == null && fat == null) return
    Text(
        "P ${(protein ?: 0.0).toInt()}g · C ${(carbs ?: 0.0).toInt()}g · F ${(fat ?: 0.0).toInt()}g",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Deficit summary for a period; only finished, fully-logged days count. */
@Composable
fun PeriodSummaryCard(label: String, totals: Map<LocalDate, DayTotal>, prefs: Prefs, start: LocalDate, endExclusive: LocalDate) {
    val today = LocalDate.now()
    val to = if (endExclusive.isAfter(today)) today else endExclusive
    val s = Stats.summarize(totals, prefs, maxOf(start, prefs.startDate), to)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (s.daysCounted == 0) {
                Text("No finished, fully logged days yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                val sign = if (s.totalDeficit >= 0) "deficit" else "surplus"
                Text(
                    "${kotlin.math.abs(s.totalDeficit).kcal()} kcal $sign ≈ ${s.kgLost.kg()} kg fat",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                Text(
                    "${s.daysCounted} days logged · ${s.daysOnGoal} on goal · avg ${s.avgIntake.kcal()} kcal/day",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
