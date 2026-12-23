package com.shmallo.fooddiary.data

import android.annotation.SuppressLint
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
    /** Add workout calories (from her watch) to the day's budget. */
    val countWorkouts: Boolean = true,
    val seenBadges: Set<String> = emptySet(),
    // ---- AI spending (USD). Monthly counters reset when the month changes.
    /** 0 = no limit */
    val monthlyLimitUsd: Double = 0.0,
    /** Her own price per 1M tokens; 0 = use the built-in price for the model. */
    val priceInPerM: Double = 0.0,
    val priceOutPerM: Double = 0.0,
    /** "yyyy-MM" the month counters belong to */
    val usageMonth: String = "",
    val monthCostUsd: Double = 0.0,
    val monthCalls: Int = 0,
    val monthInTokens: Long = 0,
    val monthOutTokens: Long = 0,
    val lastMonthCostUsd: Double = 0.0,
    val totalCostUsd: Double = 0.0,
) {
    val target: Int get() = tdee - goalDeficit
    val startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val goalWeight: Double? get() = goalWeightKg.takeIf { it > 0 }

    companion object {
        const val DEFAULT_MODEL = "gpt-5-mini"
    }
}

/**
 * Tiny SharedPreferences-backed store exposing a StateFlow.
 *
 * The OpenAI API key lives in its own file, secrets.xml, which is excluded from device backups
 * (res/xml/data_extraction_rules.xml, res/xml/full_backup_content.xml). Everything else is in settings.xml.
 */
class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val secrets = context.getSharedPreferences(SECRETS_FILE, Context.MODE_PRIVATE)
    // move an old key first, so the first read already finds it in secrets.xml
    private val state = MutableStateFlow(run { migrateApiKey(); read() })
    val flow: StateFlow<Prefs> = state.asStateFlow()
    val value: Prefs get() = state.value

    init {
        // persist the start day on first launch so it doesn't move every day
        if (!sp.contains("startEpochDay")) write(state.value)
    }

    /** Before 1.2.2 the key was in settings.xml: move it to secrets.xml, then delete the old entry. */
    @SuppressLint("ApplySharedPref") // commit() on purpose: the copy must be on disk before the old entry goes
    private fun migrateApiKey() {
        if (!sp.contains(KEY_API)) return
        val old = sp.getString(KEY_API, "") ?: ""
        if (!secrets.contains(KEY_API) && old.isNotEmpty()) {
            // commit() (synchronous) so the key is safely stored before the old copy is removed
            if (!secrets.edit().putString(KEY_API, old).commit()) return
        }
        sp.edit().remove(KEY_API).commit()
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
            apiKey = secrets.getString(KEY_API, d.apiKey) ?: "",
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
            countWorkouts = sp.getBoolean("countWorkouts", true),
            seenBadges = sp.getStringSet("seenBadges", emptySet())?.toSet() ?: emptySet(),
            monthlyLimitUsd = dbl("monthlyLimitUsd"),
            priceInPerM = dbl("priceInPerM"),
            priceOutPerM = dbl("priceOutPerM"),
            usageMonth = sp.getString("usageMonth", "") ?: "",
            monthCostUsd = dbl("monthCostUsd"),
            monthCalls = sp.getInt("monthCalls", 0),
            monthInTokens = sp.getLong("monthInTokens", 0),
            monthOutTokens = sp.getLong("monthOutTokens", 0),
            lastMonthCostUsd = dbl("lastMonthCostUsd"),
            totalCostUsd = dbl("totalCostUsd"),
        )
    }

    /** Doubles are stored as strings so money doesn't lose precision. */
    private fun dbl(key: String): Double = sp.getString(key, null)?.toDoubleOrNull() ?: 0.0

    private fun write(p: Prefs) {
        if ((secrets.getString(KEY_API, "") ?: "") != p.apiKey) secrets.edit { putString(KEY_API, p.apiKey) }
        writeSettings(p)
    }

    private fun writeSettings(p: Prefs) = sp.edit {
        remove(KEY_API) // lives in secrets.xml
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
        putBoolean("countWorkouts", p.countWorkouts)
        putStringSet("seenBadges", p.seenBadges)
        putString("monthlyLimitUsd", p.monthlyLimitUsd.toString())
        putString("priceInPerM", p.priceInPerM.toString())
        putString("priceOutPerM", p.priceOutPerM.toString())
        putString("usageMonth", p.usageMonth)
        putString("monthCostUsd", p.monthCostUsd.toString())
        putInt("monthCalls", p.monthCalls)
        putLong("monthInTokens", p.monthInTokens)
        putLong("monthOutTokens", p.monthOutTokens)
        putString("lastMonthCostUsd", p.lastMonthCostUsd.toString())
        putString("totalCostUsd", p.totalCostUsd.toString())
        remove("kcalPerKg") // now a constant
        remove("seenLevel") // levels were removed in 1.2.0
    }

    companion object {
        const val SECRETS_FILE = "secrets"
        private const val KEY_API = "apiKey"
    }
}
