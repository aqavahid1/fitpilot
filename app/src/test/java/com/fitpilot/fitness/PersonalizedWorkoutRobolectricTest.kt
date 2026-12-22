package com.fitpilot.fitness

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitpilot.fitness.ai.GeminiCoachService
import com.fitpilot.fitness.data.local.*
import com.fitpilot.fitness.data.repository.DecryptedInjury
import com.fitpilot.fitness.data.repository.FitoMemoryRepository
import com.fitpilot.fitness.data.repository.PersonalizedWorkoutRepository
import com.fitpilot.fitness.domain.*
import com.fitpilot.fitness.security.CryptoManager
import com.fitpilot.fitness.ui.WorkoutGenerationState
import com.fitpilot.fitness.ui.components.FitoPersonalizedWorkoutCard
import com.fitpilot.fitness.ui.theme.FitPilotTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalizedWorkoutRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FitPilotDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var crypto: CryptoManager
    private lateinit var memoryRepo: FitoMemoryRepository
    private lateinit var workoutRepo: PersonalizedWorkoutRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FitPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context)
        crypto = CryptoManager(context)
        memoryRepo = FitoMemoryRepository(db, prefs, crypto)
        workoutRepo = PersonalizedWorkoutRepository(db)
        runBlocking {
            prefs.updateMemorySettings(
                MemorySettings(
                    persistentMemoryEnabled = true,
                    allowHealthMemoryStorage = true,
                    activeMemoryOwnerKey = "user_alice"
                )
            )
        }
    }

    @After
    fun teardown() {
        runBlocking { prefs.clearAll() }
        db.close()
    }

    @Test
    fun `migration 2 to 3 preserves v2 records and creates fito_generated_workouts`() = runBlocking {
        val dbFile = File(context.filesDir, "migration_2_3_test.db")
        if (dbFile.exists()) dbFile.delete()

        val encryptedMem = crypto.encryptLocal("prefer morning mobility")
        val encryptedNote = crypto.encryptLocal("mild left knee discomfort")

        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `user_profile` (
                    `id` INTEGER NOT NULL, `name` TEXT NOT NULL, `ageConfirmed18Plus` INTEGER NOT NULL,
                    `ageYears` INTEGER NOT NULL, `goal` TEXT NOT NULL, `experience` TEXT NOT NULL,
                    `lifestyle` TEXT NOT NULL, `activityLevel` TEXT NOT NULL, `availableMinutesPerDay` INTEGER NOT NULL,
                    `language` TEXT NOT NULL, `encryptedMeasurementsJson` TEXT NOT NULL,
                    `dailyCalorieGoal` INTEGER NOT NULL, `dailyWaterGoalMl` INTEGER NOT NULL,
                    `dailyStepGoal` INTEGER NOT NULL, `xp` INTEGER NOT NULL, `level` INTEGER NOT NULL,
                    `fitolakStage` INTEGER NOT NULL, `selectedOutfitId` TEXT NOT NULL,
                    `unlockedAreasCsv` TEXT NOT NULL, `unlockedEquipmentCsv` TEXT NOT NULL,
                    `unlockedBadgesCsv` TEXT NOT NULL, `currentStreakDays` INTEGER NOT NULL,
                    `lastActiveEpochDay` INTEGER NOT NULL, `approvedWeeklyScheduleJson` TEXT NOT NULL,
                    PRIMARY KEY(`id`))""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `weight_measurements` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL,
                    `weightKg` REAL NOT NULL, `waistCm` REAL, `chestCm` REAL, `armCm` REAL,
                    `encryptedNote` TEXT NOT NULL)""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `workout_plans` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `titleFa` TEXT NOT NULL,
                    `titleEn` TEXT NOT NULL, `category` TEXT NOT NULL, `difficulty` TEXT NOT NULL,
                    `durationMinutes` INTEGER NOT NULL, `scheduledDaysCsv` TEXT NOT NULL,
                    `exerciseIdsCsv` TEXT NOT NULL, `isCustom` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `workout_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `planId` INTEGER NOT NULL,
                    `titleFa` TEXT NOT NULL, `titleEn` TEXT NOT NULL, `category` TEXT NOT NULL,
                    `completedAt` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL,
                    `durationSeconds` INTEGER NOT NULL, `estimatedCalories` INTEGER NOT NULL,
                    `xpAwarded` INTEGER NOT NULL, `setsSummaryJson` TEXT NOT NULL,
                    `perceivedFatigue` INTEGER NOT NULL, `rescheduledFromDay` TEXT NOT NULL)""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `meal_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL,
                    `loggedAt` INTEGER NOT NULL, `mealType` TEXT NOT NULL, `name` TEXT NOT NULL,
                    `calories` INTEGER NOT NULL, `proteinG` INTEGER NOT NULL, `carbsG` INTEGER NOT NULL,
                    `fatG` INTEGER NOT NULL, `photoUri` TEXT, `isAiEstimate` INTEGER NOT NULL,
                    `userReviewed` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `water_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL,
                    `amountMl` INTEGER NOT NULL, `loggedAt` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `daily_activity` (
                    `epochDay` INTEGER NOT NULL, `steps` INTEGER NOT NULL, `cardioMinutes` INTEGER NOT NULL,
                    `cardioCalories` INTEGER NOT NULL, `cardioSummary` TEXT NOT NULL,
                    PRIMARY KEY(`epochDay`))""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `injury_records` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bodyZoneId` TEXT NOT NULL,
                    `bodySide` TEXT NOT NULL, `severity` INTEGER NOT NULL, `onsetText` TEXT NOT NULL,
                    `durationText` TEXT NOT NULL, `painContext` TEXT NOT NULL,
                    `encryptedNotes` TEXT NOT NULL, `clearedForExercise` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `challenges` (
                    `id` TEXT NOT NULL, `titleFa` TEXT NOT NULL, `titleEn` TEXT NOT NULL,
                    `descriptionFa` TEXT NOT NULL, `descriptionEn` TEXT NOT NULL, `period` TEXT NOT NULL,
                    `targetCount` INTEGER NOT NULL, `currentCount` INTEGER NOT NULL,
                    `xpReward` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
                    PRIMARY KEY(`id`))""".trimIndent()
            )
            // Version 2 tables
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `fito_memories` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerKey` TEXT NOT NULL,
                    `category` TEXT NOT NULL, `memoryKey` TEXT NOT NULL, `title` TEXT NOT NULL,
                    `encryptedValue` TEXT NOT NULL, `source` TEXT NOT NULL,
                    `isHealthSensitive` INTEGER NOT NULL, `isActive` INTEGER NOT NULL,
                    `supersededById` INTEGER, `confidence` REAL NOT NULL,
                    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                    `lastReferencedAt` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_memories_ownerKey_memoryKey_isActive` ON `fito_memories` (`ownerKey`, `memoryKey`, `isActive`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_memories_ownerKey_category_updatedAt` ON `fito_memories` (`ownerKey`, `category`, `updatedAt`)")
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `fito_conversations` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerKey` TEXT NOT NULL,
                    `title` TEXT NOT NULL, `encryptedSummary` TEXT NOT NULL,
                    `encryptedOpenQuestionsJson` TEXT NOT NULL, `startedAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL, `messageCount` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_conversations_ownerKey_updatedAt` ON `fito_conversations` (`ownerKey`, `updatedAt`)")
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `fito_chat_messages` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `conversationId` INTEGER NOT NULL,
                    `ownerKey` TEXT NOT NULL, `isUser` INTEGER NOT NULL,
                    `encryptedText` TEXT NOT NULL, `timestamp` INTEGER NOT NULL,
                    FOREIGN KEY(`conversationId`) REFERENCES `fito_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)""".trimIndent()
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_chat_messages_conversationId_timestamp` ON `fito_chat_messages` (`conversationId`, `timestamp`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_chat_messages_ownerKey_timestamp` ON `fito_chat_messages` (`ownerKey`, `timestamp`)")
            sqlite.execSQL(
                """CREATE TABLE IF NOT EXISTS `fito_workout_memories` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerKey` TEXT NOT NULL,
                    `exerciseId` TEXT NOT NULL, `exerciseName` TEXT NOT NULL,
                    `eventType` TEXT NOT NULL, `encryptedDetails` TEXT NOT NULL,
                    `epochDay` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)""".trimIndent()
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_workout_memories_ownerKey_createdAt` ON `fito_workout_memories` (`ownerKey`, `createdAt`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_fito_workout_memories_ownerKey_exerciseId_eventType` ON `fito_workout_memories` (`ownerKey`, `exerciseId`, `eventType`)")

            sqlite.execSQL(
                "INSERT INTO user_profile VALUES (1,'Aria',1,28,'MUSCLE_TONE','INTERMEDIATE','MODERATE','MODERATE',25,'en','',2000,2000,8000,520,3,1,'starter_blue','studio_core','yoga_mat','',4,20001,'')"
            )
            sqlite.execSQL(
                "INSERT INTO workout_plans (titleFa,titleEn,category,difficulty,durationMinutes,scheduledDaysCsv,exerciseIdsCsv,isCustom,createdAt) VALUES ('قدرتی','Strength','STRENGTH','INTERMEDIATE',20,'1,3,5','classic_pushup,glute_bridge',0,1000)"
            )
            sqlite.execSQL(
                "INSERT INTO injury_records (bodyZoneId,bodySide,severity,onsetText,durationText,painContext,encryptedNotes,clearedForExercise,createdAt,updatedAt) VALUES ('knees','FRONT',4,'yesterday','2 days','MOVEMENT','$encryptedNote',0,1000,1000)"
            )
            sqlite.execSQL(
                "INSERT INTO fito_memories (ownerKey,category,memoryKey,title,encryptedValue,source,isHealthSensitive,isActive,supersededById,confidence,createdAt,updatedAt,lastReferencedAt) VALUES ('user_alice','PREFERENCE','workout_time','Workout Time','$encryptedMem','CHAT',0,1,NULL,0.9,1000,1000,1000)"
            )
            sqlite.version = 2
        } finally {
            sqlite.close()
        }

        val migratedDb = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
            .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val profile = migratedDb.userProfileDao().getProfileOnce()
            assertEquals("Aria", profile?.name)
            assertEquals(520, profile?.xp)

            val plans = migratedDb.workoutPlanDao().observeAll().first()
            assertEquals(1, plans.size)
            assertEquals("Strength", plans[0].titleEn)

            val memRepoMigrated = FitoMemoryRepository(migratedDb, prefs, crypto)
            val mems = memRepoMigrated.getActiveMemoriesOnce("user_alice")
            assertEquals(1, mems.size)
            assertEquals("prefer morning mobility", mems[0].value)

            val injuries = migratedDb.injuryRecordDao().observeAll().first()
            assertEquals("mild left knee discomfort", crypto.decryptLocalResult(injuries[0].encryptedNotes).getOrThrow())

            val genRepo = PersonalizedWorkoutRepository(migratedDb)
            val generated = LocalPersonalizedWorkoutGenerator.generate(
                requestId = "req_mig_1",
                context = WorkoutGenerationContext(ownerKey = "user_alice", profile = profile, isFa = false)
            )
            val saved = genRepo.saveGeneratedWorkoutIdempotent(generated)
            assertTrue(saved.id > 0L)
            assertEquals("req_mig_1", genRepo.getActiveWorkoutOnce("user_alice")?.requestId)
        } finally {
            migratedDb.close()
            assertTrue(dbFile.delete())
        }
    }

    @Test
    fun `safety validator and Gemini workout generator block injury, disliked, and discomfort exercises`() = runBlocking {
        // Record disliked & discomfort memories in Room
        memoryRepo.upsertMemory(
            ownerKey = "user_alice",
            category = MemoryCategory.EXERCISE_FEEDBACK,
            memoryKey = "disliked_exercise:classic_pushup",
            title = "Disliked Push-Up",
            value = "User dislikes classic push-ups"
        )
        memoryRepo.recordWorkoutMemoryEvent(
            ownerKey = "user_alice",
            exerciseId = "mountain_climber",
            exerciseName = "Mountain Climber",
            eventType = WorkoutMemoryEventType.DISCOMFORT,
            details = "Wrist discomfort during mountain climbers"
        )

        val activeInjury = DecryptedInjury(
            entity = InjuryRecordEntity(
                id = 1,
                bodyZoneId = "knees",
                bodySide = "FRONT",
                severity = 5,
                onsetText = "last week",
                durationText = "5 days",
                painContext = "MOVEMENT",
                encryptedNotes = "",
                clearedForExercise = false
            ),
            notes = "knee soreness on squatting"
        )

        val ctx = WorkoutGenerationContext(
            ownerKey = "user_alice",
            profile = UserProfileEntity(goal = "FAT_LOSS", experience = "INTERMEDIATE", availableMinutesPerDay = 25),
            activeInjuries = listOf(activeInjury),
            memories = memoryRepo.getActiveMemoriesOnce("user_alice"),
            workoutMemories = memoryRepo.observeWorkoutMemories("user_alice").first(),
            isFa = false
        )

        // Simulate a Gemini response that mistakenly tries to prescribe unsafe exercises
        val badGeminiJson = """
            {
              "titleFa": "برنامه تست فیتو",
              "titleEn": "Fito Test Plan",
              "summaryFa": "خلاصه تستی",
              "summaryEn": "Test summary",
              "category": "STRENGTH",
              "difficulty": "INTERMEDIATE",
              "estimatedDurationMin": 22,
              "safetyNotesFa": "نکته ایمنی هوش مصنوعی",
              "safetyNotesEn": "AI safety reminder",
              "exercises": [
                {"exerciseId":"bodyweight_squat","sets":3,"repsOrSec":12,"restSeconds":45,"instructionFa":"","instructionEn":"","safetyNoteFa":"","safetyNoteEn":""},
                {"exerciseId":"classic_pushup","sets":3,"repsOrSec":10,"restSeconds":45,"instructionFa":"","instructionEn":"","safetyNoteFa":"","safetyNoteEn":""},
                {"exerciseId":"mountain_climber","sets":3,"repsOrSec":30,"restSeconds":40,"instructionFa":"","instructionEn":"","safetyNoteFa":"","safetyNoteEn":""},
                {"exerciseId":"glute_bridge","sets":3,"repsOrSec":15,"restSeconds":40,"instructionFa":"","instructionEn":"","safetyNoteFa":"","safetyNoteEn":""}
              ]
            }
        """.trimIndent()

        var capturedPrompt = ""
        val gemini = GeminiCoachService(
            context = context,
            workoutTransportOverride = { prompt ->
                capturedPrompt = prompt
                badGeminiJson
            }
        )

        val result = gemini.generatePersonalizedWorkoutPlan(
            requestId = "req_gemini_safe",
            workoutContext = ctx,
            memoryContextText = "User prefers morning workouts with no equipment."
        )

        assertTrue(capturedPrompt.contains("knees"))
        assertTrue(capturedPrompt.contains("classic_pushup"))
        assertTrue(capturedPrompt.contains("mountain_climber"))
        assertEquals(GeneratedWorkoutSource.GEMINI_AI, result.source)

        val ids = result.exercises.map { it.exerciseId }
        assertFalse("Squat must be blocked due to knee injury", "bodyweight_squat" in ids)
        assertFalse("Classic push-up must be blocked as disliked", "classic_pushup" in ids)
        assertFalse("Mountain climber must be blocked due to discomfort memory", "mountain_climber" in ids)
        assertTrue("Safe exercise glute_bridge should be preserved", "glute_bridge" in ids)
        assertTrue("Classic push-up should substitute its safe alternative or another safe exercise", ids.size >= 3)
        // Confirm zero knee-loading exercises remain
        result.exercises.forEach { ex ->
            val item = ExerciseCatalog.findById(ex.exerciseId)!!
            assertFalse("${item.id} must not affect knees", item.affectedZones.any { it.id == "knees" })
        }
    }

    @Test
    fun `severe injury restricts local safety planner strictly to light and stretching exercises`() {
        val severeInjury = DecryptedInjury(
            entity = InjuryRecordEntity(
                id = 2,
                bodyZoneId = "lower_back",
                bodySide = "BACK",
                severity = 8,
                onsetText = "today",
                durationText = "1 day",
                painContext = "REST",
                encryptedNotes = "",
                clearedForExercise = false
            ),
            notes = "acute lower back pain"
        )
        val ctx = WorkoutGenerationContext(
            ownerKey = "user_alice",
            profile = UserProfileEntity(goal = "FAT_LOSS", experience = "ADVANCED", availableMinutesPerDay = 30),
            activeInjuries = listOf(severeInjury),
            isFa = false
        )

        val plan = LocalPersonalizedWorkoutGenerator.generate("req_severe", ctx)
        assertEquals("LIGHT", plan.category)
        assertEquals("BEGINNER", plan.difficulty)
        assertEquals(GeneratedWorkoutSource.LOCAL_SAFETY_PLANNER, plan.source)
        assertTrue(plan.exercises.isNotEmpty())
        plan.exercises.forEach { ex ->
            val item = ExerciseCatalog.findById(ex.exerciseId)!!
            assertTrue(
                "${item.id} must be LIGHT or STRETCHING under severe injury",
                item.category == WorkoutCategory.LIGHT || item.category == WorkoutCategory.STRETCHING
            )
            assertFalse(item.affectedZones.any { it.id == "lower_back" })
        }
    }

    @Test
    fun `idempotency, archiving history, account isolation, and cold restart persistence`() = runBlocking {
        val dbFile = File(context.filesDir, "generated_workout_restart.db")
        if (dbFile.exists()) dbFile.delete()

        val firstDb = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
            .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val repo1 = PersonalizedWorkoutRepository(firstDb)

        val planA = LocalPersonalizedWorkoutGenerator.generate(
            requestId = "req_same_123",
            context = WorkoutGenerationContext(ownerKey = "user_alice", profile = UserProfileEntity(goal = "FAT_LOSS"), isFa = false),
            nowMillis = 1_700_000_000_000L
        )
        val savedA1 = repo1.saveGeneratedWorkoutIdempotent(planA)
        val savedA2 = repo1.saveGeneratedWorkoutIdempotent(planA) // duplicate retry
        assertEquals(savedA1.id, savedA2.id)
        assertEquals(1, repo1.getHistoryOnce("user_alice").size)

        // Second plan for Alice archives first plan
        val planB = LocalPersonalizedWorkoutGenerator.generate(
            requestId = "req_second_456",
            context = WorkoutGenerationContext(ownerKey = "user_alice", profile = UserProfileEntity(goal = "MUSCLE_TONE"), isFa = false),
            nowMillis = 1_700_000_060_000L
        )
        val savedB = repo1.saveGeneratedWorkoutIdempotent(planB)
        assertNotEquals(savedA1.id, savedB.id)
        assertEquals(2, repo1.getHistoryOnce("user_alice").size)
        assertEquals(
            GeneratedWorkoutStatus.ARCHIVED,
            repo1.getByRequestId("user_alice", "req_same_123")?.status
        )
        assertEquals("req_second_456", repo1.getActiveWorkoutOnce("user_alice")?.requestId)

        // Bob is strictly isolated
        assertNull(repo1.getActiveWorkoutOnce("user_bob"))
        assertTrue(repo1.getHistoryOnce("user_bob").isEmpty())

        firstDb.close()

        // Cold restart: reopen fresh DB & repository
        val secondDb = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
            .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val repo2 = PersonalizedWorkoutRepository(secondDb)
        try {
            val restoredActive = repo2.getActiveWorkoutOnce("user_alice")
            assertNotNull(restoredActive)
            assertEquals("req_second_456", restoredActive?.requestId)
            assertEquals(2, repo2.getHistoryOnce("user_alice").size)
            assertTrue(restoredActive!!.exercises.isNotEmpty())
        } finally {
            secondDb.close()
            assertTrue(dbFile.delete())
        }
    }

    @Test
    fun `all 17 catalog exercises and every generated workout exercise have unique PoseKey animations`() {
        val allExercises = ExerciseCatalog.all
        assertEquals(17, allExercises.size)

        val poseKeys = allExercises.map { it.poseKey }
        assertEquals("Every catalog exercise must have its own unique PoseKey", allExercises.size, poseKeys.toSet().size)

        allExercises.forEach { item ->
            val spec = ExerciseDemoCatalog.specFor(item)
            assertEquals(DemoFidelityStatus.PROCEDURAL_ARTICULATED, spec.fidelityStatus)
            assertTrue(spec.executionFa.isNotBlank())
            assertTrue(spec.executionEn.isNotBlank())
            assertTrue(spec.safetyInstructionsFa.isNotBlank())
            assertTrue(spec.safetyInstructionsEn.isNotBlank())
        }

        val generated = LocalPersonalizedWorkoutGenerator.generate(
            requestId = "req_anim_check",
            context = WorkoutGenerationContext(ownerKey = "user_alice", profile = UserProfileEntity(goal = "MUSCLE_TONE", availableMinutesPerDay = 30), isFa = false)
        )
        val genPoses = generated.exercises.mapNotNull { it.catalogItem?.poseKey }
        assertEquals(generated.exercises.size, genPoses.size)
        assertEquals(generated.exercises.size, genPoses.toSet().size)
    }

    @Test
    fun `completing workout with discomfort updates plan status and persists to Fito memory`() = runBlocking {
        val plan = LocalPersonalizedWorkoutGenerator.generate(
            requestId = "req_complete_disc",
            context = WorkoutGenerationContext(ownerKey = "user_alice", profile = UserProfileEntity(goal = "GENERAL_WELLNESS"), isFa = false)
        )
        val saved = workoutRepo.saveGeneratedWorkoutIdempotent(plan)
        val firstEx = saved.exercises.first()
        val progressed = saved.exercises.mapIndexed { idx, ex ->
            if (idx == 0) ex.copy(completedSets = ex.sets, discomfortReported = true, discomfortNote = "sharp pull on left shoulder")
            else ex.copy(completedSets = ex.sets)
        }
        val discomforts = listOf(
            DiscomfortReportItem(
                exerciseId = firstEx.exerciseId,
                exerciseName = firstEx.catalogItem?.nameEn ?: firstEx.exerciseId,
                note = "sharp pull on left shoulder"
            )
        )

        val completed = workoutRepo.markWorkoutCompleted(
            ownerKey = "user_alice",
            workoutId = saved.id,
            exercises = progressed,
            discomfortNotes = discomforts
        )
        assertNotNull(completed)
        assertEquals(GeneratedWorkoutStatus.COMPLETED, completed?.status)
        assertNotNull(completed?.completedAt)
        assertEquals(1, completed?.discomfortNotes?.size)
        assertEquals("sharp pull on left shoulder", completed?.discomfortNotes?.first()?.note)

        // Persist corresponding Fito memory events as ViewModel does
        memoryRepo.recordWorkoutMemoryEvent(
            ownerKey = "user_alice",
            exerciseId = firstEx.exerciseId,
            exerciseName = firstEx.catalogItem?.nameEn ?: firstEx.exerciseId,
            eventType = WorkoutMemoryEventType.DISCOMFORT,
            details = "Discomfort during ${saved.titleEn}: sharp pull on left shoulder"
        )
        memoryRepo.recordCompletedWorkoutSummary(
            ownerKey = "user_alice",
            titleEn = saved.titleEn,
            category = saved.category,
            durationSeconds = 900,
            perceivedFatigue = 3,
            setsSummaryJson = "[]"
        )

        val memEvents = memoryRepo.observeWorkoutMemories("user_alice").first()
        assertTrue(memEvents.any { it.eventType == WorkoutMemoryEventType.DISCOMFORT && it.details.contains("left shoulder") })
        assertTrue(memEvents.any { it.eventType == WorkoutMemoryEventType.COMPLETED })
    }

    @Test
    fun `home workout card renders empty state and active English LTR plan with live exercise previews`() {
        val samplePlan = LocalPersonalizedWorkoutGenerator.generate(
            requestId = "req_ui_en",
            context = WorkoutGenerationContext(ownerKey = "user_alice", profile = UserProfileEntity(goal = "FAT_LOSS", availableMinutesPerDay = 20), isFa = false)
        ).copy(id = 1L, source = GeneratedWorkoutSource.GEMINI_AI)

        composeRule.setContent {
            FitPilotTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        FitoPersonalizedWorkoutCard(
                            workout = samplePlan,
                            generationState = WorkoutGenerationState.Idle,
                            isFa = false,
                            isGymMode = false,
                            onGenerateWorkout = {},
                            onStartWorkout = {},
                            onInspectExercise = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("home_fito_workout_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_fito_workout_title").assertTextEquals(samplePlan.titleEn)
        composeRule.onNodeWithText("Fito AI", substring = true).assertExists()
        composeRule.onNodeWithText("Active", substring = true).assertExists()
        composeRule.onNodeWithText(samplePlan.dateLabel, substring = true).assertExists()
        composeRule.onNodeWithTag("home_start_today_workout").assertExists()
        composeRule.onNodeWithTag("home_generate_fito_workout").assertExists()

        val firstId = samplePlan.exercises.first().exerciseId
        composeRule.onNodeWithTag("home_workout_exercise_$firstId").assertExists()
        composeRule.onNodeWithTag("mini_anim_$firstId").assertExists()
        composeRule.onNodeWithTag("mini_anim_play_$firstId").assertExists()
        composeRule.onNodeWithTag("mini_anim_slow_$firstId").assertExists()
        composeRule.onNodeWithTag("mini_anim_repeat_$firstId").assertExists()
        composeRule.onNodeWithTag("mini_anim_cam_$firstId").assertExists()
    }

    @Test
    fun `home workout card renders Persian RTL layout and empty generate action`() {
        composeRule.setContent {
            FitPilotTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FitoPersonalizedWorkoutCard(
                        workout = null,
                        generationState = WorkoutGenerationState.Idle,
                        isFa = true,
                        isGymMode = false,
                        onGenerateWorkout = {},
                        onStartWorkout = {},
                        onInspectExercise = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("home_fito_workout_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_generate_fito_workout").assertIsDisplayed()
        composeRule.onNodeWithText("ساخت برنامه امروز با فیتو", substring = true).assertExists()
    }
}
