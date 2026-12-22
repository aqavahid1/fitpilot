package com.fitpilot.fitness.data.repository

import androidx.room.withTransaction
import com.fitpilot.fitness.data.local.FitoGeneratedWorkoutEntity
import com.fitpilot.fitness.data.local.FitPilotDatabase
import com.fitpilot.fitness.domain.DiscomfortReportItem
import com.fitpilot.fitness.domain.GeneratedWorkoutSource
import com.fitpilot.fitness.domain.GeneratedWorkoutStatus
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.domain.PrescribedExercise
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PersonalizedWorkoutRepository(
    private val db: FitPilotDatabase
) {
    private val dao = db.fitoGeneratedWorkoutDao()

    fun observeActiveWorkout(ownerKey: String): Flow<PersonalizedWorkoutCardData?> =
        dao.observeActiveForOwner(ownerKey).map { it?.toDomain() }

    fun observeWorkoutHistory(ownerKey: String, limit: Int = 30): Flow<List<PersonalizedWorkoutCardData>> =
        dao.observeHistoryForOwner(ownerKey, limit).map { list -> list.map { it.toDomain() } }

    suspend fun getActiveWorkoutOnce(ownerKey: String): PersonalizedWorkoutCardData? =
        dao.getActiveForOwnerOnce(ownerKey)?.toDomain()

    suspend fun getHistoryOnce(ownerKey: String, limit: Int = 30): List<PersonalizedWorkoutCardData> =
        dao.getHistoryForOwnerOnce(ownerKey, limit).map { it.toDomain() }

    suspend fun getByRequestId(ownerKey: String, requestId: String): PersonalizedWorkoutCardData? =
        dao.getByRequestId(ownerKey, requestId)?.toDomain()

    /**
     * Atomically saves a new generated workout for [ownerKey] with strict idempotency:
     * - If an entry with the same (ownerKey, requestId) already exists, returns it without creating duplicates.
     * - Otherwise archives any previous ACTIVE / IN_PROGRESS plan (preserving full history) and inserts the new ACTIVE plan.
     */
    suspend fun saveGeneratedWorkoutIdempotent(
        data: PersonalizedWorkoutCardData
    ): PersonalizedWorkoutCardData = db.withTransaction {
        val existing = dao.getByRequestId(data.ownerKey, data.requestId)
        if (existing != null) {
            return@withTransaction existing.toDomain()
        }
        val now = data.updatedAt.coerceAtLeast(System.currentTimeMillis())
        dao.archiveActiveForOwner(data.ownerKey, now)
        val entity = data.toEntity(now)
        val rowId = dao.insertIgnore(entity)
        if (rowId == -1L) {
            // Concurrent retry raced into the unique index — return existing row safely
            return@withTransaction dao.getByRequestId(data.ownerKey, data.requestId)?.toDomain() ?: data
        }
        entity.copy(id = rowId).toDomain()
    }

    suspend fun updateWorkoutProgress(
        ownerKey: String,
        workoutId: Long,
        exercises: List<PrescribedExercise>,
        status: GeneratedWorkoutStatus = GeneratedWorkoutStatus.IN_PROGRESS,
        nowMillis: Long = System.currentTimeMillis()
    ): PersonalizedWorkoutCardData? {
        val existing = dao.getByIdForOwner(workoutId, ownerKey) ?: return null
        val updated = existing.copy(
            status = status.name,
            exercisesJson = PersonalizedWorkoutCardData.serializeExercisesJson(exercises),
            updatedAt = nowMillis
        )
        dao.update(updated)
        return updated.toDomain()
    }

    suspend fun markWorkoutCompleted(
        ownerKey: String,
        workoutId: Long,
        exercises: List<PrescribedExercise>,
        discomfortNotes: List<DiscomfortReportItem>,
        completedAt: Long = System.currentTimeMillis()
    ): PersonalizedWorkoutCardData? {
        val existing = dao.getByIdForOwner(workoutId, ownerKey) ?: return null
        val updated = existing.copy(
            status = GeneratedWorkoutStatus.COMPLETED.name,
            exercisesJson = PersonalizedWorkoutCardData.serializeExercisesJson(exercises),
            discomfortNotesJson = PersonalizedWorkoutCardData.serializeDiscomfortJson(discomfortNotes),
            updatedAt = completedAt,
            completedAt = completedAt
        )
        dao.update(updated)
        return updated.toDomain()
    }

    suspend fun clearForOwner(ownerKey: String) {
        dao.clearForOwner(ownerKey)
    }

    private fun FitoGeneratedWorkoutEntity.toDomain(): PersonalizedWorkoutCardData =
        PersonalizedWorkoutCardData(
            id = id,
            ownerKey = ownerKey,
            requestId = requestId,
            planId = planId,
            epochDay = epochDay,
            dateLabel = dateLabel,
            status = GeneratedWorkoutStatus.fromRaw(status),
            titleFa = titleFa,
            titleEn = titleEn,
            summaryFa = summaryFa,
            summaryEn = summaryEn,
            category = category,
            difficulty = difficulty,
            estimatedDurationMin = estimatedDurationMin,
            exercises = PersonalizedWorkoutCardData.parseExercisesJson(exercisesJson),
            safetyNotesFa = safetyNotesFa,
            safetyNotesEn = safetyNotesEn,
            source = GeneratedWorkoutSource.fromRaw(source),
            generationFingerprint = generationFingerprint,
            createdAt = createdAt,
            updatedAt = updatedAt,
            completedAt = completedAt,
            discomfortNotes = PersonalizedWorkoutCardData.parseDiscomfortJson(discomfortNotesJson)
        )

    private fun PersonalizedWorkoutCardData.toEntity(nowMillis: Long): FitoGeneratedWorkoutEntity =
        FitoGeneratedWorkoutEntity(
            id = id,
            ownerKey = ownerKey,
            requestId = requestId,
            planId = planId,
            epochDay = epochDay,
            dateLabel = dateLabel,
            status = status.name,
            titleFa = titleFa,
            titleEn = titleEn,
            summaryFa = summaryFa,
            summaryEn = summaryEn,
            category = category,
            difficulty = difficulty,
            estimatedDurationMin = estimatedDurationMin,
            exercisesJson = PersonalizedWorkoutCardData.serializeExercisesJson(exercises),
            safetyNotesFa = safetyNotesFa,
            safetyNotesEn = safetyNotesEn,
            source = source.name,
            generationFingerprint = generationFingerprint,
            createdAt = createdAt,
            updatedAt = nowMillis,
            completedAt = completedAt,
            discomfortNotesJson = PersonalizedWorkoutCardData.serializeDiscomfortJson(discomfortNotes)
        )
}
