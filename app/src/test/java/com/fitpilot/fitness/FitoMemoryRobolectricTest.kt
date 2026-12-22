package com.fitpilot.fitness

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitpilot.fitness.ai.AiShareSelections
import com.fitpilot.fitness.ai.GeminiCoachService
import com.fitpilot.fitness.data.local.*
import com.fitpilot.fitness.data.repository.BodyMeasurements
import com.fitpilot.fitness.data.repository.FitoMemoryRepository
import com.fitpilot.fitness.data.repository.FitPilotRepository
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.i18n.AppLang
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.security.CryptoManager
import com.fitpilot.fitness.ui.screens.MemoryManagementSection
import android.database.sqlite.SQLiteDatabase
import com.fitpilot.fitness.data.repository.DecryptedFitoMemory
import com.fitpilot.fitness.data.repository.FitoMemoryContextBuilder
import com.fitpilot.fitness.data.repository.MemoryDiagnosticLog
import com.fitpilot.fitness.data.repository.MemoryDiagnostics
import com.fitpilot.fitness.data.repository.MemoryRetrievalResult
import com.fitpilot.fitness.ui.PendingAiConsent
import com.fitpilot.fitness.ui.components.AiConsentDialog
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
class FitoMemoryRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FitPilotDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var crypto: CryptoManager
    private lateinit var memoryRepo: FitoMemoryRepository
    private lateinit var gemini: GeminiCoachService

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FitPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context)
        crypto = CryptoManager(context)
        memoryRepo = FitoMemoryRepository(db, prefs, crypto)
        gemini = GeminiCoachService(context)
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
    fun `memory persists across database close and reopen simulating app restart`() = runBlocking {
        val dbFile = File(context.filesDir, "restart_memory_test.db")
        if (dbFile.exists()) dbFile.delete()

        val firstDb = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
            .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val firstRepo = FitoMemoryRepository(firstDb, prefs, crypto)

        firstRepo.upsertMemory("user_alice", MemoryCategory.EQUIPMENT, "available_equipment", "Equipment", "dumbbells and yoga mat", MemorySource.CHAT)
        val convId = firstRepo.startNewConversation("user_alice", "Strength Plan")
        firstRepo.appendChatMessage("user_alice", convId, true, "I train at home with dumbbells")
        firstRepo.appendChatMessage("user_alice", convId, false, "Great! Let's build a 20-minute dumbbell routine.")
        firstRepo.recordCompletedWorkoutSummary("user_alice", "Full Body", "STRENGTH", 1200, 2, "[{\"id\":\"bodyweight_squat\",\"sets\":3,\"reps\":12}]")
        firstDb.close()

        // Reopen brand new DB instance + fresh repository instance (simulating cold app restart)
        val secondDb = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
            .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val secondRepo = FitoMemoryRepository(secondDb, prefs, crypto)

        val restoredMemories = secondRepo.getActiveMemoriesOnce("user_alice")
        assertTrue(restoredMemories.any { it.memoryKey == "available_equipment" && it.value.contains("dumbbells") })

        val restoredMsgs = secondRepo.getConversationMessages(convId, "user_alice")
        assertEquals(2, restoredMsgs.size)
        assertEquals("I train at home with dumbbells", restoredMsgs[0].text)

        val restoredWorkouts = secondRepo.observeWorkoutMemories("user_alice").first()
        assertEquals(1, restoredWorkouts.size)
        assertTrue(restoredWorkouts[0].details.contains("Bodyweight Squat 3x12"))

        secondDb.close()
        assertTrue(dbFile.delete())
    }

    @Test
    fun `new conversation retrieves memories, past conversation summary, and workout history`() = runBlocking {
        // Conversation 1 stores facts + summary + open question
        val conv1 = memoryRepo.startNewConversation("user_alice", "Knee-Safe Plan")
        memoryRepo.appendChatMessage("user_alice", conv1, true, "I prefer gentle evening workouts with resistance band. Should I swap lunges?")
        memoryRepo.extractAndPersistFromUserMessage("user_alice", "I prefer gentle evening workouts with resistance band.")
        memoryRepo.updateConversationSummary(
            ownerKey = "user_alice",
            conversationId = conv1,
            summary = "User prefers gentle workouts with resistance bands and asked about lunge swaps.",
            openQuestions = listOf("Should I swap lunges for glute bridges?")
        )
        memoryRepo.recordWorkoutMemoryEvent(
            ownerKey = "user_alice",
            exerciseId = "reverse_lunge",
            exerciseName = "Reverse Lunge",
            eventType = WorkoutMemoryEventType.DISLIKED,
            details = "Felt awkward balance"
        )

        // Start a brand-new Conversation 2 (empty message list!)
        val conv2 = memoryRepo.startNewConversation("user_alice", "Fresh Session")
        assertTrue(memoryRepo.getConversationMessages(conv2, "user_alice").isEmpty())

        val retrieved = memoryRepo.retrieveRelevantMemoryContext(
            ownerKey = "user_alice",
            userPrompt = "Suggest tonight's workout",
            currentConversationId = conv2,
            includeWorkoutMemory = true,
            includeHealthMemory = true
        )
        assertTrue(retrieved.contextText.contains("resistance band"))
        assertTrue(retrieved.contextText.contains("GENTLE"))
        assertTrue(retrieved.contextText.contains("Knee-Safe Plan"))
        assertTrue(retrieved.contextText.contains("Should I swap lunges"))
        assertTrue(retrieved.contextText.contains("Reverse Lunge"))
        assertTrue(retrieved.contextText.contains("ALWAYS override older entries"))
        assertEquals(1, retrieved.includedPreviousSummaries)
        assertTrue(retrieved.includedWorkoutEvents >= 1)
    }

    @Test
    fun `updating tracked memory updates active record and preserves historical value`() = runBlocking {
        memoryRepo.upsertMemory(
            ownerKey = "user_alice",
            category = MemoryCategory.PROFILE,
            memoryKey = "weight_kg",
            title = "Weight",
            value = "74.0 kg",
            trackHistory = true,
            nowMillis = 1_000_000L
        )
        memoryRepo.upsertMemory(
            ownerKey = "user_alice",
            category = MemoryCategory.PROFILE,
            memoryKey = "weight_kg",
            title = "Weight",
            value = "71.5 kg",
            trackHistory = true,
            nowMillis = 2_000_000L
        )

        val active = memoryRepo.getActiveMemoriesOnce("user_alice")
        assertEquals(1, active.count { it.memoryKey == "weight_kg" })
        assertEquals("71.5 kg", active.first { it.memoryKey == "weight_kg" }.value)

        val history = memoryRepo.getMemoryHistory("user_alice", "weight_kg")
        assertEquals(2, history.size)
        assertTrue(history.any { !it.isActive && it.value == "74.0 kg" && it.supersededById != null })
    }

    @Test
    fun `duplicate memories are prevented regardless of casing or whitespace`() = runBlocking {
        val firstId = memoryRepo.upsertMemory("user_alice", MemoryCategory.EQUIPMENT, "Available Equipment", "Equipment", "Dumbbells")
        val secondId = memoryRepo.upsertMemory("user_alice", MemoryCategory.EQUIPMENT, "available_equipment", "Equipment", "  dumbbells  ")

        assertNotNull(firstId)
        assertEquals(firstId, secondId)
        val active = memoryRepo.getActiveMemoriesOnce("user_alice")
        assertEquals(1, active.size)
    }

    @Test
    fun `deleting a memory removes it and clearing conversation keeps profile and workout memory`() = runBlocking {
        val profileMemId = memoryRepo.upsertMemory(
            ownerKey = "user_alice",
            category = MemoryCategory.EQUIPMENT,
            memoryKey = "available_equipment",
            title = "Equipment",
            value = "kettlebell",
            source = MemorySource.PROFILE
        )!!
        val chatMemId = memoryRepo.upsertMemory(
            ownerKey = "user_alice",
            category = MemoryCategory.CONVERSATION_FACT,
            memoryKey = "travel_week",
            title = "Travel",
            value = "Traveling next Monday",
            source = MemorySource.CHAT
        )!!
        val convId = memoryRepo.startNewConversation("user_alice", "Trip Chat")
        memoryRepo.appendChatMessage("user_alice", convId, true, "I am traveling next Monday")
        memoryRepo.recordWorkoutMemoryEvent("user_alice", "bird_dog", "Bird Dog", WorkoutMemoryEventType.COMPLETED, "3x12")

        // Delete one specific memory
        memoryRepo.deleteMemory(chatMemId, "user_alice")
        assertFalse(memoryRepo.getActiveMemoriesOnce("user_alice").any { it.id == chatMemId })

        // Re-add a chat fact and clear conversation memory
        memoryRepo.upsertMemory("user_alice", MemoryCategory.CONVERSATION_FACT, "temp_note", "Note", "Short-term", MemorySource.CHAT)
        memoryRepo.clearConversationMemory("user_alice")

        assertTrue(memoryRepo.observeConversations("user_alice").first().isEmpty())
        assertTrue(memoryRepo.getActiveMemoriesOnce("user_alice").any { it.id == profileMemId })
        assertFalse(memoryRepo.getActiveMemoriesOnce("user_alice").any { it.memoryKey == "temp_note" })
        assertEquals(1, memoryRepo.observeWorkoutMemories("user_alice").first().size)
    }

    @Test
    fun `consent settings strictly gate memory storage, health facts, and AI payload sharing`() = runBlocking {
        // 1. Disable persistent memory -> automatic writes and retrieval stop
        prefs.updateMemorySettings(
            MemorySettings(persistentMemoryEnabled = false, allowHealthMemoryStorage = false, activeMemoryOwnerKey = "user_alice")
        )
        assertNull(memoryRepo.upsertMemory("user_alice", MemoryCategory.EQUIPMENT, "available_equipment", "Equipment", "dumbbells"))
        val emptyRetrieval = memoryRepo.retrieveRelevantMemoryContext("user_alice", "equipment")
        assertEquals("", emptyRetrieval.contextText)

        // 2. Enable persistent memory, keep health consent OFF -> non-health saves, health/injury blocked
        prefs.updateMemorySettings(
            MemorySettings(persistentMemoryEnabled = true, allowHealthMemoryStorage = false, activeMemoryOwnerKey = "user_alice")
        )
        val savedCount = memoryRepo.extractAndPersistFromUserMessage(
            "user_alice",
            "I have dumbbells and my left knee hurts when I squat. وزن من ۷۲ کیلو است"
        )
        val active = memoryRepo.getActiveMemoriesOnce("user_alice")
        assertTrue(savedCount >= 2)
        assertTrue(active.any { it.memoryKey == "available_equipment" })
        assertTrue(active.any { it.memoryKey == "weight_kg" && it.value == "72.0 kg" })
        assertFalse("Health-sensitive injury memory must be blocked without consent", active.any { it.isHealthSensitive })

        // 3. Discomfort workout event also blocked when health consent is OFF
        assertNull(
            memoryRepo.recordWorkoutMemoryEvent(
                ownerKey = "user_alice",
                exerciseId = "bodyweight_squat",
                exerciseName = "Squat",
                eventType = WorkoutMemoryEventType.DISCOMFORT,
                details = "Knee twinge"
            )
        )

        // 4. Consent payload omits memory context unless sharePersistentMemory is explicitly true
        val memText = "[PERSISTENT MEMORY] Equipment: dumbbells"
        val snap = FitPilotSnapshot()
        val withoutMem = gemini.buildExactConsentPayload("Plan", AiShareSelections(sharePersistentMemory = false), snap, memoryContext = memText)
        assertFalse(withoutMem.contains("dumbbells"))
        val withMem = gemini.buildExactConsentPayload("Plan", AiShareSelections(sharePersistentMemory = true), snap, memoryContext = memText)
        assertTrue(withMem.contains("dumbbells"))
    }

    @Test
    fun `different users memories remain strictly isolated`() = runBlocking {
        memoryRepo.upsertMemory("user_alice", MemoryCategory.EQUIPMENT, "available_equipment", "Equipment", "dumbbells")
        memoryRepo.upsertMemory("user_alice", MemoryCategory.NUTRITION, "nutrition_preference", "Diet", "vegan")
        val aliceConv = memoryRepo.startNewConversation("user_alice", "Alice Private Chat")
        memoryRepo.appendChatMessage("user_alice", aliceConv, true, "Alice secret preference")

        memoryRepo.upsertMemory("user_bob", MemoryCategory.EQUIPMENT, "available_equipment", "Equipment", "barbell")
        val bobConv = memoryRepo.startNewConversation("user_bob", "Bob Chat")
        memoryRepo.appendChatMessage("user_bob", bobConv, true, "Bob lifts heavy")

        val aliceMems = memoryRepo.getActiveMemoriesOnce("user_alice")
        val bobMems = memoryRepo.getActiveMemoriesOnce("user_bob")

        assertTrue(aliceMems.all { it.ownerKey == "user_alice" })
        assertTrue(bobMems.all { it.ownerKey == "user_bob" })
        assertEquals("dumbbells", aliceMems.first { it.memoryKey == "available_equipment" }.value)
        assertEquals("barbell", bobMems.first { it.memoryKey == "available_equipment" }.value)
        assertFalse(bobMems.any { it.value == "vegan" })

        val bobContext = memoryRepo.retrieveRelevantMemoryContext("user_bob", "diet and gear", currentConversationId = 0L)
        assertTrue(bobContext.contextText.contains("barbell"))
        assertFalse(bobContext.contextText.contains("vegan"))
        assertFalse(bobContext.contextText.contains("Alice"))

        // Attempting cross-owner delete must have zero effect
        val aliceEquipId = aliceMems.first { it.memoryKey == "available_equipment" }.id
        memoryRepo.deleteMemory(aliceEquipId, "user_bob")
        assertTrue(memoryRepo.getActiveMemoriesOnce("user_alice").any { it.id == aliceEquipId })
    }

    @Test
    fun `memory management UI toggles switches, deletes item, and clears chats`() {
        var settings = MemorySettings(persistentMemoryEnabled = true, allowHealthMemoryStorage = false)
        var deletedId: Long? = null
        var clearedChats = false
        val sampleMemory = com.fitpilot.fitness.data.repository.DecryptedFitoMemory(
            id = 42L,
            ownerKey = "user_alice",
            category = MemoryCategory.EQUIPMENT,
            memoryKey = "available_equipment",
            title = "Available equipment",
            value = "resistance band",
            source = MemorySource.CHAT,
            isHealthSensitive = false,
            isActive = true,
            supersededById = null,
            confidence = 1.0f,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            lastReferencedAt = System.currentTimeMillis()
        )
        composeRule.setContent {
            FitPilotTheme(isRtl = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    MemoryManagementSection(
                        memorySettings = settings,
                        activeMemories = listOf(sampleMemory),
                        allMemories = listOf(sampleMemory),
                        conversations = emptyList(),
                        workoutMemories = emptyList(),
                        strings = Str(AppLang.EN),
                        onUpdateMemorySettings = { settings = it },
                        onAddMemory = { _, _, _, _, _ -> },
                        onEditMemory = { _, _, _ -> },
                        onDeleteMemory = { deletedId = it },
                        onClearConversationMemory = { clearedChats = true },
                        onClearAllMemories = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_enabled_switch").performScrollTo().performClick()
        assertFalse(settings.persistentMemoryEnabled)

        composeRule.onNodeWithTag("memory_health_consent_switch").performScrollTo().performClick()
        assertTrue(settings.allowHealthMemoryStorage)

        composeRule.onNodeWithTag("delete_memory_42").performScrollTo().performClick()
        assertEquals(42L, deletedId)

        composeRule.onNodeWithTag("clear_conversation_memory_btn").performScrollTo().performClick()
        composeRule.onNodeWithText("Clear").performClick()
        assertTrue(clearedChats)
    }

    @Test
    fun `encrypted records store ciphertext and corrupt records report explicit decryption error`() = runBlocking {
        // 1. Saved record must be AES-256-GCM encrypted (ENC1:) in raw SQLite and decrypt cleanly
        val memId = memoryRepo.upsertMemory(
            ownerKey = "user_alice",
            category = MemoryCategory.PREFERENCE,
            memoryKey = "favorite_color",
            title = "Favorite color",
            value = "navy blue",
            source = MemorySource.CHAT
        )!!
        val rawEntity = db.fitoMemoryDao().getByIdForOwner(memId, "user_alice")!!
        assertTrue("Expected ENC1: encrypted ciphertext in Room", rawEntity.encryptedValue.startsWith("ENC1:"))
        assertFalse("Plaintext must not appear in encrypted column", rawEntity.encryptedValue.contains("navy blue"))
        assertEquals("navy blue", crypto.decryptLocalResult(rawEntity.encryptedValue).getOrThrow())

        // 2. Corrupt ciphertext triggers explicit DECRYPTION_FAILED error, never silent empty success
        val corruptDb = Room.inMemoryDatabaseBuilder(context, FitPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val corruptRepo = FitoMemoryRepository(corruptDb, prefs, crypto)
        corruptDb.fitoMemoryDao().insert(
            FitoMemoryEntity(
                ownerKey = "user_alice",
                category = MemoryCategory.PREFERENCE,
                memoryKey = "secret_pref",
                title = "Secret",
                encryptedValue = "ENC1:corrupt!!!notbase64",
                source = MemorySource.CHAT
            )
        )
        val diagEvents = mutableListOf<MemoryDiagnostics>()
        MemoryDiagnosticLog.testSink = { diagEvents.add(it) }
        try {
            val result = corruptRepo.retrieveRelevantMemoryResult("user_alice", "secret")
            assertTrue("Expected Error result on corrupt ciphertext, got $result", result is MemoryRetrievalResult.Error)
            val err = result as MemoryRetrievalResult.Error
            assertEquals("DECRYPTION_FAILED", err.errorCode)
            assertTrue(err.diagnostics.decryptionFailureCount >= 1)
            assertTrue(diagEvents.any { it.status == "ERROR" && it.errorCode == "DECRYPTION_FAILED" })
        } finally {
            MemoryDiagnosticLog.testSink = null
            corruptDb.close()
        }
    }

    @Test
    fun `explicit user corrections override older conflicting facts in storage and context builder`() = runBlocking {
        // Save initial preference explicitly
        val firstReport = memoryRepo.extractAndPersistWithReport(
            "user_alice",
            "Remember that my favorite color is navy blue."
        )
        assertEquals(1, firstReport.persistedCount)
        assertEquals("navy blue", memoryRepo.getActiveMemoriesOnce("user_alice").first { it.memoryKey == "favorite_color" }.value)

        // Apply explicit correction overriding the older conflicting fact
        val secondReport = memoryRepo.extractAndPersistWithReport(
            "user_alice",
            "Actually, my favorite color is forest green."
        )
        assertEquals(1, secondReport.persistedCount)

        val active = memoryRepo.getActiveMemoriesOnce("user_alice")
        assertEquals(1, active.count { it.memoryKey == "favorite_color" })
        assertEquals("forest green", active.first { it.memoryKey == "favorite_color" }.value)

        val history = memoryRepo.getMemoryHistory("user_alice", "favorite_color")
        assertEquals(2, history.size)
        assertTrue(history.any { !it.isActive && it.value == "navy blue" && it.supersededById != null })

        // Verify FitoMemoryContextBuilder conflict resolution picks explicit USER_EDIT / newer record
        val builder = FitoMemoryContextBuilder()
        val older = DecryptedFitoMemory(1L, "user_alice", MemoryCategory.PREFERENCE, "favorite_color", "Favorite color", "navy blue", MemorySource.CHAT, false, true, null, 0.9f, 100L, 100L, 100L)
        val newer = DecryptedFitoMemory(2L, "user_alice", MemoryCategory.PREFERENCE, "favorite_color", "Favorite color", "forest green", MemorySource.USER_EDIT, false, true, null, 1.0f, 200L, 200L, 200L)
        val out = builder.build("user_alice", "favorite color", listOf(older, newer), emptyList(), emptyList(), includeWorkoutMemory = false, includeHealthMemory = false)
        assertTrue(out.bundle.contextText.contains("forest green"))
        assertFalse(out.bundle.contextText.contains("navy blue"))
        assertEquals(1, out.conflictsResolvedCount)
    }

    @Test
    fun `disabled memory blocks both extraction and retrieval`() = runBlocking {
        memoryRepo.upsertMemory("user_alice", MemoryCategory.PREFERENCE, "favorite_color", "Favorite color", "navy blue")

        prefs.updateMemorySettings(
            MemorySettings(
                persistentMemoryEnabled = false,
                allowAiMemorySharing = true,
                allowHealthMemoryStorage = false,
                activeMemoryOwnerKey = "user_alice"
            )
        )

        val extractReport = memoryRepo.extractAndPersistWithReport("user_alice", "Remember that my favorite drink is green tea.")
        assertEquals(0, extractReport.persistedCount)
        assertEquals("DISABLED", extractReport.diagnostics.status)

        val retrieveResult = memoryRepo.retrieveRelevantMemoryResult("user_alice", "What is my favorite color?")
        assertTrue(retrieveResult is MemoryRetrievalResult.Disabled)
        assertEquals("DISABLED", (retrieveResult as MemoryRetrievalResult.Disabled).diagnostics.status)
    }

    @Test
    fun `health data consent remains strictly independent from memory and AI sharing consent`() = runBlocking {
        // First store a health-sensitive fact while health consent is ON
        prefs.updateMemorySettings(
            MemorySettings(
                persistentMemoryEnabled = true,
                allowAiMemorySharing = true,
                allowHealthMemoryStorage = true,
                activeMemoryOwnerKey = "user_alice"
            )
        )
        memoryRepo.upsertMemory("user_alice", MemoryCategory.PREFERENCE, "favorite_color", "Favorite color", "navy blue")
        memoryRepo.upsertMemory("user_alice", MemoryCategory.INJURY, "injury:knees", "Limitation: Knees", "left knee pain", isHealthSensitive = true)
        memoryRepo.recordWorkoutMemoryEvent("user_alice", "squat", "Squat", WorkoutMemoryEventType.DISCOMFORT, "sharp knee discomfort", isHealthSensitive = true)

        // Turn health consent OFF while keeping persistent memory (A) and AI sharing (B) ON
        prefs.updateMemorySettings(
            MemorySettings(
                persistentMemoryEnabled = true,
                allowAiMemorySharing = true,
                allowHealthMemoryStorage = false,
                activeMemoryOwnerKey = "user_alice"
            )
        )

        // Even if a caller passes includeHealthMemory = true, repository MUST enforce consent C independently
        val res = memoryRepo.retrieveRelevantMemoryResult(
            ownerKey = "user_alice",
            userPrompt = "knee pain and favorite color",
            includeWorkoutMemory = true,
            includeHealthMemory = true
        ) as MemoryRetrievalResult.Success
        assertTrue(res.bundle.contextText.contains("navy blue"))
        assertFalse("Health-sensitive injury note must NOT leak when consent C is OFF", res.bundle.contextText.contains("left knee pain"))
        assertFalse("Discomfort workout event must NOT leak when consent C is OFF", res.bundle.contextText.contains("sharp knee discomfort"))

        // New health extraction must also be skipped while non-health still persists
        val report = memoryRepo.extractAndPersistWithReport("user_alice", "My shoulder hurts and I have dumbbells")
        assertTrue(report.skippedByConsentCount >= 1)
        assertTrue(report.savedTitles.any { it.contains("equipment", ignoreCase = true) })
    }

    @Test
    fun `failed database read is reported as structured error instead of silent empty success`() = runBlocking {
        val brokenDb = Room.inMemoryDatabaseBuilder(context, FitPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val brokenRepo = FitoMemoryRepository(brokenDb, prefs, crypto)
        brokenDb.close() // Force DB read failure on next query

        val events = mutableListOf<MemoryDiagnostics>()
        MemoryDiagnosticLog.testSink = { events.add(it) }
        try {
            val result = brokenRepo.retrieveRelevantMemoryResult("user_alice", "favorite color")
            assertTrue("Closed DB read must return MemoryRetrievalResult.Error, got $result", result is MemoryRetrievalResult.Error)
            val err = result as MemoryRetrievalResult.Error
            assertEquals("DB_READ_FAILED", err.errorCode)
            assertTrue(events.any { it.operation == "RETRIEVE" && it.status == "ERROR" && it.errorCode == "DB_READ_FAILED" })
        } finally {
            MemoryDiagnosticLog.testSink = null
        }
    }

    @Test
    fun `room MIGRATION_1_2 preserves all version 1 user data and enables version 2 memory tables`() = runBlocking {
        val dbFile = File(context.filesDir, "migration_1_2_test.db")
        if (dbFile.exists()) dbFile.delete()

        // Create authentic Room v1 SQLite database and populate rows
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
            val encryptedNote = crypto.encryptLocal("mild knee tightness")
            sqlite.execSQL(
                "INSERT INTO user_profile VALUES (1,'Sara',1,29,'FAT_LOSS','BEGINNER','MODERATE','LIGHT',25,'en','',1800,2000,7000,250,2,1,'starter_blue','studio_core','yoga_mat','',3,20000,'')"
            )
            sqlite.execSQL(
                "INSERT INTO injury_records (bodyZoneId,bodySide,severity,onsetText,durationText,painContext,encryptedNotes,clearedForExercise,createdAt,updatedAt) VALUES ('knees','FRONT',4,'last week','3 days','MOVEMENT','$encryptedNote',0,1000,1000)"
            )
            sqlite.execSQL(
                "INSERT INTO meal_logs (epochDay,loggedAt,mealType,name,calories,proteinG,carbsG,fatG,photoUri,isAiEstimate,userReviewed) VALUES (20000,1000,'LUNCH','Chicken Salad',420,35,20,18,NULL,0,1)"
            )
            sqlite.version = 1
        } finally {
            sqlite.close()
        }

        // Migrate v1 -> v2 via Room's real MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
            .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val profile = migratedDb.userProfileDao().getProfileOnce()
            assertNotNull(profile)
            assertEquals("Sara", profile!!.name)
            assertEquals(250, profile.xp)

            val injuries = migratedDb.injuryRecordDao().observeAll().first()
            assertEquals(1, injuries.size)
            assertEquals("mild knee tightness", crypto.decryptLocalResult(injuries[0].encryptedNotes).getOrThrow())

            val meals = migratedDb.mealLogDao().observeForDay(20000L).first()
            assertEquals(1, meals.size)
            assertEquals("Chicken Salad", meals[0].name)

            // Confirm v2 memory tables are operational immediately after migration
            val migratedRepo = FitoMemoryRepository(migratedDb, prefs, crypto)
            val id = migratedRepo.upsertMemory("user_sara", MemoryCategory.PREFERENCE, "favorite_color", "Favorite color", "navy blue")
            assertNotNull(id)
            assertEquals("navy blue", migratedRepo.getActiveMemoriesOnce("user_sara").first().value)
        } finally {
            migratedDb.close()
            assertTrue(dbFile.delete())
        }
    }

    @Test
    fun `e2e favorite color persists across new conversation, Gemini payload injection, and full restart`() = runBlocking {
        val dbFile = File(context.filesDir, "e2e_favorite_color_test.db")
        if (dbFile.exists()) dbFile.delete()

        val capturedGeminiRequests = mutableListOf<String>()
        val diagEvents = mutableListOf<MemoryDiagnostics>()
        MemoryDiagnosticLog.testSink = { diagEvents.add(it) }

        try {
            // --- Session 1: User teaches Fito "Remember that my favorite color is navy blue." ---
            val db1 = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
                .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
                .allowMainThreadQueries()
                .build()
            val repo1 = FitoMemoryRepository(db1, prefs, crypto)
            val gemini1 = GeminiCoachService(context, transportOverride = { req, _, onPartial ->
                capturedGeminiRequests.add(req)
                val reply = "Got it! I'll remember that your favorite color is navy blue."
                onPartial(reply)
                reply
            })

            val conv1 = repo1.startNewConversation("user_alice", "Colors Chat")
            val teachMsg = "Remember that my favorite color is navy blue."
            repo1.appendChatMessage("user_alice", conv1, isUser = true, text = teachMsg)
            val report = repo1.extractAndPersistWithReport("user_alice", teachMsg)
            assertEquals(1, report.persistedCount)
            assertTrue(report.savedTitles.contains("Favorite color"))

            val confirmReply = gemini1.streamCoachReply(
                approvedPayload = gemini1.buildExactConsentPayload(teachMsg, AiShareSelections(), FitPilotSnapshot()),
                history = emptyList(),
                isFa = false,
                onPartialText = {}
            )
            repo1.appendChatMessage("user_alice", conv1, isUser = false, text = confirmReply)
            assertTrue(confirmReply.contains("navy blue"))

            // --- Session 2: Close Conv 1 & start brand-new Conv 2, ask "What is my favorite color?" ---
            val conv2 = repo1.startNewConversation("user_alice", "Fresh Chat")
            assertNotEquals(conv1, conv2)
            assertTrue(repo1.getConversationMessages(conv2, "user_alice").isEmpty())

            val askMsg = "What is my favorite color?"
            val retrieval2 = repo1.retrieveRelevantMemoryResult(
                ownerKey = "user_alice",
                userPrompt = askMsg,
                currentConversationId = conv2
            ) as MemoryRetrievalResult.Success
            assertTrue("Retrieved context must contain navy blue", retrieval2.bundle.contextText.contains("navy blue"))

            val payload2 = gemini1.buildExactConsentPayload(
                prompt = askMsg,
                selections = AiShareSelections(sharePersistentMemory = true),
                snapshot = FitPilotSnapshot(),
                memoryContext = retrieval2.bundle.contextText
            )
            val reply2 = gemini1.streamCoachReply(payload2, history = emptyList(), isFa = false, onPartialText = {})
            val sentRequest2 = capturedGeminiRequests.last()
            assertTrue("Gemini request payload MUST contain retrieved memory 'navy blue'", sentRequest2.contains("navy blue"))
            assertTrue("Gemini request payload MUST contain 'Favorite color'", sentRequest2.contains("Favorite color"))
            assertTrue(reply2.contains("navy blue"))

            // --- Session 3: Complete cold restart (close DB, instantiate fresh DB/prefs/crypto/repo/gemini) ---
            db1.close()

            val db2 = Room.databaseBuilder(context, FitPilotDatabase::class.java, dbFile.absolutePath)
                .addMigrations(FitPilotDatabase.MIGRATION_1_2, FitPilotDatabase.MIGRATION_2_3)
                .allowMainThreadQueries()
                .build()
            val prefs2 = PreferencesRepository(context)
            val crypto2 = CryptoManager(context)
            val repo2 = FitoMemoryRepository(db2, prefs2, crypto2)
            val gemini2 = GeminiCoachService(context, transportOverride = { req, _, onPartial ->
                capturedGeminiRequests.add(req)
                val reply = if (req.contains("navy blue")) "Your favorite color is navy blue." else "I do not know."
                onPartial(reply)
                reply
            })

            val conv3 = repo2.startNewConversation("user_alice", "After Restart")
            val retrieval3 = repo2.retrieveRelevantMemoryResult(
                ownerKey = "user_alice",
                userPrompt = askMsg,
                currentConversationId = conv3
            ) as MemoryRetrievalResult.Success
            val payload3 = gemini2.buildExactConsentPayload(
                prompt = askMsg,
                selections = AiShareSelections(sharePersistentMemory = true),
                snapshot = FitPilotSnapshot(),
                memoryContext = retrieval3.bundle.contextText
            )
            val reply3 = gemini2.streamCoachReply(payload3, history = emptyList(), isFa = false, onPartialText = {})
            val sentRequest3 = capturedGeminiRequests.last()

            assertTrue("Post-restart Gemini request MUST contain 'navy blue'", sentRequest3.contains("navy blue"))
            assertEquals("Your favorite color is navy blue.", reply3)

            // Verify structured diagnostics NEVER logged plaintext memory values or ciphertext
            assertTrue(diagEvents.isNotEmpty())
            assertTrue(diagEvents.none { it.toString().contains("navy blue", ignoreCase = true) })
            assertTrue(diagEvents.none { it.toString().contains("ENC1:") })

            db2.close()
        } finally {
            MemoryDiagnosticLog.testSink = null
            if (dbFile.exists()) assertTrue(dbFile.delete())
        }
    }

    @Test
    fun `consent dialog pre-selects persistent memory sharing automatically when Consent B is enabled`() {
        var approved: AiShareSelections? = null
        val memPreview = "[PERSISTENT MEMORY]\nKnown User Facts:\n- Favorite color: navy blue [2026-12-21]"
        composeRule.setContent {
            FitPilotTheme(isRtl = false) {
                AiConsentDialog(
                    pending = PendingAiConsent(
                        prompt = "What is my favorite color?",
                        memoryContextPreview = memPreview,
                        defaultShareMemory = true
                    ),
                    snapshot = FitPilotSnapshot(),
                    gemini = gemini,
                    strings = Str(AppLang.EN),
                    onDismiss = {},
                    onApprove = { approved = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consent_payload_preview").performScrollTo().assertTextContains("navy blue", substring = true)
        composeRule.onNodeWithTag("consent_approve_button").performClick()
        assertNotNull(approved)
        assertTrue("sharePersistentMemory must be automatically checked when Consent B is on", approved!!.sharePersistentMemory)
    }

    @Test
    fun `memory management UI toggles Consent B AI sharing switch independently`() {
        var settings = MemorySettings(persistentMemoryEnabled = true, allowAiMemorySharing = true, allowHealthMemoryStorage = false)
        composeRule.setContent {
            FitPilotTheme(isRtl = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    MemoryManagementSection(
                        memorySettings = settings,
                        activeMemories = emptyList(),
                        allMemories = emptyList(),
                        conversations = emptyList(),
                        workoutMemories = emptyList(),
                        strings = Str(AppLang.EN),
                        onUpdateMemorySettings = { settings = it },
                        onAddMemory = { _, _, _, _, _ -> },
                        onEditMemory = { _, _, _ -> },
                        onDeleteMemory = {},
                        onClearConversationMemory = {},
                        onClearAllMemories = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_ai_sharing_switch").performScrollTo().performClick()
        assertFalse(settings.allowAiMemorySharing)
        assertTrue("Disabling AI sharing (B) must not disable local storage (A)", settings.persistentMemoryEnabled)
        assertFalse("Disabling AI sharing (B) must keep health consent (C) independent", settings.allowHealthMemoryStorage)
    }
}
