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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Training
import com.shmallo.fooddiary.stats.DayStatus
import com.shmallo.fooddiary.stats.DayTotal
import com.shmallo.fooddiary.stats.GameState
import com.shmallo.fooddiary.stats.MIN_HEALTHY_KCAL
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.ui.ActivityRings
import com.shmallo.fooddiary.ui.CountUpText
import com.shmallo.fooddiary.ui.GameCard
import com.shmallo.fooddiary.ui.GradientBar
import com.shmallo.fooddiary.ui.MacroChips
import com.shmallo.fooddiary.ui.MealThumb
import com.shmallo.fooddiary.ui.PeriodSummaryCard
import com.shmallo.fooddiary.ui.Pill
import com.shmallo.fooddiary.ui.RingSpec
import com.shmallo.fooddiary.ui.SectionTitle
import com.shmallo.fooddiary.ui.StatusLegend
import com.shmallo.fooddiary.ui.StatusPill
import com.shmallo.fooddiary.ui.subtle
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.ui.training.TrainingCard
import com.shmallo.fooddiary.ui.theme.statusColor
import com.shmallo.fooddiary.util.firstDayOfWeek
import com.shmallo.fooddiary.util.kcal
import com.shmallo.fooddiary.util.timeFmt
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val listPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp)

// ================================================================ Day

/** One thing on the day's timeline. */
private sealed interface DayItem {
    val time: LocalDateTime
    val key: String
    data class M(val m: Meal) : DayItem { override val time: LocalDateTime get() = m.dateTime; override val key get() = "m${m.id}" }
    data class T(val t: Training) : DayItem { override val time: LocalDateTime get() = t.dateTime; override val key get() = "t${t.id}" }
    data class Now(override val time: LocalDateTime) : DayItem { override val key get() = "now" }
}

@Composable
fun DayView(
    date: LocalDate,
    meals: List<Meal>,
    trainings: List<Training>,
    game: GameState,
    onOpen: (Long) -> Unit,
    onOpenTraining: (Long) -> Unit,
    onMarkEaten: (Meal) -> Unit,
) {
    val total = game.totals[date]
    // meals and workouts together, hour by hour; on today a "now" line splits done from upcoming
    val timeline = remember(meals, trainings, date) {
        val list = (meals.map { DayItem.M(it) } + trainings.map { DayItem.T(it) }).sortedBy { it.time }
        if (date == LocalDate.now() && list.isNotEmpty()) {
            val now = LocalDateTime.now()
            val i = list.indexOfFirst { it.time.isAfter(now) }
            if (i > 0) list.toMutableList<DayItem>().apply { add(i, DayItem.Now(now)) } else list
        } else list
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { DayHero(date, total, game) }
        item {
            SectionTitle("Timeline") {
                val parts = buildList {
                    if (meals.isNotEmpty()) add("🍽️ ${meals.size}")
                    if (trainings.isNotEmpty()) add("💪 ${trainings.size}")
                }
                if (parts.isNotEmpty()) Text(parts.joinToString("  "), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (timeline.isEmpty()) item { EmptyMeals(date) }
        itemsIndexed(timeline, key = { _, it -> it.key }) { i, item ->
            val prevHour = timeline.getOrNull(i - 1)?.takeIf { it !is DayItem.Now }?.time?.hour
            TimelineRow(item, showHour = item !is DayItem.Now && item.time.hour != prevHour, last = i == timeline.lastIndex) {
                when (item) {
                    is DayItem.M -> MealCard(item.m, { onOpen(item.m.id) }, { onMarkEaten(item.m) }, showTime = false)
                    is DayItem.T -> TrainingCard(item.t, showDate = false, showTime = false) { onOpenTraining(item.t.id) }
                    is DayItem.Now -> NowLine(item.time)
                }
            }
        }
    }
}

/** Left rail: hour label + dot + connecting line; right: the card. */
@Composable
private fun TimelineRow(item: DayItem, showHour: Boolean, last: Boolean, content: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val dot = when (item) {
        is DayItem.M -> if (item.m.planned) MaterialTheme.colorScheme.outline else Brand.Violet
        is DayItem.T -> Brand.Sky
        is DayItem.Now -> Brand.Coral
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(52.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (item !is DayItem.Now) {
                Text(
                    item.time.format(timeFmt), style = MaterialTheme.typography.labelLarge,
                    color = if (showHour) MaterialTheme.colorScheme.primary else subtle(), maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(12.dp).clip(CircleShape).background(dot))
            }
            if (!last) {
                Box(Modifier.weight(1f).width(2.dp).offset(y = 8.dp).background(line))
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun NowLine(now: LocalDateTime) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Pill("Now · ${now.format(timeFmt)}", SolidColor(Brand.Coral), style = MaterialTheme.typography.labelSmall)
        Box(Modifier.weight(1f).height(2.dp).background(Brand.Coral.copy(alpha = 0.5f)))
    }
}

@Composable
private fun DayHero(date: LocalDate, t: DayTotal?, game: GameState) {
    val p = game.prefs
    val finished = date.isBefore(LocalDate.now())
    val kcal = t?.kcal ?: 0.0
    val protein = t?.protein ?: 0.0
    val meals = t?.meals ?: 0
    val status = Stats.status(t, p, finished)
    val burned = Stats.burned(t, p)
    val budget = Stats.budget(t, p)
    val left = budget - kcal
    val over = left < 0

    GameCard(Modifier.fillMaxWidth(), brush = Brand.hero, padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                ActivityRings(
                    listOf(
                        RingSpec((kcal / budget).toFloat(), if (over) Brand.Rose else Brand.Gold, if (over) Brand.Pink else Brand.Coral),
                        RingSpec((protein / game.proteinTarget).toFloat(), Brand.Mint, Brand.Aqua),
                        RingSpec(meals / 3f, Color(0xFFB9E3FF), Color.White),
                    ),
                    Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                CountUpText(abs(left).roundToInt(), MaterialTheme.typography.displaySmall, prefix = if (over) "+" else "")
                Text(if (over) "kcal over target" else "kcal left", style = MaterialTheme.typography.titleSmall, color = subtle())
                Spacer(Modifier.height(10.dp))
                RingLegend(Brand.Coral, "Calories", "${kcal.kcal()} / ${budget.kcal()}")
                RingLegend(Brand.Mint, "Protein", "${protein.roundToInt()} / ${game.proteinTarget.roundToInt()} g")
                RingLegend(Color.White, "Meals", "$meals / 3")
            }
        }
        if (t != null && (t.meals > 0 || t.workouts > 0)) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.meals > 0) StatusPill(status, inProgress = !finished)
                Spacer(Modifier.width(8.dp))
                if (finished && Stats.goalHit(t, p)) Text("⭐ Goal day", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
                if (t.workouts > 0) {
                    Pill(
                        if (t.burned > 0) "💪 +${t.burned.kcal()} burned" else "💪 ${t.workouts} workout" + if (t.workouts > 1) "s" else "",
                        SolidColor(Color.White.copy(alpha = 0.2f)),
                    )
                }
            }
        }
        if (burned > 0) HeroNote("🏃 ${p.target.kcal()} target + ${burned.kcal()} kcal from training = ${budget.kcal()} kcal for today.")
        if (status == DayStatus.TOO_LOW) {
            HeroNote("🍎 Under ${MIN_HEALTHY_KCAL.kcal()} kcal. Your body needs more fuel than that. Did you forget to log something?")
        }
        if (t != null && t.unknown > 0) HeroNote("⏳ ${t.unknown} meal(s) waiting for calories, so this day isn't scored yet.")
        if (t != null && t.planned > 0) HeroNote("📅 ${t.planned} planned meal(s), not counted until eaten.")
    }
}

@Composable
private fun RingLegend(color: Color, label: String, value: String) {
    Row(Modifier.padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = subtle(), modifier = Modifier.width(58.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun HeroNote(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(
        text,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)).padding(10.dp),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun EmptyMeals(date: LocalDate) {
    val future = date.isAfter(LocalDate.now())
    GameCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (future) "📅" else "📸", fontSize = 44.sp)
            Text(if (future) "Nothing planned yet" else "Nothing logged yet", style = MaterialTheme.typography.titleMedium)
            Text(
                if (future) "Plan a meal or a training to stay one step ahead." else "Tap Meal or Training below to fill in your day.",
                style = MaterialTheme.typography.bodyMedium, color = subtle(), textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MealCard(m: Meal, onClick: () -> Unit, onMarkEaten: () -> Unit, showTime: Boolean = true) {
    GameCard(
        Modifier.fillMaxWidth(), onClick = onClick, padding = 10.dp,
        border = if (m.planned) BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(bottom = 6.dp)) {
                MealThumb(m, 92.dp, Modifier.alpha(if (m.planned) 0.6f else 1f), corner = 18.dp)
                if (m.calories != null) {
                    Pill(
                        "${m.calories.kcal()} kcal", Brand.fire, Modifier.align(Alignment.BottomCenter).offset(y = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showTime) {
                        Text(m.dateTime.format(timeFmt), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                    }
                    if (m.planned) {
                        Pill(
                            "📅 Planned", SolidColor(MaterialTheme.colorScheme.primaryContainer),
                            textColor = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                when {
                    m.calories != null -> {
                        m.weightGrams?.let { Text("${it.roundToInt()} g", style = MaterialTheme.typography.bodySmall, color = subtle()) }
                        MacroChips(m.protein, m.carbs, m.fat)
                    }
                    m.aiState == AiState.PENDING -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text("  ✨ AI is estimating…", style = MaterialTheme.typography.bodySmall)
                    }
                    m.aiState == AiState.ERROR ->
                        Text("⚠️ AI failed: tap to retry or type it in", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    else -> Text("Tap to add calories", style = MaterialTheme.typography.bodySmall, color = subtle())
                }
                if (m.planned) {
                    FilledTonalButton(
                        onClick = onMarkEaten,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp),
                    ) { Text("✓ I ate it", style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}

// ================================================================ Week

@Composable
fun WeekView(start: LocalDate, meals: List<Meal>, game: GameState, onDay: (LocalDate) -> Unit) {
    val byDay = meals.groupBy { it.date }
    val today = LocalDate.now()
    val p = game.prefs
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { PeriodSummaryCard("This week", game.totals, p, start, start.plusDays(7)) }
        items((0L until 7L).map { start.plusDays(it) }) { d ->
            val t = game.totals[d]
            val finished = d.isBefore(today)
            val status = Stats.status(t, p, finished)
            val star = finished && t != null && Stats.goalHit(t, p)
            GameCard(
                Modifier.fillMaxWidth().alpha(if (d.isAfter(today)) 0.75f else 1f), onClick = { onDay(d) }, padding = 12.dp,
                border = if (d == today) BorderStroke(2.dp, Brand.hero) else null,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                            style = MaterialTheme.typography.labelSmall, color = subtle(),
                        )
                        Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            when {
                                t != null && t.meals > 0 -> {
                                    Text(t.kcal.kcal(), style = MaterialTheme.typography.titleMedium)
                                    Text(" kcal", style = MaterialTheme.typography.bodySmall, color = subtle())
                                }
                                t != null && t.planned > 0 ->
                                    Text("📅 ${t.planned} planned", style = MaterialTheme.typography.bodyMedium, color = subtle())
                                else -> Text("—", style = MaterialTheme.typography.titleMedium, color = subtle())
                            }
                            Spacer(Modifier.weight(1f))
                            if (t != null && t.workouts > 0) Text("💪", fontSize = 18.sp, modifier = Modifier.padding(end = 6.dp))
                            if (star) Text("⭐", fontSize = 20.sp) else if (t != null && t.meals > 0) StatusPill(status, inProgress = !finished)
                        }
                        if (t != null && t.meals > 0) {
                            val scale = maxOf(p.tdee * 1.2, t.kcal)
                            GradientBar(
                                (t.kcal / scale).toFloat(), height = 8.dp,
                                brush = SolidColor(statusColor(status) ?: MaterialTheme.colorScheme.primary),
                                marker = (Stats.budget(t, p) / scale).toFloat(),
                                track = LocalContentColor.current.copy(alpha = 0.08f),
                            )
                        }
                        val list = byDay[d].orEmpty()
                        if (list.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                list.take(6).forEach { MealThumb(it, 34.dp, corner = 10.dp) }
                                if (list.size > 6) Text("+${list.size - 6}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================================================================ Month

@Composable
fun MonthView(first: LocalDate, game: GameState, onDay: (LocalDate) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PeriodSummaryCard("This month", game.totals, game.prefs, first, first.plusMonths(1))
        GameCard(Modifier.fillMaxWidth(), padding = 10.dp) {
            WeekdayHeader(small = false)
            Spacer(Modifier.height(6.dp))
            MonthGrid(first) { d ->
                if (d == null) Spacer(Modifier.aspectRatio(0.72f)) else DayCell(d, game) { onDay(d) }
            }
        }
        StatusLegend()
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
                color = subtle(),
            )
        }
    }
}

/** Lays out a month as weeks of 7 cells; null = padding cell outside the month. */
@Composable
private fun MonthGrid(first: LocalDate, gap: androidx.compose.ui.unit.Dp = 5.dp, cell: @Composable (LocalDate?) -> Unit) {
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
private fun DayCell(d: LocalDate, game: GameState, onClick: () -> Unit) {
    val today = LocalDate.now()
    val t = game.totals[d]
    val finished = d.isBefore(today)
    val status = Stats.status(t, game.prefs, finished)
    val color = statusColor(status)
    val star = finished && t != null && Stats.goalHit(t, game.prefs)
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .alpha(if (d.isAfter(today)) 0.55f else 1f)
            .clip(shape)
            .background(color?.copy(alpha = 0.2f) ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .then(if (d == today) Modifier.border(2.dp, Brand.hero, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                d.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge,
                color = if (d == today) MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
            if (t != null && t.workouts > 0) Text("💪", fontSize = 8.sp, lineHeight = 9.sp)
        }
        Spacer(Modifier.weight(1f))
        when {
            star -> Text("⭐", fontSize = 10.sp, lineHeight = 11.sp)
            t != null && t.meals > 0 -> Box(Modifier.size(8.dp).clip(CircleShape).background(color ?: MaterialTheme.colorScheme.outline))
            t != null && t.planned > 0 -> Text("📅", fontSize = 10.sp, lineHeight = 11.sp)
        }
        if (t != null && t.meals > 0) {
            Text(t.kcal.kcal(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp), maxLines = 1)
        }
    }
}

// ================================================================ Year

@Composable
fun YearView(first: LocalDate, game: GameState, onMonth: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PeriodSummaryCard("This year", game.totals, game.prefs, first, first.plusYears(1))
        for (row in 0 until 4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0 until 3) {
                    val month = first.plusMonths((row * 3 + col).toLong())
                    val stars = game.totals.values.count {
                        it.date.year == month.year && it.date.month == month.month && it.date.isBefore(today) && Stats.goalHit(it, game.prefs)
                    }
                    val current = month.month == today.month && month.year == today.year
                    GameCard(
                        Modifier.weight(1f), onClick = { onMonth(month) }, padding = 8.dp,
                        border = if (current) BorderStroke(2.dp, Brand.hero) else null,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                            )
                            if (stars > 0) Text("⭐$stars", style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        MonthGrid(month, gap = 2.dp) { d ->
                            val c = d?.let { statusColor(Stats.status(game.totals[it], game.prefs, it.isBefore(today))) }
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(
                                    when {
                                        d == null -> Color.Transparent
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
    }
}
