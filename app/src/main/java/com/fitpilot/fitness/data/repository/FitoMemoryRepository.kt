package com.fitpilot.fitness.data.repository

import androidx.room.withTransaction
import com.fitpilot.fitness.data.local.*
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.security.CryptoManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DecryptedFitoMemory(
    val id: Long,
    val ownerKey: String,
    val category: String,
    val memoryKey: String,
    val title: String,
    val value: String,
    val source: String,
    val isHealthSensitive: Boolean,
    val isActive: Boolean,
    val supersededById: Long?,
    val confidence: Float,
    val createdAt: Long,
    val updatedAt: Long,
    val lastReferencedAt: Long
)

data class DecryptedConversation(
    val id: Long,
    val ownerKey: String,
    val title: String,
    val summary: String,
    val openQuestions: List<String>,
    val startedAt: Long,
    val updatedAt: Long,
    val messageCount: Int
)

data class DecryptedChatMessage(
    val id: Long,
    val conversationId: Long,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long
)

data class DecryptedWorkoutMemory(
    val id: Long,
    val ownerKey: String,
    val exerciseId: String,
    val exerciseName: String,
    val eventType: String,
    val details: String,
    val epochDay: Long,
    val createdAt: Long
)

data class ExtractedMemoryCandidate(
    val category: String,
    val memoryKey: String,
    val title: String,
    val value: String,
    val isHealthSensitive: Boolean = false,
    val trackHistory: Boolean = false,
    val isExplicitCorrection: Boolean = false,
    val confidence: Float = 0.9f
)

class MemoryReadException(
    val errorCode: String,
    override val message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

data class RetrievedMemoryBundle(
    val contextText: String,
    val referencedMemoryIds: List<Long>,
    val activeMemoryCount: Int,
    val includedPreviousSummaries: Int,
    val includedWorkoutEvents: Int
)

class FitoMemoryRepository(
    private val db: FitPilotDatabase,
    private val prefs: PreferencesRepository,
    private val crypto: CryptoManager,
    private val contextBuilder: FitoMemoryContextBuilder = FitoMemoryContextBuilder()
) {
    private val memoryDao = db.fitoMemoryDao()
    private val conversationDao = db.fitoConversationDao()
    private val messageDao = db.fitoChatMessageDao()
    private val workoutMemoryDao = db.fitoWorkoutMemoryDao()

    companion object {
        private val HISTORICAL_CATEGORIES = setOf(
            MemoryCategory.INJURY,
            MemoryCategory.RESTRICTION,
            MemoryCategory.INTENSITY,
            MemoryCategory.GOAL
        )
        private val HISTORICAL_KEYS = setOf(
            "weight_kg", "height_cm", "experience", "goal", "preferred_intensity", "fitness_level"
        )
        private const val MAX_CONTEXT_CHARS = 1800
    }

    fun observeActiveMemories(ownerKey: String): Flow<List<DecryptedFitoMemory>> =
        memoryDao.observeActiveForOwner(ownerKey).map { list -> list.map(::decryptMemory) }

    fun observeAllMemories(ownerKey: String): Flow<List<DecryptedFitoMemory>> =
        memoryDao.observeAllForOwner(ownerKey).map { list -> list.map(::decryptMemory) }

    fun observeConversations(ownerKey: String): Flow<List<DecryptedConversation>> =
        conversationDao.observeForOwner(ownerKey).map { list -> list.map(::decryptConversation) }

    fun observeMessages(conversationId: Long, ownerKey: String): Flow<List<DecryptedChatMessage>> =
        messageDao.observeMessages(conversationId, ownerKey).map { list ->
            list.map {
                DecryptedChatMessage(
                    id = it.id,
                    conversationId = it.conversationId,
                    isUser = it.isUser,
                    text = crypto.decryptLocal(it.encryptedText),
                    timestamp = it.timestamp
                )
            }
        }

    fun observeWorkoutMemories(ownerKey: String): Flow<List<DecryptedWorkoutMemory>> =
        workoutMemoryDao.observeRecentForOwner(ownerKey).map { list -> list.map(::decryptWorkoutMemory) }

    suspend fun getActiveMemoriesOnce(ownerKey: String): List<DecryptedFitoMemory> =
        memoryDao.getActiveForOwnerOnce(ownerKey).map(::decryptMemory)

    suspend fun getMemoryHistory(ownerKey: String, memoryKey: String): List<DecryptedFitoMemory> =
        memoryDao.getHistoryForKey(ownerKey, normalizeKey(memoryKey)).map(::decryptMemory)

    /**
     * Inserts or updates a persistent memory with strict owner isolation, deduplication,
     * historical preservation for tracked metrics/symptoms, and explicit consent gating.
     */
    suspend fun upsertMemory(
        ownerKey: String,
        category: String,
        memoryKey: String,
        title: String,
        value: String,
        source: String = MemorySource.CHAT,
        isHealthSensitive: Boolean = false,
        trackHistory: Boolean = false,
        confidence: Float = 1.0f,
        bypassEnabledCheckForUserEdit: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        val cleanOwner = ownerKey.trim().ifBlank { return null }
        val cleanKey = normalizeKey(memoryKey)
        val cleanValue = value.trim()
        val cleanTitle = title.trim().ifBlank { cleanKey }
        if (cleanKey.isBlank() || cleanValue.isBlank()) return null

        val settings = prefs.getMemorySettingsOnce()
        if (!settings.persistentMemoryEnabled && !bypassEnabledCheckForUserEdit && source != MemorySource.USER_EDIT) {
            return null
        }
        val sensitive = isHealthSensitive || category == MemoryCategory.INJURY || category == MemoryCategory.RESTRICTION
        if (sensitive && !settings.allowHealthMemoryStorage) {
            // Respect explicit consent for storing sensitive health/injury memories
            return null
        }

        val shouldArchiveChange = trackHistory || category in HISTORICAL_CATEGORIES || cleanKey in HISTORICAL_KEYS

        return db.withTransaction {
            val existing = memoryDao.getActiveByKey(cleanOwner, cleanKey)
            if (existing != null) {
                val existingValue = crypto.decryptLocalResult(existing.encryptedValue).getOrDefault("").trim()
                if (existingValue.equals(cleanValue, ignoreCase = true) && existing.title == cleanTitle) {
                    // Exact duplicate — refresh timestamp only, never insert duplicate row
                    memoryDao.update(
                        existing.copy(
                            lastReferencedAt = nowMillis,
                            confidence = maxOf(existing.confidence, confidence)
                        )
                    )
                    return@withTransaction existing.id
                }
                if (shouldArchiveChange) {
                    val insertedId = memoryDao.insert(
                        FitoMemoryEntity(
                            ownerKey = cleanOwner,
                            category = category,
                            memoryKey = cleanKey,
                            title = cleanTitle,
                            encryptedValue = crypto.encryptLocal(cleanValue),
                            source = source,
                            isHealthSensitive = sensitive,
                            isActive = true,
                            confidence = confidence,
                            createdAt = nowMillis,
                            updatedAt = nowMillis,
                            lastReferencedAt = nowMillis
                        )
                    )
                    memoryDao.update(
                        existing.copy(
                            isActive = false,
                            supersededById = insertedId,
                            updatedAt = nowMillis
                        )
                    )
                    return@withTransaction insertedId
                } else {
                    memoryDao.update(
                        existing.copy(
                            category = category,
                            title = cleanTitle,
                            encryptedValue = crypto.encryptLocal(cleanValue),
                            source = source,
                            isHealthSensitive = sensitive,
                            confidence = confidence,
                            updatedAt = nowMillis,
                            lastReferencedAt = nowMillis
                        )
                    )
                    return@withTransaction existing.id
                }
            } else {
                memoryDao.insert(
                    FitoMemoryEntity(
                        ownerKey = cleanOwner,
                        category = category,
                        memoryKey = cleanKey,
                        title = cleanTitle,
                        encryptedValue = crypto.encryptLocal(cleanValue),
                        source = source,
                        isHealthSensitive = sensitive,
                        isActive = true,
                        confidence = confidence,
                        createdAt = nowMillis,
                        updatedAt = nowMillis,
                        lastReferencedAt = nowMillis
                    )
                )
            }
        }
    }

    suspend fun updateMemoryById(
        id: Long,
        ownerKey: String,
        newTitle: String,
        newValue: String
    ): Boolean {
        val existing = memoryDao.getByIdForOwner(id, ownerKey) ?: return false
        val cleanTitle = newTitle.trim().ifBlank { existing.title }
        val cleanValue = newValue.trim()
        if (cleanValue.isBlank()) return false
        val now = System.currentTimeMillis()
        memoryDao.update(
            existing.copy(
                title = cleanTitle,
                encryptedValue = crypto.encryptLocal(cleanValue),
                source = MemorySource.USER_EDIT,
                updatedAt = now,
                lastReferencedAt = now
            )
        )
        return true
    }

    suspend fun deleteMemory(id: Long, ownerKey: String) {
        memoryDao.deleteByIdForOwner(id, ownerKey)
    }

    suspend fun clearConversationMemory(ownerKey: String) {
        db.withTransaction {
            messageDao.clearForOwner(ownerKey)
            conversationDao.clearForOwner(ownerKey)
            memoryDao.deleteBySourceForOwner(ownerKey, MemorySource.CHAT)
        }
        prefs.setActiveConversationId(0L)
    }

    suspend fun clearAllMemoriesForOwner(ownerKey: String) {
        db.withTransaction {
            messageDao.clearForOwner(ownerKey)
            conversationDao.clearForOwner(ownerKey)
            workoutMemoryDao.clearForOwner(ownerKey)
            memoryDao.clearForOwner(ownerKey)
        }
        prefs.setActiveConversationId(0L)
    }

    suspend fun syncProfileSnapshotToMemory(
        ownerKey: String,
        profile: UserProfileEntity,
        measurements: BodyMeasurements,
        onboardingProfile: SmartFitOnboardingProfile,
        activeInjuries: List<DecryptedInjury>,
        source: String = MemorySource.PROFILE
    ) {
        val settings = prefs.getMemorySettingsOnce()
        if (!settings.persistentMemoryEnabled) return

        upsertMemory(ownerKey, MemoryCategory.PROFILE, "user_age", "Age", "${profile.ageYears}", source)
        upsertMemory(ownerKey, MemoryCategory.GOAL, "goal", "Fitness goal", profile.goal, source, trackHistory = true)
        upsertMemory(ownerKey, MemoryCategory.PROFILE, "experience", "Experience level", profile.experience, source, trackHistory = true)
        upsertMemory(ownerKey, MemoryCategory.PREFERENCE, "lifestyle", "Lifestyle", profile.lifestyle, source)
        upsertMemory(ownerKey, MemoryCategory.PREFERENCE, "activity_level", "Activity level", profile.activityLevel, source)
        upsertMemory(ownerKey, MemoryCategory.PREFERENCE, "available_minutes", "Session duration", "${profile.availableMinutesPerDay} min/day", source)
        upsertMemory(ownerKey, MemoryCategory.PREFERENCE, "days_per_week", "Training frequency", "${onboardingProfile.daysPerWeek} days/week", source)
        upsertMemory(ownerKey, MemoryCategory.INTENSITY, "preferred_intensity", "Preferred intensity", onboardingProfile.difficultyPreference, source, trackHistory = true)
        upsertMemory(ownerKey, MemoryCategory.NUTRITION, "nutrition_habit", "Nutrition preference", onboardingProfile.nutritionHabit, source)
        upsertMemory(ownerKey, MemoryCategory.HABIT, "sleep_habit", "Sleep habit", onboardingProfile.sleepHabit, source)
        upsertMemory(ownerKey, MemoryCategory.HABIT, "sitting_hours", "Daily sitting time", onboardingProfile.sittingHours, source)
        if (onboardingProfile.targetMusclesCsv.isNotBlank()) {
            upsertMemory(ownerKey, MemoryCategory.GOAL, "target_muscles", "Target muscle groups", onboardingProfile.targetMusclesCsv, source)
        }
        if (onboardingProfile.motivationsCsv.isNotBlank()) {
            upsertMemory(ownerKey, MemoryCategory.PREFERENCE, "motivations", "Motivations", onboardingProfile.motivationsCsv, source)
        }
        if (onboardingProfile.barriersCsv.isNotBlank()) {
            upsertMemory(ownerKey, MemoryCategory.PREFERENCE, "barriers", "Training barriers", onboardingProfile.barriersCsv, source)
        }
        measurements.heightCm?.let {
            upsertMemory(ownerKey, MemoryCategory.PROFILE, "height_cm", "Height", "${"%.1f".format(Locale.US, it)} cm", source, trackHistory = true)
        }
        measurements.weightKg?.let {
            upsertMemory(ownerKey, MemoryCategory.PROFILE, "weight_kg", "Weight", "${"%.1f".format(Locale.US, it)} kg", source, trackHistory = true)
        }
        if (settings.allowHealthMemoryStorage) {
            activeInjuries.forEach { inj ->
                val zoneName = BodyZone.entries.find { it.id == inj.entity.bodyZoneId }?.titleEn ?: inj.entity.bodyZoneId
                val detail = "severity ${inj.entity.severity}/10 (${inj.entity.painContext})${if (inj.notes.isNotBlank()) ": ${inj.notes}" else ""}"
                upsertMemory(
                    ownerKey = ownerKey,
                    category = MemoryCategory.INJURY,
                    memoryKey = "injury:${inj.entity.bodyZoneId}",
                    title = "Limitation: $zoneName",
                    value = detail,
                    source = source,
                    isHealthSensitive = true,
                    trackHistory = true
                )
            }
        }
    }

    // --- Conversations & Message Persistence ---

    suspend fun getOrCreateActiveConversation(ownerKey: String, defaultTitle: String = "Fito Session"): Long {
        val settings = prefs.getMemorySettingsOnce()
        if (settings.activeConversationId > 0L) {
            val existing = conversationDao.getByIdForOwner(settings.activeConversationId, ownerKey)
            if (existing != null) return existing.id
        }
        val recent = conversationDao.getRecentForOwner(ownerKey, limit = 1).firstOrNull()
        if (recent != null) {
            prefs.setActiveConversationId(recent.id)
            return recent.id
        }
        return startNewConversation(ownerKey, defaultTitle)
    }

    suspend fun startNewConversation(ownerKey: String, title: String = "Fito Session"): Long {
        val now = System.currentTimeMillis()
        val id = conversationDao.insert(
            FitoConversationEntity(
                ownerKey = ownerKey,
                title = title.take(60),
                startedAt = now,
                updatedAt = now,
                messageCount = 0
            )
        )
        prefs.setActiveConversationId(id)
        return id
    }

    suspend fun appendChatMessage(
        ownerKey: String,
        conversationId: Long,
        isUser: Boolean,
        text: String,
        timestamp: Long = System.currentTimeMillis()
    ): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return 0L
        val msgId = messageDao.insert(
            FitoChatMessageEntity(
                conversationId = conversationId,
                ownerKey = ownerKey,
                isUser = isUser,
                encryptedText = crypto.encryptLocal(clean),
                timestamp = timestamp
            )
        )
        val conv = conversationDao.getByIdForOwner(conversationId, ownerKey)
        if (conv != null) {
            val isDefaultTitle = conv.title in setOf(
                "Fito Session", "New Fito Session", "گفت‌وگو با فیتو", "گفت‌وگوی جدید با فیتو"
            )
            val updatedTitle = if (conv.messageCount == 0 && isUser && isDefaultTitle) {
                clean.take(44).let { if (clean.length > 44) "$it…" else it }
            } else conv.title
            conversationDao.update(
                conv.copy(
                    title = updatedTitle,
                    updatedAt = timestamp,
                    messageCount = conv.messageCount + 1
                )
            )
        }
        refreshConversationSummaryLocally(ownerKey, conversationId)
        return msgId
    }

    suspend fun getConversationMessages(conversationId: Long, ownerKey: String): List<DecryptedChatMessage> =
        messageDao.getMessagesOnce(conversationId, ownerKey).map {
            DecryptedChatMessage(
                id = it.id,
                conversationId = it.conversationId,
                isUser = it.isUser,
                text = crypto.decryptLocal(it.encryptedText),
                timestamp = it.timestamp
            )
        }

    suspend fun updateConversationSummary(
        ownerKey: String,
        conversationId: Long,
        summary: String,
        openQuestions: List<String> = emptyList()
    ) {
        val conv = conversationDao.getByIdForOwner(conversationId, ownerKey) ?: return
        val qArr = JSONArray().apply { openQuestions.take(5).forEach { put(it.trim()) } }
        conversationDao.update(
            conv.copy(
                encryptedSummary = crypto.encryptLocal(summary.trim().take(500)),
                encryptedOpenQuestionsJson = crypto.encryptLocal(qArr.toString()),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun refreshConversationSummaryLocally(ownerKey: String, conversationId: Long) {
        val messages = getConversationMessages(conversationId, ownerKey)
        if (messages.isEmpty()) return
        val userTopics = messages.filter { it.isUser }.map { it.text.replace('\n', ' ').trim() }
        val openQs = userTopics.filter { it.contains("?") || it.contains("؟") }.takeLast(2).map { it.take(90) }
        val summaryLines = buildList {
            if (userTopics.isNotEmpty()) {
                add("User discussed: ${userTopics.takeLast(3).joinToString(" | ") { it.take(80) }}")
            }
            messages.lastOrNull { !it.isUser }?.let { lastReply ->
                add("Latest Fito advice: ${lastReply.text.replace('\n', ' ').take(120)}")
            }
        }
        updateConversationSummary(ownerKey, conversationId, summaryLines.joinToString(" ; "), openQs)
    }

    // --- Workout Memory ---

    suspend fun recordWorkoutMemoryEvent(
        ownerKey: String,
        exerciseId: String,
        exerciseName: String,
        eventType: String,
        details: String,
        epochDay: Long = currentLocalEpochDay(),
        isHealthSensitive: Boolean = false
    ): Long? {
        val settings = prefs.getMemorySettingsOnce()
        if (!settings.persistentMemoryEnabled) return null
        val sensitive = isHealthSensitive || eventType == WorkoutMemoryEventType.DISCOMFORT
        if (sensitive && !settings.allowHealthMemoryStorage) return null

        val insertedId = workoutMemoryDao.insert(
            FitoWorkoutMemoryEntity(
                ownerKey = ownerKey,
                exerciseId = exerciseId.ifBlank { "*" },
                exerciseName = exerciseName.trim().ifBlank { "Workout" },
                eventType = eventType,
                encryptedDetails = crypto.encryptLocal(details.trim()),
                epochDay = epochDay,
                createdAt = System.currentTimeMillis()
            )
        )

        // Promote important recurring signals into structured user memory (deduplicated)
        when (eventType) {
            WorkoutMemoryEventType.DISLIKED -> upsertMemory(
                ownerKey = ownerKey,
                category = MemoryCategory.EXERCISE_FEEDBACK,
                memoryKey = "disliked_exercise:${normalizeKey(exerciseId.ifBlank { exerciseName })}",
                title = "Disliked exercise: $exerciseName",
                value = details.ifBlank { "User prefers to avoid or swap $exerciseName" },
                source = MemorySource.WORKOUT
            )
            WorkoutMemoryEventType.DISCOMFORT -> upsertMemory(
                ownerKey = ownerKey,
                category = MemoryCategory.INJURY,
                memoryKey = "discomfort_exercise:${normalizeKey(exerciseId.ifBlank { exerciseName })}",
                title = "Discomfort during $exerciseName",
                value = details,
                source = MemorySource.WORKOUT,
                isHealthSensitive = true,
                trackHistory = true
            )
            WorkoutMemoryEventType.DIFFICULTY_CHANGE -> upsertMemory(
                ownerKey = ownerKey,
                category = MemoryCategory.INTENSITY,
                memoryKey = "exercise_difficulty:${normalizeKey(exerciseId.ifBlank { exerciseName })}",
                title = "Difficulty adjustment: $exerciseName",
                value = details,
                source = MemorySource.WORKOUT,
                trackHistory = true
            )
        }
        return insertedId
    }

    suspend fun recordCompletedWorkoutSummary(
        ownerKey: String,
        titleEn: String,
        category: String,
        durationSeconds: Int,
        perceivedFatigue: Int,
        setsSummaryJson: String
    ) {
        val details = buildString {
            append("$category, ${durationSeconds / 60}m, fatigue=$perceivedFatigue/5")
            try {
                val arr = JSONArray(setsSummaryJson)
                val items = (0 until minOf(arr.length(), 4)).map { i ->
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id")
                    val exName = ExerciseCatalog.findById(id)?.nameEn ?: id
                    "$exName ${o.optInt("sets", 1)}x${o.optInt("reps", 10)}"
                }
                if (items.isNotEmpty()) append(" | ${items.joinToString(", ")}")
            } catch (_: Exception) {
                // Keep concise session metrics even if summary JSON is minimal
            }
        }
        recordWorkoutMemoryEvent(
            ownerKey = ownerKey,
            exerciseId = "*",
            exerciseName = titleEn,
            eventType = WorkoutMemoryEventType.COMPLETED,
            details = details
        )
    }

    // --- Deterministic Local Fact Extractor (works offline & bilingual FA/EN) ---

    fun extractFactsLocally(message: String): List<ExtractedMemoryCandidate> {
        val normalized = normalizeDigits(message)
        val lower = normalized.lowercase()
        val found = mutableListOf<ExtractedMemoryCandidate>()

        // Equipment
        val equipmentFound = mutableListOf<String>()
        if (containsAny(lower, "no equipment", "bodyweight only", "بدون تجهیزات", "بدون وسیله")) {
            equipmentFound.add("no equipment (bodyweight only)")
        }
        if (containsAny(lower, "dumbbell", "دمبل")) equipmentFound.add("dumbbells")
        if (containsAny(lower, "resistance band", "band", "کش ورزشی", "کش")) equipmentFound.add("resistance band")
        if (containsAny(lower, "yoga mat", "mat", "مت یوگا", "زیرانداز")) equipmentFound.add("yoga mat")
        if (containsAny(lower, "kettlebell", "کتل‌بل", "کتل بل")) equipmentFound.add("kettlebell")
        if (containsAny(lower, "pull-up bar", "بارفیکس")) equipmentFound.add("pull-up bar")
        if (containsAny(lower, "barbell", "هالتر")) equipmentFound.add("barbell")
        if (equipmentFound.isNotEmpty()) {
            found.add(
                ExtractedMemoryCandidate(
                    category = MemoryCategory.EQUIPMENT,
                    memoryKey = "available_equipment",
                    title = "Available equipment",
                    value = equipmentFound.distinct().joinToString(", ")
                )
            )
        }

        // Preferred intensity
        when {
            containsAny(lower, "gentle", "light workout", "easy pace", "ملایم", "سبک", "آروم") ->
                found.add(ExtractedMemoryCandidate(MemoryCategory.INTENSITY, "preferred_intensity", "Preferred intensity", "GENTLE", trackHistory = true))
            containsAny(lower, "intense", "hard workout", "challenging", "سنگین", "چالشی", "پرفشار") ->
                found.add(ExtractedMemoryCandidate(MemoryCategory.INTENSITY, "preferred_intensity", "Preferred intensity", "CHALLENGING", trackHistory = true))
            containsAny(lower, "moderate intensity", "متعادل", "متوسط") ->
                found.add(ExtractedMemoryCandidate(MemoryCategory.INTENSITY, "preferred_intensity", "Preferred intensity", "ADAPTIVE", trackHistory = true))
        }

        // Nutrition preferences
        val nutritionPrefs = mutableListOf<String>()
        if (containsAny(lower, "vegetarian", "گیاه‌خوار", "گیاه خوار")) nutritionPrefs.add("vegetarian")
        if (containsAny(lower, "vegan", "وگان")) nutritionPrefs.add("vegan")
        if (containsAny(lower, "high protein", "پرپروتئین", "پروتئین بالا")) nutritionPrefs.add("high-protein")
        if (containsAny(lower, "low carb", "کم‌کربوهیدرات", "کم کربو")) nutritionPrefs.add("low-carb")
        if (containsAny(lower, "intermittent fasting", "fasting", "فستینگ", "روزه‌داری متناوب")) nutritionPrefs.add("intermittent fasting")
        if (containsAny(lower, "lactose", "لاکتوز", "لبنیات حساسیت")) nutritionPrefs.add("lactose-sensitive")
        if (nutritionPrefs.isNotEmpty()) {
            found.add(
                ExtractedMemoryCandidate(
                    category = MemoryCategory.NUTRITION,
                    memoryKey = "nutrition_preference",
                    title = "Nutrition preference",
                    value = nutritionPrefs.distinct().joinToString(", ")
                )
            )
        }

        // Workout timing preference
        when {
            containsAny(lower, "morning workout", "train in the morning", "صبح تمرین", "صبح‌ها ورزش", "صبح ورزش") ->
                found.add(ExtractedMemoryCandidate(MemoryCategory.PREFERENCE, "preferred_workout_time", "Preferred workout time", "Morning"))
            containsAny(lower, "evening workout", "train at night", "عصر تمرین", "شب تمرین", "شب ورزش") ->
                found.add(ExtractedMemoryCandidate(MemoryCategory.PREFERENCE, "preferred_workout_time", "Preferred workout time", "Evening"))
        }

        // Weight updates
        val weightRegex = Regex("""(\d{2,3}(?:\.\d)?)\s*(?:kg|kilo|kilogram|کیلوگرم|کیلو)""", RegexOption.IGNORE_CASE)
        weightRegex.find(normalized)?.let { match ->
            val kg = match.groupValues[1].toFloatOrNull()
            if (kg != null && kg in 30f..250f) {
                found.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.PROFILE,
                        memoryKey = "weight_kg",
                        title = "Weight",
                        value = "${"%.1f".format(Locale.US, kg)} kg",
                        trackHistory = true
                    )
                )
            }
        }

        // Disliked exercises (match against known ExerciseCatalog terms)
        val hasDislikeCue = containsAny(lower, "hate ", "dislike ", "don't like ", "avoid ", "دوست ندارم", "بدم میاد", "متنفرم", "انجام ندم")
        if (hasDislikeCue) {
            ExerciseCatalog.all.forEach { ex ->
                if (lower.contains(ex.nameEn.lowercase()) || lower.contains(ex.nameFa.lowercase()) ||
                    (ex.id == "burpee" && lower.contains("burpee")) ||
                    (ex.id == "jumping_jacks" && containsAny(lower, "jumping jack", "پروانه")) ||
                    (ex.id == "bodyweight_squat" && containsAny(lower, "squat", "اسکات")) ||
                    (ex.id == "forearm_plank" && containsAny(lower, "plank", "پلانک")) ||
                    (ex.id == "reverse_lunge" && containsAny(lower, "lunge", "لانج"))
                ) {
                    found.add(
                        ExtractedMemoryCandidate(
                            category = MemoryCategory.EXERCISE_FEEDBACK,
                            memoryKey = "disliked_exercise:${ex.id}",
                            title = "Disliked exercise: ${ex.nameEn}",
                            value = "User prefers alternatives to ${ex.nameEn}"
                        )
                    )
                }
            }
        }

        // Health-sensitive injury/pain reports (ALWAYS gated by allowHealthMemoryStorage when saved!)
        val hasPainCue = containsAny(lower, "pain", "hurt", "sore", "ache", "injury", "درد", "آسیب", "گرفتگی", "ناراحتی")
        val hasImprovedCue = containsAny(lower, "no longer hurt", "pain is gone", "recovered", "better now", "بهتر شد", "خوب شد", "دیگه درد نداره")
        if (hasPainCue || hasImprovedCue) {
            val zoneMap = listOf(
                BodyZone.KNEES to listOf("knee", "زانو"),
                BodyZone.LOWER_BACK to listOf("lower back", "back", "کمر", "ستون فقرات"),
                BodyZone.SHOULDERS to listOf("shoulder", "شانه", "کتف"),
                BodyZone.WRISTS to listOf("wrist", "مچ دست", "مچ"),
                BodyZone.ANKLES to listOf("ankle", "مچ پا"),
                BodyZone.NECK to listOf("neck", "گردن")
            )
            zoneMap.forEach { (zone, keywords) ->
                if (keywords.any { lower.contains(it) }) {
                    val statusText = if (hasImprovedCue) {
                        "User reported improvement/reduced symptoms (confirm before clearing safety filter)"
                    } else {
                        "Reported discomfort in ${zone.titleEn}: ${message.take(100)}"
                    }
                    found.add(
                        ExtractedMemoryCandidate(
                            category = MemoryCategory.INJURY,
                            memoryKey = "injury:${zone.id}",
                            title = "Limitation: ${zone.titleEn}",
                            value = statusText,
                            isHealthSensitive = true,
                            trackHistory = true
                        )
                    )
                }
            }
        }

        // Explicit "remember that..." / "don't forget..." / correction statements (EN & FA)
        extractExplicitAndPreferenceFacts(normalized, lower, message).forEach { found.add(it) }

        return found.distinctBy { normalizeKey(it.memoryKey) }
    }

    private fun extractExplicitAndPreferenceFacts(
        normalized: String,
        lower: String,
        original: String
    ): List<ExtractedMemoryCandidate> {
        val results = mutableListOf<ExtractedMemoryCandidate>()
        val trimmed = normalized.trim()
        if (trimmed.length < 4) return results

        val isForgetCommand = Regex("""^(?:please\s+)?(?:forget|delete|remove)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) ||
            trimmed.startsWith("فراموش کن") || trimmed.startsWith("پاک کن")
        if (isForgetCommand) return results

        val isPureQuestion = trimmed.endsWith("?") || trimmed.endsWith("؟")

        val enCorrectionMatch = Regex(
            """^(?:actually|correction|update|wait\s*,?\s*actually|no\s*,?\s*actually)\s*[,:]?\s+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        val faCorrectionMatch = Regex(
            """^(?:در واقع|تصحیح|نه،?\s*در واقع|اصلاح)\s*[,:]?\s+(.+)"""
        ).find(trimmed)

        val enRememberMatch = Regex(
            """^(?:please\s+)?(?:remember(?:\s+that)?|don['’]t\s+forget(?:\s+that)?|keep\s+in\s+mind(?:\s+that)?|note\s+that)\s*[,:]?\s+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        val faRememberMatch = Regex(
            """^(?:لطفاً\s+)?(?:یادت\s+باشه(?:\s+که)?|به\s+خاطر\s+بسپار(?:\s+که)?|فراموش\s+نکن(?:\s+که)?|یادداشت\s+کن(?:\s+که)?)\s*[,:]?\s+(.+)"""
        ).find(trimmed)

        val isCorrection = enCorrectionMatch != null || faCorrectionMatch != null
        val isExplicitRemember = enRememberMatch != null || faRememberMatch != null

        val clause = (enCorrectionMatch ?: faCorrectionMatch ?: enRememberMatch ?: faRememberMatch)
            ?.groupValues?.getOrNull(1)
            ?.trim()
            ?.trimEnd('.', '!', '۔')
            ?: trimmed.trimEnd('.', '!', '۔')

        if (isPureQuestion && !isExplicitRemember && !isCorrection) return results

        val clauseLower = clause.lowercase(Locale.US)
        val isHealthClause = containsAny(
            clauseLower,
            "pain", "hurt", "injury", "surgery", "allergy", "allergic", "asthma",
            "diabetes", "medication", "medicine", "heart condition", "blood pressure",
            "pregnant", "pregnancy", "doctor", "diagnosis",
            "درد", "آسیب", "جراحی", "حساسیت", "آلرژی", "آسم", "دیابت", "دارو", "فشار خون", "باردار"
        )

        // Check "my favorite <attr> is <val>" (works standalone or inside remember/correction!)
        val enFavAttrVal = Regex(
            """my\s+fav(?:ou)?rite\s+([a-z][a-z\s]{1,28}?)\s+(?:is|are)\s+(.+?)(?:\s*$)""",
            RegexOption.IGNORE_CASE
        ).find(clause)
        if (enFavAttrVal != null) {
            val attr = enFavAttrVal.groupValues[1].trim().replace(Regex("\\s+"), "_")
            val value = enFavAttrVal.groupValues[2].trim().trimEnd('.', '!', ',')
            if (attr.isNotBlank() && value.isNotBlank()) {
                val niceAttr = enFavAttrVal.groupValues[1].trim().replaceFirstChar { it.titlecase(Locale.US) }
                results.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.PREFERENCE,
                        memoryKey = "favorite_$attr",
                        title = "Favorite ${niceAttr.lowercase(Locale.US)}",
                        value = value,
                        isHealthSensitive = isHealthClause,
                        trackHistory = true,
                        isExplicitCorrection = isCorrection || isExplicitRemember,
                        confidence = 0.98f
                    )
                )
                return results
            }
        }

        // Check English "my <attr> is no longer <old>, it's <new>" correction pattern
        val enReplaceMatch = Regex(
            """my\s+(fav(?:ou)?rite\s+[a-z\s]{1,24}?|[a-z][a-z\s]{1,24}?)\s+is\s+no\s+longer\s+.+?,\s*(?:it['’]s|it\s+is)\s+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(clause)
        if (enReplaceMatch != null) {
            val rawAttr = enReplaceMatch.groupValues[1].trim().lowercase(Locale.US).replace("favourite", "favorite")
            val value = enReplaceMatch.groupValues[2].trim().trimEnd('.', '!', ',')
            if (rawAttr.isNotBlank() && value.isNotBlank()) {
                results.add(
                    ExtractedMemoryCandidate(
                        category = if (isHealthClause) MemoryCategory.RESTRICTION else MemoryCategory.PREFERENCE,
                        memoryKey = normalizeKey(rawAttr),
                        title = rawAttr.replaceFirstChar { it.titlecase(Locale.US) },
                        value = value,
                        isHealthSensitive = isHealthClause,
                        trackHistory = true,
                        isExplicitCorrection = true,
                        confidence = 0.98f
                    )
                )
                return results
            }
        }

        // Check Persian favorite pattern: "رنگ مورد علاقه‌ام سرمه‌ای است" / "رنگ مورد علاقه من آبی است"
        val faFavColorMatch = Regex(
            """رنگ\s+مورد\s*علاقه(?:\u200c| )?(?:من|ام)\s+(.+?)\s+(?:است|هست|ه|می\u200cباشد|می باشد)$"""
        ).find(clause)
        if (faFavColorMatch != null) {
            val colorVal = faFavColorMatch.groupValues[1].trim()
            if (colorVal.isNotBlank()) {
                results.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.PREFERENCE,
                        memoryKey = "favorite_color",
                        title = "Favorite color",
                        value = colorVal,
                        isHealthSensitive = false,
                        trackHistory = true,
                        isExplicitCorrection = isCorrection || isExplicitRemember,
                        confidence = 0.98f
                    )
                )
                return results
            }
        }

        val faFavGenericMatch = Regex(
            """([a-zA-Z\u0600-\u06FF]+)\s+مورد\s*علاقه(?:\u200c| )?(?:من|ام)\s+(.+?)\s+(?:است|هست|ه|می\u200cباشد|می باشد)$"""
        ).find(clause)
        if (faFavGenericMatch != null) {
            val attr = faFavGenericMatch.groupValues[1].trim()
            val value = faFavGenericMatch.groupValues[2].trim()
            if (attr.isNotBlank() && value.isNotBlank()) {
                val key = if (attr == "رنگ") "favorite_color" else "favorite_${normalizeKey(attr)}"
                val title = if (attr == "رنگ") "Favorite color" else "Favorite $attr"
                results.add(
                    ExtractedMemoryCandidate(
                        category = MemoryCategory.PREFERENCE,
                        memoryKey = key,
                        title = title,
                        value = value,
                        isHealthSensitive = isHealthClause,
                        trackHistory = true,
                        isExplicitCorrection = isCorrection || isExplicitRemember,
                        confidence = 0.95f
                    )
                )
                return results
            }
        }

        // Only capture generic "my X is Y" / free-form statements when explicitly asked to remember or correct!
        if (isExplicitRemember || isCorrection) {
            val enMyAttrMatch = Regex(
                """^my\s+([a-z][a-z\s]{1,28}?)\s+(?:is|are)\s+(.+)""",
                RegexOption.IGNORE_CASE
            ).find(clause)
            if (enMyAttrMatch != null) {
                val attr = enMyAttrMatch.groupValues[1].trim().lowercase(Locale.US)
                val value = enMyAttrMatch.groupValues[2].trim().trimEnd('.', '!')
                if (attr.isNotBlank() && value.isNotBlank()) {
                    results.add(
                        ExtractedMemoryCandidate(
                            category = if (isHealthClause) MemoryCategory.RESTRICTION else MemoryCategory.PREFERENCE,
                            memoryKey = normalizeKey(attr),
                            title = attr.replaceFirstChar { it.titlecase(Locale.US) },
                            value = value,
                            isHealthSensitive = isHealthClause,
                            trackHistory = true,
                            isExplicitCorrection = true,
                            confidence = 0.95f
                        )
                    )
                    return results
                }
            }

            // General explicit "Remember that I ..." / "یادت باشه ..." fact
            val cleanClause = clause.trim().take(180)
            if (cleanClause.length >= 4) {
                val keyBody = normalizeKey(cleanClause.split(Regex("\\s+")).take(5).joinToString("_")).ifBlank { "fact" }
                results.add(
                    ExtractedMemoryCandidate(
                        category = if (isHealthClause) MemoryCategory.RESTRICTION else MemoryCategory.CONVERSATION_FACT,
                        memoryKey = "user_note:$keyBody",
                        title = if (isHealthClause) "Health note" else "Remembered preference",
                        value = cleanClause,
                        isHealthSensitive = isHealthClause,
                        trackHistory = true,
                        isExplicitCorrection = isCorrection,
                        confidence = 0.92f
                    )
                )
            }
        }

        return results
    }

    suspend fun extractAndPersistFromUserMessage(ownerKey: String, message: String): Int =
        extractAndPersistWithReport(ownerKey, message).persistedCount

    suspend fun extractAndPersistWithReport(ownerKey: String, message: String): MemoryExtractionReport {
        val startMs = System.currentTimeMillis()
        val settings = prefs.getMemorySettingsOnce()
        val ownerHash = MemoryDiagnosticLog.hashOwner(ownerKey)

        if (!settings.persistentMemoryEnabled) {
            val diag = MemoryDiagnostics(
                operation = "EXTRACT",
                ownerHash = ownerHash,
                status = "DISABLED",
                persistentMemoryEnabled = false,
                aiSharingAllowed = settings.allowAiMemorySharing,
                healthConsentAllowed = settings.allowHealthMemoryStorage,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
            MemoryDiagnosticLog.emit(diag)
            return MemoryExtractionReport(0, 0, 0, 0, emptyList(), diag)
        }

        val candidates = extractFactsLocally(message)
        var storedCount = 0
        var skippedByConsent = 0
        var failedCount = 0
        val savedTitles = mutableListOf<String>()
        var lastError: String? = null

        candidates.forEach { cand ->
            val sensitive = cand.isHealthSensitive || cand.category == MemoryCategory.INJURY || cand.category == MemoryCategory.RESTRICTION
            if (sensitive && !settings.allowHealthMemoryStorage) {
                skippedByConsent++
                return@forEach
            }
            try {
                val id = upsertMemory(
                    ownerKey = ownerKey,
                    category = cand.category,
                    memoryKey = cand.memoryKey,
                    title = cand.title,
                    value = cand.value,
                    source = MemorySource.CHAT,
                    isHealthSensitive = sensitive,
                    trackHistory = cand.trackHistory || cand.isExplicitCorrection,
                    confidence = cand.confidence
                )
                if (id != null) {
                    storedCount++
                    savedTitles.add(cand.title)
                } else {
                    skippedByConsent++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failedCount++
                lastError = "PERSIST_FAILED"
            }
        }

        val diag = MemoryDiagnostics(
            operation = "EXTRACT",
            ownerHash = ownerHash,
            status = when {
                failedCount > 0 && storedCount == 0 -> "ERROR"
                failedCount > 0 -> "PARTIAL_ERROR"
                else -> "OK"
            },
            persistentMemoryEnabled = settings.persistentMemoryEnabled,
            aiSharingAllowed = settings.allowAiMemorySharing,
            healthConsentAllowed = settings.allowHealthMemoryStorage,
            extractedCount = candidates.size,
            persistedCount = storedCount,
            skippedByConsentCount = skippedByConsent,
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L),
            errorCode = lastError
        )
        MemoryDiagnosticLog.emit(diag)
        return MemoryExtractionReport(
            extractedCount = candidates.size,
            persistedCount = storedCount,
            skippedByConsentCount = skippedByConsent,
            failedCount = failedCount,
            savedTitles = savedTitles,
            diagnostics = diag
        )
    }

    // --- Intelligent Memory Retrieval before every AI response ---

    suspend fun retrieveRelevantMemoryContext(
        ownerKey: String,
        userPrompt: String,
        currentConversationId: Long = 0L,
        includeWorkoutMemory: Boolean = true,
        includeHealthMemory: Boolean = true
    ): RetrievedMemoryBundle {
        return when (
            val result = retrieveRelevantMemoryResult(
                ownerKey = ownerKey,
                userPrompt = userPrompt,
                currentConversationId = currentConversationId,
                includeWorkoutMemory = includeWorkoutMemory,
                includeHealthMemory = includeHealthMemory
            )
        ) {
            is MemoryRetrievalResult.Success -> result.bundle
            is MemoryRetrievalResult.Disabled -> RetrievedMemoryBundle("", emptyList(), 0, 0, 0)
            is MemoryRetrievalResult.Error -> throw MemoryReadException(result.errorCode, result.message, result.cause)
        }
    }

    suspend fun retrieveRelevantMemoryResult(
        ownerKey: String,
        userPrompt: String,
        currentConversationId: Long = 0L,
        includeWorkoutMemory: Boolean = true,
        includeHealthMemory: Boolean = true
    ): MemoryRetrievalResult {
        val startMs = System.currentTimeMillis()
        val ownerHash = MemoryDiagnosticLog.hashOwner(ownerKey)
        val settings = try {
            prefs.getMemorySettingsOnce()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val diag = MemoryDiagnostics(
                operation = "RETRIEVE",
                ownerHash = ownerHash,
                status = "ERROR",
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L),
                errorCode = "PREFS_READ_FAILED"
            )
            MemoryDiagnosticLog.emit(diag)
            return MemoryRetrievalResult.Error("PREFS_READ_FAILED", "Unable to read memory preferences.", e, diag)
        }

        if (!settings.persistentMemoryEnabled) {
            val diag = MemoryDiagnostics(
                operation = "RETRIEVE",
                ownerHash = ownerHash,
                status = "DISABLED",
                persistentMemoryEnabled = false,
                aiSharingAllowed = settings.allowAiMemorySharing,
                healthConsentAllowed = settings.allowHealthMemoryStorage,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
            MemoryDiagnosticLog.emit(diag)
            return MemoryRetrievalResult.Disabled(diag)
        }

        // Enforce health-data consent independently regardless of caller parameter
        val effectiveHealth = includeHealthMemory && settings.allowHealthMemoryStorage

        val rawMemories: List<FitoMemoryEntity>
        val rawConvs: List<FitoConversationEntity>
        val rawWorkouts: List<FitoWorkoutMemoryEntity>
        try {
            rawMemories = memoryDao.getActiveForOwnerOnce(ownerKey)
            rawConvs = conversationDao.getRecentForOwner(ownerKey, limit = 5)
                .filter { it.id != currentConversationId }
            rawWorkouts = if (includeWorkoutMemory) {
                workoutMemoryDao.getRecentForOwnerOnce(ownerKey, limit = 10)
            } else emptyList()
        } catch (e: Exception) {
            if (e is CancellationException && !currentCoroutineContext().isActive) {
                throw e
            }
            val diag = MemoryDiagnostics(
                operation = "RETRIEVE",
                ownerHash = ownerHash,
                status = "ERROR",
                persistentMemoryEnabled = true,
                aiSharingAllowed = settings.allowAiMemorySharing,
                healthConsentAllowed = settings.allowHealthMemoryStorage,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L),
                errorCode = "DB_READ_FAILED"
            )
            MemoryDiagnosticLog.emit(diag)
            return MemoryRetrievalResult.Error(
                errorCode = "DB_READ_FAILED",
                message = "Failed to read persistent memories from local database.",
                cause = e,
                diagnostics = diag
            )
        }

        var decryptSuccess = 0
        var decryptFailures = 0

        val decryptedMemories = rawMemories.mapNotNull { entity ->
            val valueRes = crypto.decryptLocalResult(entity.encryptedValue)
            valueRes.fold(
                onSuccess = { plain ->
                    decryptSuccess++
                    DecryptedFitoMemory(
                        id = entity.id,
                        ownerKey = entity.ownerKey,
                        category = entity.category,
                        memoryKey = entity.memoryKey,
                        title = entity.title,
                        value = plain,
                        source = entity.source,
                        isHealthSensitive = entity.isHealthSensitive,
                        isActive = entity.isActive,
                        supersededById = entity.supersededById,
                        confidence = entity.confidence,
                        createdAt = entity.createdAt,
                        updatedAt = entity.updatedAt,
                        lastReferencedAt = entity.lastReferencedAt
                    )
                },
                onFailure = {
                    decryptFailures++
                    null
                }
            )
        }

        val decryptedConvs = rawConvs.mapNotNull { c ->
            val summaryRes = crypto.decryptLocalResult(c.encryptedSummary)
            val qRes = crypto.decryptLocalResult(c.encryptedOpenQuestionsJson)
            if (summaryRes.isFailure || qRes.isFailure) {
                decryptFailures++
                null
            } else {
                decryptSuccess++
                val qList = try {
                    val raw = qRes.getOrDefault("")
                    if (raw.isBlank()) emptyList()
                    else {
                        val arr = JSONArray(raw)
                        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                DecryptedConversation(
                    id = c.id,
                    ownerKey = c.ownerKey,
                    title = c.title,
                    summary = summaryRes.getOrDefault(""),
                    openQuestions = qList,
                    startedAt = c.startedAt,
                    updatedAt = c.updatedAt,
                    messageCount = c.messageCount
                )
            }
        }

        val decryptedWorkouts = rawWorkouts.mapNotNull { w ->
            val detRes = crypto.decryptLocalResult(w.encryptedDetails)
            detRes.fold(
                onSuccess = { plain ->
                    decryptSuccess++
                    DecryptedWorkoutMemory(
                        id = w.id,
                        ownerKey = w.ownerKey,
                        exerciseId = w.exerciseId,
                        exerciseName = w.exerciseName,
                        eventType = w.eventType,
                        details = plain,
                        epochDay = w.epochDay,
                        createdAt = w.createdAt
                    )
                },
                onFailure = {
                    decryptFailures++
                    null
                }
            )
        }

        val totalRaw = rawMemories.size + rawConvs.size + rawWorkouts.size
        if (totalRaw > 0 && decryptSuccess == 0 && decryptFailures > 0) {
            val diag = MemoryDiagnostics(
                operation = "RETRIEVE",
                ownerHash = ownerHash,
                status = "ERROR",
                persistentMemoryEnabled = true,
                aiSharingAllowed = settings.allowAiMemorySharing,
                healthConsentAllowed = settings.allowHealthMemoryStorage,
                rawRecordCount = totalRaw,
                decryptedCount = 0,
                decryptionFailureCount = decryptFailures,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L),
                errorCode = "DECRYPTION_FAILED"
            )
            MemoryDiagnosticLog.emit(diag)
            return MemoryRetrievalResult.Error(
                errorCode = "DECRYPTION_FAILED",
                message = "Unable to decrypt stored persistent memories.",
                diagnostics = diag
            )
        }

        val built = contextBuilder.build(
            ownerKey = ownerKey,
            userPrompt = userPrompt,
            memories = decryptedMemories,
            pastConversations = decryptedConvs,
            workoutMemories = decryptedWorkouts,
            includeWorkoutMemory = includeWorkoutMemory,
            includeHealthMemory = effectiveHealth,
            nowMillis = System.currentTimeMillis()
        )

        if (built.bundle.referencedMemoryIds.isNotEmpty()) {
            try {
                memoryDao.markReferenced(ownerKey, built.bundle.referencedMemoryIds, System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort metadata update; do not drop already retrieved memories
            }
        }

        val diag = MemoryDiagnostics(
            operation = "RETRIEVE",
            ownerHash = ownerHash,
            status = if (decryptFailures > 0) "PARTIAL_ERROR" else "OK",
            persistentMemoryEnabled = true,
            aiSharingAllowed = settings.allowAiMemorySharing,
            healthConsentAllowed = settings.allowHealthMemoryStorage,
            rawRecordCount = totalRaw,
            decryptedCount = decryptSuccess,
            decryptionFailureCount = decryptFailures,
            deduplicatedCount = built.deduplicatedCount,
            conflictsResolvedCount = built.conflictsResolvedCount,
            includedFactCount = built.bundle.referencedMemoryIds.size,
            includedSummaryCount = built.bundle.includedPreviousSummaries,
            includedWorkoutCount = built.bundle.includedWorkoutEvents,
            contextChars = built.bundle.contextText.length,
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L),
            errorCode = if (decryptFailures > 0) "PARTIAL_DECRYPTION_FAILURE" else null
        )
        MemoryDiagnosticLog.emit(diag)
        return MemoryRetrievalResult.Success(built.bundle, diag)
    }

    // --- Backup / Export Helpers (owner-scoped) ---

    suspend fun exportOwnerMemoriesJson(ownerKey: String): JSONObject {
        val memories = memoryDao.getActiveForOwnerOnce(ownerKey).map(::decryptMemory)
        val convs = conversationDao.getRecentForOwner(ownerKey, limit = 20).map(::decryptConversation)
        val workouts = workoutMemoryDao.getRecentForOwnerOnce(ownerKey, limit = 50).map(::decryptWorkoutMemory)
        return JSONObject().apply {
            put("ownerKey", ownerKey)
            put("memories", JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("category", m.category)
                        put("memoryKey", m.memoryKey)
                        put("title", m.title)
                        put("value", m.value)
                        put("source", m.source)
                        put("isHealthSensitive", m.isHealthSensitive)
                        put("updatedAt", m.updatedAt)
                    })
                }
            })
            put("conversations", JSONArray().apply {
                convs.forEach { c ->
                    put(JSONObject().apply {
                        put("title", c.title)
                        put("summary", c.summary)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })
            put("workoutMemories", JSONArray().apply {
                workouts.forEach { w ->
                    put(JSONObject().apply {
                        put("exerciseId", w.exerciseId)
                        put("exerciseName", w.exerciseName)
                        put("eventType", w.eventType)
                        put("details", w.details)
                        put("epochDay", w.epochDay)
                    })
                }
            })
        }
    }

    suspend fun restoreOwnerMemoriesJson(ownerKey: String, json: JSONObject?) {
        if (json == null) return
        json.optJSONArray("memories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val sensitive = m.optBoolean("isHealthSensitive", false)
                memoryDao.insert(
                    FitoMemoryEntity(
                        ownerKey = ownerKey,
                        category = m.optString("category", MemoryCategory.CONVERSATION_FACT),
                        memoryKey = normalizeKey(m.optString("memoryKey", "imported_$i")),
                        title = m.optString("title", "Memory"),
                        encryptedValue = crypto.encryptLocal(m.optString("value", "")),
                        source = m.optString("source", MemorySource.PROFILE),
                        isHealthSensitive = sensitive,
                        isActive = true,
                        updatedAt = m.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
        json.optJSONArray("workoutMemories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val w = arr.getJSONObject(i)
                workoutMemoryDao.insert(
                    FitoWorkoutMemoryEntity(
                        ownerKey = ownerKey,
                        exerciseId = w.optString("exerciseId", "*"),
                        exerciseName = w.optString("exerciseName", "Workout"),
                        eventType = w.optString("eventType", WorkoutMemoryEventType.COMPLETED),
                        encryptedDetails = crypto.encryptLocal(w.optString("details", "")),
                        epochDay = w.optLong("epochDay", currentLocalEpochDay())
                    )
                )
            }
        }
    }

    // --- Internal helpers ---

    private fun decryptMemory(e: FitoMemoryEntity) = DecryptedFitoMemory(
        id = e.id,
        ownerKey = e.ownerKey,
        category = e.category,
        memoryKey = e.memoryKey,
        title = e.title,
        value = crypto.decryptLocal(e.encryptedValue),
        source = e.source,
        isHealthSensitive = e.isHealthSensitive,
        isActive = e.isActive,
        supersededById = e.supersededById,
        confidence = e.confidence,
        createdAt = e.createdAt,
        updatedAt = e.updatedAt,
        lastReferencedAt = e.lastReferencedAt
    )

    private fun decryptConversation(c: FitoConversationEntity): DecryptedConversation {
        val qList = try {
            val raw = crypto.decryptLocal(c.encryptedOpenQuestionsJson)
            if (raw.isBlank()) emptyList()
            else {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
            }
        } catch (_: Exception) {
            emptyList()
        }
        return DecryptedConversation(
            id = c.id,
            ownerKey = c.ownerKey,
            title = c.title,
            summary = crypto.decryptLocal(c.encryptedSummary),
            openQuestions = qList,
            startedAt = c.startedAt,
            updatedAt = c.updatedAt,
            messageCount = c.messageCount
        )
    }

    private fun decryptWorkoutMemory(w: FitoWorkoutMemoryEntity) = DecryptedWorkoutMemory(
        id = w.id,
        ownerKey = w.ownerKey,
        exerciseId = w.exerciseId,
        exerciseName = w.exerciseName,
        eventType = w.eventType,
        details = crypto.decryptLocal(w.encryptedDetails),
        epochDay = w.epochDay,
        createdAt = w.createdAt
    )

    internal fun normalizeKey(raw: String): String =
        raw.lowercase(Locale.US)
            .trim()
            .replace(Regex("[^a-z0-9:_\\u0600-\\u06FF]+"), "_")
            .trim('_')

    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        input.forEach { ch ->
            when (ch) {
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean =
        phrases.any { text.contains(it) }

    private fun tokenize(text: String): Set<String> =
        normalizeDigits(text).lowercase()
            .split(Regex("[^a-z0-9\\u0600-\\u06FF]+"))
            .filter { it.length >= 2 }
            .toSet()
}
