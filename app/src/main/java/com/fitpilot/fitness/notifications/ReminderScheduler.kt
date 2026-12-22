package com.fitpilot.fitness.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.fitpilot.fitness.MainActivity
import com.fitpilot.fitness.R
import com.fitpilot.fitness.data.local.NotificationSettings
import com.fitpilot.fitness.data.local.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ReminderType(val channelId: String, val notifId: Int, val cooldownMs: Long) {
    WORKOUT("fitpilot_workout", 101, 12 * 3600_000L),
    WATER("fitpilot_water", 102, 50 * 60_000L),
    MEAL("fitpilot_meal", 103, 3 * 3600_000L),
    CHALLENGE("fitpilot_challenge", 104, 12 * 3600_000L),
    PROGRESS("fitpilot_progress", 105, 24 * 3600_000L),
    MOTIVATION("fitpilot_motivation", 106, 12 * 3600_000L)
}

object ReminderScheduler {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel("fitpilot_workout", "Workout Reminders", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("fitpilot_water", "Hydration Reminders", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel("fitpilot_meal", "Meal Reminders", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel("fitpilot_challenge", "Challenges & Progress", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("fitpilot_progress", "Weekly & Monthly Reports", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("fitpilot_motivation", "Fito Motivation", NotificationManager.IMPORTANCE_DEFAULT)
            )
            nm.createNotificationChannels(channels)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun isQuietHour(settings: NotificationSettings, hourOfDay: Int): Boolean {
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        return if (start < end) {
            hourOfDay in start until end
        } else {
            hourOfDay >= start || hourOfDay < end
        }
    }

    fun scheduleDailyWorkoutReminder(context: Context, settings: NotificationSettings) {
        ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("type", ReminderType.WORKOUT.name)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ReminderType.WORKOUT.notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (settings.globalPaused || !settings.workoutEnabled) {
            alarmManager.cancel(pi)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.workoutHour)
            set(Calendar.MINUTE, settings.workoutMinute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
    }

    suspend fun postReminderIfAllowed(
        context: Context,
        prefs: PreferencesRepository,
        type: ReminderType,
        title: String,
        body: String,
        bypassCooldown: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        val settings = prefs.notificationSettings.first()
        if (settings.globalPaused) return false
        if (settings.snoozedUntilMillis > System.currentTimeMillis()) return false

        val enabled = when (type) {
            ReminderType.WORKOUT -> settings.workoutEnabled
            ReminderType.WATER -> settings.waterEnabled
            ReminderType.MEAL -> settings.mealEnabled
            ReminderType.CHALLENGE -> settings.challengeEnabled
            ReminderType.PROGRESS -> settings.progressEnabled
            ReminderType.MOTIVATION -> settings.motivationEnabled
        }
        if (!enabled) return false

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (!bypassCooldown && isQuietHour(settings, currentHour)) return false

        val lastSent = prefs.getLastNotifiedMillis(type.name)
        val now = System.currentTimeMillis()
        if (!bypassCooldown && (now - lastSent) < type.cooldownMs) return false

        ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, type.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(type.notifId, notification)
        prefs.setLastNotifiedMillis(type.name, now)
        return true
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val typeName = intent.getStringExtra("type") ?: ReminderType.WORKOUT.name
        val type = ReminderType.entries.find { it.name == typeName } ?: ReminderType.WORKOUT
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context.applicationContext)
                ReminderScheduler.postReminderIfAllowed(
                    context = context.applicationContext,
                    prefs = prefs,
                    type = type,
                    title = "SmartFit • اسمارت‌فیت",
                    body = "فیتو منتظر توست! حتی ۱۰ دقیقه حرکت سبک امروزت عالی است."
                )
                if (type == ReminderType.WORKOUT) {
                    val settings = prefs.notificationSettings.first()
                    ReminderScheduler.scheduleDailyWorkoutReminder(context.applicationContext, settings)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
