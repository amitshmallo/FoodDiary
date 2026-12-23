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
    /** kcal of deficit per kg of body fat (commonly ~7700). */
    val kcalPerKg: Int = 7700,
    /** Deficit is counted from this day on. */
    val startEpochDay: Long = LocalDate.now().toEpochDay(),
    val reminders: Boolean = true,
    // bookkeeping for notifications
    val halfKgNotified: Int = 0,
    val streakNotified: Int = 0,
    val lastSummaryDay: Long = 0,
) {
    val target: Int get() = tdee - goalDeficit
    val startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)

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
            kcalPerKg = sp.getInt("kcalPerKg", d.kcalPerKg),
            startEpochDay = sp.getLong("startEpochDay", d.startEpochDay),
            reminders = sp.getBoolean("reminders", d.reminders),
            halfKgNotified = sp.getInt("halfKgNotified", 0),
            streakNotified = sp.getInt("streakNotified", 0),
            lastSummaryDay = sp.getLong("lastSummaryDay", 0),
        )
    }

    private fun write(p: Prefs) = sp.edit {
        putString("apiKey", p.apiKey)
        putString("model", p.model)
        putInt("tdee", p.tdee)
        putInt("goalDeficit", p.goalDeficit)
        putInt("kcalPerKg", p.kcalPerKg)
        putLong("startEpochDay", p.startEpochDay)
        putBoolean("reminders", p.reminders)
        putInt("halfKgNotified", p.halfKgNotified)
        putInt("streakNotified", p.streakNotified)
        putLong("lastSummaryDay", p.lastSummaryDay)
    }
}
