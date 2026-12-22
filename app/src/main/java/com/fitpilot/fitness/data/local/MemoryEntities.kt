package com.fitpilot.fitness.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object MemoryCategory {
    const val PROFILE = "PROFILE"
    const val GOAL = "GOAL"
    const val PREFERENCE = "PREFERENCE"
    const val EQUIPMENT = "EQUIPMENT"
    const val INTENSITY = "INTENSITY"
    const val NUTRITION = "NUTRITION"
    const val INJURY = "INJURY"
    const val RESTRICTION = "RESTRICTION"
    const val HABIT = "HABIT"
    const val EXERCISE_FEEDBACK = "EXERCISE_FEEDBACK"
    const val CONVERSATION_FACT = "CONVERSATION_FACT"
    const val OPEN_QUESTION = "OPEN_QUESTION"
}

object MemorySource {
    const val ONBOARDING = "ONBOARDING"
    const val PROFILE = "PROFILE"
    const val CHAT = "CHAT"
    const val WORKOUT = "WORKOUT"
    const val USER_EDIT = "USER_EDIT"
}

object WorkoutMemoryEventType {
    const val COMPLETED = "COMPLETED"
    const val DISLIKED = "DISLIKED"
    const val DISCOMFORT = "DISCOMFORT"
    const val DIFFICULTY_CHANGE = "DIFFICULTY_CHANGE"
    const val RECOMMENDED = "RECOMMENDED"
    const val PROGRESSION = "PROGRESSION"
}

@Entity(
    tableName = "fito_memories",
    indices = [
        Index(value = ["ownerKey", "memoryKey", "isActive"]),
        Index(value = ["ownerKey", "category", "updatedAt"])
    ]
)
data class FitoMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerKey: String = "local_user_1",
    val category: String,
    val memoryKey: String,
    val title: String,
    val encryptedValue: String,
    val source: String = MemorySource.CHAT,
    val isHealthSensitive: Boolean = false,
    val isActive: Boolean = true,
    val supersededById: Long? = null,
    val confidence: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastReferencedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fito_conversations",
    indices = [
        Index(value = ["ownerKey", "updatedAt"])
    ]
)
data class FitoConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerKey: String = "local_user_1",
    val title: String,
    val encryptedSummary: String = "",
    val encryptedOpenQuestionsJson: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val messageCount: Int = 0
)

@Entity(
    tableName = "fito_chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = FitoConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversationId", "timestamp"]),
        Index(value = ["ownerKey", "timestamp"])
    ]
)
data class FitoChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val ownerKey: String = "local_user_1",
    val isUser: Boolean,
    val encryptedText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fito_workout_memories",
    indices = [
        Index(value = ["ownerKey", "createdAt"]),
        Index(value = ["ownerKey", "exerciseId", "eventType"])
    ]
)
data class FitoWorkoutMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerKey: String = "local_user_1",
    val exerciseId: String,
    val exerciseName: String,
    val eventType: String,
    val encryptedDetails: String,
    val epochDay: Long,
    val createdAt: Long = System.currentTimeMillis()
)
