package com.shmallo.fooddiary.notify

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.ai.AiException
import com.shmallo.fooddiary.ai.OpenAiClient
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.util.Photos
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class MorningWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Notifier.morningSummary(applicationContext)
        Notifier.checkMilestones(applicationContext)
        Notifier.weighInReminder(applicationContext)
        return Result.success()
    }
}

class EveningWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Notifier.eveningReminder(applicationContext)
        return Result.success()
    }
}

/** Fills in calories/macros for one meal in the background (survives closing the app, waits for network). */
class AnalyzeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1)
        val dao = Graph.db.meals()
        val meal = dao.get(id) ?: return Result.success()
        if (meal.calories != null) return Result.success()
        val p = Graph.settings.value
        return try {
            val n = OpenAiClient.analyze(
                p.apiKey, p.model,
                Photos.fileOrNull(applicationContext, meal.photoPath),
                meal.description, meal.weightGrams,
            )
            // re-read in case she edited it meanwhile
            val fresh = dao.get(id) ?: return Result.success()
            if (fresh.calories == null) {
                dao.update(
                    fresh.copy(
                        name = fresh.name?.takeIf { it.isNotBlank() } ?: n.name,
                        calories = n.calories, protein = n.protein, carbs = n.carbs, fat = n.fat,
                        aiState = AiState.DONE, aiNote = n.note,
                    ),
                )
            }
            Notifier.checkMilestones(applicationContext)
            Result.success()
        } catch (e: AiException) {
            // At most 2 retries, and only for failures that cost nothing (see AiException.retryable).
            if (e.retryable && runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                dao.get(id)?.let { dao.update(it.copy(aiState = AiState.ERROR, aiNote = e.message)) }
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_ID = "mealId"
        private const val MAX_RETRIES = 2
    }
}

object Jobs {
    fun scheduleDaily(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        wm.enqueueUniquePeriodicWork(
            "morning", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<MorningWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntil(LocalTime.of(8, 30)), TimeUnit.MILLISECONDS).build(),
        )
        wm.enqueueUniquePeriodicWork(
            "evening", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<EveningWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntil(LocalTime.of(20, 30)), TimeUnit.MILLISECONDS).build(),
        )
    }

    fun analyze(ctx: Context, mealId: Long) {
        val req = OneTimeWorkRequestBuilder<AnalyzeWorker>()
            .setInputData(workDataOf(AnalyzeWorker.KEY_ID to mealId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("analyze-$mealId", ExistingWorkPolicy.REPLACE, req)
    }

    private fun delayUntil(time: LocalTime): Long {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }
}
