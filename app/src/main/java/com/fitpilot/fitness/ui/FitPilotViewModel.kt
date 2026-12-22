package com.fitpilot.fitness.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fitpilot.fitness.ai.AiShareSelections
import com.fitpilot.fitness.ai.ChatTurn
import com.fitpilot.fitness.ai.FoodEstimateResult
import com.fitpilot.fitness.ai.GeminiCoachService
import com.fitpilot.fitness.data.local.*
import com.fitpilot.fitness.data.repository.BodyMeasurements
import com.fitpilot.fitness.data.repository.DecryptedConversation
import com.fitpilot.fitness.data.repository.DecryptedFitoMemory
import com.fitpilot.fitness.data.repository.DecryptedWorkoutMemory
import com.fitpilot.fitness.data.repository.FitPilotRepository
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.data.repository.MemoryDiagnosticLog
import com.fitpilot.fitness.data.repository.MemoryDiagnostics
import com.fitpilot.fitness.data.repository.MemoryRetrievalResult
import com.fitpilot.fitness.domain.DiscomfortReportItem
import com.fitpilot.fitness.domain.GeneratedWorkoutSource
import com.fitpilot.fitness.domain.GeneratedWorkoutStatus
import com.fitpilot.fitness.domain.LocalPersonalizedWorkoutGenerator
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.domain.PrescribedExercise
import com.fitpilot.fitness.domain.WorkoutGenerationContext
import com.fitpilot.fitness.i18n.AppLang
import com.fitpilot.fitness.notifications.ReminderScheduler
import com.fitpilot.fitness.notifications.ReminderType
import com.fitpilot.fitness.security.CryptoManager
import com.fitpilot.fitness.sensors.StepCounterManager
import com.fitpilot.fitness.sensors.StepSensorReading
import com.fitpilot.fitness.sensors.StepSensorStatus
import com.fitpilot.fitness.voice.VoiceCoachManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

private const val TAG = "FitPilotViewModel"

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface FoodEstimateUiState {
    data object Idle : FoodEstimateUiState
    data object Loading : FoodEstimateUiState
    data class Ready(val estimate: FoodEstimateResult, val photoUri: String?) : FoodEstimateUiState
    data class Error(val message: String) : FoodEstimateUiState
}

sealed interface WorkoutGenerationState {
    data object Idle : WorkoutGenerationState
    data object Generating : WorkoutGenerationState
    data class Error(val message: String) : WorkoutGenerationState
}

data class PendingAiConsent(
    val prompt: String,
    val photoBitmap: Bitmap? = null,
    val photoUri: String? = null,
    val isFoodPhoto: Boolean = false,
    val memoryContextPreview: String = "",
    val defaultShareMemory: Boolean = false,
    val memoryError: String? = null
)

class FitPilotViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FitPilotDatabase.getInstance(application)
    val prefs = PreferencesRepository(application)
    private val crypto = CryptoManager(application)
    val repo = FitPilotRepository(db, prefs, crypto)
    val gemini = GeminiCoachService(application)
    val stepManager = StepCounterManager(application)
    val voiceCoach = VoiceCoachManager(application)

    val snapshot: StateFlow<FitPilotSnapshot> = repo.snapshotFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FitPilotSnapshot())

    val scheduleApproved: StateFlow<Boolean> = repo.scheduleApprovedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _selectedLangOverride = MutableStateFlow<AppLang?>(null)
    val activeLang: StateFlow<AppLang> = combine(snapshot, _selectedLangOverride) { snap, override ->
        override ?: AppLang.fromCode(snap.profile?.language)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLang.FA)

    private val _stepReading = MutableStateFlow(
        StepSensorReading(
            status = when {
                !stepManager.hasActivityPermission() -> StepSensorStatus.PERMISSION_REQUIRED
                !stepManager.isStepSensorAvailable() -> StepSensorStatus.SENSOR_UNAVAILABLE
                else -> StepSensorStatus.ACTIVE
            }
        )
    )
    val stepReading: StateFlow<StepSensorReading> = _stepReading.asStateFlow()

    private var stepJob: Job? = null

    private val _chatHistory = MutableStateFlow<List<ChatTurn>>(emptyList())
    val chatHistory: StateFlow<List<ChatTurn>> = _chatHistory.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _foodEstimateState = MutableStateFlow<FoodEstimateUiState>(FoodEstimateUiState.Idle)
    val foodEstimateState: StateFlow<FoodEstimateUiState> = _foodEstimateState.asStateFlow()

    private val _pendingConsent = MutableStateFlow<PendingAiConsent?>(null)
    val pendingConsent: StateFlow<PendingAiConsent?> = _pendingConsent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val memoryRepo = repo.memoryRepo

    val memorySettings: StateFlow<MemorySettings> = prefs.memorySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MemorySettings())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val fitoMemories: StateFlow<List<DecryptedFitoMemory>> = memorySettings
        .map { it.activeMemoryOwnerKey }
        .distinctUntilChanged()
        .flatMapLatest { owner -> memoryRepo.observeActiveMemories(owner) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allFitoMemories: StateFlow<List<DecryptedFitoMemory>> = memorySettings
        .map { it.activeMemoryOwnerKey }
        .distinctUntilChanged()
        .flatMapLatest { owner -> memoryRepo.observeAllMemories(owner) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val fitoConversations: StateFlow<List<DecryptedConversation>> = memorySettings
        .map { it.activeMemoryOwnerKey }
        .distinctUntilChanged()
        .flatMapLatest { owner -> memoryRepo.observeConversations(owner) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val fitoWorkoutMemories: StateFlow<List<DecryptedWorkoutMemory>> = memorySettings
        .map { it.activeMemoryOwnerKey }
        .distinctUntilChanged()
        .flatMapLatest { owner -> memoryRepo.observeWorkoutMemories(owner) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val personalizedWorkoutRepo = repo.personalizedWorkoutRepo

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeGeneratedWorkout: StateFlow<PersonalizedWorkoutCardData?> = memorySettings
        .map { it.activeMemoryOwnerKey }
        .distinctUntilChanged()
        .flatMapLatest { owner -> personalizedWorkoutRepo.observeActiveWorkout(owner) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val generatedWorkoutHistory: StateFlow<List<PersonalizedWorkoutCardData>> = memorySettings
        .map { it.activeMemoryOwnerKey }
        .distinctUntilChanged()
        .flatMapLatest { owner -> personalizedWorkoutRepo.observeWorkoutHistory(owner) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _workoutGenerationState = MutableStateFlow<WorkoutGenerationState>(WorkoutGenerationState.Idle)
    val workoutGenerationState: StateFlow<WorkoutGenerationState> = _workoutGenerationState.asStateFlow()

    private var activeConversationId: Long = 0L

    private val _lastMemorySavedNote = MutableStateFlow<String?>(null)
    val lastMemorySavedNote: StateFlow<String?> = _lastMemorySavedNote.asStateFlow()

    init {
        startStepTrackingIfPermitted()
        viewModelScope.launch {
            prefs.voiceSettings.collect { vs ->
                voiceCoach.audioEnabled = vs.audioEnabled
                voiceCoach.speechRate = vs.speechRate
                voiceCoach.preferMale = vs.voiceGender == "MALE"
            }
        }
        viewModelScope.launch {
            // Hydrate latest conversation from Room so chat survives app restarts
            try {
                val settings = prefs.getMemorySettingsOnce()
                val owner = settings.activeMemoryOwnerKey
                val convId = if (settings.activeConversationId > 0L) {
                    settings.activeConversationId
                } else {
                    memoryRepo.observeConversations(owner).first().firstOrNull()?.id ?: 0L
                }
                if (convId > 0L) {
                    activeConversationId = convId
                    val restoredMsgs = memoryRepo.getConversationMessages(convId, owner)
                    if (restoredMsgs.isNotEmpty()) {
                        _chatHistory.value = restoredMsgs.map { ChatTurn(isUser = it.isUser, text = it.text) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                MemoryDiagnosticLog.emit(
                    MemoryDiagnostics(
                        operation = "HYDRATE_CHAT",
                        ownerHash = "startup",
                        status = "ERROR",
                        errorCode = "CHAT_HYDRATION_FAILED"
                    )
                )
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setOnboardingLanguage(lang: AppLang) {
        _selectedLangOverride.value = lang
    }

    fun switchLanguage(lang: AppLang) {
        _selectedLangOverride.value = lang
        viewModelScope.launch {
            repo.updateLanguage(lang.code)
        }
    }

    fun completeOnboarding(
        name: String,
        ageYears: Int,
        goal: String,
        experience: String,
        lifestyle: String,
        activityLevel: String,
        availableMinutes: Int,
        measurements: BodyMeasurements,
        onboardingProfile: SmartFitOnboardingProfile = SmartFitOnboardingProfile(),
        initialPainZoneIds: List<String> = emptyList(),
        initialPainSeverity: Int = 4,
        initialPainNotes: String = ""
    ) {
        viewModelScope.launch {
            try {
                repo.completeAdultOnboarding(
                    name = name,
                    ageYears = ageYears,
                    goal = goal,
                    experience = experience,
                    lifestyle = lifestyle,
                    activityLevel = activityLevel,
                    availableMinutesPerDay = availableMinutes,
                    language = activeLang.value.code,
                    measurements = measurements,
                    onboardingProfile = onboardingProfile
                )
            } catch (e: IllegalArgumentException) {
                val isFa = activeLang.value == AppLang.FA
                _statusMessage.value = e.message?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "امکان ایجاد پروفایل با سن واردشده وجود ندارد." else "Unable to create profile with the entered age."
                return@launch
            }
            initialPainZoneIds.distinct().forEach { zoneId ->
                repo.saveInjuryRecord(
                    bodyZoneId = zoneId,
                    bodySide = if (zoneId.startsWith("back") || zoneId == "lower_back" || zoneId == "glutes" || zoneId == "hamstrings" || zoneId == "calves") "BACK" else "FRONT",
                    severity = initialPainSeverity.coerceIn(1, 10),
                    onsetText = if (activeLang.value == AppLang.FA) "ثبت‌شده در شروع" else "Logged during onboarding",
                    durationText = "",
                    painContext = "MOVEMENT",
                    notes = initialPainNotes,
                    clearedForExercise = false
                )
            }
            val snapAfter = repo.snapshotFlow.first()
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            snapAfter.profile?.let { prof ->
                memoryRepo.syncProfileSnapshotToMemory(
                    ownerKey = owner,
                    profile = prof,
                    measurements = snapAfter.measurements,
                    onboardingProfile = snapAfter.onboardingProfile,
                    activeInjuries = snapAfter.activeInjuries,
                    source = MemorySource.ONBOARDING
                )
            }
            _selectedLangOverride.value = null
        }
    }

    fun updateOnboardingProfile(profile: SmartFitOnboardingProfile) {
        viewModelScope.launch {
            repo.updateOnboardingProfile(profile)
            syncCurrentProfileToMemory()
        }
    }

    private suspend fun syncCurrentProfileToMemory() {
        val snap = repo.snapshotFlow.first()
        val prof = snap.profile ?: return
        val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
        memoryRepo.syncProfileSnapshotToMemory(
            ownerKey = owner,
            profile = prof,
            measurements = snap.measurements,
            onboardingProfile = snap.onboardingProfile,
            activeInjuries = snap.activeInjuries,
            source = MemorySource.PROFILE
        )
    }

    fun startStepTrackingIfPermitted() {
        stepJob?.cancel()
        stepJob = viewModelScope.launch {
            stepManager.observeSteps().collect { reading ->
                _stepReading.value = reading
                if (reading.status == StepSensorStatus.ACTIVE && reading.totalStepsSinceBoot > 0) {
                    val todaySteps = prefs.getAndUpdateDailySensorSteps(
                        reading.totalStepsSinceBoot,
                        repo.todayEpochDay()
                    )
                    repo.recordStepsFromSensor(todaySteps)
                }
            }
        }
    }

    // --- Workouts & Plans ---
    fun saveCustomPlan(
        existingId: Long? = null,
        titleFa: String,
        titleEn: String,
        category: String,
        difficulty: String,
        durationMinutes: Int,
        exerciseIds: List<String>
    ) {
        viewModelScope.launch {
            repo.saveCustomPlan(existingId, titleFa, titleEn, category, difficulty, durationMinutes, exerciseIds)
        }
    }

    fun duplicatePlan(plan: WorkoutPlanEntity) {
        viewModelScope.launch { repo.duplicatePlan(plan) }
    }

    fun deletePlan(planId: Long) {
        viewModelScope.launch { repo.deletePlan(planId) }
    }

    fun saveApprovedWeeklySchedule(json: String) {
        viewModelScope.launch {
            repo.saveApprovedWeeklySchedule(json)
            val isFa = activeLang.value == AppLang.FA
            _statusMessage.value = if (isFa) "برنامه هفتگی ذخیره شد." else "Weekly schedule updated."
        }
    }

    fun completeWorkout(
        planId: Long,
        titleFa: String,
        titleEn: String,
        category: String,
        durationSeconds: Int,
        setsSummaryJson: String,
        fatigue: Int,
        rescheduledFromDay: String = ""
    ) {
        viewModelScope.launch {
            val xp = repo.recordCompletedWorkout(
                planId, titleFa, titleEn, category, durationSeconds, setsSummaryJson, fatigue, rescheduledFromDay
            )
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.recordCompletedWorkoutSummary(
                ownerKey = owner,
                titleEn = titleEn,
                category = category,
                durationSeconds = durationSeconds,
                perceivedFatigue = fatigue,
                setsSummaryJson = setsSummaryJson
            )
            val isFa = activeLang.value == AppLang.FA
            _statusMessage.value = if (isFa) "+$xp XP دریافت شد! آفرین، به پیشرفتت ادامه بده." else "+$xp XP earned! Keep up the progress."
        }
    }

    // --- Fito Personalized Workout Card System ---

    fun generateFitoPersonalizedWorkout(
        requestId: String = "fito_${System.currentTimeMillis()}",
        isGymMode: Boolean = false
    ) {
        if (_workoutGenerationState.value is WorkoutGenerationState.Generating) return
        val isFa = activeLang.value == AppLang.FA
        viewModelScope.launch {
            _workoutGenerationState.value = WorkoutGenerationState.Generating
            try {
                val memSettings = prefs.getMemorySettingsOnce()
                val owner = memSettings.activeMemoryOwnerKey

                // Idempotency guard: if this requestId was already generated, return cleanly without duplicating
                val existing = personalizedWorkoutRepo.getByRequestId(owner, requestId)
                if (existing != null) {
                    _workoutGenerationState.value = WorkoutGenerationState.Idle
                    return@launch
                }

                val snap = repo.snapshotFlow.first()
                val activeMems = runCatching { memoryRepo.getActiveMemoriesOnce(owner) }.getOrDefault(emptyList())
                val workoutMems = runCatching { memoryRepo.observeWorkoutMemories(owner).first() }.getOrDefault(emptyList())
                val genContext = WorkoutGenerationContext(
                    ownerKey = owner,
                    profile = snap.profile,
                    onboardingProfile = snap.onboardingProfile,
                    activeInjuries = snap.activeInjuries,
                    memories = activeMems,
                    workoutMemories = workoutMems,
                    recentLogs = snap.workoutLogs,
                    isFa = isFa,
                    isGymMode = isGymMode,
                    epochDay = repo.todayEpochDay()
                )

                val memContextText = if (memSettings.persistentMemoryEnabled && memSettings.allowAiMemorySharing) {
                    when (
                        val res = memoryRepo.retrieveRelevantMemoryResult(
                            ownerKey = owner,
                            userPrompt = "Generate today's safe personalized workout plan for goal ${genContext.goal}",
                            currentConversationId = activeConversationId,
                            includeWorkoutMemory = true,
                            includeHealthMemory = memSettings.allowHealthMemoryStorage
                        )
                    ) {
                        is MemoryRetrievalResult.Success -> res.bundle.contextText
                        else -> ""
                    }
                } else ""

                val generated = if (gemini.isOnline()) {
                    try {
                        gemini.generatePersonalizedWorkoutPlan(
                            requestId = requestId,
                            workoutContext = genContext,
                            memoryContextText = memContextText
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Gemini workout generation failed, using local safety planner: ${gemini.describeException(e)}")
                        LocalPersonalizedWorkoutGenerator.generate(requestId = requestId, context = genContext)
                    }
                } else {
                    LocalPersonalizedWorkoutGenerator.generate(requestId = requestId, context = genContext)
                }

                val saved = personalizedWorkoutRepo.saveGeneratedWorkoutIdempotent(generated)
                _workoutGenerationState.value = WorkoutGenerationState.Idle
                _statusMessage.value = when (saved.source) {
                    GeneratedWorkoutSource.GEMINI_AI ->
                        if (isFa) "برنامه شخصی‌سازی‌شده فیتو آماده شد." else "Your personalized Fito workout is ready."
                    GeneratedWorkoutSource.LOCAL_SAFETY_PLANNER ->
                        if (isFa) "آفلاین: برنامه ایمن بر اساس پروفایل و محدودیت‌های شما ساخته شد." else "Offline: safe workout built from your profile and limits."
                }
            } catch (e: CancellationException) {
                _workoutGenerationState.value = WorkoutGenerationState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Personalized workout generation failed", e)
                val msg = if (isFa) "خطا در ساخت برنامه شخصی‌سازی‌شده." else "Could not generate personalized workout."
                _workoutGenerationState.value = WorkoutGenerationState.Error(msg)
                _statusMessage.value = msg
            }
        }
    }

    fun recordGeneratedWorkoutProgress(workoutId: Long, exercises: List<PrescribedExercise>) {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            personalizedWorkoutRepo.updateWorkoutProgress(
                ownerKey = owner,
                workoutId = workoutId,
                exercises = exercises,
                status = GeneratedWorkoutStatus.IN_PROGRESS
            )
        }
    }

    fun completeGeneratedWorkout(
        workout: PersonalizedWorkoutCardData,
        durationSeconds: Int,
        setsSummaryJson: String,
        fatigue: Int,
        exercisesProgress: List<PrescribedExercise>,
        discomfortItems: List<DiscomfortReportItem>
    ) {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            val xp = repo.recordCompletedWorkout(
                planId = workout.planId ?: workout.id,
                titleFa = workout.titleFa,
                titleEn = workout.titleEn,
                category = workout.category,
                durationSeconds = durationSeconds,
                setsSummaryJson = setsSummaryJson,
                perceivedFatigue = fatigue,
                rescheduledFromDay = ""
            )
            personalizedWorkoutRepo.markWorkoutCompleted(
                ownerKey = owner,
                workoutId = workout.id,
                exercises = exercisesProgress,
                discomfortNotes = discomfortItems
            )
            memoryRepo.recordCompletedWorkoutSummary(
                ownerKey = owner,
                titleEn = workout.titleEn,
                category = workout.category,
                durationSeconds = durationSeconds,
                perceivedFatigue = fatigue,
                setsSummaryJson = setsSummaryJson
            )
            discomfortItems.forEach { d ->
                memoryRepo.recordWorkoutMemoryEvent(
                    ownerKey = owner,
                    exerciseId = d.exerciseId,
                    exerciseName = d.exerciseName,
                    eventType = WorkoutMemoryEventType.DISCOMFORT,
                    details = d.note.ifBlank { "User reported discomfort during ${d.exerciseName}" },
                    isHealthSensitive = true
                )
            }
            val isFa = activeLang.value == AppLang.FA
            _statusMessage.value = if (discomfortItems.isNotEmpty()) {
                if (isFa) "+$xp XP دریافت شد! فیتو ناراحتی گزارش‌شده را برای ایمنی تمرین‌های بعدی ثبت کرد."
                else "+$xp XP earned! Fito saved your discomfort note for future workout safety."
            } else {
                if (isFa) "+$xp XP دریافت شد! تمرین شخصی‌سازی‌شده کامل شد."
                else "+$xp XP earned! Personalized workout complete."
            }
        }
    }

    fun logCardioSession(name: String, minutes: Int, calories: Int) {
        viewModelScope.launch {
            repo.logCardioSession(name, minutes, calories)
            val isFa = activeLang.value == AppLang.FA
            _statusMessage.value = if (isFa) "جلسه کاردیو ذخیره شد (+۳۰ XP)." else "Cardio session logged (+30 XP)."
        }
    }

    // --- Nutrition & Hydration ---
    fun logWater(amountMl: Int) {
        viewModelScope.launch { repo.logWater(amountMl) }
    }

    fun logMeal(
        mealType: String,
        name: String,
        calories: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int,
        photoUri: String? = null,
        isAiEstimate: Boolean = false
    ) {
        viewModelScope.launch {
            repo.logMeal(mealType, name, calories, proteinG, carbsG, fatG, photoUri, isAiEstimate)
            _foodEstimateState.value = FoodEstimateUiState.Idle
        }
    }

    fun updateMeal(meal: MealLogEntity) {
        viewModelScope.launch { repo.updateMeal(meal) }
    }

    fun deleteMeal(id: Long) {
        viewModelScope.launch { repo.deleteMeal(id) }
    }

    // --- Injury & Pain Safety ---
    fun saveInjury(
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
        viewModelScope.launch {
            repo.saveInjuryRecord(id, bodyZoneId, bodySide, severity, onsetText, durationText, painContext, notes, clearedForExercise)
            syncCurrentProfileToMemory()
        }
    }

    fun deleteInjury(id: Long) {
        viewModelScope.launch {
            repo.deleteInjuryRecord(id)
            syncCurrentProfileToMemory()
        }
    }

    // --- Fito Persistent Memory Management ---
    fun updateMemorySettings(settings: MemorySettings) {
        viewModelScope.launch {
            prefs.updateMemorySettings(settings)
            if (settings.persistentMemoryEnabled) {
                syncCurrentProfileToMemory()
            }
        }
    }

    fun addOrUpdateManualMemory(category: String, memoryKey: String, title: String, value: String, isHealthSensitive: Boolean = false) {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.upsertMemory(
                ownerKey = owner,
                category = category,
                memoryKey = memoryKey,
                title = title,
                value = value,
                source = MemorySource.USER_EDIT,
                isHealthSensitive = isHealthSensitive,
                trackHistory = isHealthSensitive || category == MemoryCategory.GOAL || category == MemoryCategory.INTENSITY,
                bypassEnabledCheckForUserEdit = true
            )
        }
    }

    fun editMemory(id: Long, newTitle: String, newValue: String) {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.updateMemoryById(id, owner, newTitle, newValue)
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.deleteMemory(id, owner)
        }
    }

    fun clearConversationMemory() {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.clearConversationMemory(owner)
            activeConversationId = 0L
            _chatHistory.value = emptyList()
            _aiState.value = AiUiState.Idle
            val isFa = activeLang.value == AppLang.FA
            _statusMessage.value = if (isFa) "حافظه گفت‌وگوها پاک شد." else "Conversation memory cleared."
        }
    }

    fun clearAllFitoMemories() {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.clearAllMemoriesForOwner(owner)
            activeConversationId = 0L
            _chatHistory.value = emptyList()
            _aiState.value = AiUiState.Idle
        }
    }

    fun startNewFitoConversation() {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            val isFa = activeLang.value == AppLang.FA
            if (activeConversationId > 0L) {
                memoryRepo.refreshConversationSummaryLocally(owner, activeConversationId)
            }
            activeConversationId = memoryRepo.startNewConversation(
                ownerKey = owner,
                title = if (isFa) "گفت‌وگوی جدید با فیتو" else "New Fito Session"
            )
            _chatHistory.value = emptyList()
            _aiState.value = AiUiState.Idle
            _lastMemorySavedNote.value = null
            _statusMessage.value = if (isFa) "گفت‌وگوی جدید شروع شد؛ فیتو حافظه قبلی شما را به یاد دارد." else "New conversation started; Fito keeps your saved memory."
        }
    }

    fun recordExerciseFeedback(exerciseId: String, exerciseName: String, eventType: String, details: String) {
        viewModelScope.launch {
            val owner = prefs.getMemorySettingsOnce().activeMemoryOwnerKey
            memoryRepo.recordWorkoutMemoryEvent(
                ownerKey = owner,
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                eventType = eventType,
                details = details
            )
        }
    }

    // --- Profile, Notifications, Voice, Encrypted Backups ---
    fun updateProfile(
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
        viewModelScope.launch {
            repo.updateProfileAndMeasurements(
                name, goal, experience, lifestyle, availableMinutes,
                calorieGoal, waterGoalMl, stepGoal, measurements
            )
            syncCurrentProfileToMemory()
        }
    }

    fun updateNotificationSettings(settings: NotificationSettings) {
        viewModelScope.launch {
            prefs.updateNotificationSettings(settings)
            ReminderScheduler.scheduleDailyWorkoutReminder(getApplication(), settings)
        }
    }

    fun sendTestReminderIfAllowed() {
        viewModelScope.launch {
            val isFa = activeLang.value == AppLang.FA
            val sent = ReminderScheduler.postReminderIfAllowed(
                context = getApplication(),
                prefs = prefs,
                type = ReminderType.MOTIVATION,
                title = if (isFa) "اسمارت‌فیت • فیتو" else "SmartFit • Fito",
                body = if (isFa) "وقت یک حرکت کوتاه و نوشیدن یک لیوان آب است!" else "Time for a quick stretch and a glass of water!",
                bypassCooldown = true
            )
            _statusMessage.value = if (sent) {
                if (isFa) "یادآور با موفقیت ارسال شد." else "Reminder sent."
            } else {
                if (isFa) "یادآور مسدود شد (مکث سراسری، ساعت سکوت یا مجوز نوتیفیکیشن)." else "Reminder skipped (paused, quiet hours, or permission)."
            }
        }
    }

    fun updateVoiceSettings(settings: VoiceSettings) {
        viewModelScope.launch { prefs.updateVoiceSettings(settings) }
    }

    suspend fun exportPlainJson(): String = repo.exportPlainInspectableJson()

    suspend fun exportEncryptedBackup(password: String): String = repo.exportEncryptedBackup(password)

    suspend fun restoreEncryptedBackup(payload: String, password: String) {
        repo.restoreEncryptedBackup(payload, password)
    }

    fun deleteAllData() {
        viewModelScope.launch {
            repo.deleteAllUserData()
            activeConversationId = 0L
            _chatHistory.value = emptyList()
            _aiState.value = AiUiState.Idle
            _lastMemorySavedNote.value = null
        }
    }

    // --- Explicit-Consent Gemini Flows ---
    fun requestGeminiConsent(prompt: String) {
        viewModelScope.launch {
            val settings = prefs.getMemorySettingsOnce()
            val isFa = activeLang.value == AppLang.FA
            if (!settings.persistentMemoryEnabled || !settings.allowAiMemorySharing) {
                _pendingConsent.value = PendingAiConsent(
                    prompt = prompt,
                    isFoodPhoto = false,
                    memoryContextPreview = "",
                    defaultShareMemory = false
                )
                return@launch
            }
            when (
                val result = memoryRepo.retrieveRelevantMemoryResult(
                    ownerKey = settings.activeMemoryOwnerKey,
                    userPrompt = prompt,
                    currentConversationId = activeConversationId,
                    includeWorkoutMemory = true,
                    includeHealthMemory = settings.allowHealthMemoryStorage
                )
            ) {
                is MemoryRetrievalResult.Success -> {
                    _pendingConsent.value = PendingAiConsent(
                        prompt = prompt,
                        isFoodPhoto = false,
                        memoryContextPreview = result.bundle.contextText,
                        defaultShareMemory = result.bundle.contextText.isNotBlank(),
                        memoryError = if (result.diagnostics.decryptionFailureCount > 0) {
                            if (isFa) "برخی از رکوردهای حافظه رمزگشایی نشدند." else "Some stored memory entries could not be decrypted."
                        } else null
                    )
                }
                is MemoryRetrievalResult.Disabled -> {
                    _pendingConsent.value = PendingAiConsent(
                        prompt = prompt,
                        isFoodPhoto = false,
                        memoryContextPreview = "",
                        defaultShareMemory = false
                    )
                }
                is MemoryRetrievalResult.Error -> {
                    val errText = if (isFa) {
                        "خواندن حافظه پایدار فیتو با خطا مواجه شد (${result.errorCode})."
                    } else {
                        "Could not read persistent memory (${result.errorCode})."
                    }
                    _statusMessage.value = errText
                    _pendingConsent.value = PendingAiConsent(
                        prompt = prompt,
                        isFoodPhoto = false,
                        memoryContextPreview = "",
                        defaultShareMemory = false,
                        memoryError = errText
                    )
                }
            }
        }
    }

    fun requestFoodPhotoConsent(bitmap: Bitmap, uriString: String?) {
        val isFa = activeLang.value == AppLang.FA
        val prompt = if (isFa) "برآورد کالری و درشت‌مغذی‌های تصویر غذا" else "Estimate approximate calories and macros from food photo"
        _pendingConsent.value = PendingAiConsent(prompt = prompt, photoBitmap = bitmap, photoUri = uriString, isFoodPhoto = true)
    }

    fun dismissConsent() {
        _pendingConsent.value = null
    }

    fun approveAndSendConsent(selections: AiShareSelections) {
        val pending = _pendingConsent.value ?: return
        _pendingConsent.value = null
        val isFa = activeLang.value == AppLang.FA

        if (!gemini.isOnline()) {
            val offlineMsg = if (isFa) {
                "اتصال اینترنت برقرار نیست. برای استفاده از جمینی اینترنت لازم است؛ سایر امکانات به‌صورت آفلاین در دسترس هستند."
            } else {
                "No internet connection. Gemini features require internet while local tracking remains available offline."
            }
            if (pending.isFoodPhoto) {
                _foodEstimateState.value = FoodEstimateUiState.Error(offlineMsg)
            } else {
                _aiState.value = AiUiState.Error(offlineMsg)
            }
            return
        }

        val approvedPayload = gemini.buildExactConsentPayload(
            prompt = pending.prompt,
            selections = selections,
            snapshot = snapshot.value,
            includesPhoto = pending.photoBitmap != null,
            memoryContext = pending.memoryContextPreview
        )

        if (pending.isFoodPhoto && pending.photoBitmap != null) {
            viewModelScope.launch {
                _foodEstimateState.value = FoodEstimateUiState.Loading
                try {
                    val est = gemini.analyzeFoodPhoto(pending.photoBitmap, approvedPayload, isFa)
                    _foodEstimateState.value = FoodEstimateUiState.Ready(est, pending.photoUri)
                } catch (e: TimeoutCancellationException) {
                    Log.e(TAG, "Food photo analysis timed out", e)
                    _foodEstimateState.value = FoodEstimateUiState.Error(
                        if (isFa) "زمان تحلیل تصویر به پایان رسید. لطفاً دوباره تلاش کنید." else "Image analysis timed out. Please try again."
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val details = gemini.describeException(e)
                    Log.e(TAG, "Food photo analysis failed: $details", e)
                    _foodEstimateState.value = FoodEstimateUiState.Error(
                        details.ifBlank { if (isFa) "خطا در تحلیل تصویر." else "Image analysis failed." }
                    )
                }
            }
            return
        }

        // Standard Gemini Coach Chat / Analysis with Persistent Memory Continuity
        if (_aiState.value is AiUiState.Loading || _aiState.value is AiUiState.Streaming) return
        val historySnapshot = _chatHistory.value
        _chatHistory.value = historySnapshot + ChatTurn(isUser = true, text = pending.prompt)

        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            val memSettings = prefs.getMemorySettingsOnce()
            val owner = memSettings.activeMemoryOwnerKey
            val convId = if (activeConversationId > 0L) activeConversationId else memoryRepo.getOrCreateActiveConversation(
                ownerKey = owner,
                defaultTitle = if (isFa) "گفت‌وگو با فیتو" else "Fito Session"
            ).also { activeConversationId = it }

            // Save user message & extract structured durable facts locally (respecting consent flags)
            memoryRepo.appendChatMessage(owner, convId, isUser = true, text = pending.prompt)
            val localReport = memoryRepo.extractAndPersistWithReport(owner, pending.prompt)
            val savedLocalFacts = localReport.persistedCount
            if (savedLocalFacts > 0) {
                _lastMemorySavedNote.value = if (isFa) "$savedLocalFacts نکته در حافظه فیتو ذخیره شد" else "Saved $savedLocalFacts memory update(s)"
            }

            MemoryDiagnosticLog.logInjection(
                ownerKey = owner,
                payloadChars = approvedPayload.length,
                memoryIncluded = selections.sharePersistentMemory && pending.memoryContextPreview.isNotBlank(),
                reason = when {
                    !memSettings.persistentMemoryEnabled -> "MEMORY_DISABLED"
                    !memSettings.allowAiMemorySharing -> "AI_SHARING_CONSENT_OFF"
                    pending.memoryContextPreview.isBlank() -> "EMPTY_CONTEXT"
                    !selections.sharePersistentMemory -> "USER_UNCHECKED"
                    else -> "OK"
                }
            )

            try {
                val reply = gemini.streamCoachReply(
                    approvedPayload = approvedPayload,
                    history = historySnapshot,
                    isFa = isFa
                ) { partial ->
                    _aiState.value = AiUiState.Streaming(partial)
                }
                _chatHistory.value = _chatHistory.value + ChatTurn(isUser = false, text = reply)
                _aiState.value = AiUiState.Success(reply)
                memoryRepo.appendChatMessage(owner, convId, isUser = false, text = reply)

                // Async AI-assisted structured memory extraction & concise summary when consents A & B are enabled
                if (memSettings.persistentMemoryEnabled && memSettings.allowAiMemorySharing) {
                    launch {
                        val aiExtract = gemini.extractMemoriesWithAi(
                            userMessage = pending.prompt,
                            assistantReply = reply,
                            allowHealthSensitive = memSettings.allowHealthMemoryStorage
                        )
                        if (aiExtract != null) {
                            var added = 0
                            aiExtract.facts.forEach { f ->
                                val id = memoryRepo.upsertMemory(
                                    ownerKey = owner,
                                    category = f.category,
                                    memoryKey = f.memoryKey,
                                    title = f.title,
                                    value = f.value,
                                    source = MemorySource.CHAT,
                                    isHealthSensitive = f.isHealthSensitive,
                                    trackHistory = f.trackHistory
                                )
                                if (id != null) added++
                            }
                            if (aiExtract.summary.isNotBlank()) {
                                memoryRepo.updateConversationSummary(owner, convId, aiExtract.summary, aiExtract.openQuestions)
                            }
                            if (added > 0 && savedLocalFacts == 0) {
                                _lastMemorySavedNote.value = if (isFa) "$added نکته در حافظه فیتو ذخیره شد" else "Saved $added memory update(s)"
                            }
                        }
                    }
                }

                if (voiceCoach.audioEnabled) {
                    voiceCoach.speak(reply, isFa)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat timed out", e)
                _aiState.value = AiUiState.Error(
                    if (isFa) "پاسخ‌گویی جمینی طول کشید. لطفاً دوباره امتحان کنید." else "Gemini timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val details = gemini.describeException(e)
                Log.e(TAG, "Gemini chat failed: $details", e)
                _aiState.value = AiUiState.Error(
                    details.ifBlank { if (isFa) "خطا در ارتباط با جمینی." else "Gemini request failed." }
                )
            }
        }
    }

    fun clearFoodEstimate() {
        _foodEstimateState.value = FoodEstimateUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        voiceCoach.release()
    }
}
