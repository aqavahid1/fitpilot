package com.fitpilot.fitness.domain

import com.fitpilot.fitness.data.local.MemoryCategory
import com.fitpilot.fitness.data.local.SmartFitOnboardingProfile
import com.fitpilot.fitness.data.local.UserProfileEntity
import com.fitpilot.fitness.data.local.WorkoutLogEntity
import com.fitpilot.fitness.data.local.WorkoutMemoryEventType
import com.fitpilot.fitness.data.local.WorkoutPlanEntity
import com.fitpilot.fitness.data.repository.DecryptedFitoMemory
import com.fitpilot.fitness.data.repository.DecryptedInjury
import com.fitpilot.fitness.data.repository.DecryptedWorkoutMemory
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GeneratedWorkoutStatus(val labelFa: String, val labelEn: String) {
    ACTIVE("فعال", "Active"),
    IN_PROGRESS("در حال انجام", "In Progress"),
    COMPLETED("تکمیل‌شده", "Completed"),
    ARCHIVED("آرشیو", "Archived");

    companion object {
        fun fromRaw(raw: String?): GeneratedWorkoutStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class GeneratedWorkoutSource(val badgeFa: String, val badgeEn: String) {
    GEMINI_AI("فیتو AI", "Fito AI"),
    LOCAL_SAFETY_PLANNER("برنامه‌ریز ایمن آفلاین", "Offline Safety Planner");

    companion object {
        fun fromRaw(raw: String?): GeneratedWorkoutSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOCAL_SAFETY_PLANNER
    }
}

data class PrescribedExercise(
    val exerciseId: String,
    val sets: Int,
    val repsOrSec: Int,
    val isTimedSeconds: Boolean,
    val restSeconds: Int,
    val instructionFa: String,
    val instructionEn: String,
    val safetyNoteFa: String,
    val safetyNoteEn: String,
    val completedSets: Int = 0,
    val skipped: Boolean = false,
    val discomfortReported: Boolean = false,
    val discomfortNote: String = ""
) {
    val catalogItem: ExerciseItem? get() = ExerciseCatalog.findById(exerciseId)
    val demoSpec: ExerciseDemoSpec? get() = catalogItem?.let { ExerciseDemoCatalog.specFor(it) }
}

data class DiscomfortReportItem(
    val exerciseId: String,
    val exerciseName: String,
    val note: String
)

data class PersonalizedWorkoutCardData(
    val id: Long = 0L,
    val ownerKey: String,
    val requestId: String,
    val planId: Long? = null,
    val epochDay: Long,
    val dateLabel: String,
    val status: GeneratedWorkoutStatus = GeneratedWorkoutStatus.ACTIVE,
    val titleFa: String,
    val titleEn: String,
    val summaryFa: String,
    val summaryEn: String,
    val category: String,
    val difficulty: String,
    val estimatedDurationMin: Int,
    val exercises: List<PrescribedExercise>,
    val safetyNotesFa: String = "",
    val safetyNotesEn: String = "",
    val source: GeneratedWorkoutSource = GeneratedWorkoutSource.LOCAL_SAFETY_PLANNER,
    val generationFingerprint: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val discomfortNotes: List<DiscomfortReportItem> = emptyList()
) {
    fun toWorkoutPlanEntity(): WorkoutPlanEntity = WorkoutPlanEntity(
        id = planId ?: 0L,
        titleFa = titleFa,
        titleEn = titleEn,
        category = category,
        difficulty = difficulty,
        durationMinutes = estimatedDurationMin,
        scheduledDaysCsv = "",
        exerciseIdsCsv = exercises.joinToString(",") { it.exerciseId },
        isCustom = false,
        createdAt = createdAt
    )

    companion object {
        fun formatDateLabel(epochMillis: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))

        fun serializeExercisesJson(list: List<PrescribedExercise>): String {
            val arr = JSONArray()
            list.forEach { ex ->
                arr.put(
                    JSONObject().apply {
                        put("exerciseId", ex.exerciseId)
                        put("sets", ex.sets)
                        put("repsOrSec", ex.repsOrSec)
                        put("isTimedSeconds", ex.isTimedSeconds)
                        put("restSeconds", ex.restSeconds)
                        put("instructionFa", ex.instructionFa)
                        put("instructionEn", ex.instructionEn)
                        put("safetyNoteFa", ex.safetyNoteFa)
                        put("safetyNoteEn", ex.safetyNoteEn)
                        put("completedSets", ex.completedSets)
                        put("skipped", ex.skipped)
                        put("discomfortReported", ex.discomfortReported)
                        put("discomfortNote", ex.discomfortNote)
                    }
                )
            }
            return arr.toString()
        }

        fun parseExercisesJson(raw: String): List<PrescribedExercise> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("exerciseId").trim()
                        val item = ExerciseCatalog.findById(id) ?: continue
                        val spec = ExerciseDemoCatalog.specFor(item)
                        add(
                            PrescribedExercise(
                                exerciseId = item.id,
                                sets = o.optInt("sets", item.defaultSets).coerceIn(1, 6),
                                repsOrSec = o.optInt("repsOrSec", item.defaultRepsOrSec).coerceIn(5, 120),
                                isTimedSeconds = o.optBoolean("isTimedSeconds", item.isTimedSeconds),
                                restSeconds = o.optInt("restSeconds", 45).coerceIn(15, 180),
                                instructionFa = o.optString("instructionFa").ifBlank { spec.executionFa },
                                instructionEn = o.optString("instructionEn").ifBlank { spec.executionEn },
                                safetyNoteFa = o.optString("safetyNoteFa").ifBlank { spec.safetyInstructionsFa },
                                safetyNoteEn = o.optString("safetyNoteEn").ifBlank { spec.safetyInstructionsEn },
                                completedSets = o.optInt("completedSets", 0).coerceAtLeast(0),
                                skipped = o.optBoolean("skipped", false),
                                discomfortReported = o.optBoolean("discomfortReported", false),
                                discomfortNote = o.optString("discomfortNote", "")
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeDiscomfortJson(list: List<DiscomfortReportItem>): String {
            val arr = JSONArray()
            list.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("exerciseId", d.exerciseId)
                        put("exerciseName", d.exerciseName)
                        put("note", d.note)
                    }
                )
            }
            return arr.toString()
        }

        fun parseDiscomfortJson(raw: String): List<DiscomfortReportItem> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val exId = o.optString("exerciseId").trim()
                        if (exId.isNotEmpty()) {
                            add(
                                DiscomfortReportItem(
                                    exerciseId = exId,
                                    exerciseName = o.optString("exerciseName", exId),
                                    note = o.optString("note", "")
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class WorkoutGenerationContext(
    val ownerKey: String,
    val profile: UserProfileEntity?,
    val onboardingProfile: SmartFitOnboardingProfile = SmartFitOnboardingProfile(),
    val activeInjuries: List<DecryptedInjury> = emptyList(),
    val memories: List<DecryptedFitoMemory> = emptyList(),
    val workoutMemories: List<DecryptedWorkoutMemory> = emptyList(),
    val recentLogs: List<WorkoutLogEntity> = emptyList(),
    val isFa: Boolean = true,
    val isGymMode: Boolean = false,
    val epochDay: Long = System.currentTimeMillis() / 86_400_000L
) {
    val availableMinutes: Int get() = (profile?.availableMinutesPerDay ?: 20).coerceIn(10, 60)
    val experience: String get() = profile?.experience ?: "BEGINNER"
    val goal: String get() = profile?.goal ?: "GENERAL_WELLNESS"
    val equipmentNote: String
        get() = memories.firstOrNull {
            it.isActive && (it.category == MemoryCategory.EQUIPMENT || it.memoryKey == "available_equipment")
        }?.value ?: if (isGymMode) "standard bodyweight/gym space" else "no equipment (bodyweight only)"
    val hasSevereInjury: Boolean get() = activeInjuries.any { it.entity.severity >= 7 }
}

data class SanitizedWorkoutResult(
    val exercises: List<PrescribedExercise>,
    val removedIds: List<String>,
    val substitutedPairs: List<Pair<String, String>>,
    val safetyNotesFa: String,
    val safetyNotesEn: String
)

/**
 * Deterministic safety gate enforced on BOTH AI-generated plans and local fallback plans.
 * Never allows any exercise conflicting with active injuries, pain memories, or disliked movements.
 */
object WorkoutSafetyValidator {

    fun collectBlockedZones(context: WorkoutGenerationContext): Set<String> {
        val zones = mutableSetOf<String>()
        context.activeInjuries.filter { !it.entity.clearedForExercise }.forEach {
            zones.add(it.entity.bodyZoneId.lowercase(Locale.US))
        }
        context.memories.filter { it.isActive }.forEach { mem ->
            if (mem.memoryKey.startsWith("injury:", ignoreCase = true)) {
                val valLower = mem.value.lowercase(Locale.US)
                // Only skip if user explicitly reported recovery/improvement AND there's no active injury record
                val recovered = ("improved" in valLower || "pain is gone" in valLower || "بهتر شد" in valLower || "خوب شد" in valLower)
                if (!recovered) {
                    zones.add(mem.memoryKey.substringAfter(":").trim().lowercase(Locale.US))
                }
            }
        }
        return zones
    }

    fun collectBlockedExerciseIds(context: WorkoutGenerationContext): Set<String> {
        val blocked = mutableSetOf<String>()
        context.memories.filter { it.isActive }.forEach { mem ->
            when {
                mem.memoryKey.startsWith("disliked_exercise:", ignoreCase = true) ->
                    blocked.add(mem.memoryKey.substringAfter(":").trim().lowercase(Locale.US))
                mem.memoryKey.startsWith("discomfort_exercise:", ignoreCase = true) ->
                    blocked.add(mem.memoryKey.substringAfter(":").trim().lowercase(Locale.US))
            }
        }
        context.workoutMemories.forEach { wm ->
            if (wm.eventType == WorkoutMemoryEventType.DISLIKED || wm.eventType == WorkoutMemoryEventType.DISCOMFORT) {
                if (wm.exerciseId.isNotBlank() && wm.exerciseId != "*") {
                    blocked.add(wm.exerciseId.trim().lowercase(Locale.US))
                }
            }
        }
        return blocked
    }

    fun isExerciseSafe(
        item: ExerciseItem,
        blockedZones: Set<String>,
        blockedIds: Set<String>,
        hasSevereInjury: Boolean
    ): Boolean {
        if (item.id.lowercase(Locale.US) in blockedIds) return false
        if (item.affectedZones.any { it.id.lowercase(Locale.US) in blockedZones }) return false
        if (hasSevereInjury && item.category !in setOf(WorkoutCategory.STRETCHING, WorkoutCategory.LIGHT)) {
            return false
        }
        return true
    }

    fun sanitizePrescribedList(
        candidates: List<PrescribedExercise>,
        context: WorkoutGenerationContext,
        desiredMinCount: Int = 3,
        desiredMaxCount: Int = 6
    ): SanitizedWorkoutResult {
        val blockedZones = collectBlockedZones(context)
        val blockedIds = collectBlockedExerciseIds(context)
        val severe = context.hasSevereInjury

        val finalList = mutableListOf<PrescribedExercise>()
        val seenIds = mutableSetOf<String>()
        val removed = mutableListOf<String>()
        val substituted = mutableListOf<Pair<String, String>>()

        fun toPrescribed(item: ExerciseItem, src: PrescribedExercise? = null): PrescribedExercise {
            val spec = ExerciseDemoCatalog.specFor(item)
            val baseSets = when (context.experience.uppercase(Locale.US)) {
                "BEGINNER" -> item.defaultSets.coerceAtMost(3)
                "ADVANCED" -> (item.defaultSets + 1).coerceAtMost(5)
                else -> item.defaultSets
            }
            val baseRest = when (context.experience.uppercase(Locale.US)) {
                "BEGINNER" -> 50
                "ADVANCED" -> 35
                else -> 45
            }
            return PrescribedExercise(
                exerciseId = item.id,
                sets = (src?.sets ?: baseSets).coerceIn(1, 5),
                repsOrSec = (src?.repsOrSec ?: item.defaultRepsOrSec).coerceIn(5, 90),
                isTimedSeconds = item.isTimedSeconds,
                restSeconds = (src?.restSeconds ?: baseRest).coerceIn(20, 120),
                instructionFa = src?.instructionFa?.ifBlank { spec.executionFa } ?: spec.executionFa,
                instructionEn = src?.instructionEn?.ifBlank { spec.executionEn } ?: spec.executionEn,
                safetyNoteFa = src?.safetyNoteFa?.ifBlank { spec.safetyInstructionsFa } ?: spec.safetyInstructionsFa,
                safetyNoteEn = src?.safetyNoteEn?.ifBlank { spec.safetyInstructionsEn } ?: spec.safetyInstructionsEn
            )
        }

        candidates.forEach { cand ->
            if (finalList.size >= desiredMaxCount) return@forEach
            val item = ExerciseCatalog.findById(cand.exerciseId) ?: return@forEach
            if (isExerciseSafe(item, blockedZones, blockedIds, severe)) {
                if (seenIds.add(item.id)) {
                    finalList.add(toPrescribed(item, cand))
                }
            } else {
                val alt = item.safeLowRiskAlternativeId?.let { ExerciseCatalog.findById(it) }
                if (alt != null && seenIds.add(alt.id) && isExerciseSafe(alt, blockedZones, blockedIds, severe)) {
                    finalList.add(toPrescribed(alt))
                    substituted.add(item.id to alt.id)
                } else {
                    removed.add(item.id)
                }
            }
        }

        // Fill with safe catalog exercises so the user always gets a coherent plan if safe options exist
        if (finalList.size < desiredMinCount) {
            val safePool = ExerciseCatalog.all.filter {
                it.id !in seenIds && isExerciseSafe(it, blockedZones, blockedIds, severe)
            }.sortedWith(
                compareBy<ExerciseItem> {
                    if (context.experience == "BEGINNER" && it.difficulty == "BEGINNER") 0 else 1
                }.thenBy {
                    when (context.goal) {
                        "FAT_LOSS" -> if (it.category == WorkoutCategory.CARDIO || it.category == WorkoutCategory.STRENGTH) 0 else 1
                        "MUSCLE_TONE" -> if (it.category == WorkoutCategory.STRENGTH || it.category == WorkoutCategory.CORE) 0 else 1
                        "ENDURANCE" -> if (it.category == WorkoutCategory.CARDIO || it.category == WorkoutCategory.LIGHT) 0 else 1
                        else -> if (it.category == WorkoutCategory.LIGHT || it.category == WorkoutCategory.STRETCHING) 0 else 1
                    }
                }
            )
            for (ex in safePool) {
                if (finalList.size >= desiredMinCount) break
                if (seenIds.add(ex.id)) {
                    finalList.add(toPrescribed(ex))
                }
            }
        }

        val safetyFa = buildString {
            if (severe) {
                append("به‌دلیل ثبت ناراحتی شدید (۷+)، این جلسه فقط شامل حرکات بسیار سبک و ایمن است. در صورت ادامه درد، تمرین را متوقف و با پزشک مشورت کنید.")
            } else if (substituted.isNotEmpty() || removed.isNotEmpty() || blockedZones.isNotEmpty()) {
                val names = (substituted.mapNotNull { ExerciseCatalog.findById(it.first)?.nameFa } +
                    removed.mapNotNull { ExerciseCatalog.findById(it)?.nameFa }).distinct()
                if (names.isNotEmpty()) {
                    append("برای ایمنی مفاصل، حرکات زیر حذف یا با جایگزین سبک تعویض شدند: ${names.joinToString("، ")}.")
                } else {
                    append("این برنامه بر اساس نواحی حساس ثبت‌شده شما فیلتر شده است.")
                }
            } else {
                append("با ریتم کنترل‌شده تمرین کنید و در صورت احساس درد تیز یا سرگیجه فوراً توقف کنید.")
            }
        }

        val safetyEn = buildString {
            if (severe) {
                append("Because a high-severity limitation (7+) is active, only gentle low-load movements are included. Stop and consult a clinician if pain persists.")
            } else if (substituted.isNotEmpty() || removed.isNotEmpty() || blockedZones.isNotEmpty()) {
                val names = (substituted.mapNotNull { ExerciseCatalog.findById(it.first)?.nameEn } +
                    removed.mapNotNull { ExerciseCatalog.findById(it)?.nameEn }).distinct()
                if (names.isNotEmpty()) {
                    append("For joint safety, the following were removed or substituted with lower-load alternatives: ${names.joinToString(", ")}.")
                } else {
                    append("Filtered against your recorded pain zones and movement preferences.")
                }
            } else {
                append("Move with controlled tempo and stop immediately if you feel sharp pain or dizziness.")
            }
        }

        return SanitizedWorkoutResult(
            exercises = finalList,
            removedIds = removed,
            substitutedPairs = substituted,
            safetyNotesFa = safetyFa,
            safetyNotesEn = safetyEn
        )
    }

    fun buildGenerationFingerprint(context: WorkoutGenerationContext): String {
        val raw = buildString {
            append(context.ownerKey).append('|')
            append(context.epochDay).append('|')
            append(context.goal).append('|')
            append(context.experience).append('|')
            append(context.availableMinutes).append('|')
            append(context.isGymMode).append('|')
            append(collectBlockedZones(context).sorted().joinToString(",")).append('|')
            append(collectBlockedExerciseIds(context).sorted().joinToString(",")).append('|')
            append(context.equipmentNote)
        }
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(Charsets.UTF_8))
                .take(8)
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            raw.hashCode().toUInt().toString(16)
        }
    }
}

/**
 * Honest deterministic local workout generator used when offline or if Gemini is unavailable.
 * Always passes through [WorkoutSafetyValidator] before returning.
 */
object LocalPersonalizedWorkoutGenerator {

    fun generate(
        requestId: String,
        context: WorkoutGenerationContext,
        nowMillis: Long = System.currentTimeMillis()
    ): PersonalizedWorkoutCardData {
        val targetCount = when {
            context.availableMinutes <= 12 -> 3
            context.availableMinutes <= 22 -> 4
            else -> 5
        }

        val seedIds = when {
            context.hasSevereInjury -> listOf(
                "step_touch_cardio",
                "yoga_cat_cow",
                "yoga_child_pose"
            )
            context.goal == "FAT_LOSS" -> listOf(
                "jumping_jacks",
                "bodyweight_squat",
                "wall_incline_pushup",
                "mountain_climber",
                "forearm_plank"
            )
            context.goal == "MUSCLE_TONE" -> listOf(
                "bodyweight_squat",
                "classic_pushup",
                "glute_bridge",
                "reverse_lunge",
                "bird_dog"
            )
            context.goal == "ENDURANCE" -> listOf(
                "step_touch_cardio",
                "jumping_jacks",
                "wall_sit",
                "mountain_climber",
                "forearm_plank"
            )
            else -> listOf(
                "bodyweight_squat",
                "wall_incline_pushup",
                "glute_bridge",
                "bird_dog",
                "yoga_child_pose"
            )
        }

        val rawCandidates = seedIds.mapNotNull { id ->
            val item = ExerciseCatalog.findById(id) ?: return@mapNotNull null
            val spec = ExerciseDemoCatalog.specFor(item)
            PrescribedExercise(
                exerciseId = item.id,
                sets = when (context.experience) {
                    "BEGINNER" -> item.defaultSets.coerceAtMost(3)
                    "ADVANCED" -> (item.defaultSets + 1).coerceAtMost(4)
                    else -> item.defaultSets
                },
                repsOrSec = item.defaultRepsOrSec,
                isTimedSeconds = item.isTimedSeconds,
                restSeconds = if (context.experience == "BEGINNER") 50 else 40,
                instructionFa = spec.executionFa,
                instructionEn = spec.executionEn,
                safetyNoteFa = spec.safetyInstructionsFa,
                safetyNoteEn = spec.safetyInstructionsEn
            )
        }

        val sanitized = WorkoutSafetyValidator.sanitizePrescribedList(
            candidates = rawCandidates,
            context = context,
            desiredMinCount = minOf(targetCount, 4).coerceAtLeast(1),
            desiredMaxCount = targetCount
        )

        val category = when {
            context.hasSevereInjury -> "LIGHT"
            context.goal == "FAT_LOSS" -> "CARDIO"
            context.goal == "MUSCLE_TONE" -> "STRENGTH"
            context.goal == "ENDURANCE" -> "CARDIO"
            else -> "STRENGTH"
        }

        val titleFa = when {
            context.hasSevereInjury -> "ریکاوری فوق‌ایمن امروز فیتو"
            context.goal == "FAT_LOSS" -> "برنامه چربی‌سوزی هوشمند امروز"
            context.goal == "MUSCLE_TONE" -> "قدرتی و فرم‌دهی شخصی‌سازی‌شده"
            context.goal == "ENDURANCE" -> "استقامت و انرژی بدون تجهیزات"
            else -> "فول‌بادی متعادل امروز فیتو"
        }
        val titleEn = when {
            context.hasSevereInjury -> "Today's Gentle Safety Recovery"
            context.goal == "FAT_LOSS" -> "Smart Fat-Loss Session"
            context.goal == "MUSCLE_TONE" -> "Personalized Tone & Strength"
            context.goal == "ENDURANCE" -> "No-Equipment Endurance Flow"
            else -> "Balanced Full-Body Session"
        }

        val summaryFa = "طراحی‌شده برای سطح ${context.experience} با هدف ${context.goal} در حدود ${context.availableMinutes} دقیقه (${sanitized.exercises.size} حرکت ایمن)."
        val summaryEn = "Built for ${context.experience.lowercase(Locale.US)} level targeting ${context.goal.lowercase(Locale.US).replace('_', ' ')} in ~${context.availableMinutes} min (${sanitized.exercises.size} safe exercises)."

        return PersonalizedWorkoutCardData(
            ownerKey = context.ownerKey,
            requestId = requestId,
            epochDay = context.epochDay,
            dateLabel = PersonalizedWorkoutCardData.formatDateLabel(nowMillis),
            status = GeneratedWorkoutStatus.ACTIVE,
            titleFa = titleFa,
            titleEn = titleEn,
            summaryFa = summaryFa,
            summaryEn = summaryEn,
            category = category,
            difficulty = if (context.hasSevereInjury) "BEGINNER" else context.experience,
            estimatedDurationMin = (sanitized.exercises.size * 4).coerceIn(10, context.availableMinutes.coerceAtLeast(12)),
            exercises = sanitized.exercises,
            safetyNotesFa = sanitized.safetyNotesFa,
            safetyNotesEn = sanitized.safetyNotesEn,
            source = GeneratedWorkoutSource.LOCAL_SAFETY_PLANNER,
            generationFingerprint = WorkoutSafetyValidator.buildGenerationFingerprint(context),
            createdAt = nowMillis,
            updatedAt = nowMillis
        )
    }
}
