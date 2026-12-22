package com.fitpilot.fitness.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.data.local.WorkoutPlanEntity
import com.fitpilot.fitness.data.repository.FitPilotRepository
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.*
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.sensors.StepSensorReading
import com.fitpilot.fitness.sensors.StepSensorStatus
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*
import kotlinx.coroutines.delay
import org.json.JSONArray
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutsScreen(
    snapshot: FitPilotSnapshot,
    stepReading: StepSensorReading,
    repo: FitPilotRepository,
    strings: Str,
    scheduleApproved: Boolean = false,
    initialPlanToRun: WorkoutPlanEntity? = null,
    onConsumeInitialPlan: () -> Unit,
    initialGeneratedWorkoutToRun: PersonalizedWorkoutCardData? = null,
    onConsumeInitialGeneratedWorkout: () -> Unit = {},
    onGeneratedWorkoutProgress: (Long, List<PrescribedExercise>) -> Unit = { _, _ -> },
    onCompleteGeneratedWorkout: (PersonalizedWorkoutCardData, Int, String, Int, List<PrescribedExercise>, List<DiscomfortReportItem>) -> Unit = { _, _, _, _, _, _ -> },
    onSavePlan: (Long?, String, String, String, String, Int, List<String>) -> Unit,
    onDuplicatePlan: (WorkoutPlanEntity) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onSaveSchedule: (String) -> Unit,
    onCompleteWorkout: (Long, String, String, String, Int, String, Int, String) -> Unit,
    onLogCardio: (String, Int, Int) -> Unit,
    onAskFito: (String) -> Unit
) {
    val isFa = strings.isFa
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=Plans, 1=Library, 2=Yoga, 3=Cardio, 4=History
    var tutorialExercise by remember { mutableStateOf<ExerciseItem?>(null) }
    var activePlan by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var activeGeneratedWorkout by remember { mutableStateOf<PersonalizedWorkoutCardData?>(null) }
    var detailsPlan by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var editingPlan by remember { mutableStateOf<WorkoutPlanEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialPlanToRun) {
        if (initialPlanToRun != null) {
            activeGeneratedWorkout = null
            activePlan = initialPlanToRun
            onConsumeInitialPlan()
        }
    }

    LaunchedEffect(initialGeneratedWorkoutToRun) {
        if (initialGeneratedWorkoutToRun != null) {
            activeGeneratedWorkout = initialGeneratedWorkoutToRun
            activePlan = initialGeneratedWorkoutToRun.toWorkoutPlanEntity()
            onConsumeInitialGeneratedWorkout()
        }
    }

    if (activePlan != null) {
        BackHandler {
            activePlan = null
            activeGeneratedWorkout = null
        }
        ActiveWorkoutScreen(
            plan = activePlan!!,
            snapshot = snapshot,
            repo = repo,
            strings = strings,
            onOpenTutorial = { tutorialExercise = it },
            onCancel = {
                activePlan = null
                activeGeneratedWorkout = null
            },
            onFinish = { durationSec, setsJson, fatigue, rescheduled ->
                val p = activePlan!!
                onCompleteWorkout(p.id, p.titleFa, p.titleEn, p.category, durationSec, setsJson, fatigue, rescheduled)
                activePlan = null
                activeGeneratedWorkout = null
            },
            generatedWorkout = activeGeneratedWorkout,
            onGeneratedProgress = { exProgress ->
                activeGeneratedWorkout?.let { onGeneratedWorkoutProgress(it.id, exProgress) }
            },
            onFinishGenerated = { durationSec, setsJson, fatigue, exProgress, discomforts ->
                val gw = activeGeneratedWorkout
                if (gw != null) {
                    onCompleteGeneratedWorkout(gw, durationSec, setsJson, fatigue, exProgress, discomforts)
                }
                activePlan = null
                activeGeneratedWorkout = null
            },
            onAskFitoDiscomfort = { prompt ->
                onAskFito(prompt)
            }
        )
        if (tutorialExercise != null) {
            ExerciseTutorialDialog(
                exercise = tutorialExercise!!,
                isFa = isFa,
                onDismiss = { tutorialExercise = null }
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasOffWhite)
    ) {
        SecondaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = SurfaceWhite,
            contentColor = PrimaryBlue,
            edgePadding = 12.dp
        ) {
            val tabs = if (isFa) listOf("برنامه‌ها", "حرکات", "یوگا", "کاردیو و گام", "تاریخچه")
            else listOf("Plans", "Exercises", "Yoga", "Cardio & Steps", "History")
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        ResponsiveContentContainer(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                0 -> PlansTab(
                    snapshot = snapshot,
                    isFa = isFa,
                    strings = strings,
                    scheduleApproved = scheduleApproved,
                    onStartPlan = { activePlan = it },
                    onInspectPlan = { detailsPlan = it },
                    onCreatePlan = { editingPlan = null; showCreateDialog = true },
                    onEditPlan = { editingPlan = it; showCreateDialog = true },
                    onDuplicatePlan = onDuplicatePlan,
                    onDeletePlan = onDeletePlan,
                    onSaveSchedule = onSaveSchedule,
                    onAskFito = onAskFito
                )
                1 -> ExercisesLibraryTab(
                    snapshot = snapshot,
                    repo = repo,
                    strings = strings,
                    onSelectExercise = { tutorialExercise = it }
                )
                2 -> YogaTab(
                    snapshot = snapshot,
                    isFa = isFa,
                    onStartYogaPlan = { activePlan = it },
                    onInspectPose = { tutorialExercise = it }
                )
                3 -> CardioAndStepsTab(
                    snapshot = snapshot,
                    stepReading = stepReading,
                    isFa = isFa,
                    onLogCardio = onLogCardio
                )
                4 -> HistoryTab(
                    snapshot = snapshot,
                    isFa = isFa,
                    onExplorePlans = { selectedTab = 0 }
                )
            }
        }
    }

    if (tutorialExercise != null) {
        ExerciseTutorialDialog(
            exercise = tutorialExercise!!,
            isFa = isFa,
            onDismiss = { tutorialExercise = null }
        )
    }

    if (detailsPlan != null) {
        DailyWorkoutDetailsDialog(
            plan = detailsPlan!!,
            isFa = isFa,
            onDismiss = { detailsPlan = null },
            onStartWorkout = {
                val p = detailsPlan!!
                detailsPlan = null
                activePlan = p
            },
            onInspectExercise = { ex ->
                tutorialExercise = ex
            }
        )
    }

    if (showCreateDialog) {
        PlanEditorDialog(
            existing = editingPlan,
            isFa = isFa,
            onDismiss = { showCreateDialog = false },
            onSave = { id, titleFa, titleEn, cat, diff, mins, exIds ->
                onSavePlan(id, titleFa, titleEn, cat, diff, mins, exIds)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun PlansTab(
    snapshot: FitPilotSnapshot,
    isFa: Boolean,
    strings: Str,
    scheduleApproved: Boolean,
    onStartPlan: (WorkoutPlanEntity) -> Unit,
    onInspectPlan: (WorkoutPlanEntity) -> Unit,
    onCreatePlan: () -> Unit,
    onEditPlan: (WorkoutPlanEntity) -> Unit,
    onDuplicatePlan: (WorkoutPlanEntity) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onSaveSchedule: (String) -> Unit,
    onAskFito: (String) -> Unit
) {
    val profile = snapshot.profile
    var showSwapDialog by remember { mutableStateOf(false) }
    var selectedWeekday by remember { mutableIntStateOf(((Calendar.getInstance().get(Calendar.DAY_OF_WEEK) % 7) + 1)) }
    var expandedPlanId by rememberSaveable { mutableStateOf<Long?>(snapshot.workoutPlans.firstOrNull()?.id) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartFitChip(
                    label = strings.noEquipmentBadge,
                    containerColor = PrimaryBlueSoft,
                    contentColor = PrimaryBlueDeep,
                    icon = Icons.Default.Home
                )
                GordolDarkPillButton(
                    text = strings.createPlan,
                    icon = Icons.Default.Add,
                    onClick = onCreatePlan,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("create_plan_button")
                )
            }
        }

        item {
            SerpentineWeeklyRouteCard(
                selectedDay = selectedWeekday,
                logs = snapshot.workoutLogs,
                todayEpochDay = snapshot.todayEpochDay,
                isFa = isFa,
                onSelectDay = { selectedWeekday = it },
                onStartSelectedDay = {
                    val dayPlan = snapshot.workoutPlans.firstOrNull { plan ->
                        plan.scheduledDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.contains(selectedWeekday)
                    } ?: snapshot.workoutPlans.firstOrNull()
                    if (dayPlan != null) onInspectPlan(dayPlan)
                }
            )
        }

        item {
            val dayPlans = snapshot.workoutPlans.filter { plan ->
                plan.scheduledDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.contains(selectedWeekday)
            }
            FitPilotCard {
                FitPilotSectionHeader(
                    title = if (isFa) "تمرین‌های این روز" else "Sessions for this day",
                    icon = Icons.Default.EventAvailable,
                    tint = PrimaryBlue,
                    trailing = {
                        TextButton(onClick = {
                            onAskFito(
                                if (isFa) "برنامه تمرین روز شماره $selectedWeekday را با توجه به وضعیت ایمنی، انرژی و زمان در دسترسم بررسی و در صورت نیاز سبک‌تر کن."
                                else "Review my workout for weekday $selectedWeekday against my safety context, energy, and available time; make it lighter if needed."
                            )
                        }) {
                            Text(if (isFa) "پرسش از فیتو" else "Ask Fito")
                        }
                    }
                )
                if (dayPlans.isEmpty()) {
                    Text(
                        text = if (isFa) "برای این روز برنامه‌ای تعیین نشده؛ می‌توانی روز دیگری را انتخاب کنی یا برنامه بسازی." else "No session is scheduled for this day. Choose another day or create a plan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedNavyText
                    )
                } else {
                    dayPlans.forEach { plan ->
                        val exercises = plan.exerciseIdsCsv.split(",").mapNotNull { ExerciseCatalog.findById(it.trim()) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(BackgroundLight)
                                .clickable { expandedPlanId = if (expandedPlanId == plan.id) null else plan.id }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(12.dp), color = PrimaryBlueSoft) {
                                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.padding(10.dp).size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(if (isFa) plan.titleFa else plan.titleEn, fontWeight = FontWeight.SemiBold, color = DarkNavyText)
                                Text(
                                    text = if (isFa) "${exercises.size} حرکت • ${plan.durationMinutes} دقیقه • ${plan.difficulty}" else "${exercises.size} exercises • ${plan.durationMinutes} min • ${plan.difficulty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedNavyText
                                )
                            }
                            Icon(if (expandedPlanId == plan.id) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = PrimaryBlue)
                        }
                        if (expandedPlanId == plan.id) {
                            Column(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                exercises.forEachIndexed { index, exercise ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = SurfaceBlueTint) {
                                            Text("${index + 1}", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = PrimaryBlue, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(if (isFa) exercise.nameFa else exercise.nameEn, color = DarkNavyText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = if (exercise.isTimedSeconds) "${exercise.defaultRepsOrSec} ${if (isFa) "ثانیه" else "sec"} × ${exercise.defaultSets}" else "${exercise.defaultRepsOrSec} × ${exercise.defaultSets} ${if (isFa) "ست" else "sets"}",
                                                color = MutedNavyText,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = { onStartPlan(plan) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_day_plan_${plan.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isFa) "شروع این جلسه" else "Start this session")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fito Proposed Weekly Schedule (approve, edit/swap days guilt-free)
        if (profile != null && profile.approvedWeeklyScheduleJson.isNotBlank()) {
            item {
                val arr = remember(profile.approvedWeeklyScheduleJson) {
                    try { JSONArray(profile.approvedWeeklyScheduleJson) } catch (_: Exception) { JSONArray() }
                }
                FitPilotCard {
                    FitPilotSectionHeader(
                        title = if (isFa) "برنامه هفتگی پیشنهادی فیتو" else "Fito's Weekly Schedule",
                        icon = Icons.Default.CalendarMonth,
                        tint = PrimaryBlue,
                        trailing = {
                            TextButton(onClick = {
                                onAskFito(
                                    if (isFa) "برنامه هفتگی تمرین من را بر اساس انرژی و زمانم بازبینی کن."
                                    else "Adjust my weekly schedule based on my energy and time."
                                )
                            }) {
                                Text(if (isFa) "تنظیم با فیتو" else "Ask Fito")
                            }
                        }
                    )

                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(BackgroundLight)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFa) obj.optString("labelFa") else obj.optString("labelEn"),
                                style = MaterialTheme.typography.labelMedium,
                                color = PrimaryBlue
                            )
                            Text(
                                text = if (isFa) obj.optString("focusFa") else obj.optString("focusEn"),
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkNavyText
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onSaveSchedule(profile.approvedWeeklyScheduleJson) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("approve_schedule_btn")
                        ) {
                            Text(
                                if (scheduleApproved) {
                                    if (isFa) "تأیید شد ✓" else "Approved ✓"
                                } else {
                                    if (isFa) "تأیید هفته" else "Approve"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = { showSwapDialog = true },
                            enabled = arr.length() >= 2,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reschedule_days_btn")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFa) "جابه‌جایی روز" else "Swap Days")
                        }
                    }

                    FitPilotStatusBanner(
                        tone = BannerTone.SUCCESS,
                        message = if (isFa)
                            "روزهای استراحت یا تمرین‌های جابه‌جاشده هرگز XP کم نمی‌کنند."
                        else
                            "Rest days and rescheduled sessions never reduce XP."
                    )
                }

                if (showSwapDialog && arr.length() >= 2) {
                    WeeklyScheduleSwapDialog(
                        scheduleArray = arr,
                        isFa = isFa,
                        onDismiss = { showSwapDialog = false },
                        onApplySwapped = { updatedJson ->
                            showSwapDialog = false
                            onSaveSchedule(updatedJson)
                        }
                    )
                }
            }
        }

        if (snapshot.workoutPlans.isEmpty()) {
            item {
                FitPilotEmptyState(
                    icon = Icons.Default.FitnessCenter,
                    title = if (isFa) "هنوز برنامه‌ای وجود ندارد" else "No Workout Plans Yet",
                    message = if (isFa) "اولین برنامه تمرین خانگی بدون وسیله خود را بسازید." else "Create your first equipment-free home workout plan.",
                    actionLabel = strings.createPlan,
                    onAction = onCreatePlan
                )
            }
        } else {
            items(snapshot.workoutPlans, key = { it.id }) { plan ->
                FitPilotCard(
                    modifier = Modifier.clickable { onInspectPlan(plan) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isFa) plan.titleFa else plan.titleEn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DarkNavyText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmartFitChip(
                                    label = "${plan.durationMinutes} ${if (isFa) "دقیقه" else "min"}",
                                    icon = Icons.Default.Schedule
                                )
                                SmartFitChip(
                                    label = plan.difficulty,
                                    containerColor = BackgroundSubtle,
                                    contentColor = MutedNavyText
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { onDuplicatePlan(plan) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = PrimaryBlue)
                            }
                            if (plan.isCustom) {
                                IconButton(onClick = { onEditPlan(plan) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = SecondaryPurple)
                                }
                                IconButton(onClick = { onDeletePlan(plan.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = RedDanger)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onInspectPlan(plan) },
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFa) "جزئیات" else "Details")
                        }
                        Button(
                            onClick = { onStartPlan(plan) },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("start_plan_${plan.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.startWorkout)
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun WeeklyWorkoutJourney(
    selectedDay: Int,
    logs: List<com.fitpilot.fitness.data.local.WorkoutLogEntity>,
    todayEpochDay: Long,
    isFa: Boolean,
    onSelectDay: (Int) -> Unit
) {
    val todayCalendar = remember(todayEpochDay) { Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() } }
    val todayWeekIndex = remember(todayCalendar) { (todayCalendar.get(Calendar.DAY_OF_WEEK) % 7) + 1 }
    val labels = if (isFa) listOf("ش", "ی", "د", "س", "چ", "پ", "ج") else listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
    FitPilotCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (isFa) "مسیر تمرینی هفته" else "Your weekly workout path", style = MaterialTheme.typography.titleMedium, color = DarkNavyText, fontWeight = FontWeight.Bold)
                Text(if (isFa) "قدم‌به‌قدم تا هدف" else "One session at a time", style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
            }
            Icon(Icons.Default.Route, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            (1..7).forEach { day ->
                val dayEpoch = todayEpochDay + (day - todayWeekIndex)
                val completed = logs.any { it.epochDay == dayEpoch }
                val isToday = day == todayWeekIndex
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clickable { onSelectDay(day) }) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = when {
                            completed -> GreenSuccess
                            selectedDay == day -> PrimaryBlue
                            else -> SurfaceBlueTint
                        },
                        border = if (selectedDay == day && !completed) androidx.compose.foundation.BorderStroke(2.dp, PrimaryBlueLight) else null
                    ) {
                        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (completed) Icons.Default.Check else if (isToday) Icons.Default.RadioButtonChecked else Icons.Default.FiberManualRecord,
                                contentDescription = null,
                                tint = if (completed || selectedDay == day) Color.White else MutedNavyText,
                                modifier = Modifier.size(if (completed || isToday) 18.dp else 10.dp)
                            )
                        }
                    }
                    Text(labels[day - 1], style = MaterialTheme.typography.labelMedium, color = if (selectedDay == day) PrimaryBlue else MutedNavyText, fontWeight = if (selectedDay == day) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun ExercisesLibraryTab(
    snapshot: FitPilotSnapshot,
    repo: FitPilotRepository,
    strings: Str,
    onSelectExercise: (ExerciseItem) -> Unit
) {
    val isFa = strings.isFa
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<WorkoutCategory?>(null) }
    val searched = remember(query, selectedCategory) {
        ExerciseCatalog.searchNatural(query).filter { selectedCategory == null || it.category == selectedCategory }
    }
    val (safeList, pausedList) = remember(searched, snapshot.activeInjuries) {
        repo.filterSafeExercises(searched, snapshot.activeInjuries)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                placeholder = { Text(strings.searchPersianHint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exercise_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text(if (isFa) "همه" else "All") }
                    )
                }
                items(WorkoutCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(if (isFa) cat.titleFa else cat.titleEn) }
                    )
                }
            }
        }

        if (pausedList.isNotEmpty()) {
            item {
                FitPilotStatusBanner(
                    tone = BannerTone.WARNING,
                    message = if (isFa)
                        "${pausedList.size} حرکت به‌دلیل درد/آسیب ثبت‌شده موقتاً متوقف شدند."
                    else
                        "${pausedList.size} exercises paused due to active reported pain."
                )
            }
        }

        if (safeList.isEmpty()) {
            item {
                FitPilotEmptyState(
                    icon = Icons.Default.SearchOff,
                    title = if (isFa) "حرکتی پیدا نشد" else "No Matching Exercises",
                    message = if (isFa) "عبارت جست‌وجو یا فیلتر دسته‌بندی را تغییر دهید." else "Try adjusting your search phrase or category filter.",
                    actionLabel = if (isFa) "نمایش همه" else "Reset Filters",
                    onAction = { query = ""; selectedCategory = null }
                )
            }
        } else {
            items(safeList, key = { it.id }) { ex ->
                FitPilotCard(
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .clickable { onSelectExercise(ex) }
                        .testTag("exercise_card_${ex.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PrimaryBlueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FitnessCenter,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isFa) ex.nameFa else ex.nameEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DarkNavyText
                            )
                            Text(
                                text = if (isFa) ex.targetMusclesFa else ex.targetMusclesEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedNavyText
                            )
                            SmartFitChip(
                                label = if (ex.isTimedSeconds) "${ex.defaultSets} × ${ex.defaultRepsOrSec}s" else "${ex.defaultSets} × ${ex.defaultRepsOrSec}",
                                containerColor = BackgroundSubtle,
                                contentColor = PrimaryBlueDeep
                            )
                        }
                        AssistChip(
                            onClick = { onSelectExercise(ex) },
                            label = { Text(if (isFa) "آموزش" else "Guide") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YogaTab(
    snapshot: FitPilotSnapshot,
    isFa: Boolean,
    onStartYogaPlan: (WorkoutPlanEntity) -> Unit,
    onInspectPose: (ExerciseItem) -> Unit
) {
    val yogaExercises = remember {
        ExerciseCatalog.all.filter {
            it.category == WorkoutCategory.YOGA || it.category == WorkoutCategory.STRETCHING
        }
    }
    val yogaPlans = snapshot.workoutPlans.filter { it.category == "YOGA" || it.category == "LIGHT" }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FitPilotCard(
                containerColor = SecondaryPurpleSoft,
                borderColor = SecondaryPurple.copy(alpha = 0.28f)
            ) {
                FitPilotSectionHeader(
                    title = if (isFa) "استودیو یوگا و انعطاف اسمارت‌فیت" else "SmartFit Yoga & Mobility Studio",
                    icon = Icons.Default.SelfImprovement,
                    tint = SecondaryPurple
                )
                Text(
                    text = if (isFa)
                        "جلسات سطح‌بندی‌شده از مبتدی تا پیشرفته با تمرکز بر تنفس، آرامش ستون فقرات و فرم ایمن."
                    else
                        "Beginner-to-advanced flows focused on breath guidance, posture safety, and calm recovery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkNavyText
                )
            }
        }

        items(yogaPlans, key = { it.id }) { plan ->
            FitPilotCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isFa) plan.titleFa else plan.titleEn, style = MaterialTheme.typography.titleSmall, color = DarkNavyText)
                        Text("${plan.durationMinutes}m • ${plan.difficulty}", style = MaterialTheme.typography.bodySmall, color = MutedNavyText)
                    }
                    Button(
                        onClick = { onStartYogaPlan(plan) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (isFa) "شروع" else "Start")
                    }
                }
            }
        }

        items(yogaExercises, key = { it.id }) { pose ->
            FitPilotCard(
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.clickable { onInspectPose(pose) }
            ) {
                Text(if (isFa) pose.nameFa else pose.nameEn, style = MaterialTheme.typography.titleSmall, color = DarkNavyText)
                Text(if (isFa) pose.breathingFa else pose.breathingEn, style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
            }
        }
    }
}

@Composable
private fun CardioAndStepsTab(
    snapshot: FitPilotSnapshot,
    stepReading: StepSensorReading,
    isFa: Boolean,
    onLogCardio: (String, Int, Int) -> Unit
) {
    var selectedCardio by remember { mutableStateOf(CardioActivity.WALKING) }
    var running by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    val weightKg = snapshot.measurements.weightKg ?: 70f

    LaunchedEffect(running) {
        while (running) {
            delay(1000L)
            seconds += 1
        }
    }

    val minutes = (seconds / 60).coerceAtLeast(if (seconds > 0) 1 else 0)
    val estCalories = selectedCardio.estimateCalories(minutes, weightKg)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FitPilotCard {
                FitPilotSectionHeader(
                    title = if (isFa) "گام‌شمار خودکار (بدون GPS)" else "Automatic Step Counter (No GPS)",
                    icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                    tint = PrimaryBlue
                )
                when (stepReading.status) {
                    StepSensorStatus.ACTIVE -> Text(
                        text = "${snapshot.todayActivity.steps} ${if (isFa) "گام ثبت‌شده امروز" else "steps today"}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = PrimaryBlue
                    )
                    StepSensorStatus.PERMISSION_REQUIRED -> FitPilotStatusBanner(
                        tone = BannerTone.WARNING,
                        message = if (isFa) "برای شمارش خودکار گام‌ها، دسترسی ACTIVITY_RECOGNITION را از صفحه خانه فعال کنید."
                        else "Grant ACTIVITY_RECOGNITION from Home to track real sensor steps."
                    )
                    StepSensorStatus.SENSOR_UNAVAILABLE -> FitPilotStatusBanner(
                        tone = BannerTone.INFO,
                        message = if (isFa) "سنسور سخت‌افزاری گام‌شمار روی این دستگاه موجود نیست (تعداد گام جعلی ساخته نمی‌شود)."
                        else "Hardware step sensor unavailable on this device (no simulated steps used)."
                    )
                }
            }
        }

        item {
            FitPilotCard {
                FitPilotSectionHeader(
                    title = if (isFa) "تایمر کاردیو و کالری تخمینی" else "Cardio Session Timer & Est. Calories",
                    icon = Icons.Default.Timer,
                    tint = SecondaryPurple
                )
                CardioActivity.entries.forEach { act ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedCardio = act }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedCardio == act, onClick = { selectedCardio = act })
                        Text(if (isFa) act.titleFa else act.titleEn, style = MaterialTheme.typography.bodyMedium, color = DarkNavyText)
                    }
                }

                Surface(
                    color = PrimaryBlueSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "%02d:%02d  •  ~%d kcal".format(seconds / 60, seconds % 60, estCalories),
                        style = MaterialTheme.typography.headlineSmall,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { running = !running },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(if (running) (if (isFa) "توقف" else "Pause") else (if (isFa) "شروع" else "Start"))
                    }
                    OutlinedButton(
                        onClick = {
                            running = false
                            if (seconds > 0) {
                                onLogCardio(
                                    if (isFa) selectedCardio.titleFa else selectedCardio.titleEn,
                                    minutes.coerceAtLeast(1),
                                    estCalories.coerceAtLeast(5)
                                )
                                seconds = 0
                            }
                        },
                        enabled = seconds > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(if (isFa) "ذخیره جلسه" else "Save Session")
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTab(
    snapshot: FitPilotSnapshot,
    isFa: Boolean,
    onExplorePlans: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (snapshot.workoutLogs.isEmpty()) {
            item {
                FitPilotEmptyState(
                    icon = Icons.Default.History,
                    title = if (isFa) "تاریخچه تمرین خالی است" else "No Completed Workouts Yet",
                    message = if (isFa) "با تکمیل اولین تمرین +۴۵ XP دریافت کنید!"
                    else "Complete your first session to earn +45 XP!",
                    actionLabel = if (isFa) "مشاهده برنامه‌ها" else "Browse Plans",
                    onAction = onExplorePlans
                )
            }
        }
        items(snapshot.workoutLogs, key = { it.id }) { log ->
            val durationLabel = if (log.durationSeconds < 60) "${log.durationSeconds}s" else "${log.durationSeconds / 60}m"
            FitPilotCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isFa) log.titleFa else log.titleEn, style = MaterialTheme.typography.titleSmall, color = DarkNavyText)
                        Text(
                            text = "$durationLabel • ~${log.estimatedCalories} kcal • Fatigue ${log.perceivedFatigue}/5",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedNavyText
                        )
                    }
                    Surface(color = GreenSuccessSoft, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            "+${log.xpAwarded} XP",
                            style = MaterialTheme.typography.labelMedium,
                            color = GreenSuccess,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyScheduleSwapDialog(
    scheduleArray: JSONArray,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onApplySwapped: (String) -> Unit
) {
    var firstIdx by remember { mutableIntStateOf(0) }
    var secondIdx by remember { mutableIntStateOf(1.coerceAtMost(scheduleArray.length() - 1)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isFa) "جابه‌جایی روزهای هفته" else "Reschedule / Swap Days") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isFa)
                        "دو روز را برای جابه‌جایی تمرکز تمرین انتخاب کنید (بدون هیچ جریمه XP):"
                    else
                        "Pick two days to swap workout focus cleanly (zero XP penalty):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedNavyText
                )
                Text(if (isFa) "روز اول:" else "First Day:", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(scheduleArray.length()) { idx ->
                        val obj = scheduleArray.getJSONObject(idx)
                        FilterChip(
                            selected = firstIdx == idx,
                            onClick = { firstIdx = idx },
                            label = { Text(if (isFa) obj.optString("labelFa") else obj.optString("labelEn")) }
                        )
                    }
                }
                Text(if (isFa) "روز دوم:" else "Second Day:", style = MaterialTheme.typography.labelLarge, color = SecondaryPurple)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(scheduleArray.length()) { idx ->
                        val obj = scheduleArray.getJSONObject(idx)
                        FilterChip(
                            selected = secondIdx == idx,
                            onClick = { secondIdx = idx },
                            label = { Text(if (isFa) obj.optString("labelFa") else obj.optString("labelEn")) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val copy = JSONArray(scheduleArray.toString())
                    if (firstIdx != secondIdx && firstIdx in 0 until copy.length() && secondIdx in 0 until copy.length()) {
                        val a = copy.getJSONObject(firstIdx)
                        val b = copy.getJSONObject(secondIdx)
                        val tmpFa = a.optString("focusFa")
                        val tmpEn = a.optString("focusEn")
                        val tmpCat = a.optString("planCategory")
                        a.put("focusFa", b.optString("focusFa"))
                        a.put("focusEn", b.optString("focusEn"))
                        a.put("planCategory", b.optString("planCategory"))
                        b.put("focusFa", tmpFa)
                        b.put("focusEn", tmpEn)
                        b.put("planCategory", tmpCat)
                    }
                    onApplySwapped(copy.toString())
                }
            ) {
                Text(if (isFa) "اعمال جابه‌جایی" else "Apply Swap")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isFa) "انصراف" else "Cancel") }
        }
    )
}
