package com.fitpilot.fitness

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitpilot.fitness.ai.AiShareSelections
import com.fitpilot.fitness.ai.GeminiCoachService
import com.fitpilot.fitness.data.local.*
import com.fitpilot.fitness.data.repository.BodyMeasurements
import com.fitpilot.fitness.data.repository.FitPilotRepository
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.domain.WorkoutCategory
import com.fitpilot.fitness.i18n.AppLang
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.notifications.ReminderScheduler
import com.fitpilot.fitness.notifications.ReminderType
import com.fitpilot.fitness.security.CryptoManager
import com.fitpilot.fitness.sensors.StepSensorReading
import com.fitpilot.fitness.sensors.StepSensorStatus
import com.fitpilot.fitness.ui.components.AiConsentDialog
import com.fitpilot.fitness.ui.screens.ActiveWorkoutScreen
import com.fitpilot.fitness.ui.screens.OnboardingScreen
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FitPilotRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FitPilotDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var crypto: CryptoManager
    private lateinit var repo: FitPilotRepository
    private lateinit var gemini: GeminiCoachService

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FitPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context)
        crypto = CryptoManager(context)
        repo = FitPilotRepository(db, prefs, crypto)
        gemini = GeminiCoachService(context)
    }

    @After
    fun teardown() {
        runBlocking { prefs.clearAll() }
        db.close()
    }

    @Test
    fun `package name and official app names are configured cleanly`() {
        assertEquals("com.fitpilot.fitness", context.packageName)
        assertEquals("SmartFit", context.getString(R.string.app_name))
        assertFalse(context.getString(R.string.app_name).contains("AI", ignoreCase = true))
    }

    @Test
    fun `under 18 onboarding is strictly blocked and retains zero profile`() = runBlocking {
        var threw = false
        try {
            repo.completeAdultOnboarding(
                name = "Minor",
                ageYears = 16,
                goal = "GENERAL_WELLNESS",
                experience = "BEGINNER",
                lifestyle = "MODERATE",
                activityLevel = "LIGHT",
                availableMinutesPerDay = 20,
                language = "fa",
                measurements = BodyMeasurements()
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
        assertNull(db.userProfileDao().getProfileOnce())
    }

    @Test
    fun `plans CRUD, non-punitive XP, water single daily reward, generic progression and full backup restore work`() = runBlocking {
        repo.completeAdultOnboarding(
            name = "Sara",
            ageYears = 28,
            goal = "GENERAL_WELLNESS",
            experience = "BEGINNER",
            lifestyle = "DESK_JOB",
            activityLevel = "SEDENTARY",
            availableMinutesPerDay = 25,
            language = "fa",
            measurements = BodyMeasurements(heightCm = 168f, weightKg = 64f, waistCm = 72f, chestCm = 88f, armCm = 27f)
        )

        // Custom plan create, edit, duplicate, delete
        repo.saveCustomPlan(
            existingId = null,
            titleFa = "صبحگاهی اختصاصی",
            titleEn = "Morning Custom",
            category = "CORE",
            difficulty = "INTERMEDIATE",
            durationMinutes = 18,
            exerciseIds = listOf("forearm_plank", "bird_dog")
        )
        var snap = repo.snapshotFlow.first()
        val customPlan = snap.workoutPlans.first { it.isCustom }
        assertEquals("CORE", customPlan.category)
        assertEquals("INTERMEDIATE", customPlan.difficulty)

        repo.saveCustomPlan(
            existingId = customPlan.id,
            titleFa = "صبحگاهی ویرایش‌شده",
            titleEn = "Morning Edited",
            category = "CORE",
            difficulty = "ADVANCED",
            durationMinutes = 22,
            exerciseIds = listOf("forearm_plank", "bird_dog", "glute_bridge")
        )
        repo.duplicatePlan(customPlan)
        snap = repo.snapshotFlow.first()
        val duplicated = snap.workoutPlans.first { it.titleEn.contains("(Copy)") }
        repo.deletePlan(duplicated.id)
        snap = repo.snapshotFlow.first()
        assertFalse(snap.workoutPlans.any { it.id == duplicated.id })

        // Schedule approval persists
        val editedSchedule = repo.buildProposedWeeklySchedule(30, "INTERMEDIATE")
        repo.saveApprovedWeeklySchedule(editedSchedule)
        assertTrue(repo.scheduleApprovedFlow.first())

        // Workout & Cardio & Meals & Steps
        val xpEarned = repo.recordCompletedWorkout(
            planId = customPlan.id,
            titleFa = customPlan.titleFa,
            titleEn = customPlan.titleEn,
            category = "STRENGTH",
            durationSeconds = 900,
            setsSummaryJson = "[{\"id\":\"bird_dog\",\"sets\":3,\"reps\":12}]",
            perceivedFatigue = 2,
            rescheduledFromDay = "Sat"
        )
        assertEquals(45, xpEarned)
        repo.recordStepsFromSensor(4321)
        repo.logCardioSession("برنامه پیاده‌روی", minutes = 15, calories = 75) // +30 XP -> 75 XP
        repo.logMeal("LUNCH", "خوراک عدس", calories = 420, proteinG = 22, carbsG = 58, fatG = 9, isAiEstimate = true)

        // Guard: Negative XP delta is ignored (never punishes rest days)
        repo.awardXpAndCheckProgress(-100, emptyList())
        snap = repo.snapshotFlow.first()
        assertEquals(75, snap.profile?.xp)

        // Water goal XP (+10 XP) & challenge (+1) is claimed ONLY ONCE per day even after exceeding target multiple times
        repo.logWater(1500)
        repo.logWater(700)
        repo.logWater(500)
        repo.logWater(500)
        snap = repo.snapshotFlow.first()
        assertEquals(3200, snap.todayWaterMl)
        assertEquals(85, snap.profile?.xp) // 45 workout + 30 cardio + 10 single daily water reward
        val hydrationChallenge = snap.challenges.first { it.id == "weekly_hydration_5" }
        assertEquals(1, hydrationChallenge.currentCount)

        // Generic progression is retained without a companion/avatar unlock system.
        repo.awardXpAndCheckProgress(75, emptyList())
        snap = repo.snapshotFlow.first()
        assertEquals(160, snap.profile?.xp)
        assertEquals(2, snap.profile?.level)

        // Log injury and test backup/restore full fidelity + failed restore rollback safety
        repo.saveInjuryRecord(
            bodyZoneId = BodyZone.KNEES.id,
            bodySide = "FRONT",
            severity = 5,
            onsetText = "Stairs",
            durationText = "2 days",
            painContext = "MOVEMENT",
            notes = "Mild knee soreness",
            clearedForExercise = false
        )
        val encryptedBackup = repo.exportEncryptedBackup("secret123")
        assertTrue(encryptedBackup.startsWith("FITPILOT_ENC_V1:"))

        // Corrupt restore with wrong password MUST NOT wipe existing data
        var wrongPwdFailed = false
        try {
            repo.restoreEncryptedBackup(encryptedBackup, "wrongpass")
        } catch (_: Exception) {
            wrongPwdFailed = true
        }
        assertTrue(wrongPwdFailed)
        assertEquals("Sara", repo.snapshotFlow.first().profile?.name)

        // Full wipe then restore must recover all history, steps, cardio, badges, challenges, and measurements
        repo.deleteAllUserData()
        assertNull(db.userProfileDao().getProfileOnce())

        repo.restoreEncryptedBackup(encryptedBackup, "secret123")
        val restored = repo.snapshotFlow.first()
        assertEquals("Sara", restored.profile?.name)
        assertEquals(165, restored.profile?.xp)
        assertEquals("starter_blue", restored.profile?.legacyCoachOutfitId)
        assertTrue(restored.profile?.unlockedBadgesCsv.orEmpty().contains("hydration_hero"))
        assertEquals(4321, restored.todayActivity.steps)
        assertEquals(15, restored.todayActivity.cardioMinutes)
        assertEquals(420, restored.todayCalories)
        assertEquals(3200, restored.todayWaterMl)
        assertEquals(1, restored.workoutLogs.size)
        assertEquals("Sat", restored.workoutLogs.first().rescheduledFromDay)
        assertEquals(1, restored.challenges.first { it.id == "weekly_hydration_5" }.currentCount)
        assertEquals(72f, restored.weightHistory.first().waistCm)
        assertEquals(88f, restored.weightHistory.first().chestCm)
        assertEquals(27f, restored.weightHistory.first().armCm)
        assertEquals("Mild knee soreness", restored.injuries.first().notes)
    }

    @Test
    fun `severe pain restricts workouts to stretching only until cleared`() = runBlocking {
        repo.completeAdultOnboarding(
            name = "Reza",
            ageYears = 31,
            goal = "MUSCLE_TONE",
            experience = "INTERMEDIATE",
            lifestyle = "ACTIVE",
            activityLevel = "ACTIVE",
            availableMinutesPerDay = 30,
            language = "en",
            measurements = BodyMeasurements()
        )
        repo.saveInjuryRecord(
            bodyZoneId = BodyZone.LOWER_BACK.id,
            bodySide = "BACK",
            severity = 8,
            onsetText = "Sudden",
            durationText = "1 day",
            painContext = "BOTH",
            notes = "Sharp lumbar pain",
            clearedForExercise = false
        )
        var snap = repo.snapshotFlow.first()
        val (safeSevere, pausedSevere) = repo.filterSafeExercises(ExerciseCatalog.all, snap.activeInjuries)
        assertTrue(pausedSevere.any { BodyZone.LOWER_BACK in it.affectedZones })
        assertTrue(safeSevere.all { it.category == WorkoutCategory.STRETCHING && BodyZone.LOWER_BACK !in it.affectedZones })

        // Mark cleared -> exercises resume
        val rec = snap.injuries.first()
        repo.saveInjuryRecord(
            id = rec.entity.id,
            bodyZoneId = rec.entity.bodyZoneId,
            bodySide = rec.entity.bodySide,
            severity = rec.entity.severity,
            onsetText = rec.entity.onsetText,
            durationText = rec.entity.durationText,
            painContext = rec.entity.painContext,
            notes = rec.notes,
            clearedForExercise = true
        )
        snap = repo.snapshotFlow.first()
        val (safeAfterClear, pausedAfterClear) = repo.filterSafeExercises(ExerciseCatalog.all, snap.activeInjuries)
        assertEquals(ExerciseCatalog.all.size, safeAfterClear.size)
        assertTrue(pausedAfterClear.isEmpty())
    }

    @Test
    fun `offline check and Gemini explicit consent payload respects user checkboxes`() = runBlocking {
        // Disconnect network in Robolectric ConnectivityManager
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        shadowOf(cm).setDefaultNetworkActive(false)
        @Suppress("DEPRECATION")
        shadowOf(cm).setActiveNetworkInfo(null)
        assertFalse(gemini.isOnline())

        // Verify markdown JSON stripping helper handles Gemini responses with surrounding fences
        val parsed = gemini.extractJsonObject("Sure!\n```json\n{\"foodName\":\"Kuku\",\"calories\":280}\n```")
        assertEquals("{\"foodName\":\"Kuku\",\"calories\":280}", parsed)

        // Verify consent payload includes ONLY selected fields
        val snap = FitPilotSnapshot(
            profile = UserProfileEntity(
                name = "Mina",
                ageConfirmed18Plus = true,
                ageYears = 27,
                goal = "FAT_LOSS",
                experience = "BEGINNER",
                lifestyle = "MODERATE",
                activityLevel = "LIGHT",
                availableMinutesPerDay = 20,
                language = "en"
            ),
            mealLogs = listOf(MealLogEntity(epochDay = currentLocalDayForTest(), mealType = "LUNCH", name = "Salad", calories = 350, proteinG = 20, carbsG = 30, fatG = 14)),
            measurements = BodyMeasurements(weightKg = 62f, heightCm = 165f)
        )

        val minimalPayload = gemini.buildExactConsentPayload(
            prompt = "Healthy snack ideas",
            selections = AiShareSelections(),
            snapshot = snap,
            includesPhoto = false
        )
        assertTrue(minimalPayload.contains("Healthy snack ideas"))
        assertFalse(minimalPayload.contains("FAT_LOSS"))
        assertFalse(minimalPayload.contains("350 kcal"))
        assertFalse(minimalPayload.contains("62.0"))

        val withNutritionOnly = gemini.buildExactConsentPayload(
            prompt = "Healthy snack ideas",
            selections = AiShareSelections(shareNutritionAndWater = true),
            snapshot = snap
        )
        assertTrue(withNutritionOnly.contains("350 kcal"))
        assertFalse(withNutritionOnly.contains("FAT_LOSS"))
        assertFalse(withNutritionOnly.contains("62.0"))

        // Render Consent Dialog and verify preview + approve callback
        var approvedSelections: AiShareSelections? = null
        composeRule.setContent {
            FitPilotTheme(isRtl = false) {
                AiConsentDialog(
                    pending = com.fitpilot.fitness.ui.PendingAiConsent(prompt = "Ask Fito"),
                    snapshot = snap,
                    gemini = gemini,
                    strings = Str(AppLang.EN),
                    onDismiss = {},
                    onApprove = { approvedSelections = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consent_payload_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("consent_approve_button").performClick()
        assertNotNull(approvedSelections)
        assertEquals(AiShareSelections(), approvedSelections)
    }

    @Test
    fun `notification channels register all types and permission plus global pause gating work`() = runBlocking {
        ReminderScheduler.ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ReminderType.entries.forEach { type ->
                assertNotNull("Missing channel ${type.channelId}", nm.getNotificationChannel(type.channelId))
            }
        }

        // Grant POST_NOTIFICATIONS permission in Robolectric and verify global pause blocks vs allowed posts
        shadowOf(context.applicationContext as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(ReminderScheduler.hasNotificationPermission(context))

        prefs.updateNotificationSettings(NotificationSettings(globalPaused = true))
        assertFalse(
            ReminderScheduler.postReminderIfAllowed(
                context = context,
                prefs = prefs,
                type = ReminderType.PROGRESS,
                title = "Report",
                body = "Weekly summary",
                bypassCooldown = true
            )
        )

        prefs.updateNotificationSettings(NotificationSettings(globalPaused = false, progressEnabled = true))
        assertTrue(
            ReminderScheduler.postReminderIfAllowed(
                context = context,
                prefs = prefs,
                type = ReminderType.PROGRESS,
                title = "Report",
                body = "Weekly summary",
                bypassCooldown = true
            )
        )
    }

    @Test
    fun `onboarding UI omits 18 plus checkbox and switches RTL and LTR`() {
        var currentLang = AppLang.FA
        composeRule.setContent {
            FitPilotTheme(isRtl = currentLang.isRtl) {
                OnboardingScreen(
                    activeLang = currentLang,
                    strings = Str(currentLang),
                    onLanguageChange = { currentLang = it },
                    onComplete = { _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("onboarding_18_checkbox").assertCountEquals(0)
        composeRule.onAllNodesWithTag("underage_blocked_banner").assertCountEquals(0)

        composeRule.onNodeWithTag("onboarding_language_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(AppLang.EN, currentLang)

        composeRule.onNodeWithTag("onboarding_step0_next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_step1_next").assertIsDisplayed()
        composeRule.onAllNodesWithTag("underage_blocked_banner").assertCountEquals(0)
    }

    @Test
    fun `active workout manual reps stepper, pause resume, and rest timer update UI state`() {
        val plan = WorkoutPlanEntity(
            id = 1L,
            titleFa = "تست",
            titleEn = "Test Plan",
            category = "STRENGTH",
            difficulty = "BEGINNER",
            durationMinutes = 15,
            scheduledDaysCsv = "1,3,5",
            exerciseIdsCsv = "bodyweight_squat"
        )
        var completedSeconds = 0
        composeRule.setContent {
            FitPilotTheme(isRtl = false) {
                ActiveWorkoutScreen(
                    plan = plan,
                    snapshot = FitPilotSnapshot(),
                    repo = repo,
                    strings = Str(AppLang.EN),
                    onOpenTutorial = {},
                    onCancel = {},
                    onFinish = { sec, _, _, _ -> completedSeconds = sec }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reps_value_bodyweight_squat").assertTextEquals("12")
        composeRule.onNodeWithTag("reps_plus_bodyweight_squat").performScrollTo().performClick()
        composeRule.onNodeWithTag("reps_value_bodyweight_squat").assertTextEquals("13")

        composeRule.onNodeWithTag("workout_rest_timer_btn").performClick()
        composeRule.onNodeWithTag("workout_rest_timer_btn").assertTextContains("45s", substring = true)

        composeRule.onNodeWithTag("workout_pause_resume").performClick()
        composeRule.onNodeWithTag("workout_pause_resume").assertTextContains("Resume", substring = true)

        composeRule.onNodeWithTag("finish_workout_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workout_completion_done").assertIsDisplayed().performClick()
        assertTrue(completedSeconds >= 30)
    }

    @Test
    fun `redesigned exercise screen displays 3D demo stage, progress indicator, Persian instructions, and camera controls`() {
        val plan = WorkoutPlanEntity(
            id = 2L,
            titleFa = "برنامه ترکیبی قدرت و یوگا",
            titleEn = "Strength & Yoga Flow",
            category = "STRENGTH",
            difficulty = "BEGINNER",
            durationMinutes = 20,
            scheduledDaysCsv = "1,3,5",
            exerciseIdsCsv = "bodyweight_squat,yoga_cat_cow"
        )
        composeRule.setContent {
            FitPilotTheme(isRtl = true) {
                ActiveWorkoutScreen(
                    plan = plan,
                    snapshot = FitPilotSnapshot(),
                    repo = repo,
                    strings = Str(AppLang.FA),
                    onOpenTutorial = {},
                    onCancel = {},
                    onFinish = { _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exercise_progress_label").performScrollTo().assertTextContains("حرکت 1 از 2", substring = true)
        composeRule.onNodeWithTag("active_exercise_title").performScrollTo().assertTextContains("اسکات", substring = true)
        composeRule.onNodeWithTag("fito_3d_stage_viewport").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("workout_countdown_timer").performScrollTo().assertIsDisplayed()
            .assertTextContains(":", substring = true)
        composeRule.onNodeWithTag("camera_angle_front").performScrollTo().performClick()
        composeRule.onNodeWithTag("camera_angle_side").performScrollTo().performClick()
        composeRule.onNodeWithTag("demo_replay").performScrollTo().performClick()

        // Tap 3D character viewport to hide playback controls, then tap again to reveal
        composeRule.onNodeWithTag("fito_3d_stage_viewport").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("demo_playback_controls").assertCountEquals(0)
        composeRule.onNodeWithTag("fito_3d_stage_viewport").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("demo_playback_controls").assertExists()

        // Expand to full-screen focus mode hides secondary bottom controls while keeping timer & progress visible
        composeRule.onNodeWithTag("workout_fullscreen_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("prominent_rep_counter_card").assertCountEquals(0)
        composeRule.onNodeWithTag("workout_countdown_timer").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("workout_fullscreen_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("prominent_rep_counter_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("exercise_instructions_card").performScrollTo().assertIsDisplayed()

        // Switch to next exercise and confirm progress indicator updates smoothly
        composeRule.onNodeWithTag("next_exercise_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exercise_progress_label").performScrollTo().assertTextContains("حرکت 2 از 2", substring = true)
        composeRule.onNodeWithTag("active_exercise_title").performScrollTo().assertTextContains("گربه", substring = true)
    }

    @Test
    fun `exercise tutorial dialog keeps Fito as the only coach and explains all five steps`() {
        val squat = ExerciseCatalog.findById("bodyweight_squat")!!
        composeRule.setContent {
            FitPilotTheme(isRtl = true) {
                com.fitpilot.fitness.ui.screens.ExerciseTutorialDialog(
                    exercise = squat,
                    isFa = true,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_actor_label").assertTextContains("فیتو", substring = true)
        (0..4).forEach { step ->
            composeRule.onNodeWithTag("tutorial_step_$step").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("tutorial_actor_label").assertTextContains("فیتو", substring = true)
        }
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp")
    fun `tablet expanded screen renders NavigationRail with all five sections accessible`() = runBlocking {
        // Ensure we render FitPilotAppRoot using real ViewModel state seeded with an adult profile
        val dbApp = FitPilotDatabase.getInstance(context)
        val appPrefs = PreferencesRepository(context)
        val appRepo = FitPilotRepository(dbApp, appPrefs, CryptoManager(context))
        appRepo.completeAdultOnboarding(
            name = "TabletUser",
            ageYears = 30,
            goal = "GENERAL_WELLNESS",
            experience = "BEGINNER",
            lifestyle = "MODERATE",
            activityLevel = "LIGHT",
            availableMinutesPerDay = 25,
            language = "en",
            measurements = BodyMeasurements()
        )
        val vm = com.fitpilot.fitness.ui.FitPilotViewModel(context.applicationContext as Application)
        composeRule.setContent {
            FitPilotAppRoot(vm = vm)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_workout").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_plan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_nutrition").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_water_250").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_profile").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_language_toggle").assertIsDisplayed()

        // Clean singleton DB after test
        appRepo.deleteAllUserData()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun `compact phone screen renders bottom NavigationBar and interactive sections cleanly`() = runBlocking {
        val dbApp = FitPilotDatabase.getInstance(context)
        val appPrefs = PreferencesRepository(context)
        val appRepo = FitPilotRepository(dbApp, appPrefs, CryptoManager(context))
        appRepo.completeAdultOnboarding(
            name = "PhoneUser",
            ageYears = 29,
            goal = "GENERAL_WELLNESS",
            experience = "BEGINNER",
            lifestyle = "MODERATE",
            activityLevel = "LIGHT",
            availableMinutesPerDay = 20,
            language = "fa",
            measurements = BodyMeasurements()
        )
        val vm = com.fitpilot.fitness.ui.FitPilotViewModel(context.applicationContext as Application)
        composeRule.setContent {
            FitPilotAppRoot(vm = vm)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_fito_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_workout").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_plan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_profile").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_language_toggle").assertIsDisplayed()

        appRepo.deleteAllUserData()
    }

    private fun currentLocalDayForTest(): Long {
        val now = System.currentTimeMillis()
        val offset = java.util.TimeZone.getDefault().getOffset(now)
        return (now + offset) / 86_400_000L
    }
}
