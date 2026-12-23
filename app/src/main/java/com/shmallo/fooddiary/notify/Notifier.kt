package com.shmallo.fooddiary.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.MainActivity
import com.shmallo.fooddiary.R
import com.shmallo.fooddiary.stats.Stats
import com.shmallo.fooddiary.util.kcal
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

object Notifier {
    private const val CH_PROGRESS = "progress"
    private const val CH_REMINDERS = "reminders"
    private val STREAK_MILESTONES = listOf(3, 7, 14, 21, 30, 60, 100, 365)

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_PROGRESS, "Progress & achievements", NotificationManager.IMPORTANCE_DEFAULT),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDERS, "Meal reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun show(ctx: Context, id: Int, title: String, text: String, channel: String = CH_PROGRESS) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }

    /**
     * Fat-loss and streak milestones. Safe to call often: each milestone fires only once.
     * Only finished days count, so a half-logged "today" never triggers a false celebration.
     */
    suspend fun checkMilestones(ctx: Context) {
        val settings = Graph.settings
        val p = settings.value
        val totals = Stats.dayTotals(Graph.db.meals().all())
        val today = LocalDate.now()
        val sum = Stats.summarize(totals, p, p.startDate, today)

        // every 0.5 kg of fat
        val halfKgUnits = (sum.totalDeficit / (p.kcalPerKg / 2.0)).toInt()
        if (halfKgUnits > p.halfKgNotified) {
            val kg = halfKgUnits / 2.0
            val kgText = if (kg % 1.0 == 0.0) "${kg.toInt()} kg" else String.format(Locale.getDefault(), "%.1f kg", kg)
            val title = if (kg % 1.0 == 0.0) "🎉 $kgText of fat burned!" else "🌱 $kgText of fat burned!"
            show(
                ctx, 1000 + halfKgUnits, title,
                "You've built a ${sum.totalDeficit.kcal()} kcal deficit since ${p.startDate}. " +
                    "At ${p.kcalPerKg.kcal()} kcal per kg, that's about $kgText of fat gone. Keep going!",
            )
            settings.update { it.copy(halfKgNotified = halfKgUnits) }
        }

        // streaks
        val streak = Stats.currentStreak(totals, p, today)
        if (streak == 0 && p.streakNotified != 0) settings.update { it.copy(streakNotified = 0) }
        val reached = STREAK_MILESTONES.lastOrNull { streak >= it } ?: 0
        if (reached > settings.value.streakNotified) {
            show(
                ctx, 2000 + reached, "🔥 $reached-day streak!",
                "You hit your ${p.goalDeficit} kcal goal $reached days in a row. Don't break the chain!",
            )
            settings.update { it.copy(streakNotified = reached) }
        }
    }

    /** Morning: how did yesterday go? Once per day. */
    suspend fun morningSummary(ctx: Context) {
        val p = Graph.settings.value
        val today = LocalDate.now()
        if (p.lastSummaryDay == today.toEpochDay()) return
        Graph.settings.update { it.copy(lastSummaryDay = today.toEpochDay()) }
        val y = today.minusDays(1)
        val t = Stats.dayTotals(Graph.db.meals().all())[y] ?: return
        if (!t.complete) return
        val d = Stats.deficit(t, p)
        val (title, text) = when {
            d >= p.goalDeficit -> "✅ Goal hit yesterday" to
                "You ate ${t.kcal.kcal()} kcal, ${d.kcal()} under maintenance (goal ${p.goalDeficit}). Nice work!"
            d > 0 -> "👍 Under maintenance yesterday" to
                "You ate ${t.kcal.kcal()} kcal, ${d.kcal()} under maintenance. ${(p.goalDeficit - d).kcal()} more to hit the goal next time."
            else -> "💪 Fresh start today" to
                "Yesterday was ${abs(d).kcal()} kcal over maintenance. One day doesn't undo your progress, today's a new one."
        }
        show(ctx, 3000, title, text)
    }

    /** Evening: nudge if nothing was logged today. */
    suspend fun eveningReminder(ctx: Context) {
        val p = Graph.settings.value
        if (!p.reminders) return
        val t = Stats.dayTotals(Graph.db.meals().all())[LocalDate.now()]
        if (t == null || t.meals == 0) {
            show(ctx, 4000, "🍴 Log today's meals", "Nothing logged for today yet. Snap a photo or add it from memory.", CH_REMINDERS)
        } else if (t.unknown > 0) {
            show(ctx, 4001, "🍴 Finish today's log", "${t.unknown} meal(s) today still need calories.", CH_REMINDERS)
        }
    }
}
