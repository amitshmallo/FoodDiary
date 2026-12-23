package com.shmallo.fooddiary.stats

data class Badge(val emoji: String, val title: String, val detail: String, val unlocked: Boolean)

object Badges {
    fun all(mealsLogged: Int, photos: Int, bestStreak: Int, kgLost: Double, daysOnGoal: Int): List<Badge> = listOf(
        Badge("🍽️", "First bite", "Log your first meal", mealsLogged >= 1),
        Badge("📸", "Food photographer", "Log 25 meals with photos", photos >= 25),
        Badge("📒", "Diary keeper", "Log 100 meals", mealsLogged >= 100),
        Badge("🎯", "On target", "Hit your goal on 1 day", daysOnGoal >= 1),
        Badge("🔥", "Hat trick", "3-day goal streak", bestStreak >= 3),
        Badge("⚡", "Full week", "7-day goal streak", bestStreak >= 7),
        Badge("🏅", "Fortnight", "14-day goal streak", bestStreak >= 14),
        Badge("🏆", "Unstoppable", "30-day goal streak", bestStreak >= 30),
        Badge("🌱", "Half a kilo", "0.5 kg of fat burned", kgLost >= 0.5),
        Badge("💪", "One kilo", "1 kg of fat burned", kgLost >= 1.0),
        Badge("🚀", "Two kilos", "2 kg of fat burned", kgLost >= 2.0),
        Badge("🌟", "Five kilos", "5 kg of fat burned", kgLost >= 5.0),
        Badge("👑", "Ten kilos", "10 kg of fat burned", kgLost >= 10.0),
    )
}
