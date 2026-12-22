package com.fitpilot.fitness.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "fit_pilot_prefs")

data class NotificationSettings(
    val workoutEnabled: Boolean = true,
    val workoutHour: Int = 18,
    val workoutMinute: Int = 0,
    val waterEnabled: Boolean = true,
    val waterIntervalHours: Int = 2,
    val mealEnabled: Boolean = false,
    val challengeEnabled: Boolean = true,
    val progressEnabled: Boolean = true,
    val motivationEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val globalPaused: Boolean = false,
    val snoozedUntilMillis: Long = 0L
)

data class VoiceSettings(
    val audioEnabled: Boolean = true,
    val voiceGender: String = "FEMALE", // FEMALE or MALE
    val speechRate: Float = 1.0f
)

data class SmartFitOnboardingProfile(
    val gender: String = "PREFER_NOT_TO_SAY", // MALE, FEMALE, PREFER_NOT_TO_SAY
    val motivationsCsv: String = "",
    val barriersCsv: String = "",
    val sleepHabit: String = "BALANCED", // SHORT, BALANCED, GOOD
    val nutritionHabit: String = "BALANCED", // IRREGULAR, BALANCED, HIGH_PROTEIN
    val sittingHours: String = "4_TO_6", // UNDER_4, 4_TO_6, OVER_6
    val daysPerWeek: Int = 4,
    val targetMusclesCsv: String = "",
    val difficultyPreference: String = "ADAPTIVE" // GENTLE, ADAPTIVE, CHALLENGING
)

data class MemorySettings(
    val persistentMemoryEnabled: Boolean = true,
    val allowHealthMemoryStorage: Boolean = false,
    val allowAiMemorySharing: Boolean = true,
    val activeMemoryOwnerKey: String = "local_user_1",
    val activeConversationId: Long = 0L
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val WORKOUT_ENABLED = booleanPreferencesKey("notif_workout")
        val WORKOUT_HOUR = intPreferencesKey("notif_workout_hour")
        val WORKOUT_MINUTE = intPreferencesKey("notif_workout_minute")
        val WATER_ENABLED = booleanPreferencesKey("notif_water")
        val WATER_INTERVAL = intPreferencesKey("notif_water_interval")
        val MEAL_ENABLED = booleanPreferencesKey("notif_meal")
        val CHALLENGE_ENABLED = booleanPreferencesKey("notif_challenge")
        val PROGRESS_ENABLED = booleanPreferencesKey("notif_progress")
        val MOTIVATION_ENABLED = booleanPreferencesKey("notif_motivation")
        val QUIET_START = intPreferencesKey("notif_quiet_start")
        val QUIET_END = intPreferencesKey("notif_quiet_end")
        val GLOBAL_PAUSED = booleanPreferencesKey("notif_global_paused")
        val SNOOZED_UNTIL = longPreferencesKey("notif_snoozed_until")
        val VOICE_AUDIO = booleanPreferencesKey("voice_audio_enabled")
        val VOICE_GENDER = stringPreferencesKey("voice_gender")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val STEP_SENSOR_BASELINE = intPreferencesKey("step_sensor_baseline")
        val STEP_SENSOR_BASELINE_DAY = longPreferencesKey("step_sensor_baseline_day")
        val LAST_HYDRATION_XP_DAY = longPreferencesKey("last_hydration_xp_day")
        val WEEKLY_SCHEDULE_APPROVED = booleanPreferencesKey("weekly_schedule_approved")
        val SF_GENDER = stringPreferencesKey("sf_gender")
        val SF_MOTIVATIONS = stringPreferencesKey("sf_motivations")
        val SF_BARRIERS = stringPreferencesKey("sf_barriers")
        val SF_SLEEP_HABIT = stringPreferencesKey("sf_sleep_habit")
        val SF_NUTRITION_HABIT = stringPreferencesKey("sf_nutrition_habit")
        val SF_SITTING_HOURS = stringPreferencesKey("sf_sitting_hours")
        val SF_DAYS_PER_WEEK = intPreferencesKey("sf_days_per_week")
        val SF_TARGET_MUSCLES = stringPreferencesKey("sf_target_muscles")
        val SF_DIFFICULTY_PREF = stringPreferencesKey("sf_difficulty_pref")
        val MEMORY_ENABLED = booleanPreferencesKey("fito_memory_enabled")
        val MEMORY_HEALTH_CONSENT = booleanPreferencesKey("fito_memory_health_consent")
        val MEMORY_AI_SHARING_CONSENT = booleanPreferencesKey("fito_memory_ai_sharing_consent")
        val MEMORY_OWNER_KEY = stringPreferencesKey("fito_memory_owner_key")
        val ACTIVE_CONVERSATION_ID = longPreferencesKey("fito_active_conversation_id")
        val LAST_NOTIFIED_PREFIX = "last_notified_"
    }

    val notificationSettings: Flow<NotificationSettings> = context.dataStore.data.map { prefs ->
        NotificationSettings(
            workoutEnabled = prefs[Keys.WORKOUT_ENABLED] ?: true,
            workoutHour = prefs[Keys.WORKOUT_HOUR] ?: 18,
            workoutMinute = prefs[Keys.WORKOUT_MINUTE] ?: 0,
            waterEnabled = prefs[Keys.WATER_ENABLED] ?: true,
            waterIntervalHours = prefs[Keys.WATER_INTERVAL] ?: 2,
            mealEnabled = prefs[Keys.MEAL_ENABLED] ?: false,
            challengeEnabled = prefs[Keys.CHALLENGE_ENABLED] ?: true,
            progressEnabled = prefs[Keys.PROGRESS_ENABLED] ?: true,
            motivationEnabled = prefs[Keys.MOTIVATION_ENABLED] ?: true,
            quietStartHour = prefs[Keys.QUIET_START] ?: 22,
            quietEndHour = prefs[Keys.QUIET_END] ?: 7,
            globalPaused = prefs[Keys.GLOBAL_PAUSED] ?: false,
            snoozedUntilMillis = prefs[Keys.SNOOZED_UNTIL] ?: 0L
        )
    }

    val voiceSettings: Flow<VoiceSettings> = context.dataStore.data.map { prefs ->
        VoiceSettings(
            audioEnabled = prefs[Keys.VOICE_AUDIO] ?: true,
            voiceGender = prefs[Keys.VOICE_GENDER] ?: "FEMALE",
            speechRate = prefs[Keys.VOICE_RATE] ?: 1.0f
        )
    }

    val onboardingProfile: Flow<SmartFitOnboardingProfile> = context.dataStore.data.map { prefs ->
        SmartFitOnboardingProfile(
            gender = prefs[Keys.SF_GENDER] ?: "PREFER_NOT_TO_SAY",
            motivationsCsv = prefs[Keys.SF_MOTIVATIONS] ?: "",
            barriersCsv = prefs[Keys.SF_BARRIERS] ?: "",
            sleepHabit = prefs[Keys.SF_SLEEP_HABIT] ?: "BALANCED",
            nutritionHabit = prefs[Keys.SF_NUTRITION_HABIT] ?: "BALANCED",
            sittingHours = prefs[Keys.SF_SITTING_HOURS] ?: "4_TO_6",
            daysPerWeek = prefs[Keys.SF_DAYS_PER_WEEK] ?: 4,
            targetMusclesCsv = prefs[Keys.SF_TARGET_MUSCLES] ?: "",
            difficultyPreference = prefs[Keys.SF_DIFFICULTY_PREF] ?: "ADAPTIVE"
        )
    }

    suspend fun updateOnboardingProfile(profile: SmartFitOnboardingProfile) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SF_GENDER] = profile.gender
            prefs[Keys.SF_MOTIVATIONS] = profile.motivationsCsv
            prefs[Keys.SF_BARRIERS] = profile.barriersCsv
            prefs[Keys.SF_SLEEP_HABIT] = profile.sleepHabit
            prefs[Keys.SF_NUTRITION_HABIT] = profile.nutritionHabit
            prefs[Keys.SF_SITTING_HOURS] = profile.sittingHours
            prefs[Keys.SF_DAYS_PER_WEEK] = profile.daysPerWeek.coerceIn(1, 7)
            prefs[Keys.SF_TARGET_MUSCLES] = profile.targetMusclesCsv
            prefs[Keys.SF_DIFFICULTY_PREF] = profile.difficultyPreference
        }
    }

    val memorySettings: Flow<MemorySettings> = context.dataStore.data.map { prefs ->
        MemorySettings(
            persistentMemoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            allowHealthMemoryStorage = prefs[Keys.MEMORY_HEALTH_CONSENT] ?: false,
            allowAiMemorySharing = prefs[Keys.MEMORY_AI_SHARING_CONSENT] ?: true,
            activeMemoryOwnerKey = prefs[Keys.MEMORY_OWNER_KEY]?.takeIf { it.isNotBlank() } ?: "local_user_1",
            activeConversationId = prefs[Keys.ACTIVE_CONVERSATION_ID] ?: 0L
        )
    }

    suspend fun getMemorySettingsOnce(): MemorySettings = memorySettings.first()

    suspend fun updateMemorySettings(settings: MemorySettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEMORY_ENABLED] = settings.persistentMemoryEnabled
            prefs[Keys.MEMORY_HEALTH_CONSENT] = settings.allowHealthMemoryStorage
            prefs[Keys.MEMORY_AI_SHARING_CONSENT] = settings.allowAiMemorySharing
            prefs[Keys.MEMORY_OWNER_KEY] = settings.activeMemoryOwnerKey.ifBlank { "local_user_1" }
            prefs[Keys.ACTIVE_CONVERSATION_ID] = settings.activeConversationId
        }
    }

    suspend fun setActiveConversationId(conversationId: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CONVERSATION_ID] = conversationId
        }
    }

    suspend fun setMemoryOwnerKey(ownerKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEMORY_OWNER_KEY] = ownerKey.ifBlank { "local_user_1" }
            prefs[Keys.ACTIVE_CONVERSATION_ID] = 0L
        }
    }

    suspend fun updateNotificationSettings(settings: NotificationSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WORKOUT_ENABLED] = settings.workoutEnabled
            prefs[Keys.WORKOUT_HOUR] = settings.workoutHour
            prefs[Keys.WORKOUT_MINUTE] = settings.workoutMinute
            prefs[Keys.WATER_ENABLED] = settings.waterEnabled
            prefs[Keys.WATER_INTERVAL] = settings.waterIntervalHours
            prefs[Keys.MEAL_ENABLED] = settings.mealEnabled
            prefs[Keys.CHALLENGE_ENABLED] = settings.challengeEnabled
            prefs[Keys.PROGRESS_ENABLED] = settings.progressEnabled
            prefs[Keys.MOTIVATION_ENABLED] = settings.motivationEnabled
            prefs[Keys.QUIET_START] = settings.quietStartHour
            prefs[Keys.QUIET_END] = settings.quietEndHour
            prefs[Keys.GLOBAL_PAUSED] = settings.globalPaused
            prefs[Keys.SNOOZED_UNTIL] = settings.snoozedUntilMillis
        }
    }

    suspend fun updateVoiceSettings(settings: VoiceSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_AUDIO] = settings.audioEnabled
            prefs[Keys.VOICE_GENDER] = settings.voiceGender
            prefs[Keys.VOICE_RATE] = settings.speechRate.coerceIn(0.6f, 1.5f)
        }
    }

    suspend fun getLastNotifiedMillis(channelType: String): Long {
        val prefs = context.dataStore.data.first()
        return prefs[longPreferencesKey("${Keys.LAST_NOTIFIED_PREFIX}$channelType")] ?: 0L
    }

    suspend fun setLastNotifiedMillis(channelType: String, timeMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[longPreferencesKey("${Keys.LAST_NOTIFIED_PREFIX}$channelType")] = timeMillis
        }
    }

    suspend fun getAndUpdateDailySensorSteps(totalSinceBoot: Int, epochDay: Long): Int {
        var computedToday = 0
        context.dataStore.edit { prefs ->
            val savedDay = prefs[Keys.STEP_SENSOR_BASELINE_DAY] ?: -1L
            var baseline = prefs[Keys.STEP_SENSOR_BASELINE] ?: totalSinceBoot
            if (savedDay != epochDay || totalSinceBoot < baseline) {
                baseline = totalSinceBoot
                prefs[Keys.STEP_SENSOR_BASELINE_DAY] = epochDay
                prefs[Keys.STEP_SENSOR_BASELINE] = baseline
            }
            computedToday = (totalSinceBoot - baseline).coerceAtLeast(0)
        }
        return computedToday
    }

    val scheduleApproved: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.WEEKLY_SCHEDULE_APPROVED] ?: false
    }

    suspend fun setScheduleApproved(approved: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEEKLY_SCHEDULE_APPROVED] = approved
        }
    }

    /**
     * Atomically marks today's hydration XP reward as claimed; returns true only on first claim for [epochDay].
     */
    suspend fun claimDailyHydrationReward(epochDay: Long): Boolean {
        var claimedNow = false
        context.dataStore.edit { prefs ->
            val lastDay = prefs[Keys.LAST_HYDRATION_XP_DAY] ?: -1L
            if (lastDay != epochDay) {
                prefs[Keys.LAST_HYDRATION_XP_DAY] = epochDay
                claimedNow = true
            }
        }
        return claimedNow
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
