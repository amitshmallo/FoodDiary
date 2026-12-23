package com.shmallo.fooddiary

import android.content.Context
import com.shmallo.fooddiary.data.AppDatabase
import com.shmallo.fooddiary.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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

    fun init(context: Context) {
        app = context.applicationContext
        db = AppDatabase.create(app)
        settings = Settings(app)
    }
}
