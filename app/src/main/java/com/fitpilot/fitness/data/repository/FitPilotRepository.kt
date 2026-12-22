package com.fitpilot.fitness.data.repository

import androidx.room.withTransaction
import com.fitpilot.fitness.data.local.*
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.domain.ExerciseItem
import com.fitpilot.fitness.domain.FitnessProgressionCatalog
import com.fitpilot.fitness.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone

internal fun currentLocalEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
    val offset = TimeZone.getDefault().getOffset(nowMillis)
    return (nowMillis + offset) / 86_400_000L
}

data class BodyMeasurements(
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val waistCm: Float? = null,
    val chestCm: Float? = null,
    val armCm: Float? = null
)

data class DecryptedInjury(
    val entity: InjuryRecordEntity,
    val notes: String
)

data class FitPilotSnapshot(
    val profile: UserProfileEntity? = null,
    val measurements: BodyMeasurements = BodyMeasurements(),
    val weightHistory: List<WeightMeasurementEntity> = emptyList(),
    val workoutPlans: List<WorkoutPlanEntity> = emptyList(),
    val workoutLogs: List<WorkoutLogEntity> = emptyList(),
    val mealLogs: List<MealLogEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val dailyActivities: List<DailyActivityEntity> = emptyList(),
    val injuries: List<DecryptedInjury> = emptyList(),
    val challenges: List<ChallengeEntity> = emptyList(),
    val notificationSettings: NotificationSettings = NotificationSettings(),
    val voiceSettings: VoiceSettings = VoiceSettings(),
    val onboardingProfile: SmartFitOnboardingProfile = SmartFitOnboardingProfile()
) {
    val todayEpochDay: Long get() = currentLocalEpochDay()

    val todayCalories: Int
        get() = mealLogs.filter { it.epochDay == todayEpochDay }.sumOf { it.calories }

    val todayProteinG: Int
        get() = mealLogs.filter { it.epochDay == todayEpochDay }.sumOf { it.proteinG }

    val todayCarbsG: Int
        get() = mealLogs.filter { it.epochDay == todayEpochDay }.sumOf { it.carbsG }

    val todayFatG: Int
        get() = mealLogs.filter { it.epochDay == todayEpochDay }.sumOf { it.fatG }

    val todayWaterMl: Int
        get() = waterLogs.filter { it.epochDay == todayEpochDay }.sumOf { it.amountMl }

    val todayActivity: DailyActivityEntity
        get() = dailyActivities.find { it.epochDay == todayEpochDay }
            ?: DailyActivityEntity(epochDay = todayEpochDay)

    val activeInjuries: List<DecryptedInjury>
        get() = injuries.filter { !it.entity.clearedForExercise }
}

class FitPilotRepository(
    private val db: FitPilotDatabase,
    private val prefs: PreferencesRepository,
    private val crypto: CryptoManager
) {
    private val profileDao = db.userProfileDao()
    private val weightDao = db.weightMeasurementDao()
    private val planDao = db.workoutPlanDao()
    private val logDao = db.workoutLogDao()
    private val mealDao = db.mealLogDao()
    private val waterDao = db.waterLogDao()
    private val activityDao = db.dailyActivityDao()
    private val injuryDao = db.injuryRecordDao()
    private val challengeDao = db.challengeDao()
    val memoryRepo = FitoMemoryRepository(db, prefs, crypto)
    val personalizedWorkoutRepo = PersonalizedWorkoutRepository(db)

    val scheduleApprovedFlow: Flow<Boolean> = prefs.scheduleApproved

    fun todayEpochDay(): Long = currentLocalEpochDay()

    val snapshotFlow: Flow<FitPilotSnapshot> = combine(
        combine(
            profileDao.observeProfile(),
            weightDao.observeAll(),
            planDao.observeAll(),
            logDao.observeAll(),
            mealDao.observeAll()
        ) { profile, weights, plans, logs, meals ->
            Tuple5(profile, weights, plans, logs, meals)
        },
        combine(
            waterDao.observeAll(),
            activityDao.observeAll(),
            injuryDao.observeAll(),
            challengeDao.observeAll(),
            prefs.notificationSettings,
            prefs.voiceSettings,
            prefs.onboardingProfile
        ) { flows: Array<Any?> ->
            @Suppress("UNCHECKED_CAST")
            Tuple7(
                flows[0] as List<WaterLogEntity>,
                flows[1] as List<DailyActivityEntity>,
                flows[2] as List<InjuryRecordEntity>,
                flows[3] as List<ChallengeEntity>,
                flows[4] as NotificationSettings,
                flows[5] as VoiceSettings,
                flows[6] as SmartFitOnboardingProfile
            )
        }
    ) { part1, part2 ->
        val measurements = decodeMeasurements(part1.first?.encryptedMeasurementsJson.orEmpty())
        val decryptedInjuries = part2.third.map {
            DecryptedInjury(entity = it, notes = crypto.decryptLocal(it.encryptedNotes))
        }
        FitPilotSnapshot(
            profile = part1.first,
            measurements = measurements,
            weightHistory = part1.second,
            workoutPlans = part1.third,
            workoutLogs = part1.fourth,
            mealLogs = part1.fifth,
            waterLogs = part2.first,
            dailyActivities = part2.second,
            injuries = decryptedInjuries,
            challenges = part2.fourth,
            notificationSettings = part2.fifth,
            voiceSettings = part2.sixth,
            onboardingProfile = part2.seventh
        )
    }

    suspend fun completeAdultOnboarding(
        name: String,
        ageYears: Int,
        goal: String,
        experience: String,
        lifestyle: String,
        activityLevel: String,
        availableMinutesPerDay: Int,
        language: String,
        measurements: BodyMeasurements,
        onboardingProfile: SmartFitOnboardingProfile = SmartFitOnboardingProfile()
    ) {
        // Strictly block under-18 profile creation or retention
        require(ageYears >= 18) { "SmartFit is strictly for adults aged 18 and above." }

        val calorieTarget = when (goal) {
            "FAT_LOSS" -> 1850
            "MUSCLE_TONE" -> 2250
            "ENDURANCE" -> 2150
            else -> 2000
        }
        val waterTarget = ((measurements.weightKg ?: 68f) * 33f).toInt().coerceIn(1800, 3400)
        val encryptedMeasurements = encodeMeasurements(measurements)
        val defaultSchedule = buildProposedWeeklySchedule(availableMinutesPerDay, experience)

        db.withTransaction {
            val profile = UserProfileEntity(
                id = 1,
                name = name.trim().ifBlank { "Athlete" },
                ageConfirmed18Plus = false,
                ageYears = ageYears,
                goal = goal,
                experience = experience,
                lifestyle = lifestyle,
                activityLevel = activityLevel,
                availableMinutesPerDay = availableMinutesPerDay,
                language = language,
                encryptedMeasurementsJson = encryptedMeasurements,
                dailyCalorieGoal = calorieTarget,
                dailyWaterGoalMl = waterTarget,
                dailyStepGoal = if (activityLevel == "SEDENTARY") 5500 else 7500,
                xp = 0,
                level = 1,
                approvedWeeklyScheduleJson = defaultSchedule
            )
            profileDao.upsertProfile(profile)

            if (measurements.weightKg != null) {
                weightDao.insert(
                    WeightMeasurementEntity(
                        epochDay = todayEpochDay(),
                        weightKg = measurements.weightKg,
                        waistCm = measurements.waistCm,
                        chestCm = measurements.chestCm,
                        armCm = measurements.armCm,
                        encryptedNote = crypto.encryptLocal("Onboarding baseline")
                    )
                )
            }

            seedDefaultPlansIfEmpty()
            seedChallengesIfEmpty()
        }
        prefs.updateOnboardingProfile(onboardingProfile)
    }

    suspend fun updateOnboardingProfile(profile: SmartFitOnboardingProfile) {
        prefs.updateOnboardingProfile(profile)
    }

    suspend fun updateLanguage(language: String) {
        val current = profileDao.getProfileOnce() ?: return
        profileDao.upsertProfile(current.copy(language = language))
    }

    suspend fun updateProfileAndMeasurements(
        name: String,
        goal: String,
        experience: String,
        lifestyle: String,
        availableMinutes: Int,
        calorieGoal: Int,
        waterGoalMl: Int,
        stepGoal: Int,
        measurements: BodyMeasurements
    ) {
        val current = profileDao.getProfileOnce() ?: return
        profileDao.upsertProfile(
            current.copy(
                name = name.trim().ifEmpty { current.name },
                goal = goal,
                experience = experience,
                lifestyle = lifestyle,
                availableMinutesPerDay = availableMinutes,
                dailyCalorieGoal = calorieGoal.coerceIn(1200, 4500),
                dailyWaterGoalMl = waterGoalMl.coerceIn(1200, 5000),
                dailyStepGoal = stepGoal.coerceIn(2000, 25000),
                encryptedMeasurementsJson = encodeMeasurements(measurements)
            )
        )
        if (measurements.weightKg != null) {
            weightDao.insert(
                WeightMeasurementEntity(
                    epochDay = todayEpochDay(),
                    weightKg = measurements.weightKg,
                    waistCm = measurements.waistCm,
                    chestCm = measurements.chestCm,
                    armCm = measurements.armCm,
                    encryptedNote = crypto.encryptLocal("Profile check-in")
                )
            )
        }
    }

    suspend fun saveApprovedWeeklySchedule(scheduleJson: String) {
        val current = profileDao.getProfileOnce() ?: return
        profileDao.upsertProfile(current.copy(approvedWeeklyScheduleJson = scheduleJson))
        prefs.setScheduleApproved(true)
    }

    suspend fun seedDefaultPlansIfEmpty() {
        if (planDao.getAllOnce().isNotEmpty()) return
        val defaults = listOf(
            WorkoutPlanEntity(
                titleFa = "فول‌بادی هوشمند در خانه",
                titleEn = "Smart Home Full-Body",
                category = "STRENGTH",
                difficulty = "BEGINNER",
                durationMinutes = 20,
                scheduledDaysCsv = "1,3,5",
                exerciseIdsCsv = "bodyweight_squat,wall_incline_pushup,glute_bridge,bird_dog,yoga_child_pose",
                isCustom = false
            ),
            WorkoutPlanEntity(
                titleFa = "کاردیو پرانرژی بدون تجهیزات",
                titleEn = "No-Equipment Cardio Boost",
                category = "CARDIO",
                difficulty = "INTERMEDIATE",
                durationMinutes = 18,
                scheduledDaysCsv = "2,4",
                exerciseIdsCsv = "jumping_jacks,mountain_climber,reverse_lunge,step_touch_cardio",
                isCustom = false
            ),
            WorkoutPlanEntity(
                titleFa = "شکم و میان‌تنه متعادل",
                titleEn = "Balanced Core & Abs",
                category = "CORE",
                difficulty = "BEGINNER",
                durationMinutes = 15,
                scheduledDaysCsv = "3,6",
                exerciseIdsCsv = "forearm_plank,bird_dog,dead_bug_crunch,glute_bridge",
                isCustom = false
            ),
            WorkoutPlanEntity(
                titleFa = "یوگا و آرامش ستون فقرات",
                titleEn = "Spinal Yoga & Calm Flow",
                category = "YOGA",
                difficulty = "BEGINNER",
                durationMinutes = 20,
                scheduledDaysCsv = "4,7",
                exerciseIdsCsv = "yoga_cat_cow,yoga_downward_dog,yoga_warrior_two,cobra_gentle_stretch,yoga_child_pose",
                isCustom = false
            ),
            WorkoutPlanEntity(
                titleFa = "حرکات سبک و ریکاوری مفاصل",
                titleEn = "Light Joint-Friendly Recovery",
                category = "LIGHT",
                difficulty = "BEGINNER",
                durationMinutes = 12,
                scheduledDaysCsv = "7",
                exerciseIdsCsv = "step_touch_cardio,yoga_cat_cow,glute_bridge,yoga_child_pose",
                isCustom = false
            )
        )
        defaults.forEach { planDao.insert(it) }
    }

    suspend fun seedChallengesIfEmpty() {
        if (challengeDao.getAllOnce().isNotEmpty()) return
        challengeDao.upsertAll(
            listOf(
                ChallengeEntity(
                    id = "weekly_3_sessions",
                    titleFa = "۳ جلسه تمرین متعادل در هفته",
                    titleEn = "3 Balanced Workouts This Week",
                    descriptionFa = "هر نوع تمرین از قدرتی تا یوگا و حرکات سبک پذیرفته است.",
                    descriptionEn = "Any strength, cardio, yoga, or light recovery session counts.",
                    period = "WEEKLY",
                    targetCount = 3,
                    currentCount = 0,
                    xpReward = 80
                ),
                ChallengeEntity(
                    id = "weekly_hydration_5",
                    titleFa = "۵ روز آبرسانی کامل",
                    titleEn = "5 Days of Healthy Hydration",
                    descriptionFa = "رسیدن به هدف آب روزانه در ۵ روز مختلف.",
                    descriptionEn = "Hit your daily water target on 5 days.",
                    period = "WEEKLY",
                    targetCount = 5,
                    currentCount = 0,
                    xpReward = 60
                ),
                ChallengeEntity(
                    id = "monthly_yoga_6",
                    titleFa = "۶ جلسه یوگا و کشش ماهانه",
                    titleEn = "6 Monthly Yoga & Mobility Sessions",
                    descriptionFa = "حفظ انعطاف‌پذیری و آرامش مفاصل در طول ماه.",
                    descriptionEn = "Maintain mobility and joint calm all month.",
                    period = "MONTHLY",
                    targetCount = 6,
                    currentCount = 0,
                    xpReward = 140
                ),
                ChallengeEntity(
                    id = "monthly_12_sessions",
                    titleFa = "۱۲ روز فعالیت سالم ماهانه",
                    titleEn = "12 Healthy Active Sessions",
                    descriptionFa = "بدون عجله و بدون جریمه در روزهای استراحت.",
                    descriptionEn = "Steady consistency with zero penalty on rest days.",
                    period = "MONTHLY",
                    targetCount = 12,
                    currentCount = 0,
                    xpReward = 200
                )
            )
        )
    }

    suspend fun saveCustomPlan(
        existingId: Long? = null,
        titleFa: String,
        titleEn: String,
        category: String,
        difficulty: String,
        durationMinutes: Int,
        exerciseIds: List<String>,
        scheduledDaysCsv: String = "1,3,5"
    ) {
        val plan = WorkoutPlanEntity(
            id = existingId ?: 0L,
            titleFa = titleFa.ifBlank { titleEn },
            titleEn = titleEn.ifBlank { titleFa },
            category = category,
            difficulty = difficulty,
            durationMinutes = durationMinutes.coerceIn(5, 90),
            scheduledDaysCsv = scheduledDaysCsv,
            exerciseIdsCsv = exerciseIds.joinToString(","),
            isCustom = true
        )
        if (existingId != null && existingId > 0) {
            planDao.update(plan)
        } else {
            planDao.insert(plan)
        }
    }

    suspend fun duplicatePlan(plan: WorkoutPlanEntity) {
        planDao.insert(
            plan.copy(
                id = 0L,
                titleFa = "${plan.titleFa} (کپی)",
                titleEn = "${plan.titleEn} (Copy)",
                isCustom = true,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePlan(planId: Long) {
        planDao.deleteById(planId)
    }

    /**
     * Awards XP strictly for healthy completed workouts/yoga/stretching/challenges.
     * XP and levels are independent progress metrics; no companion growth system is used.
     */
    suspend fun recordCompletedWorkout(
        planId: Long,
        titleFa: String,
        titleEn: String,
        category: String,
        durationSeconds: Int,
        setsSummaryJson: String,
        perceivedFatigue: Int,
        rescheduledFromDay: String = ""
    ): Int {
        val xpEarned = when (category) {
            "YOGA", "STRETCHING", "LIGHT" -> 35
            else -> 45
        }
        val estCalories = ((durationSeconds / 60f).coerceAtLeast(1f) * when (category) {
            "CARDIO" -> 7.5f
            "STRENGTH", "CORE" -> 5.5f
            else -> 3.2f
        }).toInt()

        logDao.insert(
            WorkoutLogEntity(
                planId = planId,
                titleFa = titleFa,
                titleEn = titleEn,
                category = category,
                epochDay = todayEpochDay(),
                durationSeconds = durationSeconds,
                estimatedCalories = estCalories,
                xpAwarded = xpEarned,
                setsSummaryJson = setsSummaryJson,
                perceivedFatigue = perceivedFatigue.coerceIn(1, 5),
                rescheduledFromDay = rescheduledFromDay
            )
        )

        val badges = mutableListOf("first_workout")
        if (category == "YOGA" || category == "STRETCHING") badges.add("zen_explorer")
        awardXpAndCheckProgress(xpEarned, badges)

        // Increment workout challenges
        val challenges = challengeDao.getAllOnce().map { ch ->
            var nextCount = ch.currentCount
            if (ch.id == "weekly_3_sessions" || ch.id == "monthly_12_sessions") {
                nextCount += 1
            } else if (ch.id == "monthly_yoga_6" && (category == "YOGA" || category == "STRETCHING")) {
                nextCount += 1
            }
            val nowDone = !ch.completed && nextCount >= ch.targetCount
            if (nowDone) {
                awardXpAndCheckProgress(ch.xpReward, emptyList())
            }
            ch.copy(
                currentCount = nextCount.coerceAtMost(ch.targetCount),
                completed = ch.completed || nextCount >= ch.targetCount
            )
        }
        challengeDao.upsertAll(challenges)
        return xpEarned
    }

    suspend fun awardXpAndCheckProgress(deltaXp: Int, unlockedBadges: List<String>) {
        if (deltaXp < 0) return // Guard: never subtract XP
        val profile = profileDao.getProfileOnce() ?: return
        val newXp = profile.xp + deltaXp
        val newLevel = FitnessProgressionCatalog.levelForXp(newXp)
        val today = todayEpochDay()
        val nextStreak = when {
            profile.lastActiveEpochDay == today -> profile.currentStreakDays.coerceAtLeast(1)
            profile.lastActiveEpochDay == today - 1 -> profile.currentStreakDays + 1
            else -> 1 // Rest days reset streak count gently without removing XP or punishing
        }

        val currentBadges = profile.unlockedBadgesCsv
            .split(",")
            .filter { it.isNotBlank() }
            .toMutableSet()
        currentBadges.addAll(unlockedBadges)
        if (nextStreak >= 3) currentBadges.add("consistency_3")
        profileDao.upsertProfile(
            profile.copy(
                xp = newXp,
                level = newLevel,
                unlockedBadgesCsv = currentBadges.joinToString(","),
                currentStreakDays = nextStreak,
                lastActiveEpochDay = today
            )
        )
    }

    suspend fun logMeal(
        mealType: String,
        name: String,
        calories: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int,
        photoUri: String? = null,
        isAiEstimate: Boolean = false
    ) {
        mealDao.insert(
            MealLogEntity(
                epochDay = todayEpochDay(),
                mealType = mealType,
                name = name.trim(),
                calories = calories.coerceAtLeast(0),
                proteinG = proteinG.coerceAtLeast(0),
                carbsG = carbsG.coerceAtLeast(0),
                fatG = fatG.coerceAtLeast(0),
                photoUri = photoUri,
                isAiEstimate = isAiEstimate,
                userReviewed = true
            )
        )
    }

    suspend fun updateMeal(meal: MealLogEntity) {
        mealDao.update(meal.copy(userReviewed = true))
    }

    suspend fun deleteMeal(id: Long) {
        mealDao.deleteById(id)
    }

    suspend fun logWater(amountMl: Int) {
        val today = todayEpochDay()
        waterDao.insert(WaterLogEntity(epochDay = today, amountMl = amountMl.coerceIn(50, 2000)))
        val profile = profileDao.getProfileOnce()
        if (profile != null) {
            val allToday = waterDao.observeAll().first().filter { it.epochDay == today }.sumOf { it.amountMl }
            if (allToday >= profile.dailyWaterGoalMl && prefs.claimDailyHydrationReward(today)) {
                awardXpAndCheckProgress(10, listOf("hydration_hero"))
                val challenges = challengeDao.getAllOnce().map { ch ->
                    if (ch.id == "weekly_hydration_5" && !ch.completed) {
                        val next = (ch.currentCount + 1).coerceAtMost(ch.targetCount)
                        ch.copy(currentCount = next, completed = next >= ch.targetCount)
                    } else ch
                }
                challengeDao.upsertAll(challenges)
            }
        }
    }

    suspend fun recordStepsFromSensor(todaySteps: Int) {
        val today = todayEpochDay()
        val existing = activityDao.getForDay(today) ?: DailyActivityEntity(epochDay = today)
        if (todaySteps != existing.steps) {
            activityDao.upsert(existing.copy(steps = todaySteps))
        }
    }

    suspend fun logCardioSession(activityName: String, minutes: Int, calories: Int) {
        val today = todayEpochDay()
        val existing = activityDao.getForDay(today) ?: DailyActivityEntity(epochDay = today)
        val summary = listOf(existing.cardioSummary, "$activityName (${minutes}m)")
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        activityDao.upsert(
            existing.copy(
                cardioMinutes = existing.cardioMinutes + minutes,
                cardioCalories = existing.cardioCalories + calories,
                cardioSummary = summary
            )
        )
        awardXpAndCheckProgress(30, emptyList())
    }

    suspend fun saveInjuryRecord(
        id: Long = 0L,
        bodyZoneId: String,
        bodySide: String,
        severity: Int,
        onsetText: String,
        durationText: String,
        painContext: String,
        notes: String,
        clearedForExercise: Boolean
    ) {
        val entity = InjuryRecordEntity(
            id = id,
            bodyZoneId = bodyZoneId,
            bodySide = bodySide,
            severity = severity.coerceIn(1, 10),
            onsetText = onsetText.trim(),
            durationText = durationText.trim(),
            painContext = painContext,
            encryptedNotes = crypto.encryptLocal(notes.trim()),
            clearedForExercise = clearedForExercise,
            updatedAt = System.currentTimeMillis()
        )
        if (id > 0L) injuryDao.update(entity) else injuryDao.insert(entity)
        awardXpAndCheckProgress(5, listOf("safety_first"))
    }

    suspend fun deleteInjuryRecord(id: Long) {
        injuryDao.deleteById(id)
    }

    /**
     * Filters out exercises affecting any active uncleared pain zone,
     * and suggests safe low-risk alternatives only when no severe (7+) injury blocks movement.
     */
    fun filterSafeExercises(
        exercises: List<ExerciseItem>,
        activeInjuries: List<DecryptedInjury>
    ): Pair<List<ExerciseItem>, List<ExerciseItem>> {
        val blockedZoneIds = activeInjuries.map { it.entity.bodyZoneId }.toSet()
        val hasSevereInjury = activeInjuries.any { it.entity.severity >= 7 }
        if (blockedZoneIds.isEmpty()) return exercises to emptyList()

        val safe = exercises.filter { item ->
            item.affectedZones.none { it.id in blockedZoneIds } &&
                (!hasSevereInjury || item.category == com.fitpilot.fitness.domain.WorkoutCategory.STRETCHING)
        }
        val paused = exercises.filter { item ->
            item.affectedZones.any { it.id in blockedZoneIds }
        }
        return safe to paused
    }

    fun buildProposedWeeklySchedule(minutesPerDay: Int, experience: String): String {
        val intensity = if (experience == "BEGINNER") "ملایم / Light-Moderate" else "متعادل / Balanced"
        return JSONArray().apply {
            put(JSONObject().put("day", 1).put("labelFa", "شنبه").put("labelEn", "Sat").put("focusFa", "فول‌بادی ($minutesPerDay دقیقه • $intensity)").put("focusEn", "Full-Body (${minutesPerDay}m)").put("planCategory", "STRENGTH"))
            put(JSONObject().put("day", 2).put("labelFa", "یکشنبه").put("labelEn", "Sun").put("focusFa", "کاردیو سبک و گام").put("focusEn", "Light Cardio").put("planCategory", "CARDIO"))
            put(JSONObject().put("day", 3).put("labelFa", "دوشنبه").put("labelEn", "Mon").put("focusFa", "روز استراحت فعال و آب‌رسانی").put("focusEn", "Active Rest").put("planCategory", "REST"))
            put(JSONObject().put("day", 4).put("labelFa", "سه‌شنبه").put("labelEn", "Tue").put("focusFa", "شکم و میان‌تنه").put("focusEn", "Core & Abs").put("planCategory", "CORE"))
            put(JSONObject().put("day", 5).put("labelFa", "چهارشنبه").put("labelEn", "Wed").put("focusFa", "یوگا و انعطاف").put("focusEn", "Yoga Flow").put("planCategory", "YOGA"))
            put(JSONObject().put("day", 6).put("labelFa", "پنج‌شنبه").put("labelEn", "Thu").put("focusFa", "تقویت خانگی بدون تجهیزات").put("focusEn", "Home Strength").put("planCategory", "STRENGTH"))
            put(JSONObject().put("day", 7).put("labelFa", "جمعه").put("labelEn", "Fri").put("focusFa", "کشش و ریکاوری کامل").put("focusEn", "Full Recovery").put("planCategory", "LIGHT"))
        }.toString()
    }

    suspend fun exportPlainInspectableJson(): String {
        val profile = profileDao.getProfileOnce()
        val measurements = decodeMeasurements(profile?.encryptedMeasurementsJson.orEmpty())
        val weights = weightDao.observeAll().first()
        val plans = planDao.getAllOnce()
        val logs = logDao.getAllOnce()
        val meals = mealDao.observeAll().first()
        val waters = waterDao.observeAll().first()
        val activities = activityDao.observeAll().first()
        val injuries = injuryDao.getAllOnce()
        val challenges = challengeDao.getAllOnce()

        return JSONObject().apply {
            put("app", "SmartFit")
            put("exportedAt", System.currentTimeMillis())
            if (profile != null) {
                put("profile", JSONObject().apply {
                    put("name", profile.name)
                    put("ageConfirmed18Plus", profile.ageConfirmed18Plus)
                    put("ageYears", profile.ageYears)
                    put("goal", profile.goal)
                    put("experience", profile.experience)
                    put("lifestyle", profile.lifestyle)
                    put("activityLevel", profile.activityLevel)
                    put("availableMinutesPerDay", profile.availableMinutesPerDay)
                    put("language", profile.language)
                    put("dailyCalorieGoal", profile.dailyCalorieGoal)
                    put("dailyWaterGoalMl", profile.dailyWaterGoalMl)
                    put("dailyStepGoal", profile.dailyStepGoal)
                    put("xp", profile.xp)
                    put("level", profile.level)
                    put("selectedOutfitId", profile.legacyCoachOutfitId)
                    put("unlockedAreasCsv", profile.unlockedAreasCsv)
                    put("unlockedEquipmentCsv", profile.unlockedEquipmentCsv)
                    put("unlockedBadgesCsv", profile.unlockedBadgesCsv)
                    put("currentStreakDays", profile.currentStreakDays)
                    put("lastActiveEpochDay", profile.lastActiveEpochDay)
                    put("approvedWeeklyScheduleJson", profile.approvedWeeklyScheduleJson)
                    put("heightCm", measurements.heightCm ?: JSONObject.NULL)
                    put("weightKg", measurements.weightKg ?: JSONObject.NULL)
                    put("waistCm", measurements.waistCm ?: JSONObject.NULL)
                    put("chestCm", measurements.chestCm ?: JSONObject.NULL)
                    put("armCm", measurements.armCm ?: JSONObject.NULL)
                })
            }
            put("workoutPlans", JSONArray().apply {
                plans.forEach { p ->
                    put(JSONObject().apply {
                        put("titleFa", p.titleFa)
                        put("titleEn", p.titleEn)
                        put("category", p.category)
                        put("difficulty", p.difficulty)
                        put("durationMinutes", p.durationMinutes)
                        put("scheduledDaysCsv", p.scheduledDaysCsv)
                        put("exerciseIdsCsv", p.exerciseIdsCsv)
                        put("isCustom", p.isCustom)
                    })
                }
            })
            put("workoutLogs", JSONArray().apply {
                logs.forEach { l ->
                    put(JSONObject().apply {
                        put("titleFa", l.titleFa)
                        put("titleEn", l.titleEn)
                        put("category", l.category)
                        put("completedAt", l.completedAt)
                        put("epochDay", l.epochDay)
                        put("durationSeconds", l.durationSeconds)
                        put("estimatedCalories", l.estimatedCalories)
                        put("xpAwarded", l.xpAwarded)
                        put("setsSummaryJson", l.setsSummaryJson)
                        put("perceivedFatigue", l.perceivedFatigue)
                        put("rescheduledFromDay", l.rescheduledFromDay)
                    })
                }
            })
            put("mealLogs", JSONArray().apply {
                meals.forEach { m ->
                    put(JSONObject().apply {
                        put("epochDay", m.epochDay)
                        put("loggedAt", m.loggedAt)
                        put("mealType", m.mealType)
                        put("name", m.name)
                        put("calories", m.calories)
                        put("proteinG", m.proteinG)
                        put("carbsG", m.carbsG)
                        put("fatG", m.fatG)
                        put("isAiEstimate", m.isAiEstimate)
                    })
                }
            })
            put("waterLogs", JSONArray().apply {
                waters.forEach { w ->
                    put(JSONObject().put("epochDay", w.epochDay).put("amountMl", w.amountMl).put("loggedAt", w.loggedAt))
                }
            })
            put("weightHistory", JSONArray().apply {
                weights.forEach { w ->
                    put(JSONObject().apply {
                        put("epochDay", w.epochDay)
                        put("weightKg", w.weightKg.toDouble())
                        w.waistCm?.let { put("waistCm", it.toDouble()) }
                        w.chestCm?.let { put("chestCm", it.toDouble()) }
                        w.armCm?.let { put("armCm", it.toDouble()) }
                    })
                }
            })
            put("dailyActivities", JSONArray().apply {
                activities.forEach { a ->
                    put(JSONObject().apply {
                        put("epochDay", a.epochDay)
                        put("steps", a.steps)
                        put("cardioMinutes", a.cardioMinutes)
                        put("cardioCalories", a.cardioCalories)
                        put("cardioSummary", a.cardioSummary)
                    })
                }
            })
            put("injuries", JSONArray().apply {
                injuries.forEach { inj ->
                    put(JSONObject().apply {
                        put("bodyZoneId", inj.bodyZoneId)
                        put("bodySide", inj.bodySide)
                        put("severity", inj.severity)
                        put("onsetText", inj.onsetText)
                        put("durationText", inj.durationText)
                        put("painContext", inj.painContext)
                        put("notes", crypto.decryptLocal(inj.encryptedNotes))
                        put("clearedForExercise", inj.clearedForExercise)
                    })
                }
            })
            put("challenges", JSONArray().apply {
                challenges.forEach { ch ->
                    put(JSONObject().apply {
                        put("id", ch.id)
                        put("currentCount", ch.currentCount)
                        put("completed", ch.completed)
                    })
                }
            })
            put("challengesCount", challenges.size)
            val ownerKey = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            put("fitoMemory", memoryRepo.exportOwnerMemoriesJson(ownerKey))
        }.toString(2)
    }

    suspend fun exportEncryptedBackup(password: String): String {
        val plain = exportPlainInspectableJson()
        return crypto.encryptBackupWithPassword(plain, password)
    }

    suspend fun restoreEncryptedBackup(payload: String, password: String) {
        val jsonStr = crypto.decryptBackupWithPassword(payload, password)
        val root = JSONObject(jsonStr)
        val profJson = root.optJSONObject("profile") ?: error("Backup missing profile.")
        val restoredAgeConfirmed = profJson.optBoolean("ageConfirmed18Plus", false)
        require(profJson.optInt("ageYears", 0) >= 18) {
            "Adult 18+ requirement not met."
        }

        val measurements = BodyMeasurements(
            heightCm = profJson.optDouble("heightCm").takeIf { !it.isNaN() }?.toFloat(),
            weightKg = profJson.optDouble("weightKg").takeIf { !it.isNaN() }?.toFloat(),
            waistCm = profJson.optDouble("waistCm").takeIf { !it.isNaN() }?.toFloat(),
            chestCm = profJson.optDouble("chestCm").takeIf { !it.isNaN() }?.toFloat(),
            armCm = profJson.optDouble("armCm").takeIf { !it.isNaN() }?.toFloat()
        )
        val xpVal = profJson.optInt("xp", 0).coerceAtLeast(0)
        val computedAreas = FitnessProgressionCatalog.gymAreas
            .filter { xpVal >= it.requiredXp }
            .joinToString(",") { it.id }
        val computedEquip = FitnessProgressionCatalog.gymEquipment
            .filter { xpVal >= it.requiredXp }
            .joinToString(",") { it.id }

        db.withTransaction {
            deleteAllUserData()

            profileDao.upsertProfile(
                UserProfileEntity(
                    id = 1,
                    name = profJson.optString("name", "User"),
                    ageConfirmed18Plus = restoredAgeConfirmed,
                    ageYears = profJson.optInt("ageYears", 25),
                    goal = profJson.optString("goal", "GENERAL_WELLNESS"),
                    experience = profJson.optString("experience", "BEGINNER"),
                    lifestyle = profJson.optString("lifestyle", "MODERATE"),
                    activityLevel = profJson.optString("activityLevel", "LIGHT"),
                    availableMinutesPerDay = profJson.optInt("availableMinutesPerDay", 25),
                    language = profJson.optString("language", "fa"),
                    encryptedMeasurementsJson = encodeMeasurements(measurements),
                    dailyCalorieGoal = profJson.optInt("dailyCalorieGoal", 2000),
                    dailyWaterGoalMl = profJson.optInt("dailyWaterGoalMl", 2200),
                    dailyStepGoal = profJson.optInt("dailyStepGoal", 7000),
                    xp = xpVal,
                    level = profJson.optInt("level", FitnessProgressionCatalog.levelForXp(xpVal)),
                    legacyCoachOutfitId = profJson.optString("selectedOutfitId", "starter_blue"),
                    unlockedAreasCsv = profJson.optString("unlockedAreasCsv", "").ifBlank { computedAreas },
                    unlockedEquipmentCsv = profJson.optString("unlockedEquipmentCsv", "").ifBlank { computedEquip },
                    unlockedBadgesCsv = profJson.optString("unlockedBadgesCsv", ""),
                    currentStreakDays = profJson.optInt("currentStreakDays", 0),
                    lastActiveEpochDay = profJson.optLong("lastActiveEpochDay", 0L),
                    approvedWeeklyScheduleJson = profJson.optString("approvedWeeklyScheduleJson", "")
                )
            )

            root.optJSONArray("workoutPlans")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val p = arr.getJSONObject(i)
                    planDao.insert(
                        WorkoutPlanEntity(
                            titleFa = p.optString("titleFa"),
                            titleEn = p.optString("titleEn"),
                            category = p.optString("category", "STRENGTH"),
                            difficulty = p.optString("difficulty", "BEGINNER"),
                            durationMinutes = p.optInt("durationMinutes", 20),
                            scheduledDaysCsv = p.optString("scheduledDaysCsv", "1,3,5"),
                            exerciseIdsCsv = p.optString("exerciseIdsCsv", "bodyweight_squat"),
                            isCustom = p.optBoolean("isCustom", false)
                        )
                    )
                }
            }
            seedDefaultPlansIfEmpty()
            seedChallengesIfEmpty()

            root.optJSONArray("challenges")?.let { arr ->
                val progressMap = buildMap<String, Pair<Int, Boolean>> {
                    for (i in 0 until arr.length()) {
                        val c = arr.getJSONObject(i)
                        put(c.optString("id"), c.optInt("currentCount", 0) to c.optBoolean("completed", false))
                    }
                }
                val updatedChallenges = challengeDao.getAllOnce().map { ch ->
                    val restored = progressMap[ch.id]
                    if (restored != null) {
                        ch.copy(
                            currentCount = restored.first.coerceIn(0, ch.targetCount),
                            completed = restored.second
                        )
                    } else ch
                }
                challengeDao.upsertAll(updatedChallenges)
            }

            root.optJSONArray("workoutLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val l = arr.getJSONObject(i)
                    logDao.insert(
                        WorkoutLogEntity(
                            planId = 0L,
                            titleFa = l.optString("titleFa"),
                            titleEn = l.optString("titleEn"),
                            category = l.optString("category", "STRENGTH"),
                            completedAt = l.optLong("completedAt", System.currentTimeMillis()),
                            epochDay = l.optLong("epochDay", todayEpochDay()),
                            durationSeconds = l.optInt("durationSeconds", 600),
                            estimatedCalories = l.optInt("estimatedCalories", 80),
                            xpAwarded = l.optInt("xpAwarded", 40),
                            setsSummaryJson = l.optString("setsSummaryJson", "[]"),
                            perceivedFatigue = l.optInt("perceivedFatigue", 2),
                            rescheduledFromDay = l.optString("rescheduledFromDay", "")
                        )
                    )
                }
            }
            root.optJSONArray("mealLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    mealDao.insert(
                        MealLogEntity(
                            epochDay = m.optLong("epochDay", todayEpochDay()),
                            loggedAt = m.optLong("loggedAt", System.currentTimeMillis()),
                            mealType = m.optString("mealType", "LUNCH"),
                            name = m.optString("name", "Meal"),
                            calories = m.optInt("calories", 0),
                            proteinG = m.optInt("proteinG", 0),
                            carbsG = m.optInt("carbsG", 0),
                            fatG = m.optInt("fatG", 0),
                            isAiEstimate = m.optBoolean("isAiEstimate", false)
                        )
                    )
                }
            }
            root.optJSONArray("waterLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val w = arr.getJSONObject(i)
                    waterDao.insert(
                        WaterLogEntity(
                            epochDay = w.optLong("epochDay", todayEpochDay()),
                            amountMl = w.optInt("amountMl", 250),
                            loggedAt = w.optLong("loggedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            root.optJSONArray("weightHistory")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val w = arr.getJSONObject(i)
                    weightDao.insert(
                        WeightMeasurementEntity(
                            epochDay = w.optLong("epochDay", todayEpochDay()),
                            weightKg = w.optDouble("weightKg", 70.0).toFloat(),
                            waistCm = w.optDouble("waistCm").takeIf { !it.isNaN() }?.toFloat(),
                            chestCm = w.optDouble("chestCm").takeIf { !it.isNaN() }?.toFloat(),
                            armCm = w.optDouble("armCm").takeIf { !it.isNaN() }?.toFloat()
                        )
                    )
                }
            }
            root.optJSONArray("dailyActivities")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val a = arr.getJSONObject(i)
                    activityDao.upsert(
                        DailyActivityEntity(
                            epochDay = a.optLong("epochDay", todayEpochDay()),
                            steps = a.optInt("steps", 0),
                            cardioMinutes = a.optInt("cardioMinutes", 0),
                            cardioCalories = a.optInt("cardioCalories", 0),
                            cardioSummary = a.optString("cardioSummary", "")
                        )
                    )
                }
            }
            root.optJSONArray("injuries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val inj = arr.getJSONObject(i)
                    injuryDao.insert(
                        InjuryRecordEntity(
                            bodyZoneId = inj.optString("bodyZoneId", "knees"),
                            bodySide = inj.optString("bodySide", "FRONT"),
                            severity = inj.optInt("severity", 3),
                            onsetText = inj.optString("onsetText", ""),
                            durationText = inj.optString("durationText", ""),
                            painContext = inj.optString("painContext", "MOVEMENT"),
                            encryptedNotes = crypto.encryptLocal(inj.optString("notes", "")),
                            clearedForExercise = inj.optBoolean("clearedForExercise", false)
                        )
                    )
                }
            }
            val ownerKey = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.restoreOwnerMemoriesJson(ownerKey, root.optJSONObject("fitoMemory"))
        }
    }

    suspend fun deleteAllUserData() {
        val ownerKey = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
        profileDao.clearAll()
        weightDao.clearAll()
        planDao.clearAll()
        logDao.clearAll()
        mealDao.clearAll()
        waterDao.clearAll()
        activityDao.clearAll()
        injuryDao.clearAll()
        challengeDao.clearAll()
        memoryRepo.clearAllMemoriesForOwner(ownerKey)
        personalizedWorkoutRepo.clearForOwner(ownerKey)
        prefs.clearAll()
    }

    private fun encodeMeasurements(m: BodyMeasurements): String {
        val json = JSONObject().apply {
            m.heightCm?.let { put("heightCm", it.toDouble()) }
            m.weightKg?.let { put("weightKg", it.toDouble()) }
            m.waistCm?.let { put("waistCm", it.toDouble()) }
            m.chestCm?.let { put("chestCm", it.toDouble()) }
            m.armCm?.let { put("armCm", it.toDouble()) }
        }
        return crypto.encryptLocal(json.toString())
    }

    private fun decodeMeasurements(encrypted: String): BodyMeasurements {
        if (encrypted.isBlank()) return BodyMeasurements()
        return try {
            val raw = crypto.decryptLocal(encrypted)
            val json = JSONObject(raw)
            BodyMeasurements(
                heightCm = if (json.has("heightCm")) json.getDouble("heightCm").toFloat() else null,
                weightKg = if (json.has("weightKg")) json.getDouble("weightKg").toFloat() else null,
                waistCm = if (json.has("waistCm")) json.getDouble("waistCm").toFloat() else null,
                chestCm = if (json.has("chestCm")) json.getDouble("chestCm").toFloat() else null,
                armCm = if (json.has("armCm")) json.getDouble("armCm").toFloat() else null
            )
        } catch (_: Exception) {
            BodyMeasurements()
        }
    }

    private data class Tuple5<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
    private data class Tuple7<A, B, C, D, E, F, G>(
        val first: A, val second: B, val third: C, val fourth: D, val fifth: E, val sixth: F, val seventh: G
    )
}
