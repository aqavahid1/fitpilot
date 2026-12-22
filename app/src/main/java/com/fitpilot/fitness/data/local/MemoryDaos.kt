package com.fitpilot.fitness.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FitoMemoryDao {
    @Query("SELECT * FROM fito_memories WHERE ownerKey = :ownerKey AND isActive = 1 ORDER BY updatedAt DESC")
    fun observeActiveForOwner(ownerKey: String): Flow<List<FitoMemoryEntity>>

    @Query("SELECT * FROM fito_memories WHERE ownerKey = :ownerKey ORDER BY updatedAt DESC")
    fun observeAllForOwner(ownerKey: String): Flow<List<FitoMemoryEntity>>

    @Query("SELECT * FROM fito_memories WHERE ownerKey = :ownerKey AND isActive = 1 ORDER BY updatedAt DESC")
    suspend fun getActiveForOwnerOnce(ownerKey: String): List<FitoMemoryEntity>

    @Query("SELECT * FROM fito_memories WHERE ownerKey = :ownerKey AND memoryKey = :memoryKey ORDER BY updatedAt DESC")
    suspend fun getHistoryForKey(ownerKey: String, memoryKey: String): List<FitoMemoryEntity>

    @Query("SELECT * FROM fito_memories WHERE ownerKey = :ownerKey AND memoryKey = :memoryKey AND isActive = 1 LIMIT 1")
    suspend fun getActiveByKey(ownerKey: String, memoryKey: String): FitoMemoryEntity?

    @Query("SELECT * FROM fito_memories WHERE id = :id AND ownerKey = :ownerKey LIMIT 1")
    suspend fun getByIdForOwner(id: Long, ownerKey: String): FitoMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FitoMemoryEntity): Long

    @Update
    suspend fun update(entity: FitoMemoryEntity)

    @Query("UPDATE fito_memories SET lastReferencedAt = :timestamp WHERE ownerKey = :ownerKey AND id IN (:ids)")
    suspend fun markReferenced(ownerKey: String, ids: List<Long>, timestamp: Long)

    @Query("DELETE FROM fito_memories WHERE id = :id AND ownerKey = :ownerKey")
    suspend fun deleteByIdForOwner(id: Long, ownerKey: String)

    @Query("DELETE FROM fito_memories WHERE ownerKey = :ownerKey AND source = :source")
    suspend fun deleteBySourceForOwner(ownerKey: String, source: String)

    @Query("DELETE FROM fito_memories WHERE ownerKey = :ownerKey")
    suspend fun clearForOwner(ownerKey: String)
}

@Dao
interface FitoConversationDao {
    @Query("SELECT * FROM fito_conversations WHERE ownerKey = :ownerKey ORDER BY updatedAt DESC")
    fun observeForOwner(ownerKey: String): Flow<List<FitoConversationEntity>>

    @Query("SELECT * FROM fito_conversations WHERE ownerKey = :ownerKey ORDER BY updatedAt DESC LIMIT :limit")
    suspend fun getRecentForOwner(ownerKey: String, limit: Int = 6): List<FitoConversationEntity>

    @Query("SELECT * FROM fito_conversations WHERE id = :id AND ownerKey = :ownerKey LIMIT 1")
    suspend fun getByIdForOwner(id: Long, ownerKey: String): FitoConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conversation: FitoConversationEntity): Long

    @Update
    suspend fun update(conversation: FitoConversationEntity)

    @Query("DELETE FROM fito_conversations WHERE id = :id AND ownerKey = :ownerKey")
    suspend fun deleteByIdForOwner(id: Long, ownerKey: String)

    @Query("DELETE FROM fito_conversations WHERE ownerKey = :ownerKey")
    suspend fun clearForOwner(ownerKey: String)
}

@Dao
interface FitoChatMessageDao {
    @Query("SELECT * FROM fito_chat_messages WHERE conversationId = :conversationId AND ownerKey = :ownerKey ORDER BY timestamp ASC, id ASC")
    fun observeMessages(conversationId: Long, ownerKey: String): Flow<List<FitoChatMessageEntity>>

    @Query("SELECT * FROM fito_chat_messages WHERE conversationId = :conversationId AND ownerKey = :ownerKey ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long, ownerKey: String): List<FitoChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: FitoChatMessageEntity): Long

    @Query("DELETE FROM fito_chat_messages WHERE ownerKey = :ownerKey")
    suspend fun clearForOwner(ownerKey: String)
}

@Dao
interface FitoWorkoutMemoryDao {
    @Query("SELECT * FROM fito_workout_memories WHERE ownerKey = :ownerKey ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentForOwner(ownerKey: String, limit: Int = 40): Flow<List<FitoWorkoutMemoryEntity>>

    @Query("SELECT * FROM fito_workout_memories WHERE ownerKey = :ownerKey ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentForOwnerOnce(ownerKey: String, limit: Int = 30): List<FitoWorkoutMemoryEntity>

    @Query("SELECT * FROM fito_workout_memories WHERE ownerKey = :ownerKey AND exerciseId = :exerciseId ORDER BY createdAt DESC")
    suspend fun getByExerciseForOwner(ownerKey: String, exerciseId: String): List<FitoWorkoutMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FitoWorkoutMemoryEntity): Long

    @Query("DELETE FROM fito_workout_memories WHERE id = :id AND ownerKey = :ownerKey")
    suspend fun deleteByIdForOwner(id: Long, ownerKey: String)

    @Query("DELETE FROM fito_workout_memories WHERE ownerKey = :ownerKey")
    suspend fun clearForOwner(ownerKey: String)
}
