package com.shmallo.fooddiary.stats

import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import java.time.LocalDate

/** Energy in 1 kg of body fat. */
const val KCAL_PER_KG = 7700

/**
 * Below this a finished day is "very low": it never counts as a goal day, earns no goal XP and
 * doesn't extend streaks. The game should reward consistency, not starving.
 */
const val MIN_HEALTHY_KCAL = 1200

data class DayTotal(
    val date: LocalDate,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    /** eaten meals (planned ones excluded) */
    val meals: Int,
    /** eaten meals that still have no calories (AI pending / not filled) */
    val unknown: Int,
    val planned: Int,
    val photos: Int,
) {
    /** A day counts toward progress only if something was logged and every meal has calories. */
    val complete: Boolean get() = meals > 0 && unknown == 0
}

enum class DayStatus { NONE, ON_GOAL, UNDER_MAINTENANCE, OVER, TOO_LOW }

object Stats {
    fun dayTotals(meals: List<Meal>): Map<LocalDate, DayTotal> =
        meals.groupBy { it.date }.mapValues { (date, list) ->
            val eaten = list.filter { !it.planned }
            DayTotal(
                date = date,
                kcal = eaten.sumOf { it.calories ?: 0.0 },
                protein = eaten.sumOf { it.protein ?: 0.0 },
                carbs = eaten.sumOf { it.carbs ?: 0.0 },
                fat = eaten.sumOf { it.fat ?: 0.0 },
                meals = eaten.size,
                unknown = eaten.count { it.calories == null },
                planned = list.size - eaten.size,
                photos = eaten.count { it.photoPath != null },
            )
        }

    /** [finished] = the day is over (before today); only then can it be "too low". */
    fun status(t: DayTotal?, p: Prefs, finished: Boolean): DayStatus = when {
        t == null || t.meals == 0 -> DayStatus.NONE
        finished && t.complete && t.kcal < MIN_HEALTHY_KCAL -> DayStatus.TOO_LOW
        t.kcal <= p.target -> DayStatus.ON_GOAL
        t.kcal <= p.tdee -> DayStatus.UNDER_MAINTENANCE
        else -> DayStatus.OVER
    }

    fun deficit(t: DayTotal, p: Prefs): Double = p.tdee - t.kcal

    /** A healthy goal day: fully logged, deficit reached, and not under the healthy minimum. */
    fun goalHit(t: DayTotal, p: Prefs): Boolean =
        t.complete && deficit(t, p) >= p.goalDeficit && t.kcal >= MIN_HEALTHY_KCAL

    data class Summary(
        val totalDeficit: Double,
        val kgLost: Double,
        val daysCounted: Int,
        val daysOnGoal: Int,
        val avgIntake: Double,
    )

    /** Progress over [from, toExclusive), counting only complete days. */
    fun summarize(totals: Map<LocalDate, DayTotal>, p: Prefs, from: LocalDate, toExclusive: LocalDate): Summary {
        val days = totals.values.filter { it.complete && !it.date.isBefore(from) && it.date.isBefore(toExclusive) }
        val deficit = days.sumOf { deficit(it, p) }
        return Summary(
            totalDeficit = deficit,
            kgLost = deficit / KCAL_PER_KG,
            daysCounted = days.size,
            daysOnGoal = days.count { goalHit(it, p) },
            avgIntake = if (days.isEmpty()) 0.0 else days.sumOf { it.kcal } / days.size,
        )
    }

    /** Consecutive healthy goal days, ending yesterday (today is still in progress). */
    fun currentStreak(totals: Map<LocalDate, DayTotal>, p: Prefs, today: LocalDate = LocalDate.now()): Int {
        var d = today.minusDays(1)
        var n = 0
        while (true) {
            val t = totals[d] ?: break
            if (!goalHit(t, p)) break
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** Length of the goal streak each finished goal day belongs to, keyed by date (1 = first day of a run). */
    fun streakRuns(totals: Map<LocalDate, DayTotal>, p: Prefs, today: LocalDate): Map<LocalDate, Int> {
        val out = HashMap<LocalDate, Int>()
        totals.values.filter { it.date.isBefore(today) && goalHit(it, p) }.sortedBy { it.date }.forEach { t ->
            out[t.date] = (out[t.date.minusDays(1)] ?: 0) + 1
        }
        return out
    }

    fun bestStreak(totals: Map<LocalDate, DayTotal>, p: Prefs, today: LocalDate = LocalDate.now()): Int =
        streakRuns(totals, p, today).values.maxOrNull() ?: 0
}
