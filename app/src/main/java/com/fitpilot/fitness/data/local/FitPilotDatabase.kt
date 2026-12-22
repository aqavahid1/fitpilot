package com.fitpilot.fitness.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        WeightMeasurementEntity::class,
        WorkoutPlanEntity::class,
        WorkoutLogEntity::class,
        MealLogEntity::class,
        WaterLogEntity::class,
        DailyActivityEntity::class,
        InjuryRecordEntity::class,
        ChallengeEntity::class,
        FitoMemoryEntity::class,
        FitoConversationEntity::class,
        FitoChatMessageEntity::class,
        FitoWorkoutMemoryEntity::class,
        FitoGeneratedWorkoutEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FitPilotDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun weightMeasurementDao(): WeightMeasurementDao
    abstract fun workoutPlanDao(): WorkoutPlanDao
    abstract fun workoutLogDao(): WorkoutLogDao
    abstract fun mealLogDao(): MealLogDao
    abstract fun waterLogDao(): WaterLogDao
    abstract fun dailyActivityDao(): DailyActivityDao
    abstract fun injuryRecordDao(): InjuryRecordDao
    abstract fun challengeDao(): ChallengeDao
    abstract fun fitoMemoryDao(): FitoMemoryDao
    abstract fun fitoConversationDao(): FitoConversationDao
    abstract fun fitoChatMessageDao(): FitoChatMessageDao
    abstract fun fitoWorkoutMemoryDao(): FitoWorkoutMemoryDao
    abstract fun fitoGeneratedWorkoutDao(): FitoGeneratedWorkoutDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fito_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerKey` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `memoryKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `encryptedValue` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `isHealthSensitive` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `supersededById` INTEGER,
                        `confidence` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `lastReferencedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_memories_ownerKey_memoryKey_isActive` ON `fito_memories` (`ownerKey`, `memoryKey`, `isActive`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_memories_ownerKey_category_updatedAt` ON `fito_memories` (`ownerKey`, `category`, `updatedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fito_conversations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `encryptedSummary` TEXT NOT NULL,
                        `encryptedOpenQuestionsJson` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `messageCount` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_conversations_ownerKey_updatedAt` ON `fito_conversations` (`ownerKey`, `updatedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fito_chat_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `conversationId` INTEGER NOT NULL,
                        `ownerKey` TEXT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `encryptedText` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        FOREIGN KEY(`conversationId`) REFERENCES `fito_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_chat_messages_conversationId_timestamp` ON `fito_chat_messages` (`conversationId`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_chat_messages_ownerKey_timestamp` ON `fito_chat_messages` (`ownerKey`, `timestamp`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fito_workout_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerKey` TEXT NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `exerciseName` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `encryptedDetails` TEXT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_workout_memories_ownerKey_createdAt` ON `fito_workout_memories` (`ownerKey`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_workout_memories_ownerKey_exerciseId_eventType` ON `fito_workout_memories` (`ownerKey`, `exerciseId`, `eventType`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fito_generated_workouts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerKey` TEXT NOT NULL,
                        `requestId` TEXT NOT NULL,
                        `planId` INTEGER,
                        `epochDay` INTEGER NOT NULL,
                        `dateLabel` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `titleFa` TEXT NOT NULL,
                        `titleEn` TEXT NOT NULL,
                        `summaryFa` TEXT NOT NULL,
                        `summaryEn` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `difficulty` TEXT NOT NULL,
                        `estimatedDurationMin` INTEGER NOT NULL,
                        `exercisesJson` TEXT NOT NULL,
                        `safetyNotesFa` TEXT NOT NULL,
                        `safetyNotesEn` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `generationFingerprint` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        `discomfortNotesJson` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_fito_generated_workouts_ownerKey_requestId` " +
                        "ON `fito_generated_workouts` (`ownerKey`, `requestId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_fito_generated_workouts_ownerKey_status_createdAt` " +
                        "ON `fito_generated_workouts` (`ownerKey`, `status`, `createdAt`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: FitPilotDatabase? = null

        fun getInstance(context: Context): FitPilotDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FitPilotDatabase::class.java,
                    "fit_pilot_local.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
