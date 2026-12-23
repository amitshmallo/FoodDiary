package com.shmallo.fooddiary.stats

import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.data.WeightEntry
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The game layer. Everything is DERIVED from her diary (no stored XP), so it can't drift out
 * of sync, and editing a past day re-scores it fairly.
 *
 * XP rewards the habits that actually work: logging, photos, protein, staying in a healthy range,
 * consistency, weighing in weekly. Never extreme restriction (see [MIN_HEALTHY_KCAL]).
 */
object Xp {
    const val MEAL = 10
    const val PHOTO = 5
    const val QUEST = 15
    const val COMPLETE_DAY = 20
    const val GOAL_DAY = 30
    const val WEIGH_IN = 15
    /** per day inside a goal streak: STREAK_STEP x min(position, 10) */
    const val STREAK_STEP = 2
}

data class Quest(
    val id: String,
    val emoji: String,
    val title: String,
    val done: Boolean,
    val progress: Float,
    val detail: String,
)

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

data class Level(
    val number: Int,
    val emoji: String,
    val title: String,
    val xpIntoLevel: Int,
    val xpForLevel: Int,
) {
    val fraction: Float get() = xpIntoLevel.toFloat() / xpForLevel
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
    val totals: Map<LocalDate, DayTotal>,
    val summary: Stats.Summary,
    val streak: Int,
    val bestStreak: Int,
    val xp: Int,
    val xpToday: Int,
    val level: Level,
    val badges: List<Badge>,
    val todayQuests: List<Quest>,
    val proteinTarget: Double,
    val weight: WeightStats,
) {
    companion object {
        val EMPTY = Game.compute(emptyList(), emptyList(), Prefs(), LocalDate.now()).copy(loaded = false)
    }
}

object Game {
    private val ranks = listOf(
        1 to ("🌱" to "Fresh Start"),
        2 to ("🥕" to "Snack Scout"),
        3 to ("🍽️" to "Plate Explorer"),
        4 to ("🥗" to "Portion Pro"),
        5 to ("🥑" to "Macro Apprentice"),
        6 to ("📅" to "Meal Planner"),
        7 to ("🧘" to "Balance Seeker"),
        8 to ("🌟" to "Habit Builder"),
        10 to ("🥷" to "Macro Ninja"),
        12 to ("🧭" to "Calorie Captain"),
        15 to ("🛡️" to "Nutrition Knight"),
        20 to ("🧙" to "Wellness Wizard"),
        25 to ("👑" to "Legend"),
    )

    /** Total XP needed to reach level [l]: 0, 100, 300, 600, 1000, ... */
    private fun threshold(l: Int): Int = 50 * l * (l - 1)

    fun level(xp: Int): Level {
        var l = 1
        while (threshold(l + 1) <= xp) l++
        val (emoji, title) = ranks.last { it.first <= l }.second
        return Level(l, emoji, title, xp - threshold(l), threshold(l + 1) - threshold(l))
    }

    fun proteinTarget(latestKg: Double?): Double = latestKg?.let { (it * 1.5 / 5).roundToInt() * 5.0 } ?: 100.0

    /** Quests for one day. [finished] = the day is over. */
    fun quests(
        t: DayTotal?,
        p: Prefs,
        proteinTarget: Double,
        weighedToday: Boolean,
        weighInDue: Boolean,
    ): List<Quest> {
        val meals = t?.meals ?: 0
        val photos = t?.photos ?: 0
        val protein = t?.protein ?: 0.0
        val kcal = t?.kcal ?: 0.0
        val list = mutableListOf(
            Quest(
                "meals", "🍳", "Log 3 meals", meals >= 3,
                (meals / 3f).coerceAtMost(1f), "$meals / 3 logged",
            ),
            Quest(
                "photos", "📸", "A photo for every meal", meals > 0 && photos == meals,
                if (meals == 0) 0f else photos.toFloat() / meals, "$photos / $meals with photos",
            ),
            Quest(
                "protein", "💪", "Reach ${proteinTarget.roundToInt()} g protein", protein >= proteinTarget,
                (protein / proteinTarget).toFloat().coerceIn(0f, 1f), "${protein.roundToInt()} / ${proteinTarget.roundToInt()} g",
            ),
            Quest(
                "range", "🎯", "Land between ${MIN_HEALTHY_KCAL} and ${p.target} kcal",
                t != null && t.complete && kcal >= MIN_HEALTHY_KCAL && kcal <= p.target,
                when {
                    kcal > p.target -> 1f
                    else -> (kcal / MIN_HEALTHY_KCAL).toFloat().coerceIn(0f, 1f)
                },
                when {
                    kcal > p.target -> "${(kcal - p.target).roundToInt()} kcal over"
                    kcal < MIN_HEALTHY_KCAL -> "${kcal.roundToInt()} kcal so far, fuel up to ${MIN_HEALTHY_KCAL}+"
                    else -> "${kcal.roundToInt()} kcal, in the zone"
                },
            ),
        )
        if (weighInDue || weighedToday) {
            list += Quest("weigh", "⚖️", "Weekly weigh-in", weighedToday, if (weighedToday) 1f else 0f,
                if (weighedToday) "Done, see you next week" else "Due today: log it on the Weight tab")
        }
        return list
    }

    fun compute(meals: List<Meal>, weights: List<WeightEntry>, p: Prefs, today: LocalDate): GameState {
        val totals = Stats.dayTotals(meals)
        val summary = Stats.summarize(totals, p, p.startDate, today)
        val runs = Stats.streakRuns(totals, p, today)
        val weighDays = weights.map { it.epochDay }.toSortedSet()
        val latestKg = weights.lastOrNull()?.kg
        val protein = proteinTarget(latestKg)

        fun weighDue(d: LocalDate): Boolean {
            val prev = weighDays.headSet(d.toEpochDay()).lastOrNull() ?: return d == today // first weigh-in: only nudge today
            return d.toEpochDay() - prev >= 7
        }

        // ---- XP, day by day
        var xp = 0
        var xpToday = 0
        var perfectQuestDays = 0
        val days = (totals.keys + weights.map { it.date }).filter { !it.isAfter(today) }.toSortedSet()
        for (d in days) {
            val t = totals[d]
            val finished = d.isBefore(today)
            var dayXp = 0
            if (t != null) {
                dayXp += t.meals * Xp.MEAL + t.photos * Xp.PHOTO
                if (finished && t.complete) dayXp += Xp.COMPLETE_DAY
                if (finished && Stats.goalHit(t, p)) dayXp += Xp.GOAL_DAY
            }
            val weighed = d.toEpochDay() in weighDays
            if (weighed) dayXp += Xp.WEIGH_IN
            val qs = quests(t, p, protein, weighed, weighDue(d))
            val doneQuests = qs.count { it.done }
            dayXp += doneQuests * Xp.QUEST
            if (t != null && t.meals > 0 && doneQuests == qs.size) perfectQuestDays++
            runs[d]?.let { dayXp += Xp.STREAK_STEP * minOf(it, 10) }
            xp += dayXp
            if (d == today) xpToday = dayXp
        }

        val streak = Stats.currentStreak(totals, p, today)
        val best = runs.values.maxOrNull() ?: 0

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
        val badges = listOf(
            Badge("meals1", "🍽️", "First bite", "Log your first meal", n, 1.0),
            Badge("photos25", "📸", "Food photographer", "25 meals with photos", photos, 25.0),
            Badge("meals100", "📒", "Diary keeper", "Log 100 meals", n, 100.0),
            Badge("meals500", "📚", "Archivist", "Log 500 meals", n, 500.0),
            Badge("goal1", "🎯", "On target", "1 healthy goal day", goalDays, 1.0),
            Badge("goal10", "🏹", "Sharpshooter", "10 healthy goal days", goalDays, 10.0),
            Badge("goal50", "💎", "Precision pro", "50 healthy goal days", goalDays, 50.0),
            Badge("quest1", "✅", "Quest master", "Finish every quest in a day", perfectQuestDays.toDouble(), 1.0),
            Badge("quest10", "🎖️", "Quest legend", "10 perfect quest days", perfectQuestDays.toDouble(), 10.0),
            Badge("streak3", "🔥", "Hat trick", "3-day goal streak", best.toDouble(), 3.0),
            Badge("streak7", "⚡", "Full week", "7-day goal streak", best.toDouble(), 7.0),
            Badge("streak14", "🏅", "Fortnight", "14-day goal streak", best.toDouble(), 14.0),
            Badge("streak30", "🏆", "Unstoppable", "30-day goal streak", best.toDouble(), 30.0),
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

        val todayT = totals[today]
        return GameState(
            loaded = true,
            prefs = p,
            meals = meals,
            totals = totals,
            summary = summary,
            streak = streak,
            bestStreak = best,
            xp = xp,
            xpToday = xpToday,
            level = level(xp),
            badges = badges,
            todayQuests = quests(todayT, p, protein, today.toEpochDay() in weighDays, weighDue(today)),
            proteinTarget = protein,
            weight = ws,
        )
    }
}
