package com.shmallo.fooddiary.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

data class Prefs(
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
    /** Maintenance calories (TDEE): what she burns per day. */
    val tdee: Int = 2000,
    /** Daily deficit goal, e.g. 250 means "eat 250 under maintenance". */
    val goalDeficit: Int = 250,
    /** Deficit is counted from this day on. */
    val startEpochDay: Long = LocalDate.now().toEpochDay(),
    val reminders: Boolean = true,
    /** Goal body weight in kg, 0 = not set. */
    val goalWeightKg: Double = 0.0,
    // bookkeeping for notifications & celebrations
    val halfKgNotified: Int = 0,
    val streakNotified: Int = 0,
    val lastSummaryDay: Long = 0,
    val scaleKgNotified: Int = 0,
    val goalReachedNotified: Boolean = false,
    val lastWeighReminderDay: Long = 0,
    val seenLevel: Int = 1,
    val seenBadges: Set<String> = emptySet(),
) {
    val target: Int get() = tdee - goalDeficit
    val startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val goalWeight: Double? get() = goalWeightKg.takeIf { it > 0 }

    companion object {
        const val DEFAULT_MODEL = "gpt-5-mini"
    }
}

/** Tiny SharedPreferences-backed store exposing a StateFlow. */
class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val flow: StateFlow<Prefs> = state.asStateFlow()
    val value: Prefs get() = state.value

    init {
        // persist the start day on first launch so it doesn't move every day
        if (!sp.contains("startEpochDay")) write(state.value)
    }

    @Synchronized
    fun update(block: (Prefs) -> Prefs) {
        val next = block(state.value)
        write(next)
        state.value = next
    }

    private fun read(): Prefs {
        val d = Prefs()
        return Prefs(
            apiKey = sp.getString("apiKey", d.apiKey) ?: "",
            model = sp.getString("model", d.model) ?: d.model,
            tdee = sp.getInt("tdee", d.tdee),
            goalDeficit = sp.getInt("goalDeficit", d.goalDeficit),
            startEpochDay = sp.getLong("startEpochDay", d.startEpochDay),
            reminders = sp.getBoolean("reminders", d.reminders),
            goalWeightKg = sp.getFloat("goalWeightKg", 0f).toDouble(),
            halfKgNotified = sp.getInt("halfKgNotified", 0),
            streakNotified = sp.getInt("streakNotified", 0),
            lastSummaryDay = sp.getLong("lastSummaryDay", 0),
            scaleKgNotified = sp.getInt("scaleKgNotified", 0),
            goalReachedNotified = sp.getBoolean("goalReachedNotified", false),
            lastWeighReminderDay = sp.getLong("lastWeighReminderDay", 0),
            seenLevel = sp.getInt("seenLevel", 1),
            seenBadges = sp.getStringSet("seenBadges", emptySet())?.toSet() ?: emptySet(),
        )
    }

    private fun write(p: Prefs) = sp.edit {
        putString("apiKey", p.apiKey)
        putString("model", p.model)
        putInt("tdee", p.tdee)
        putInt("goalDeficit", p.goalDeficit)
        putLong("startEpochDay", p.startEpochDay)
        putBoolean("reminders", p.reminders)
        putFloat("goalWeightKg", p.goalWeightKg.toFloat())
        putInt("halfKgNotified", p.halfKgNotified)
        putInt("streakNotified", p.streakNotified)
        putLong("lastSummaryDay", p.lastSummaryDay)
        putInt("scaleKgNotified", p.scaleKgNotified)
        putBoolean("goalReachedNotified", p.goalReachedNotified)
        putLong("lastWeighReminderDay", p.lastWeighReminderDay)
        putInt("seenLevel", p.seenLevel)
        putStringSet("seenBadges", p.seenBadges)
        remove("kcalPerKg") // now a constant
    }
}
