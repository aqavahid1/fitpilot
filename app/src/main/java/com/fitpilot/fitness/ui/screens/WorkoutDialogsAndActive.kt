package com.fitpilot.fitness.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitpilot.fitness.data.local.WorkoutPlanEntity
import com.fitpilot.fitness.data.repository.FitPilotRepository
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.DiscomfortReportItem
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.domain.ExerciseDemoCatalog
import com.fitpilot.fitness.domain.ExerciseItem
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.domain.PrescribedExercise
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun ActiveWorkoutScreen(
    plan: WorkoutPlanEntity,
    snapshot: FitPilotSnapshot,
    repo: FitPilotRepository,
    strings: Str,
    onOpenTutorial: (ExerciseItem) -> Unit,
    onCancel: () -> Unit,
    onFinish: (durationSec: Int, setsJson: String, fatigue: Int, rescheduledFrom: String) -> Unit,
    generatedWorkout: PersonalizedWorkoutCardData? = null,
    onGeneratedProgress: ((List<PrescribedExercise>) -> Unit)? = null,
    onFinishGenerated: ((durationSec: Int, setsJson: String, fatigue: Int, exercisesProgress: List<PrescribedExercise>, discomfortItems: List<DiscomfortReportItem>) -> Unit)? = null,
    onAskFitoDiscomfort: ((String) -> Unit)? = null
) {
    val isFa = strings.isFa
    val prescribedById = remember(generatedWorkout) {
        generatedWorkout?.exercises?.associateBy { it.exerciseId }.orEmpty()
    }
    val rawExercises = remember(plan, generatedWorkout) {
        if (generatedWorkout != null) {
            generatedWorkout.exercises.mapNotNull { it.catalogItem }
        } else {
            plan.exerciseIdsCsv.split(",").mapNotNull { ExerciseCatalog.findById(it.trim()) }
        }
    }
    val (safeExercises, pausedExercises) = remember(rawExercises, snapshot.activeInjuries) {
        repo.filterSafeExercises(rawExercises, snapshot.activeInjuries)
    }

    var currentIdx by remember(safeExercises) { mutableIntStateOf(0) }
    var showMistakeCheck by remember { mutableStateOf(false) }
    var isRunning by remember { mutableStateOf(true) }
    var isExpanded by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showCompletionScreen by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showDiscomfortDialog by remember { mutableStateOf(false) }
    var discomfortDraftNote by remember { mutableStateOf("") }
    var darkStageMode by remember { mutableStateOf(true) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var sfxEnabled by remember { mutableStateOf(true) }
    var vibrateEnabled by remember { mutableStateOf(true) }
    var autoResumeAfterRest by remember { mutableStateOf(true) }
    var keepScreenOn by remember { mutableStateOf(true) }

    var completedSetsJson by remember { mutableStateOf("[]") }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var restSecondsLeft by remember { mutableIntStateOf(0) }
    var restSessionTrigger by remember { mutableIntStateOf(0) }
    var fatigueLevel by remember { mutableIntStateOf(2) }

    val repsMap = remember(safeExercises, prescribedById) {
        mutableStateMapOf<String, Int>().apply {
            safeExercises.forEach { put(it.id, prescribedById[it.id]?.repsOrSec ?: it.defaultRepsOrSec) }
        }
    }
    val setsMap = remember(safeExercises, prescribedById) {
        mutableStateMapOf<String, Int>().apply {
            safeExercises.forEach { put(it.id, prescribedById[it.id]?.sets ?: it.defaultSets) }
        }
    }
    val completedSetsMap = remember(safeExercises, prescribedById) {
        mutableStateMapOf<String, Int>().apply {
            safeExercises.forEach { put(it.id, prescribedById[it.id]?.completedSets ?: 0) }
        }
    }
    val skippedMap = remember(safeExercises, prescribedById) {
        mutableStateMapOf<String, Boolean>().apply {
            safeExercises.forEach { put(it.id, prescribedById[it.id]?.skipped ?: false) }
        }
    }
    val discomfortMap = remember(safeExercises, prescribedById) {
        mutableStateMapOf<String, String>().apply {
            safeExercises.forEach { ex ->
                val note = prescribedById[ex.id]?.discomfortNote.orEmpty()
                if (note.isNotBlank()) put(ex.id, note)
            }
        }
    }

    fun buildProgressSnapshot(): List<PrescribedExercise> {
        return safeExercises.map { ex ->
            val base = prescribedById[ex.id]
            val spec = ExerciseDemoCatalog.specFor(ex)
            val dNote = discomfortMap[ex.id].orEmpty()
            PrescribedExercise(
                exerciseId = ex.id,
                sets = setsMap[ex.id] ?: base?.sets ?: ex.defaultSets,
                repsOrSec = repsMap[ex.id] ?: base?.repsOrSec ?: ex.defaultRepsOrSec,
                isTimedSeconds = ex.isTimedSeconds,
                restSeconds = base?.restSeconds ?: 45,
                instructionFa = base?.instructionFa ?: spec.executionFa,
                instructionEn = base?.instructionEn ?: spec.executionEn,
                safetyNoteFa = base?.safetyNoteFa ?: spec.safetyInstructionsFa,
                safetyNoteEn = base?.safetyNoteEn ?: spec.safetyInstructionsEn,
                completedSets = completedSetsMap[ex.id] ?: 0,
                skipped = skippedMap[ex.id] ?: false,
                discomfortReported = dNote.isNotBlank(),
                discomfortNote = dNote
            )
        }
    }

    fun buildDiscomfortItems(): List<DiscomfortReportItem> =
        safeExercises.mapNotNull { ex ->
            val note = discomfortMap[ex.id]?.trim().orEmpty()
            if (note.isNotBlank()) {
                DiscomfortReportItem(
                    exerciseId = ex.id,
                    exerciseName = if (isFa) ex.nameFa else ex.nameEn,
                    note = note
                )
            } else null
        }

    fun commitFinish(askFito: Boolean = false) {
        val dur = elapsedSec.coerceAtLeast(30)
        val discomforts = buildDiscomfortItems()
        if (generatedWorkout != null && onFinishGenerated != null) {
            onFinishGenerated(dur, completedSetsJson, fatigueLevel, buildProgressSnapshot(), discomforts)
        } else {
            onFinish(dur, completedSetsJson, fatigueLevel, "")
        }
        if (askFito && discomforts.isNotEmpty() && onAskFitoDiscomfort != null) {
            val names = discomforts.joinToString(", ") { "${it.exerciseName} (${it.note})" }
            val prompt = if (isFa) {
                "در تمرین «${generatedWorkout?.titleFa ?: plan.titleFa}» هنگام این حرکات ناراحتی حس کردم: $names. لطفاً جایگزین ایمن‌تر و تنظیم برنامه بعدی را پیشنهاد بده."
            } else {
                "During \"${generatedWorkout?.titleEn ?: plan.titleEn}\" I felt discomfort on: $names. Please suggest safer alternatives and adjust my next workout."
            }
            onAskFitoDiscomfort(prompt)
        }
    }

    val safeIndex = if (safeExercises.isNotEmpty()) currentIdx.coerceIn(0, safeExercises.lastIndex) else 0
    val currentEx = safeExercises.getOrNull(safeIndex)
    val currentRestIntervalSec = prescribedById[currentEx?.id]?.restSeconds ?: 45
    val initialCountdown = remember(currentEx?.id, repsMap[currentEx?.id]) {
        val ex = currentEx
        if (ex == null) 30
        else if (ex.isTimedSeconds) (repsMap[ex.id] ?: ex.defaultRepsOrSec).coerceIn(10, 180)
        else ((repsMap[ex.id] ?: ex.defaultRepsOrSec) * 3).coerceIn(20, 120)
    }
    var exerciseCountdownSec by remember(currentEx?.id) { mutableIntStateOf(initialCountdown) }

    LaunchedEffect(isRunning, restSecondsLeft, showCompletionScreen) {
        while (isRunning && !showCompletionScreen) {
            delay(1000L)
            elapsedSec += 1
            if (restSecondsLeft == 0 && exerciseCountdownSec > 0) {
                exerciseCountdownSec -= 1
            }
        }
    }

    LaunchedEffect(restSessionTrigger) {
        while (restSecondsLeft > 0) {
            delay(1000L)
            restSecondsLeft = (restSecondsLeft - 1).coerceAtLeast(0)
        }
    }

    fun requestExit() {
        if (showCompletionScreen) {
            commitFinish(askFito = false)
        } else if (elapsedSec >= 5) {
            showExitConfirm = true
        } else {
            onCancel()
        }
    }

    BackHandler {
        when {
            showDiscomfortDialog -> showDiscomfortDialog = false
            showSettingsSheet -> showSettingsSheet = false
            showCompletionScreen -> commitFinish(askFito = false)
            isExpanded -> isExpanded = false
            else -> requestExit()
        }
    }

    // Dynamic palette supporting both Gordol Light Minimal (#ECEDEF) and Dark Focused (#13151A)
    val stageBg = if (darkStageMode) PlayerDarkBg else PlayerLightBg
    val stageSurface = if (darkStageMode) PlayerDarkSurface else SurfaceWhite
    val stageSurfaceHigh = if (darkStageMode) PlayerDarkSurfaceHigh else BackgroundSubtle
    val stageBorder = if (darkStageMode) PlayerDarkBorder else BorderBlueTint
    val stageInk = if (darkStageMode) PlayerTextPrimary else DarkNavyText
    val stageMuted = if (darkStageMode) PlayerTextMuted else MutedNavyText

    if (showDiscomfortDialog && currentEx != null) {
        AlertDialog(
            onDismissRequest = { showDiscomfortDialog = false },
            containerColor = stageSurface,
            titleContentColor = stageInk,
            textContentColor = stageMuted,
            title = {
                Text(if (isFa) "گزارش ناراحتی یا درد" else "Report Discomfort")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isFa) "اگر در «${currentEx.nameFa}» درد یا ناراحتی حس می‌کنید، فوراً متوقف شوید و یادداشت بگذارید تا فیتو در تمرین‌های بعدی این حرکت را فیلتر کند."
                        else "If \"${currentEx.nameEn}\" causes discomfort, stop right away. Note it here so Fito avoids it in future workouts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = stageMuted
                    )
                    OutlinedTextField(
                        value = discomfortDraftNote,
                        onValueChange = { discomfortDraftNote = it },
                        label = { Text(if (isFa) "محل و نوع ناراحتی (مثلاً درد زانو)" else "Area & note (e.g. mild knee ache)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discomfort_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val note = discomfortDraftNote.trim().ifBlank {
                            if (isFa) "ناراحتی حین اجرا" else "Discomfort reported during exercise"
                        }
                        discomfortMap[currentEx.id] = note
                        skippedMap[currentEx.id] = true
                        onGeneratedProgress?.invoke(buildProgressSnapshot())
                        discomfortDraftNote = ""
                        showDiscomfortDialog = false
                        if (safeIndex < safeExercises.lastIndex) {
                            currentIdx = safeIndex + 1
                            showMistakeCheck = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OrangeWarning),
                    modifier = Modifier.testTag("discomfort_save_button")
                ) {
                    Text(if (isFa) "ثبت و رد شدن" else "Save & Skip")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscomfortDialog = false }) {
                    Text(if (isFa) "لغو" else "Cancel", color = PrimaryBlue)
                }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = stageSurface,
            titleContentColor = stageInk,
            textContentColor = stageMuted,
            title = { Text(if (isFa) "خروج از تمرین؟" else "Leave Workout?") },
            text = {
                Text(
                    if (isFa) "پیشرفت این جلسه هنوز ذخیره نشده است. می‌خواهید تمرین را متوقف کنید؟"
                    else "Your progress for this session is not saved yet. Exit workout?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGeneratedProgress?.invoke(buildProgressSnapshot())
                        showExitConfirm = false
                        onCancel()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text(if (isFa) "خروج" else "Exit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text(if (isFa) "ادامه تمرین" else "Keep Going", color = PrimaryBlue)
                }
            }
        )
    }

    // Celebratory Workout Completion Screen
    if (showCompletionScreen) {
        val estCalories = ((elapsedSec.coerceAtLeast(60) / 60f) * when (plan.category) {
            "CARDIO" -> 7.5f
            "STRENGTH", "CORE" -> 5.5f
            else -> 3.2f
        }).toInt()
        val xpEarned = when (plan.category) {
            "YOGA", "STRETCHING", "LIGHT" -> 35
            else -> 45
        }
        val streakDays = (snapshot.profile?.currentStreakDays ?: 0) + 1

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(PlayerDarkSurfaceHigh, PlayerDarkBg)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FitoAnimatedAvatar(size = 64.dp, mood = FitoMood.CHEERING, animateJumpWave = false)

                Text(
                    text = if (isFa) "آفرین! تمرین کامل شد 🎉" else "Workout Complete! 🎉",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isFa) plan.titleFa else plan.titleEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlayerTextMuted,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompletionStatPill("XP", "+$xpEarned", PlayerAccentCyan, Modifier.weight(1f))
                    CompletionStatPill(
                        if (isFa) "زمان" else "Time",
                        "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60),
                        Color(0xFF60A5FA),
                        Modifier.weight(1f)
                    )
                    CompletionStatPill(if (isFa) "کالری" else "Burn", "~$estCalories", AmberReady, Modifier.weight(1f))
                }

                Surface(
                    color = PlayerDarkSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, PlayerDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = AmberReady, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isFa) "تداوم فعال تو: ${toLocaleDigits(streakDays, true)} روز متوالی" else "Active streak: $streakDays days",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlayerTextPrimary
                        )
                    }
                }

                val reportedDiscomforts = buildDiscomfortItems()
                Surface(
                    color = PlayerDarkSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (reportedDiscomforts.isNotEmpty()) OrangeWarning else PlayerDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (reportedDiscomforts.isEmpty()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = GreenSuccess, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isFa) "موردی از ناراحتی ثبت نشد — فیتو جلسه را ذخیره می‌کند."
                                else "No discomfort reported — Fito will save your progress.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PlayerTextMuted
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isFa) "بررسی ایمنی و ناراحتی" else "Discomfort Check-In",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AmberReady
                            )
                            reportedDiscomforts.forEach { d ->
                                Text(
                                    text = "• ${d.exerciseName}: ${d.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberReady
                                )
                            }
                        }
                    }
                }

                if (reportedDiscomforts.isNotEmpty() && onAskFitoDiscomfort != null) {
                    OutlinedButton(
                        onClick = { commitFinish(askFito = true) },
                        border = BorderStroke(1.dp, AmberReady),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberReady),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("completion_send_to_fito")
                    ) {
                        Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isFa) "ثبت و ارسال به فیتو برای اصلاح برنامه" else "Save & Send Discomfort to Fito")
                    }
                }

                GordolBluePillButton(
                    text = if (isFa) "ثبت و بازگشت به برنامه‌ها" else "Save & Finish",
                    icon = Icons.Default.CheckCircle,
                    onClick = { commitFinish(askFito = false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workout_completion_done")
                )
            }
        }
        return
    }

    // Main Gordol Active Workout Player
    ResponsiveContentContainer(modifier = Modifier.background(stageBg)) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stageBg)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (safeExercises.isEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            IconButton(onClick = { onCancel() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = stageInk)
                            }
                        }
                        Surface(
                            color = stageSurface,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, stageBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = OrangeWarning, modifier = Modifier.size(42.dp))
                                Text(
                                    text = if (isFa) "همه حرکات این برنامه به‌دلیل ایمنی متوقف شده‌اند" else "All Exercises Paused for Injury Safety",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = stageInk,
                                    textAlign = TextAlign.Center
                                )
                                Button(onClick = onCancel) {
                                    Text(if (isFa) "بازگشت" else "Go Back")
                                }
                            }
                        }
                    } else {
                        val activeEx = currentEx!!
                        val currentSets = setsMap[activeEx.id] ?: activeEx.defaultSets
                        val currentReps = repsMap[activeEx.id] ?: activeEx.defaultRepsOrSec

                        // Top chrome: Exit | Progress Pill (`حرکت X از Y`) | Settings + Guide + Fullscreen
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { requestExit() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(stageSurface)
                                    .testTag("workout_exit_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = if (isFa) "بستن تمرین" else "Exit", tint = stageInk)
                            }

                            Surface(
                                color = stageSurface,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, stageBorder),
                                modifier = Modifier.testTag("exercise_progress_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isFa) "حرکت ${safeIndex + 1} از ${safeExercises.size}" else "${safeIndex + 1} of ${safeExercises.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = stageInk,
                                        modifier = Modifier.testTag("exercise_progress_label")
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!isExpanded) {
                                    IconButton(
                                        onClick = { showSettingsSheet = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(stageSurface)
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = "Settings", tint = stageInk, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { onOpenTutorial(activeEx) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(stageSurface)
                                            .testTag("workout_guide_button")
                                    ) {
                                        Icon(Icons.Default.Info, contentDescription = "Guide", tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { isExpanded = !isExpanded },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(stageSurface)
                                        .testTag("workout_fullscreen_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                        contentDescription = "Fullscreen",
                                        tint = stageInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (!isRunning) {
                            Surface(
                                color = AmberReady.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, AmberReady.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = if (isFa) "مکث — برای ادامه ضربه بزن" else "PAUSED",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberReady,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (!isExpanded && pausedExercises.isNotEmpty()) {
                            Surface(
                                color = OrangeWarning.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, OrangeWarning.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isFa) "ایمنی درد: ${pausedExercises.joinToString("، ") { it.nameFa }} متوقف شد."
                                    else "Pain safety: paused ${pausedExercises.joinToString(", ") { it.nameEn }}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberReady,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // 3D Fito Animation Stage (exact variation spec, prop, camera & muscle highlights)
                        val activeSpec = remember(activeEx.id) { ExerciseDemoCatalog.specFor(activeEx) }
                        ExerciseDemoStage(
                            poseKey = activeEx.poseKey,
                            affectedZones = activeEx.affectedZones,
                            isMistakeDemo = showMistakeCheck,
                            isFa = isFa,
                            category = activeEx.category,
                            viewportHeight = if (isExpanded) 380.dp else 256.dp,
                            minimalistMode = true,
                            externalPlaying = isRunning,
                            isDarkStage = darkStageMode,
                            exerciseSpec = activeSpec
                        )

                        // Centered title + 1-line cue
                        val shortCue = remember(activeEx.id, isFa, showMistakeCheck) {
                            if (showMistakeCheck) {
                                if (isFa) "پرهیز از: ${activeEx.mistakeFa}" else "Avoid: ${activeEx.mistakeEn}"
                            } else {
                                (if (isFa) activeEx.stepsFa else activeEx.stepsEn).firstOrNull().orEmpty()
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .testTag("exercise_instructions_card"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isFa) activeEx.nameFa else activeEx.nameEn,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = stageInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("active_exercise_title")
                            )
                            Text(
                                text = shortCue,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (showMistakeCheck) AmberReady else stageMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }

                        // Giant Rounded Pill Countdown Timer (`MM:SS`)
                        val displaySeconds = if (restSecondsLeft > 0) restSecondsLeft else exerciseCountdownSec
                        val timerFormatted = "%02d:%02d".format(displaySeconds / 60, displaySeconds % 60)
                        Surface(
                            color = if (restSecondsLeft > 0) GreenSuccess else if (darkStageMode) PrimaryBlue else SurfaceWhite,
                            shape = RoundedCornerShape(36.dp),
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.5.dp, if (darkStageMode) Color.White.copy(alpha = 0.2f) else BorderBlueTint),
                            modifier = Modifier
                                .widthIn(min = 212.dp)
                                .clip(RoundedCornerShape(36.dp))
                                .clickable {
                                    if (restSecondsLeft > 0) restSecondsLeft = 0
                                    else if (exerciseCountdownSec == 0) {
                                        exerciseCountdownSec = initialCountdown
                                        isRunning = true
                                    } else isRunning = !isRunning
                                }
                                .testTag("workout_countdown_timer")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 36.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (restSecondsLeft > 0) {
                                    Text(
                                        text = if (isFa) "استراحت" else "REST",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                                Text(
                                    text = timerFormatted,
                                    fontSize = 40.sp,
                                    lineHeight = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkStageMode || restSecondsLeft > 0) Color.White else DarkNavyText,
                                    modifier = Modifier.testTag("workout_countdown_text")
                                )
                            }
                        }

                        // Segmented Dash Progress Bar matching Gordol player
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            safeExercises.indices.forEach { i ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            when {
                                                i < safeIndex -> GreenSuccess
                                                i == safeIndex -> PrimaryBlue
                                                else -> stageBorder
                                            }
                                        )
                                )
                            }
                        }

                        if (!isExpanded) {
                            // Reps & Sets Card
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(stageSurface)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("prominent_rep_counter_card"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            val nv = (currentReps - 1).coerceAtLeast(1)
                                            repsMap[activeEx.id] = nv
                                            if (activeEx.isTimedSeconds) exerciseCountdownSec = nv
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease reps", tint = stageInk)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$currentReps",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue,
                                            modifier = Modifier.testTag("reps_value_${activeEx.id}")
                                        )
                                        Text(
                                            text = if (activeEx.isTimedSeconds) (if (isFa) "ثانیه" else "sec") else (if (isFa) "تکرار" else "reps"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = stageMuted
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val nv = (currentReps + 1).coerceAtMost(120)
                                            repsMap[activeEx.id] = nv
                                            if (activeEx.isTimedSeconds) exerciseCountdownSec = nv
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("reps_plus_${activeEx.id}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase reps", tint = PrimaryBlue)
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { setsMap[activeEx.id] = (currentSets - 1).coerceAtLeast(1) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease sets", tint = stageMuted)
                                    }
                                    Text(
                                        text = "$currentSets ${if (isFa) "ست" else "sets"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = stageInk
                                    )
                                    IconButton(
                                        onClick = { setsMap[activeEx.id] = (currentSets + 1).coerceAtMost(10) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase sets", tint = stageMuted)
                                    }
                                }
                            }

                            // Set completion + Skip + Discomfort quick row
                            val doneSets = completedSetsMap[activeEx.id] ?: 0
                            val hasDiscomfort = !discomfortMap[activeEx.id].isNullOrBlank()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val nextDone = (doneSets + 1).coerceAtMost(currentSets)
                                        completedSetsMap[activeEx.id] = nextDone
                                        onGeneratedProgress?.invoke(buildProgressSnapshot())
                                        if (nextDone < currentSets) {
                                            restSecondsLeft = currentRestIntervalSec
                                            restSessionTrigger += 1
                                        }
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (doneSets >= currentSets) GreenSuccess else PrimaryBlueSoft,
                                        contentColor = if (doneSets >= currentSets) Color.White else PrimaryBlueDeep
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(48.dp)
                                        .testTag("active_complete_set_btn")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isFa) "ست $doneSets از $currentSets" else "Set $doneSets/$currentSets",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        skippedMap[activeEx.id] = true
                                        onGeneratedProgress?.invoke(buildProgressSnapshot())
                                        if (safeIndex < safeExercises.lastIndex) {
                                            currentIdx = safeIndex + 1
                                            showMistakeCheck = false
                                        }
                                    },
                                    border = BorderStroke(1.dp, stageBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = stageMuted),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("active_skip_exercise_btn")
                                ) {
                                    Text(if (isFa) "رد کردن" else "Skip", maxLines = 1)
                                }

                                IconButton(
                                    onClick = {
                                        discomfortDraftNote = discomfortMap[activeEx.id].orEmpty()
                                        showDiscomfortDialog = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (hasDiscomfort) OrangeWarning else stageSurfaceHigh)
                                        .testTag("active_discomfort_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = if (isFa) "گزارش ناراحتی" else "Report discomfort",
                                        tint = if (hasDiscomfort) Color.White else OrangeWarning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Prev / Mistake / Next Controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (safeExercises.size > 1) {
                                    OutlinedButton(
                                        onClick = {
                                            if (safeIndex > 0) {
                                                currentIdx = safeIndex - 1
                                                showMistakeCheck = false
                                            }
                                        },
                                        enabled = safeIndex > 0,
                                        border = BorderStroke(1.dp, stageBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = stageInk),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isFa) "قبلی" else "Prev")
                                    }
                                }

                                FilterChip(
                                    selected = showMistakeCheck,
                                    onClick = { showMistakeCheck = !showMistakeCheck },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = stageSurface,
                                        labelColor = stageInk,
                                        selectedContainerColor = AmberReady,
                                        selectedLabelColor = InkDarkPill
                                    ),
                                    label = {
                                        Text(
                                            if (showMistakeCheck) (if (isFa) "فرم صحیح" else "Correct")
                                            else (if (isFa) "اشتباه رایج" else "Mistake"),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )

                                if (safeExercises.size > 1) {
                                    FilledTonalButton(
                                        onClick = {
                                            if (safeIndex < safeExercises.lastIndex) {
                                                currentIdx = safeIndex + 1
                                                showMistakeCheck = false
                                            }
                                        },
                                        enabled = safeIndex < safeExercises.lastIndex,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = stageSurfaceHigh,
                                            contentColor = stageInk
                                        ),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("next_exercise_button")
                                    ) {
                                        Text(if (isFa) "بعدی" else "Next")
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            // Fatigue selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isFa) "خستگی:" else "Fatigue:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = stageMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (1..5).forEach { level ->
                                        FilterChip(
                                            selected = fatigueLevel == level,
                                            onClick = { fatigueLevel = level },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = stageSurface,
                                                labelColor = stageMuted,
                                                selectedContainerColor = PrimaryBlue,
                                                selectedLabelColor = Color.White
                                            ),
                                            label = { Text("$level", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            GordolBluePillButton(
                                text = if (isFa) "تکمیل تمرین و دریافت XP" else "Complete Workout & Earn XP",
                                icon = Icons.Default.CheckCircle,
                                onClick = {
                                    completedSetsJson = JSONArray().apply {
                                        safeExercises.forEach { ex ->
                                            put(JSONObject().put("id", ex.id).put("sets", setsMap[ex.id] ?: 1).put("reps", repsMap[ex.id] ?: 10))
                                        }
                                    }.toString()
                                    showCompletionScreen = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("finish_workout_button")
                            )
                        }
                    }
                }

                // Bottom Pinned Control Bar
                if (safeExercises.isNotEmpty() && !isExpanded) {
                    HorizontalDivider(color = stageBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(stageSurface)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { isRunning = !isRunning },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = stageSurfaceHigh,
                                contentColor = stageInk
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("workout_pause_resume")
                        ) {
                            Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "%02d:%02d • %s".format(
                                    elapsedSec / 60,
                                    elapsedSec % 60,
                                    if (isRunning) (if (isFa) "مکث" else "Pause") else (if (isFa) "ادامه" else "Resume")
                                ),
                                maxLines = 1
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                if (restSecondsLeft > 0) restSecondsLeft = 0
                                else {
                                    restSecondsLeft = currentRestIntervalSec
                                    restSessionTrigger += 1
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (restSecondsLeft > 0) GreenSuccess else stageSurfaceHigh,
                                contentColor = if (restSecondsLeft > 0) Color.White else stageInk
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("workout_rest_timer_btn")
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (restSecondsLeft > 0) "${restSecondsLeft}s (${if (isFa) "لغو" else "Skip"})"
                                else (if (isFa) "استراحت ${currentRestIntervalSec}ث" else "Rest ${currentRestIntervalSec}s"),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Gordol Dark Workout Settings Bottom Sheet
            if (showSettingsSheet) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { showSettingsSheet = false },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        color = DarkSurfaceCard,
                        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                        modifier = Modifier.fillMaxWidth().clickable(enabled = false) {}
                    ) {
                        Column(
                            modifier = Modifier.navigationBarsPadding().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isFa) "تنظیمات تمرین" else "Workout Settings",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                IconButton(onClick = { showSettingsSheet = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }
                            PlayerSettingSwitchRow(if (isFa) "حالت تاریک" else "Dark Stage Mode", darkStageMode) { darkStageMode = it }
                            PlayerSettingSwitchRow(if (isFa) "صدای مربی فیتو" else "Fito Voice Coach", voiceEnabled) { voiceEnabled = it }
                            PlayerSettingSwitchRow(if (isFa) "افکت‌های صوتی" else "Sound Effects", sfxEnabled) { sfxEnabled = it }
                            PlayerSettingSwitchRow(if (isFa) "لرزش" else "Vibration", vibrateEnabled) { vibrateEnabled = it }
                            PlayerSettingSwitchRow(if (isFa) "ادامه خودکار بعد استراحت" else "Auto-resume after rest", autoResumeAfterRest) { autoResumeAfterRest = it }
                            PlayerSettingSwitchRow(if (isFa) "روشن ماندن صفحه" else "Keep screen on", keepScreenOn) { keepScreenOn = it }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PlayerTextPrimary)
        GordolEmeraldSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CompletionStatPill(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        color = PlayerDarkSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, PlayerDarkBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = tint)
            Text(label, style = MaterialTheme.typography.labelSmall, color = PlayerTextMuted)
        }
    }
}

/**
 * Full-Screen Gordol Daily Workout Details Sheet with intensity switcher, 3-metric strip,
 * emerald Warm-Up/Cooldown toggles, 3-bar emerald signal intensity rows, and bottom dark pill CTA.
 */
@Composable
fun DailyWorkoutDetailsDialog(
    plan: WorkoutPlanEntity,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onStartWorkout: () -> Unit,
    onInspectExercise: (ExerciseItem) -> Unit
) {
    val exercises = remember(plan) {
        plan.exerciseIdsCsv.split(",").mapNotNull { ExerciseCatalog.findById(it.trim()) }
    }
    var intensityIndex by remember { mutableIntStateOf(1) } // 0=Lighter, 1=Recommended, 2=Harder
    var includeWarmup by remember { mutableStateOf(true) }
    var includeCooldown by remember { mutableStateOf(true) }
    val estCalories = (plan.durationMinutes * when (intensityIndex) { 0 -> 4.2f; 2 -> 7.0f; else -> 5.5f }).toInt()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = CanvasOffWhite,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(SurfaceWhite)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkNavyText)
                    }
                    SmartFitChip(
                        label = if (isFa) "برنامه امروز" else "Today's Session",
                        containerColor = SurfaceWhite,
                        contentColor = DarkNavyText
                    )
                    IconButton(
                        onClick = { intensityIndex = (intensityIndex + 1) % 3 },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(SurfaceWhite)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "Intensity", tint = DarkNavyText)
                    }
                }
            },
            bottomBar = {
                Surface(color = CanvasOffWhite, shadowElevation = 4.dp) {
                    Box(modifier = Modifier.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        GordolDarkPillButton(
                            text = if (isFa) "شروع تمرین" else "Start Workout",
                            icon = Icons.Default.PlayArrow,
                            onClick = onStartWorkout,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FitoAnimatedAvatar(size = 84.dp, mood = FitoMood.COACHING, animateJumpWave = false)
                    Text(
                        text = if (isFa) plan.titleFa else plan.titleEn,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavyText,
                        textAlign = TextAlign.Center
                    )
                    // Intensity segmented pill toggle (`سبک‌تر | ✨ | سخت‌تر`)
                    Surface(shape = RoundedCornerShape(999.dp), color = PillDockBg) {
                        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                0 to (if (isFa) "سبک‌تر" else "Lighter"),
                                1 to (if (isFa) "متعادل ✨" else "Auto ✨"),
                                2 to (if (isFa) "سخت‌تر" else "Harder")
                            ).forEach { (idx, lbl) ->
                                val active = intensityIndex == idx
                                Surface(
                                    onClick = { intensityIndex = idx },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) SurfaceWhite else Color.Transparent,
                                    shadowElevation = if (active) 2.dp else 0.dp
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) DarkNavyText else MutedNavyText,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // White 3-metric strip (min | count | kcal)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderBlueTint),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        DailyMetricColumn(Icons.Default.Schedule, PrimaryBlue, toLocaleDigits(plan.durationMinutes, isFa), if (isFa) "دقیقه" else "min")
                        DailyMetricColumn(Icons.Default.FitnessCenter, SecondaryPurple, toLocaleDigits(exercises.size, isFa), if (isFa) "حرکت" else "moves")
                        DailyMetricColumn(Icons.Default.LocalFireDepartment, OrangeWarning, "~${toLocaleDigits(estCalories, isFa)}", "kcal")
                    }
                }

                // Warm-up toggle row
                Surface(shape = RoundedCornerShape(22.dp), color = SurfaceWhite, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isFa) "🔥 گرم‌کردن" else "🔥 Warm-Up", fontWeight = FontWeight.Bold, color = DarkNavyText)
                            Text(if (isFa) "۳ دقیقه آماده‌سازی مفاصل" else "3 min joint prep", style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
                        }
                        GordolEmeraldSwitch(checked = includeWarmup, onCheckedChange = { includeWarmup = it })
                    }
                }

                // Main exercise rows with circular play badge & 3-bar emerald signal meter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isFa) "حرکات اصلی" else "Main Exercises", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkNavyText)
                    SmartFitChip(
                        label = if (isFa) "${toLocaleDigits(intensityIndex + 2, true)} دور" else "${intensityIndex + 2} rounds",
                        containerColor = PrimaryBlueSoft,
                        contentColor = PrimaryBlue
                    )
                }

                exercises.forEachIndexed { idx, ex ->
                    val intensityLevel = when {
                        intensityIndex == 2 -> 3
                        idx % 3 == 2 -> 3
                        idx % 2 == 0 -> 2
                        else -> 1
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderBlueTint),
                        modifier = Modifier.fillMaxWidth().clickable { onInspectExercise(ex) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Box(
                                    modifier = Modifier.size(52.dp).clip(CircleShape).background(PastelIce),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(toLocaleDigits(idx + 1, isFa), fontWeight = FontWeight.Bold, color = PrimaryBlue, fontSize = 18.sp)
                                }
                                Box(
                                    modifier = Modifier.size(20.dp).clip(CircleShape).background(InkDarkPill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(if (isFa) ex.nameFa else ex.nameEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DarkNavyText)
                                Text(
                                    text = if (ex.isTimedSeconds) "${toLocaleDigits(ex.defaultSets, isFa)} × ${toLocaleDigits(ex.defaultRepsOrSec, isFa)} ${if (isFa) "ثانیه" else "sec"}"
                                    else "${toLocaleDigits(ex.defaultSets, isFa)} × ${toLocaleDigits(ex.defaultRepsOrSec, isFa)} ${if (isFa) "تکرار" else "reps"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedNavyText
                                )
                            }
                            GordolSignalIntensityBars(level = intensityLevel)
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SoftGrayText, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Cooldown toggle row
                Surface(shape = RoundedCornerShape(22.dp), color = SurfaceWhite, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isFa) "🧘 سردکردن" else "🧘 Cooldown", fontWeight = FontWeight.Bold, color = DarkNavyText)
                            Text(if (isFa) "۳ دقیقه کشش و تنفس عمیق" else "3 min recovery stretch", style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
                        }
                        GordolEmeraldSwitch(checked = includeCooldown, onCheckedChange = { includeCooldown = it })
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DailyMetricColumn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
    label: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkNavyText)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
    }
}

/**
 * Exercise Details / 5-Step Fito Coaching Dialog featuring:
 * - Interactive 3D fixed-bone demonstration stage (orbit, camera presets, slow-mo, phase strip)
 * - Exact variation badge (e.g., wall incline vs classic push-up, low-impact step touch)
 * - Distinct Primary vs Secondary muscle legend
 * - Complete 7-part guidance (Start, Execution, End, Controlled Return, Breathing, Mistakes, Safety)
 * - Honest procedural 3D guide disclaimer
 * Preserves all tutorial_* testTags.
 */
@Composable
fun ExerciseTutorialDialog(
    exercise: ExerciseItem,
    isFa: Boolean,
    onDismiss: () -> Unit
) {
    val spec = remember(exercise.id) { ExerciseDemoCatalog.specFor(exercise) }
    var teachingStep by remember { mutableIntStateOf(0) } // 0..4
    val isMistakeStep = teachingStep == 1 || teachingStep == 2

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurfaceCard,
        titleContentColor = PlayerTextPrimary,
        textContentColor = PlayerTextMuted,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FitoAnimatedAvatar(
                    size = 44.dp,
                    mood = if (isMistakeStep) FitoMood.EMPATHETIC else FitoMood.COACHING,
                    animateJumpWave = false,
                    expressionOverride = if (isMistakeStep) FitoExpression.SURPRISE else FitoExpression.ENCOURAGEMENT
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isFa) exercise.nameFa else exercise.nameEn,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = if (isFa) "فیتو (مربی) • ${exercise.targetMusclesFa}" else "Fito (Coach) • ${exercise.targetMusclesEn}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMistakeStep) AmberReady else PrimaryBlueLight,
                        modifier = Modifier.testTag("tutorial_actor_label")
                    )
                    val varLabel = if (isFa) spec.variationLabelFa else spec.variationLabelEn
                    if (!varLabel.isNullOrBlank()) {
                        Surface(
                            color = PrimaryBlue.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = varLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlueLight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExerciseDemoStage(
                    poseKey = exercise.poseKey,
                    affectedZones = exercise.affectedZones,
                    isMistakeDemo = isMistakeStep,
                    isFa = isFa,
                    category = exercise.category,
                    expressionOverride = when (teachingStep) {
                        0 -> FitoExpression.HAPPINESS
                        1, 2 -> FitoExpression.SURPRISE
                        3 -> FitoExpression.CONCENTRATION
                        else -> FitoExpression.ENCOURAGEMENT
                    },
                    viewportHeight = 232.dp,
                    minimalistMode = false,
                    proportions = FitoProportions.ADULT_FITO,
                    monochromaticDemo = false,
                    isDarkStage = true,
                    exerciseSpec = spec
                )

                // 5-step coaching selector (preserves tutorial_step_0..4 testTags)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val labels = if (isFa) {
                        listOf("شروع", "اشتباه", "ایمنی", "۴ مرحله", "تنفس")
                    } else {
                        listOf("Start", "Mistake", "Safety", "4-Phase", "Breath")
                    }
                    (0..4).forEach { idx ->
                        FilterChip(
                            selected = teachingStep == idx,
                            onClick = { teachingStep = idx },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PlayerDarkSurfaceHigh,
                                labelColor = PlayerTextMuted,
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = Color.White
                            ),
                            label = {
                                Text(
                                    text = labels[idx],
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("tutorial_step_$idx")
                        )
                    }
                }

                // Detailed instructional card tailored to the active coaching step
                Surface(
                    color = PlayerDarkSurfaceHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tutorial_instruction_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when (teachingStep) {
                            0 -> {
                                Text(
                                    text = if (isFa) "۱. توضیح و وضعیت شروع" else "1. Overview & Starting Position",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlueLight
                                )
                                Text(
                                    text = if (isFa) exercise.purposeFa else exercise.purposeEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextMuted
                                )
                                Text(
                                    text = if (isFa) "• شروع: ${spec.startPositionFa}" else "• Start: ${spec.startPositionEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                            }
                            1 -> {
                                Text(
                                    text = if (isFa) "۲. اشتباه رایج (در حال نمایش)" else "2. Common Mistake (Shown Above)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFCA5A5)
                                )
                                Text(
                                    text = if (isFa) spec.commonMistakeFa else spec.commonMistakeEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                            }
                            2 -> {
                                Text(
                                    text = if (isFa) "۳. چرا اشتباه است و نکات ایمنی" else "3. Why It Matters & Safety",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberReady
                                )
                                Text(
                                    text = if (isFa) spec.mistakeWhyFa else spec.mistakeWhyEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                                Text(
                                    text = if (isFa) "• ایمنی: ${spec.safetyInstructionsFa}" else "• Safety: ${spec.safetyInstructionsEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberReady
                                )
                            }
                            3 -> {
                                Text(
                                    text = if (isFa) "۴. چرخه کامل ۴ مرحله‌ای" else "4. Full 4-Phase Movement Cycle",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlueLight
                                )
                                Text(
                                    text = if (isFa) "۱) شروع: ${spec.startPositionFa}" else "1) Start: ${spec.startPositionEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                                Text(
                                    text = if (isFa) "۲) اجرا: ${spec.executionFa}" else "2) Execute: ${spec.executionEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                                Text(
                                    text = if (isFa) "۳) انتها / مکث: ${spec.endPositionFa}" else "3) End Position: ${spec.endPositionEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                                Text(
                                    text = if (isFa) "۴) بازگشت کنترل‌شده: ${spec.controlledReturnFa}" else "4) Controlled Return: ${spec.controlledReturnEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                            }
                            else -> {
                                Text(
                                    text = if (isFa) "۵. پوسچر و راهنمای تنفس" else "5. Posture & Breathing Guide",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GreenSuccess
                                )
                                Text(
                                    text = if (isFa) "• پوسچر: ${exercise.postureFa}" else "• Posture: ${exercise.postureEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerTextPrimary
                                )
                                Text(
                                    text = if (isFa) "• تنفس: ${spec.breathingCueFa}" else "• Breathing: ${spec.breathingCueEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerAccentCyan
                                )
                            }
                        }
                    }
                }

                // Exercise-specific form cue + mistake callouts
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = GreenSuccess.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GreenSuccess, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isFa) exercise.postureFa else exercise.postureEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 3
                            )
                        }
                    }
                    Surface(
                        color = CoralHighlight.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, tint = CoralHighlight, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isFa) spec.commonMistakeFa else spec.commonMistakeEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 3
                            )
                        }
                    }
                }

                // Honest fidelity disclaimer
                Text(
                    text = if (isFa) spec.fidelityStatus.disclaimerFa else spec.fidelityStatus.disclaimerEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = PlayerTextMuted.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("tutorial_fidelity_disclaimer")
                )
            }
        },
        confirmButton = {
            GordolBluePillButton(
                text = if (isFa) "متوجه شدم" else "Got It",
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanEditorDialog(
    existing: WorkoutPlanEntity?,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long?, String, String, String, String, Int, List<String>) -> Unit
) {
    var title by remember { mutableStateOf(existing?.let { if (isFa) it.titleFa else it.titleEn } ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "STRENGTH") }
    var difficulty by remember { mutableStateOf(existing?.difficulty ?: "BEGINNER") }
    var duration by remember { mutableIntStateOf(existing?.durationMinutes ?: 20) }
    val selectedIds = remember {
        mutableStateListOf<String>().apply {
            existing?.exerciseIdsCsv?.split(",")?.filter { it.isNotBlank() }?.let { addAll(it) }
                ?: addAll(listOf("bodyweight_squat", "wall_incline_pushup", "glute_bridge"))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text(if (isFa) "ویرایش / ساخت برنامه خانگی" else "Custom Home Workout Plan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isFa) "نام برنامه" else "Plan Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("STRENGTH", "CORE", "CARDIO", "YOGA", "LIGHT").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BEGINNER", "INTERMEDIATE", "ADVANCED").forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                            label = { Text(diff.take(5), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("${if (isFa) "مدت" else "Duration"}: $duration min", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                Slider(value = duration.toFloat(), onValueChange = { duration = it.toInt() }, valueRange = 10f..60f)
                ExerciseCatalog.all.forEach { ex ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Checkbox(
                            checked = ex.id in selectedIds,
                            onCheckedChange = { checked ->
                                if (checked) selectedIds.add(ex.id) else if (selectedIds.size > 1) selectedIds.remove(ex.id)
                            }
                        )
                        Text(if (isFa) ex.nameFa else ex.nameEn, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val clean = title.trim().ifBlank { if (isFa) "برنامه شخصی من" else "My Custom Plan" }
                onSave(existing?.id, clean, clean, category, difficulty, duration, selectedIds.toList())
            }) {
                Text(if (isFa) "ذخیره" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isFa) "انصراف" else "Cancel") }
        }
    )
}
