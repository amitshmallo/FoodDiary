package com.shmallo.fooddiary

import android.content.Context
import com.shmallo.fooddiary.data.AppDatabase
import com.shmallo.fooddiary.data.Settings
import com.shmallo.fooddiary.stats.Game
import com.shmallo.fooddiary.stats.GameState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/** Poor man's dependency injection: app-wide singletons. */
object Graph {
    lateinit var app: Context
        private set
    lateinit var db: AppDatabase
        private set
    lateinit var settings: Settings
        private set

    /** For fire-and-forget work that must outlive a screen (e.g. milestone checks). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Everything the UI shows (totals, streaks, badges, weight), recomputed whenever data changes. */
    val game: StateFlow<GameState> by lazy {
        combine(db.meals().allFlow(), db.weights().allFlow(), db.trainings().allFlow(), settings.flow) { meals, weights, trainings, prefs ->
            Game.compute(meals, weights, trainings, prefs, LocalDate.now())
        }.flowOn(Dispatchers.Default).stateIn(appScope, SharingStarted.Eagerly, GameState.EMPTY)
    }

    fun init(context: Context) {
        app = context.applicationContext
        db = AppDatabase.create(app)
        settings = Settings(app)
    }
}
