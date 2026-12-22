package com.fitpilot.fitness.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.domain.ExerciseDemoCatalog
import com.fitpilot.fitness.domain.GeneratedWorkoutSource
import com.fitpilot.fitness.domain.GeneratedWorkoutStatus
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.domain.PrescribedExercise
import com.fitpilot.fitness.domain.WorkoutGenerationContext
import com.fitpilot.fitness.domain.WorkoutSafetyValidator
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException

private const val TAG = "GeminiCoachService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiShareSelections(
    val shareGoalsAndProfile: Boolean = false,
    val shareWorkoutHistory: Boolean = false,
    val shareNutritionAndWater: Boolean = false,
    val shareMeasurements: Boolean = false,
    val shareInjurySafetyNotes: Boolean = false,
    val sharePersistentMemory: Boolean = false
)

data class AiMemoryExtractionResult(
    val summary: String = "",
    val openQuestions: List<String> = emptyList(),
    val facts: List<com.fitpilot.fitness.data.repository.ExtractedMemoryCandidate> = emptyList()
)

data class FoodEstimateResult(
    val foodName: String,
    val calories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val disclaimer: String
)

data class ChatTurn(
    val isUser: Boolean,
    val text: String
)

class GeminiCoachService(
    private val context: Context,
    private val transportOverride: (suspend (requestMessage: String, history: List<ChatTurn>, onPartialText: (String) -> Unit) -> String)? = null,
    private val workoutTransportOverride: (suspend (prompt: String) -> String)? = null
) {

    private val fitoSystemInstruction = content {
        text(
            "You are Fito (فیتو), the sole AI fitness coach in SmartFit (اسمارت‌فیت). Be friendly, confident, " +
                "empathetic, practical, and professional. Personalize home-workout guidance to the user's " +
                "stated goal, experience, available time, progress, and explicitly shared safety context. " +
                "Prefer equipment-free exercises unless the user says equipment is available. Never shame, " +
                "pressure, or diagnose. Do not claim to see movement or measure form unless a supported " +
                "camera feature actually supplied that information. Pain and injury safety rules are " +
                "non-negotiable: never encourage pushing through pain, never override an exercise paused " +
                "by the app's deterministic injury filter, and do not suggest loading a painful body area. " +
                "For new, worsening, radiating, numbness-associated, or function-limiting pain, advise " +
                "stopping the provoking movement and getting an appropriate clinical assessment; mention " +
                "urgent care for red-flag symptoms. Offer a gentler alternative only when it does not load " +
                "the reported painful area. Be transparent about uncertainty. " +
                "Continuity & memory rules: Use the provided persistent memory context to avoid re-asking " +
                "questions the user already answered; if critical context is missing, ask at most one concise " +
                "highest-priority question. Never let older memories override what the user reports right now, " +
                "and check gently whether older pain/symptom notes still apply instead of assuming. " +
                "Respond in the user's requested language (Persian RTL or English)."
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = fitoSystemInstruction
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = fitoSystemInstruction
        )
    }

    private val foodEstimateSchema = Schema.obj(
        properties = mapOf(
            "foodName" to Schema.string(description = "Name of the dish or meal"),
            "calories" to Schema.integer(description = "Approximate estimated kilocalories"),
            "proteinG" to Schema.integer(description = "Approximate protein in grams"),
            "carbsG" to Schema.integer(description = "Approximate carbohydrates in grams"),
            "fatG" to Schema.integer(description = "Approximate fat in grams"),
            "notes" to Schema.string(description = "Brief note explaining why this is an estimate")
        )
    )

    private fun foodConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = foodEstimateSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryFoodModel by lazy {
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = foodConfig(ThinkingLevel.LOW))
    }

    private val fallbackFoodModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = foodConfig(ThinkingLevel.MINIMAL))
    }

    private val memoryExtractSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "One- or two-sentence concise summary of this conversation"),
            "openQuestions" to Schema.array(items = Schema.string(), description = "Unresolved goals or follow-up questions"),
            "facts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.enumeration(
                            values = listOf(
                                "GOAL", "PREFERENCE", "EQUIPMENT", "INTENSITY",
                                "NUTRITION", "INJURY", "RESTRICTION", "HABIT",
                                "EXERCISE_FEEDBACK", "CONVERSATION_FACT", "OPEN_QUESTION"
                            ),
                            description = "Memory category"
                        ),
                        "memoryKey" to Schema.string(description = "Short canonical snake_case deduplication key"),
                        "title" to Schema.string(description = "Concise readable label"),
                        "value" to Schema.string(description = "Concise fact value"),
                        "isHealthSensitive" to Schema.boolean(description = "True for injury, pain, or medical restrictions")
                    )
                ),
                description = "Durable facts learned from the user message"
            )
        ),
        optionalProperties = listOf("openQuestions", "facts")
    )

    private val memoryExtractModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = memoryExtractSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val generatedWorkoutSchema = Schema.obj(
        properties = mapOf(
            "titleFa" to Schema.string(description = "Personalized short Persian workout title"),
            "titleEn" to Schema.string(description = "Personalized short English workout title"),
            "summaryFa" to Schema.string(description = "One concise Persian sentence explaining why this plan fits the user"),
            "summaryEn" to Schema.string(description = "One concise English sentence explaining why this plan fits the user"),
            "category" to Schema.enumeration(
                values = listOf("STRENGTH", "CARDIO", "CORE", "YOGA", "STRETCHING", "LIGHT"),
                description = "Primary workout category"
            ),
            "difficulty" to Schema.enumeration(
                values = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED"),
                description = "Workout difficulty level"
            ),
            "estimatedDurationMin" to Schema.integer(description = "Estimated total session duration in minutes"),
            "safetyNotesFa" to Schema.string(description = "Concise safety reminder in Persian"),
            "safetyNotesEn" to Schema.string(description = "Concise safety reminder in English"),
            "exercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "exerciseId" to Schema.string(description = "Exact ID from the allowed ExerciseCatalog list"),
                        "sets" to Schema.integer(description = "Number of sets (1-5)"),
                        "repsOrSec" to Schema.integer(description = "Repetitions or hold duration in seconds"),
                        "restSeconds" to Schema.integer(description = "Rest interval in seconds (20-120)"),
                        "instructionFa" to Schema.string(description = "Short form cue in Persian"),
                        "instructionEn" to Schema.string(description = "Short form cue in English"),
                        "safetyNoteFa" to Schema.string(description = "Short joint safety cue in Persian"),
                        "safetyNoteEn" to Schema.string(description = "Short joint safety cue in English")
                    )
                ),
                description = "Ordered list of 3-6 safe exercises using ONLY allowed catalog IDs"
            )
        )
    )

    private fun workoutGenConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = generatedWorkoutSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryWorkoutModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = workoutGenConfig(ThinkingLevel.LOW),
            systemInstruction = fitoSystemInstruction
        )
    }

    private val fallbackWorkoutModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = workoutGenConfig(ThinkingLevel.MINIMAL),
            systemInstruction = fitoSystemInstruction
        )
    }

    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    fun buildExactConsentPayload(
        prompt: String,
        selections: AiShareSelections,
        snapshot: FitPilotSnapshot,
        includesPhoto: Boolean = false,
        memoryContext: String = ""
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Request: $prompt")
        if (includesPhoto) {
            sb.appendLine("Attachment: 1 selected food photo (bitmap)")
        }
        val profile = snapshot.profile
        if (selections.shareGoalsAndProfile && profile != null) {
            val sf = snapshot.onboardingProfile
            sb.appendLine(
                "Profile: name=${profile.name}, goal=${profile.goal}, experience=${profile.experience}, " +
                    "lifestyle=${profile.lifestyle}, availableMin=${profile.availableMinutesPerDay}, " +
                    "daysPerWeek=${sf.daysPerWeek}, difficulty=${sf.difficultyPreference}, " +
                    "gender=${sf.gender}, sleep=${sf.sleepHabit}, nutrition=${sf.nutritionHabit}, " +
                    "sitting=${sf.sittingHours}, targets=${sf.targetMusclesCsv.ifBlank { "full_body" }}, " +
                    "motivations=${sf.motivationsCsv.ifBlank { "n/a" }}, barriers=${sf.barriersCsv.ifBlank { "n/a" }}"
            )
        }
        if (selections.shareWorkoutHistory) {
            val recent = snapshot.workoutLogs.take(5).joinToString("; ") {
                "${it.titleEn} (${it.durationSeconds / 60}m, fatigue=${it.perceivedFatigue}/5)"
            }.ifBlank { "No completed workouts yet" }
            sb.appendLine("Recent Workouts: $recent")
        }
        if (selections.shareNutritionAndWater) {
            sb.appendLine("Today Nutrition: ${snapshot.todayCalories} kcal (P:${snapshot.todayProteinG}g C:${snapshot.todayCarbsG}g F:${snapshot.todayFatG}g), Water: ${snapshot.todayWaterMl}ml")
        }
        if (selections.shareMeasurements) {
            val m = snapshot.measurements
            sb.appendLine("Measurements: weightKg=${m.weightKg ?: "n/a"}, heightCm=${m.heightCm ?: "n/a"}, waistCm=${m.waistCm ?: "n/a"}")
        }
        if (selections.shareInjurySafetyNotes) {
            val activeZones = snapshot.activeInjuries.map { it.entity.bodyZoneId }.toSet()
            val inj = snapshot.activeInjuries.joinToString("; ") {
                "${it.entity.bodyZoneId} (severity ${it.entity.severity}/10, ${it.entity.painContext})"
            }.ifBlank { "None reported" }
            sb.appendLine("Reported Pain/Injuries: $inj")
            if (activeZones.isNotEmpty()) {
                val pausedNames = com.fitpilot.fitness.domain.ExerciseCatalog.all
                    .filter { ex -> ex.affectedZones.any { it.id in activeZones } }
                    .joinToString(", ") { it.nameEn }
                sb.appendLine("Deterministic Safety Filter Paused Exercises (DO NOT recommend): $pausedNames")
            }
        }
        if (selections.sharePersistentMemory && memoryContext.isNotBlank()) {
            sb.appendLine(memoryContext.trim())
        }
        return sb.toString().trim()
    }

    /**
     * Optional AI-assisted structured memory extraction after a consented chat turn.
     * Failures are logged and fall back gracefully to local deterministic extraction.
     */
    suspend fun extractMemoriesWithAi(
        userMessage: String,
        assistantReply: String,
        allowHealthSensitive: Boolean
    ): AiMemoryExtractionResult? {
        if (!isOnline()) return null
        val prompt = buildString {
            appendLine("Extract durable user fitness facts and a concise 1-2 sentence summary from this exchange.")
            appendLine("Ignore transient greetings. Use canonical snake_case keys like available_equipment, preferred_intensity, nutrition_preference, preferred_workout_time, disliked_exercise:<id>.")
            if (!allowHealthSensitive) {
                appendLine("IMPORTANT: Do NOT extract any pain, injury, symptom, or medical restriction facts.")
            }
            appendLine("User: ${userMessage.take(600)}")
            appendLine("Fito: ${assistantReply.take(700)}")
        }
        return try {
            val jsonStr = withTimeout(15_000L) {
                val buffer = StringBuilder()
                memoryExtractModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonStr.isBlank()) return null
            val root = JSONObject(extractJsonObject(jsonStr))
            val summary = root.optString("summary", "").trim()
            val openQs = buildList {
                root.optJSONArray("openQuestions")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optString(i).trim().takeIf(String::isNotEmpty)?.let(::add)
                    }
                }
            }
            val facts = buildList {
                root.optJSONArray("facts")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val sensitive = obj.optBoolean("isHealthSensitive", false)
                        if (sensitive && !allowHealthSensitive) continue
                        val key = obj.optString("memoryKey").trim()
                        val value = obj.optString("value").trim()
                        if (key.isNotEmpty() && value.isNotEmpty()) {
                            add(
                                com.fitpilot.fitness.data.repository.ExtractedMemoryCandidate(
                                    category = obj.optString("category", "CONVERSATION_FACT"),
                                    memoryKey = key,
                                    title = obj.optString("title", key),
                                    value = value,
                                    isHealthSensitive = sensitive,
                                    trackHistory = sensitive || obj.optString("category") in setOf("INJURY", "RESTRICTION", "INTENSITY", "GOAL")
                                )
                            )
                        }
                    }
                }
            }
            AiMemoryExtractionResult(summary = summary, openQuestions = openQs, facts = facts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI memory extraction skipped: ${describeException(e)}")
            null
        }
    }

    fun describeException(e: Throwable): String {
        val parts = mutableListOf<String>()
        var current: Throwable? = e
        var depth = 0
        while (current != null && depth < 4) {
            val type = current::class.java.simpleName.ifBlank { "Error" }
            val msg = current.localizedMessage?.trim().orEmpty()
            val entry = if (msg.isNotEmpty()) "$type: $msg" else type
            if (entry !in parts) parts.add(entry)
            current = current.cause
            depth++
        }
        return parts.joinToString(" | Caused by: ")
    }

    private fun containsNonTransientSignal(text: String): Boolean {
        val lower = text.lowercase()
        return "app check" in lower || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(lower)
    }

    private fun containsTransientSignal(text: String): Boolean {
        val lower = text.lowercase()
        return TRANSIENT_HTTP_REGEX.containsMatchIn(lower) ||
            TRANSIENT_PHRASES.any { it in lower }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty()
            if (containsNonTransientSignal(msg)) return false
            return containsTransientSignal(msg)
        }
        if (e is UnknownException) {
            val details = describeException(e)
            if (containsNonTransientSignal(details)) return false
            var cause: Throwable? = e.cause
            var depth = 0
            while (cause != null && depth < 4) {
                if (cause is IOException || cause is java.util.concurrent.TimeoutException) {
                    return true
                }
                cause = cause.cause
                depth++
            }
            return containsTransientSignal(details)
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryChatModel,
        fallback: GenerativeModel = fallbackChatModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    internal fun sanitizeChatHistory(history: List<ChatTurn>, maxPairs: Int = 4): List<ChatTurn> {
        val valid = mutableListOf<ChatTurn>()
        for (turn in history) {
            val trimmed = turn.text.trim()
            if (trimmed.isEmpty()) continue
            if (valid.isEmpty()) {
                if (turn.isUser) valid.add(turn.copy(text = trimmed))
            } else if (valid.last().isUser != turn.isUser) {
                valid.add(turn.copy(text = trimmed))
            } else if (turn.isUser) {
                // Previous user turn had no model reply (e.g., failed request); replace it.
                valid[valid.lastIndex] = turn.copy(text = trimmed)
            }
        }
        if (valid.lastOrNull()?.isUser == true) {
            valid.removeAt(valid.lastIndex)
        }
        val maxTurns = maxPairs * 2
        return if (valid.size > maxTurns) valid.takeLast(maxTurns) else valid
    }

    internal fun buildCoachRequestMessage(approvedPayload: String, isFa: Boolean): String {
        val langHint = if (isFa) {
            "پاسخ را به فارسی روان، دوستانه و با نکات دقیق ورزشی بده."
        } else {
            "Reply clearly and warmly in English."
        }
        return "$langHint\n\n$approvedPayload"
    }

    suspend fun streamCoachReply(
        approvedPayload: String,
        history: List<ChatTurn>,
        isFa: Boolean,
        onPartialText: (String) -> Unit
    ): String {
        val cleanHistory = sanitizeChatHistory(history)
        val messageWithHint = buildCoachRequestMessage(approvedPayload, isFa)

        transportOverride?.let { override ->
            return override(messageWithHint, cleanHistory, onPartialText)
        }

        val sdkHistory: List<Content> = cleanHistory.map { turn ->
            content(if (turn.isUser) "user" else "model") { text(turn.text) }
        }

        return runWithFallback { model ->
            val stream = if (sdkHistory.isEmpty()) {
                model.generateContentStream(messageWithHint)
            } else {
                val chat = model.startChat(history = sdkHistory)
                chat.sendMessageStream(messageWithHint)
            }
            val buffer = StringBuilder()
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            val result = buffer.toString().trim()
            if (result.isEmpty()) error("Empty response from Gemini.")
            result
        }
    }

    suspend fun analyzeFoodPhoto(
        bitmap: Bitmap,
        approvedPayload: String,
        isFa: Boolean
    ): FoodEstimateResult {
        val scaled = scaleBitmapUnderLimit(bitmap)
        val instruction = if (isFa) {
            "این عکس غذا را تحلیل کن و یک برآورد تقریبی از نام غذا، کالری، پروتئین، کربوهیدرات و چربی بده. یادآور شو که مقادیر تقریبی هستند.\n$approvedPayload"
        } else {
            "Analyze this meal photo and return approximate estimated calories and macros. Emphasize values are estimates.\n$approvedPayload"
        }
        val jsonStr = runWithFallback(primaryFoodModel, fallbackFoodModel) { model ->
            val buffer = StringBuilder()
            val prompt = content {
                image(scaled)
                text(instruction)
            }
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonStr.isBlank()) error("Empty response from Gemini food estimator.")
        val cleanedJson = extractJsonObject(jsonStr)
        val json = JSONObject(cleanedJson)
        return FoodEstimateResult(
            foodName = json.optString("foodName", if (isFa) "وعده غذایی" else "Meal"),
            calories = json.optInt("calories", 350).coerceAtLeast(0),
            proteinG = json.optInt("proteinG", 15).coerceAtLeast(0),
            carbsG = json.optInt("carbsG", 40).coerceAtLeast(0),
            fatG = json.optInt("fatG", 12).coerceAtLeast(0),
            disclaimer = json.optString(
                "notes",
                if (isFa) "برآورد تقریبی هوش مصنوعی — لطفاً پیش از ذخیره بررسی و اصلاح کنید."
                else "Approximate AI estimate — please review and adjust before saving."
            )
        )
    }

    /**
     * Generates a structured personalized workout plan via Firebase AI Logic (Gemini)
     * and ALWAYS validates every prescribed exercise through [WorkoutSafetyValidator].
     * Throws on network/AI failure so callers can explicitly fall back to LocalPersonalizedWorkoutGenerator.
     */
    suspend fun generatePersonalizedWorkoutPlan(
        requestId: String,
        workoutContext: WorkoutGenerationContext,
        memoryContextText: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PersonalizedWorkoutCardData {
        val blockedZones = WorkoutSafetyValidator.collectBlockedZones(workoutContext)
        val blockedIds = WorkoutSafetyValidator.collectBlockedExerciseIds(workoutContext)
        val allowedCatalog = ExerciseCatalog.all.filter {
            WorkoutSafetyValidator.isExerciseSafe(it, blockedZones, blockedIds, workoutContext.hasSevereInjury)
        }
        val prompt = buildString {
            appendLine("Create a safe, personalized workout plan as strict JSON matching the schema.")
            appendLine("User Profile: goal=${workoutContext.goal}, experience=${workoutContext.experience}, availableMinutes=${workoutContext.availableMinutes}, venue=${if (workoutContext.isGymMode) "gym" else "home"}, equipment=${workoutContext.equipmentNote}")
            appendLine("Blocked pain zones (NEVER target): ${blockedZones.ifEmpty { setOf("none") }.joinToString(", ")}")
            appendLine("Blocked disliked/pain exercise IDs (NEVER include): ${blockedIds.ifEmpty { setOf("none") }.joinToString(", ")}")
            if (workoutContext.recentLogs.isNotEmpty()) {
                val recent = workoutContext.recentLogs.take(4).joinToString("; ") {
                    "${it.titleEn} (${it.category}, ${it.durationSeconds / 60}m, fatigue=${it.perceivedFatigue}/5)"
                }
                appendLine("Recent completed workouts: $recent")
            }
            if (memoryContextText.isNotBlank()) {
                appendLine("Persistent Memory Context:")
                appendLine(memoryContextText.take(1200))
            }
            appendLine("ALLOWED exerciseId VALUES (choose ONLY 3 to 6 IDs from this exact list):")
            allowedCatalog.forEach { ex ->
                appendLine("- ${ex.id}: ${ex.nameEn} (${ex.category.name}, ${ex.difficulty}, ${if (ex.isTimedSeconds) "timed_sec" else "reps"})")
            }
            appendLine("Include bilingual Persian (titleFa, summaryFa, instructionFa, safetyNoteFa, safetyNotesFa) and English fields.")
        }

        val rawJson = workoutTransportOverride?.invoke(prompt) ?: runWithFallback(
            primary = primaryWorkoutModel,
            fallback = fallbackWorkoutModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) error("Empty response from Gemini workout generator.")
        val root = JSONObject(extractJsonObject(rawJson))

        val candidates = buildList {
            root.optJSONArray("exercises")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val exId = o.optString("exerciseId").trim()
                    val item = ExerciseCatalog.findById(exId) ?: continue
                    val spec = ExerciseDemoCatalog.specFor(item)
                    add(
                        PrescribedExercise(
                            exerciseId = item.id,
                            sets = o.optInt("sets", item.defaultSets).coerceIn(1, 5),
                            repsOrSec = o.optInt("repsOrSec", item.defaultRepsOrSec).coerceIn(5, 90),
                            isTimedSeconds = item.isTimedSeconds,
                            restSeconds = o.optInt("restSeconds", 45).coerceIn(20, 120),
                            instructionFa = o.optString("instructionFa").ifBlank { spec.executionFa },
                            instructionEn = o.optString("instructionEn").ifBlank { spec.executionEn },
                            safetyNoteFa = o.optString("safetyNoteFa").ifBlank { spec.safetyInstructionsFa },
                            safetyNoteEn = o.optString("safetyNoteEn").ifBlank { spec.safetyInstructionsEn }
                        )
                    )
                }
            }
        }

        val sanitized = WorkoutSafetyValidator.sanitizePrescribedList(
            candidates = candidates,
            context = workoutContext,
            desiredMinCount = 3,
            desiredMaxCount = 6
        )

        val mergedSafetyFa = listOf(root.optString("safetyNotesFa").trim(), sanitized.safetyNotesFa)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        val mergedSafetyEn = listOf(root.optString("safetyNotesEn").trim(), sanitized.safetyNotesEn)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")

        return PersonalizedWorkoutCardData(
            ownerKey = workoutContext.ownerKey,
            requestId = requestId,
            epochDay = workoutContext.epochDay,
            dateLabel = PersonalizedWorkoutCardData.formatDateLabel(nowMillis),
            status = GeneratedWorkoutStatus.ACTIVE,
            titleFa = root.optString("titleFa").ifBlank { "برنامه شخصی‌سازی‌شده فیتو" },
            titleEn = root.optString("titleEn").ifBlank { "Fito Personalized Workout" },
            summaryFa = root.optString("summaryFa").ifBlank { "ساخته‌شده بر اساس هدف، سطح و محدودیت‌های ثبت‌شده شما." },
            summaryEn = root.optString("summaryEn").ifBlank { "Built from your goal, level, and recorded safety notes." },
            category = root.optString("category", "STRENGTH").uppercase().takeIf {
                it in setOf("STRENGTH", "CARDIO", "CORE", "YOGA", "STRETCHING", "LIGHT")
            } ?: "STRENGTH",
            difficulty = root.optString("difficulty", workoutContext.experience).uppercase().takeIf {
                it in setOf("BEGINNER", "INTERMEDIATE", "ADVANCED")
            } ?: workoutContext.experience,
            estimatedDurationMin = root.optInt("estimatedDurationMin", workoutContext.availableMinutes).coerceIn(8, 75),
            exercises = sanitized.exercises,
            safetyNotesFa = mergedSafetyFa,
            safetyNotesEn = mergedSafetyEn,
            source = GeneratedWorkoutSource.GEMINI_AI,
            generationFingerprint = WorkoutSafetyValidator.buildGenerationFingerprint(workoutContext),
            createdAt = nowMillis,
            updatedAt = nowMillis
        )
    }

    private fun scaleBitmapUnderLimit(src: Bitmap, maxDim: Int = 1024): Bitmap {
        val ratio = minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height, 1f)
        if (ratio >= 1f) return src
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    internal fun extractJsonObject(raw: String): String {
        val stripped = raw
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        val start = stripped.indexOf('{')
        val end = stripped.lastIndexOf('}')
        return if (start >= 0 && end > start) stripped.substring(start, end + 1) else stripped
    }
}
