package com.shmallo.fooddiary.stats

import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import java.time.LocalDate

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
) {
    /** A day counts toward progress only if something was logged and every meal has calories. */
    val complete: Boolean get() = meals > 0 && unknown == 0
}

enum class DayStatus { NONE, ON_GOAL, UNDER_MAINTENANCE, OVER }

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
            )
        }

    fun status(t: DayTotal?, p: Prefs): DayStatus = when {
        t == null || t.meals == 0 -> DayStatus.NONE
        t.kcal <= p.target -> DayStatus.ON_GOAL
        t.kcal <= p.tdee -> DayStatus.UNDER_MAINTENANCE
        else -> DayStatus.OVER
    }

    fun deficit(t: DayTotal, p: Prefs): Double = p.tdee - t.kcal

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
            kgLost = deficit / p.kcalPerKg,
            daysCounted = days.size,
            daysOnGoal = days.count { deficit(it, p) >= p.goalDeficit },
            avgIntake = if (days.isEmpty()) 0.0 else days.sumOf { it.kcal } / days.size,
        )
    }

    /** Consecutive complete days on goal, ending yesterday (today is still in progress). */
    fun currentStreak(totals: Map<LocalDate, DayTotal>, p: Prefs, today: LocalDate = LocalDate.now()): Int {
        var d = today.minusDays(1)
        var n = 0
        while (true) {
            val t = totals[d] ?: break
            if (!t.complete || deficit(t, p) < p.goalDeficit) break
            n++
            d = d.minusDays(1)
        }
        // today already on goal at the end of the day? count it once the day is done (handled tomorrow)
        return n
    }

    fun bestStreak(totals: Map<LocalDate, DayTotal>, p: Prefs, today: LocalDate = LocalDate.now()): Int {
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (t in totals.values.sortedBy { it.date }) {
            if (!t.date.isBefore(today)) break
            val ok = t.complete && deficit(t, p) >= p.goalDeficit
            run = if (ok && prev != null && t.date == prev.plusDays(1) && run > 0) run + 1 else if (ok) 1 else 0
            prev = t.date
            if (run > best) best = run
        }
        return best
    }
}
