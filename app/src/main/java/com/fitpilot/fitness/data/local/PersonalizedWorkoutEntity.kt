package com.fitpilot.fitness.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "fito_generated_workouts",
    indices = [
        Index(value = ["ownerKey", "requestId"], unique = true),
        Index(value = ["ownerKey", "status", "createdAt"])
    ]
)
data class FitoGeneratedWorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerKey: String = "local_user_1",
    val requestId: String,
    val planId: Long? = null,
    val epochDay: Long,
    val dateLabel: String,
    val status: String = "ACTIVE",
    val titleFa: String,
    val titleEn: String,
    val summaryFa: String,
    val summaryEn: String,
    val category: String,
    val difficulty: String,
    val estimatedDurationMin: Int,
    val exercisesJson: String,
    val safetyNotesFa: String = "",
    val safetyNotesEn: String = "",
    val source: String = "LOCAL_SAFETY_PLANNER",
    val generationFingerprint: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val discomfortNotesJson: String = "[]"
)

@Dao
interface FitoGeneratedWorkoutDao {
    @Query(
        "SELECT * FROM fito_generated_workouts " +
            "WHERE ownerKey = :ownerKey AND status IN ('ACTIVE', 'IN_PROGRESS') " +
            "ORDER BY updatedAt DESC, id DESC LIMIT 1"
    )
    fun observeActiveForOwner(ownerKey: String): Flow<FitoGeneratedWorkoutEntity?>

    @Query(
        "SELECT * FROM fito_generated_workouts " +
            "WHERE ownerKey = :ownerKey AND status IN ('ACTIVE', 'IN_PROGRESS') " +
            "ORDER BY updatedAt DESC, id DESC LIMIT 1"
    )
    suspend fun getActiveForOwnerOnce(ownerKey: String): FitoGeneratedWorkoutEntity?

    @Query("SELECT * FROM fito_generated_workouts WHERE ownerKey = :ownerKey ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeHistoryForOwner(ownerKey: String, limit: Int = 30): Flow<List<FitoGeneratedWorkoutEntity>>

    @Query("SELECT * FROM fito_generated_workouts WHERE ownerKey = :ownerKey ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun getHistoryForOwnerOnce(ownerKey: String, limit: Int = 30): List<FitoGeneratedWorkoutEntity>

    @Query("SELECT * FROM fito_generated_workouts WHERE ownerKey = :ownerKey AND requestId = :requestId LIMIT 1")
    suspend fun getByRequestId(ownerKey: String, requestId: String): FitoGeneratedWorkoutEntity?

    @Query("SELECT * FROM fito_generated_workouts WHERE id = :id AND ownerKey = :ownerKey LIMIT 1")
    suspend fun getByIdForOwner(id: Long, ownerKey: String): FitoGeneratedWorkoutEntity?

    @Query(
        "UPDATE fito_generated_workouts SET status = 'ARCHIVED', updatedAt = :nowMillis " +
            "WHERE ownerKey = :ownerKey AND status IN ('ACTIVE', 'IN_PROGRESS')"
    )
    suspend fun archiveActiveForOwner(ownerKey: String, nowMillis: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: FitoGeneratedWorkoutEntity): Long

    @Update
    suspend fun update(entity: FitoGeneratedWorkoutEntity)

    @Query("DELETE FROM fito_generated_workouts WHERE ownerKey = :ownerKey")
    suspend fun clearForOwner(ownerKey: String)
}
