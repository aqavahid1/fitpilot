package com.fitpilot.fitness.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.fitness.data.local.WorkoutPlanEntity
import com.fitpilot.fitness.data.repository.FitPilotRepository
import com.fitpilot.fitness.data.repository.FitPilotSnapshot
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.domain.ExerciseItem
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.i18n.Str
import com.fitpilot.fitness.sensors.StepSensorReading
import com.fitpilot.fitness.sensors.StepSensorStatus
import com.fitpilot.fitness.ui.WorkoutGenerationState
import com.fitpilot.fitness.ui.components.*
import com.fitpilot.fitness.ui.theme.*

@Composable
fun HomeScreen(
    snapshot: FitPilotSnapshot,
    stepReading: StepSensorReading,
    repo: FitPilotRepository,
    strings: Str,
    isGymMode: Boolean = false,
    activeGeneratedWorkout: PersonalizedWorkoutCardData? = null,
    workoutGenerationState: WorkoutGenerationState = WorkoutGenerationState.Idle,
    onGenerateFitoWorkout: () -> Unit = {},
    onStartGeneratedWorkout: (PersonalizedWorkoutCardData) -> Unit = {},
    onStartWorkout: (WorkoutPlanEntity) -> Unit,
    onQuickWater: (Int) -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenFitoCoach: () -> Unit,
    onOpenChallenges: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenRoute: () -> Unit = {},
    onStepPermissionGranted: () -> Unit
) {
    val profile = snapshot.profile ?: return
    val isFa = strings.isFa
    var inspectedExercise by remember { mutableStateOf<ExerciseItem?>(null) }

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> if (granted) onStepPermissionGranted() }
    )

    val todayWorkout = remember(snapshot.workoutPlans, isGymMode) {
        if (isGymMode) {
            snapshot.workoutPlans.firstOrNull { it.category == "STRENGTH" } ?: snapshot.workoutPlans.firstOrNull()
        } else {
            snapshot.workoutPlans.firstOrNull()
        }
    }

    val weekStartDay = snapshot.todayEpochDay - 6
    val weeklyLogsCount = snapshot.workoutLogs.count { it.epochDay >= weekStartDay }
    val weeklyGoalSessions = 3
    val weeklyProgress = (weeklyLogsCount.toFloat() / weeklyGoalSessions).coerceIn(0f, 1f)
    val programDay = ((snapshot.workoutLogs.size % 30) + 1)

    var selectedFocusChip by remember { mutableStateOf("ALL") }
    val focusChips = if (isFa) {
        listOf("ALL" to "همه", "CORE" to "شکم", "STRENGTH" to "بالاتنه و پا", "YOGA" to "انعطاف", "CARDIO" to "چربی‌سوزی")
    } else {
        listOf("ALL" to "All", "CORE" to "Core", "STRENGTH" to "Full Body", "YOGA" to "Mobility", "CARDIO" to "Cardio")
    }

    val filteredPlans = remember(snapshot.workoutPlans, selectedFocusChip) {
        if (selectedFocusChip == "ALL") snapshot.workoutPlans
        else snapshot.workoutPlans.filter { it.category.equals(selectedFocusChip, ignoreCase = true) }
            .ifEmpty { snapshot.workoutPlans }
    }

    val (safeRecommended, _) = remember(snapshot.activeInjuries) {
        repo.filterSafeExercises(ExerciseCatalog.all, snapshot.activeInjuries)
    }

    ResponsiveContentContainer(modifier = Modifier.background(CanvasOffWhite)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. PROMINENT FITO PERSONALIZED WORKOUT CARD (live animated 3D previews for every exercise)
            item {
                FitoPersonalizedWorkoutCard(
                    workout = activeGeneratedWorkout,
                    generationState = workoutGenerationState,
                    isFa = isFa,
                    isGymMode = isGymMode,
                    onGenerateWorkout = onGenerateFitoWorkout,
                    onStartWorkout = onStartGeneratedWorkout,
                    onInspectExercise = { ex -> inspectedExercise = ex }
                )
            }

            // 1b. Balanced Bento Row: Streak & Weekly Goal Ring (+ Quick Today Plan when no Fito card yet)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeGeneratedWorkout == null && todayWorkout != null) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SurfaceWhite,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                                .clickable { onStartWorkout(todayWorkout) }
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                SmartFitChip(
                                    label = "${toLocaleDigits(todayWorkout.durationMinutes, isFa)} ${if (isFa) "دقیقه" else "min"}",
                                    containerColor = PrimaryBlueSoft,
                                    contentColor = PrimaryBlueDeep
                                )
                                Text(
                                    text = if (isFa) todayWorkout.titleFa else todayWorkout.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                GordolDarkPillButton(
                                    text = if (isFa) "شروع سریع" else "Quick Start",
                                    icon = Icons.Default.PlayArrow,
                                    onClick = { onStartWorkout(todayWorkout) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("home_start_today_workout")
                                )
                            }
                        }
                    }

                    // Streak card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = SurfaceWhite,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, BorderBlueTint),
                        modifier = Modifier.weight(1f).fillMaxHeight().clickable(onClick = onOpenRoute)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isFa) "پیوستگی" else "Streak",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedNavyText
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = toLocaleDigits(profile.currentStreakDays, isFa),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText
                                )
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = OrangeWarning,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = if (isFa) "روز ${toLocaleDigits(programDay, true)} از ۳۰" else "Day $programDay of 30",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedNavyText
                            )
                        }
                    }

                    // Weekly Goal mini ring card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = SurfaceWhite,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, BorderBlueTint),
                        modifier = Modifier.weight(1f).fillMaxHeight().clickable(onClick = onOpenReports)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isFa) "هدف هفتگی" else "Weekly",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedNavyText
                            )
                            GordolMiniProgressRing(
                                progress = weeklyProgress,
                                ringColor = PrimaryBlue,
                                trackColor = DividerSoft,
                                sizeDp = 52.dp,
                                strokeWidthDp = 5.dp
                            ) {
                                Text(
                                    text = "${toLocaleDigits(weeklyLogsCount, isFa)}/${toLocaleDigits(weeklyGoalSessions, isFa)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText
                                )
                            }
                        }
                    }
                }
            }

            // Optional step permission banner if needed
            if (stepReading.status == StepSensorStatus.PERMISSION_REQUIRED) {
                item {
                    Surface(
                        color = OrangeWarningSoft,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isFa) "برای شمارش واقعی گام‌ها مجوز فعالیت بده." else "Allow activity access for real step tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkNavyText,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                }
                            }) {
                                Text(if (isFa) "فعال‌سازی" else "Allow")
                            }
                        }
                    }
                }
            }

            // 2. Your Programs Pastel Carousel
            item {
                HomeSectionTitle(
                    title = if (isFa) "برنامه‌های تو" else "Your Programs",
                    actionLabel = if (isFa) "مسیر هفته" else "Route",
                    onAction = onOpenRoute
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val palette = listOf(PastelLavender, PastelSky, PastelIce)
                    snapshot.workoutPlans.take(4).forEachIndexed { idx, plan ->
                        PastelProgramCard(
                            title = if (isFa) plan.titleFa else plan.titleEn,
                            meta = "${toLocaleDigits(plan.durationMinutes, isFa)} ${if (isFa) "دقیقه" else "min"} • ${plan.difficulty}",
                            bgColor = palette[idx % palette.size],
                            icon = when (plan.category) {
                                "YOGA", "LIGHT" -> Icons.Default.SelfImprovement
                                "CARDIO" -> Icons.Default.DirectionsRun
                                else -> Icons.Default.FitnessCenter
                            },
                            ctaLabel = if (isFa) "شروع" else "Start",
                            onClick = { onStartWorkout(plan) }
                        )
                    }
                }
            }

            // 3. 30-Day Challenges Pastel Carousel
            item {
                HomeSectionTitle(
                    title = if (isFa) "چالش‌های ۳۰ روزه" else "30-Day Challenges",
                    actionLabel = if (isFa) "آمار" else "Stats",
                    onAction = onOpenChallenges
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    snapshot.challenges.take(4).forEachIndexed { idx, ch ->
                        val bg = if (idx % 2 == 0) PastelIce else PastelLavender
                        val ratio = (ch.currentCount.toFloat() / ch.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = bg,
                            modifier = Modifier.width(214.dp).clickable(onClick = onOpenChallenges)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SmartFitChip(
                                        label = "+${toLocaleDigits(ch.xpReward, isFa)} XP",
                                        containerColor = SurfaceWhite,
                                        contentColor = PrimaryBlue
                                    )
                                    Text(
                                        text = "${toLocaleDigits(ch.currentCount, isFa)}/${toLocaleDigits(ch.targetCount, isFa)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkNavyText
                                    )
                                }
                                Text(
                                    text = if (isFa) ch.titleFa else ch.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText,
                                    maxLines = 2
                                )
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                                    color = PrimaryBlue,
                                    trackColor = SurfaceWhite
                                )
                            }
                        }
                    }
                }
            }

            // 4. Body Focus Filter Chips + Horizontal Plan Cards
            item {
                HomeSectionTitle(title = if (isFa) "تمرکز روی بدن" else "Focus by Area")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    focusChips.forEach { (id, lbl) ->
                        GordolPillChipOption(
                            label = lbl,
                            selected = selectedFocusChip == id,
                            onClick = { selectedFocusChip = id }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    filteredPlans.take(4).forEach { plan ->
                        val exCount = plan.exerciseIdsCsv.split(",").count { it.isNotBlank() }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderBlueTint),
                            shadowElevation = 1.dp,
                            modifier = Modifier.width(226.dp).clickable { onStartWorkout(plan) }
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(PrimaryBlueSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(22.dp))
                                    }
                                    SmartFitChip(
                                        label = "${toLocaleDigits(exCount, isFa)} ${if (isFa) "حرکت" else "moves"}",
                                        containerColor = BackgroundSubtle,
                                        contentColor = MutedNavyText
                                    )
                                }
                                Text(
                                    text = if (isFa) plan.titleFa else plan.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${toLocaleDigits(plan.durationMinutes, isFa)} ${if (isFa) "دقیقه" else "min"} • ${if (isFa) "۳ دور" else "3 rounds"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedNavyText
                                )
                                GordolDarkPillButton(
                                    text = if (isFa) "شروع" else "Start",
                                    icon = Icons.Default.PlayArrow,
                                    onClick = { onStartWorkout(plan) },
                                    modifier = Modifier.fillMaxWidth().height(44.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Competition Arena Teaser Card (Real solo benchmarks, no fake multiplayer!)
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderBlueTint),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenChallenges)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(OrangeWarningSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = OrangeWarning, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isFa) "میدان رقابت و رکوردها" else "Arena & Personal Records",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DarkNavyText
                            )
                            Text(
                                text = if (isFa) "سطح ${toLocaleDigits(profile.level, true)} • ${toLocaleDigits(profile.xp, true)} XP — رکورد خودت رو بشکن" else "Level ${profile.level} • ${profile.xp} XP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedNavyText
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MutedNavyText)
                    }
                }
            }

            // 6. Unlocked Recovery / Corrective Cards + Quick Stretch List
            item {
                HomeSectionTitle(title = if (isFa) "الان چی بهت می‌خوره؟" else "Quick Recovery & Moves")
                Spacer(Modifier.height(10.dp))
                FitPilotCard(containerColor = SurfaceWhite, borderColor = BorderBlueTint, contentPadding = PaddingValues(14.dp)) {
                    safeRecommended.take(3).forEachIndexed { idx, ex ->
                        if (idx > 0) HorizontalDivider(color = DividerSoft)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { todayWorkout?.let(onStartWorkout) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(PastelSky),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.SelfImprovement, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFa) ex.nameFa else ex.nameEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkNavyText
                                )
                                Text(
                                    text = "${toLocaleDigits(ex.defaultSets, isFa)} × ${toLocaleDigits(ex.defaultRepsOrSec, isFa)} ${if (ex.isTimedSeconds) (if (isFa) "ثانیه" else "sec") else (if (isFa) "تکرار" else "reps")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedNavyText
                                )
                            }
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(InkDarkPill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            // 7. Fito Coach Spotlight + Quick Water / Nutrition Actions
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PastelMint,
                        modifier = Modifier.weight(1f).clickable { onQuickWater(250) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = GreenSuccess)
                            Column {
                                Text(if (isFa) "+۲۵۰ آب" else "+250 ml", fontWeight = FontWeight.Bold, color = DarkNavyText, style = MaterialTheme.typography.labelLarge)
                                Text(toLocaleDigits("${snapshot.todayWaterMl}ml", isFa), style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PastelSky,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenNutrition)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Restaurant, contentDescription = null, tint = PrimaryBlue)
                            Column {
                                Text(if (isFa) "تغذیه" else "Nutrition", fontWeight = FontWeight.Bold, color = DarkNavyText, style = MaterialTheme.typography.labelLarge)
                                Text("${toLocaleDigits(snapshot.todayCalories, isFa)} kcal", style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
                            }
                        }
                    }
                }
            }

            // 8. Fito AI Coach Card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = PrimaryBlueSoft,
                    border = BorderStroke(1.dp, BorderBlueTint),
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenFitoCoach)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FitoAnimatedAvatar(size = 58.dp, mood = FitoMood.HAPPY_WAVE, animateJumpWave = false)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isFa) "مربی هوشمند فیتو" else "Fito AI Coach",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlueDeep
                            )
                            Text(
                                text = strings.fitoGreeting(profile.name),
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkNavyText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(PrimaryBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Forum, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }

    if (inspectedExercise != null) {
        ExerciseTutorialDialog(
            exercise = inspectedExercise!!,
            isFa = isFa,
            onDismiss = { inspectedExercise = null }
        )
    }
}

@Composable
private fun HomeSectionTitle(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = DarkNavyText
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryBlue,
                modifier = Modifier.clickable(onClick = onAction).padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun PastelProgramCard(
    title: String,
    meta: String,
    bgColor: Color,
    icon: ImageVector,
    ctaLabel: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = bgColor,
        modifier = Modifier.width(204.dp).clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceWhite),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = DarkNavyText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(text = meta, style = MaterialTheme.typography.labelSmall, color = MutedNavyText)
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = SurfaceWhite
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkNavyText, modifier = Modifier.size(16.dp))
                    Text(ctaLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DarkNavyText)
                }
            }
        }
    }
}
