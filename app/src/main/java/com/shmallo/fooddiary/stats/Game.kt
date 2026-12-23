package com.shmallo.fooddiary.stats

import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.data.Training
import com.shmallo.fooddiary.data.WeightEntry
import java.time.LocalDate
import kotlin.math.roundToInt

data class Badge(
    val id: String,
    val emoji: String,
    val title: String,
    val detail: String,
    val current: Double,
    val target: Double,
) {
    val unlocked: Boolean get() = current >= target
    val fraction: Float get() = (current / target).toFloat().coerceIn(0f, 1f)
}

data class WeightStats(
    val entries: List<WeightEntry>,
    val start: WeightEntry?,
    val latest: WeightEntry?,
    val lowest: Double?,
    val goal: Double?,
    /** 0..1 toward the goal, null if no goal or no weigh-ins */
    val progress: Float?,
    /** latest - start (negative = lost) */
    val change: Double?,
    /** latest minus the weigh-in closest to 7 days before it */
    val weekChange: Double?,
    val daysSinceLast: Long?,
)

data class GameState(
    val loaded: Boolean,
    val prefs: Prefs,
    val meals: List<Meal>,
    val trainings: List<Training>,
    val totals: Map<LocalDate, DayTotal>,
    val summary: Stats.Summary,
    val streak: Int,
    val bestStreak: Int,
    val badges: List<Badge>,
    val proteinTarget: Double,
    val weight: WeightStats,
) {
    companion object {
        val EMPTY = Game.compute(emptyList(), emptyList(), emptyList(), Prefs(), LocalDate.now()).copy(loaded = false)
    }
}

object Game {
    fun proteinTarget(latestKg: Double?): Double = latestKg?.let { (it * 1.5 / 5).roundToInt() * 5.0 } ?: 100.0

    fun compute(meals: List<Meal>, weights: List<WeightEntry>, trainings: List<Training>, p: Prefs, today: LocalDate): GameState {
        val totals = Stats.dayTotals(meals, trainings)
        val summary = Stats.summarize(totals, p, p.startDate, today)
        val streak = Stats.currentStreak(totals, p, today)
        val best = Stats.bestStreak(totals, p, today)

        // ---- weight
        val start = weights.firstOrNull { !it.date.isBefore(p.startDate) } ?: weights.firstOrNull()
        val latest = weights.lastOrNull()
        val goal = p.goalWeight
        val progress = if (goal != null && start != null && latest != null && start.kg != goal) {
            ((start.kg - latest.kg) / (start.kg - goal)).toFloat().coerceIn(0f, 1f)
        } else null
        val weekAgo = latest?.let { l -> weights.lastOrNull { it.epochDay <= l.epochDay - 6 } }
        val ws = WeightStats(
            entries = weights,
            start = start,
            latest = latest,
            lowest = weights.minOfOrNull { it.kg },
            goal = goal,
            progress = progress,
            change = if (start != null && latest != null) latest.kg - start.kg else null,
            weekChange = if (weekAgo != null && latest != null) latest.kg - weekAgo.kg else null,
            daysSinceLast = latest?.let { today.toEpochDay() - it.epochDay },
        )

        // ---- badges
        val eaten = meals.filter { !it.planned }
        val photos = eaten.count { it.photoPath != null }.toDouble()
        val n = eaten.size.toDouble()
        val goalDays = summary.daysOnGoal.toDouble()
        val kg = summary.kgLost
        val scaleLost = if (start != null && latest != null) start.kg - latest.kg else 0.0
        val done = trainings.filter { !it.date.isAfter(today) }
        val workouts = done.size.toDouble()
        val burnedTotal = done.sumOf { it.caloriesBurned ?: 0.0 }
        val badges = listOf(
            Badge("meals1", "🍽️", "First bite", "Log your first meal", n, 1.0),
            Badge("photos25", "📸", "Food photographer", "25 meals with photos", photos, 25.0),
            Badge("meals100", "📒", "Diary keeper", "Log 100 meals", n, 100.0),
            Badge("meals500", "📚", "Archivist", "Log 500 meals", n, 500.0),
            Badge("goal1", "🎯", "On target", "1 healthy goal day", goalDays, 1.0),
            Badge("goal10", "🏹", "Sharpshooter", "10 healthy goal days", goalDays, 10.0),
            Badge("goal50", "💎", "Precision pro", "50 healthy goal days", goalDays, 50.0),
            Badge("streak3", "🔥", "Hat trick", "3-day goal streak", best.toDouble(), 3.0),
            Badge("streak7", "⚡", "Full week", "7-day goal streak", best.toDouble(), 7.0),
            Badge("streak14", "🏅", "Fortnight", "14-day goal streak", best.toDouble(), 14.0),
            Badge("streak30", "🏆", "Unstoppable", "30-day goal streak", best.toDouble(), 30.0),
            Badge("train1", "👟", "First workout", "Log a training", workouts, 1.0),
            Badge("train10", "🏃", "Getting fit", "10 workouts", workouts, 10.0),
            Badge("train50", "🏋️", "Gym regular", "50 workouts", workouts, 50.0),
            Badge("burn10k", "☄️", "Furnace", "10,000 kcal burned training", burnedTotal, 10_000.0),
            Badge("fat05", "🌱", "Half a kilo", "0.5 kg of fat burned", kg, 0.5),
            Badge("fat1", "💪", "One kilo", "1 kg of fat burned", kg, 1.0),
            Badge("fat2", "🚀", "Two kilos", "2 kg of fat burned", kg, 2.0),
            Badge("fat5", "🌟", "Five kilos", "5 kg of fat burned", kg, 5.0),
            Badge("fat10", "👑", "Ten kilos", "10 kg of fat burned", kg, 10.0),
            Badge("weigh1", "⚖️", "First weigh-in", "Log your weight", weights.size.toDouble(), 1.0),
            Badge("weigh10", "📈", "Weigh-in habit", "10 weigh-ins", weights.size.toDouble(), 10.0),
            Badge("scale1", "📉", "Scale is moving", "1 kg down on the scale", scaleLost, 1.0),
            Badge("goalhalf", "🏁", "Halfway there", "50% of the way to goal weight", (progress ?: 0f).toDouble(), 0.5),
            Badge("goaldone", "🎉", "Goal weight!", "Reach your goal weight", (progress ?: 0f).toDouble(), 1.0),
        )

        return GameState(
            loaded = true,
            prefs = p,
            meals = meals,
            trainings = trainings,
            totals = totals,
            summary = summary,
            streak = streak,
            bestStreak = best,
            badges = badges,
            proteinTarget = proteinTarget(latest?.kg),
            weight = ws,
        )
    }
}
