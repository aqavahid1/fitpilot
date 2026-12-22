package com.fitpilot.fitness.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.fitness.domain.DemoFidelityStatus
import com.fitpilot.fitness.domain.ExerciseDemoCatalog
import com.fitpilot.fitness.domain.ExerciseItem
import com.fitpilot.fitness.domain.GeneratedWorkoutSource
import com.fitpilot.fitness.domain.GeneratedWorkoutStatus
import com.fitpilot.fitness.domain.PersonalizedWorkoutCardData
import com.fitpilot.fitness.domain.PrescribedExercise
import com.fitpilot.fitness.ui.WorkoutGenerationState
import com.fitpilot.fitness.ui.theme.*

/**
 * Prominent Home screen Bento card displaying the active Fito-generated personalized workout.
 * Shows metadata, safety notes, source honesty badge, and every exercise with live animated 3D preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FitoPersonalizedWorkoutCard(
    workout: PersonalizedWorkoutCardData?,
    generationState: WorkoutGenerationState,
    isFa: Boolean,
    isGymMode: Boolean,
    onGenerateWorkout: () -> Unit,
    onStartWorkout: (PersonalizedWorkoutCardData) -> Unit,
    onInspectExercise: (ExerciseItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isGenerating = generationState is WorkoutGenerationState.Generating

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = SurfaceWhite,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, BorderBlueTint),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_fito_workout_card")
    ) {
        if (workout == null) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        FitoAnimatedAvatar(size = 52.dp, mood = FitoMood.HAPPY_WAVE, animateJumpWave = false)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isFa) "برنامه شخصی‌سازی‌شده فیتو" else "Fito Personalized Workout",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DarkNavyText
                            )
                            Text(
                                text = if (isFa) "ساخته‌شده بر اساس هدف، سطح، تجهیزات و ایمنی مفاصل شما."
                                else "Tailored to your goal, level, equipment, and joint safety.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedNavyText
                            )
                        }
                    }
                }

                if (generationState is WorkoutGenerationState.Error) {
                    FitPilotStatusBanner(tone = BannerTone.WARNING, message = generationState.message)
                }

                GordolBluePillButton(
                    text = if (isGenerating) {
                        if (isFa) "در حال طراحی برنامه..." else "Building Your Plan..."
                    } else {
                        if (isFa) "ساخت برنامه امروز با فیتو" else "Build Today's Workout with Fito"
                    },
                    icon = Icons.Default.AutoAwesome,
                    onClick = onGenerateWorkout,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("home_generate_fito_workout")
                )
            }
            return@Surface
        }

        var showAllExercises by remember(workout.id) { mutableStateOf(true) }

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top badges: status, date, honest source + regenerate action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val statusColor = when (workout.status) {
                        GeneratedWorkoutStatus.COMPLETED -> GreenSuccess
                        GeneratedWorkoutStatus.IN_PROGRESS -> OrangeWarning
                        else -> PrimaryBlue
                    }
                    SmartFitChip(
                        label = if (isFa) workout.status.labelFa else workout.status.labelEn,
                        containerColor = statusColor.copy(alpha = 0.14f),
                        contentColor = statusColor
                    )
                    SmartFitChip(
                        label = if (isFa) workout.source.badgeFa else workout.source.badgeEn,
                        containerColor = if (workout.source == GeneratedWorkoutSource.GEMINI_AI) PrimaryBlueSoft else BackgroundSubtle,
                        contentColor = if (workout.source == GeneratedWorkoutSource.GEMINI_AI) PrimaryBlueDeep else MutedNavyText
                    )
                    SmartFitChip(
                        label = workout.dateLabel,
                        containerColor = BackgroundSubtle,
                        contentColor = MutedNavyText
                    )
                }

                IconButton(
                    onClick = onGenerateWorkout,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(BackgroundSubtle)
                        .testTag("home_generate_fito_workout")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PrimaryBlue
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isFa) "بازسازی برنامه با فیتو" else "Regenerate workout with Fito",
                            tint = PrimaryBlue
                        )
                    }
                }
            }

            // Title & personalized summary with Fito avatar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FitoAnimatedAvatar(size = 50.dp, mood = FitoMood.COACHING, animateJumpWave = false)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isFa) workout.titleFa else workout.titleEn,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavyText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_fito_workout_title")
                    )
                    Text(
                        text = if (isFa) workout.summaryFa else workout.summaryEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedNavyText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Duration / Difficulty / Exercise Count strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PastelIce)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetaMiniMetric(
                    icon = Icons.Default.Schedule,
                    value = "${toLocaleDigits(workout.estimatedDurationMin, isFa)} ${if (isFa) "دقیقه" else "min"}",
                    label = if (isFa) "زمان تخمینی" else "Duration"
                )
                MetaMiniMetric(
                    icon = Icons.Default.Speed,
                    value = workout.difficulty.lowercase().replaceFirstChar { it.uppercase() },
                    label = if (isFa) "سطح" else "Level"
                )
                MetaMiniMetric(
                    icon = Icons.Default.FitnessCenter,
                    value = toLocaleDigits(workout.exercises.size, isFa),
                    label = if (isFa) "حرکت" else "Exercises"
                )
            }

            // Safety reminder banner
            val safetySummary = if (isFa) workout.safetyNotesFa else workout.safetyNotesEn
            if (safetySummary.isNotBlank()) {
                Surface(
                    color = OrangeWarningSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = OrangeWarning, modifier = Modifier.size(18.dp))
                        Text(
                            text = safetySummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkNavyText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Primary action: Start Workout (preserves existing home_start_today_workout testTag)
            GordolDarkPillButton(
                text = when (workout.status) {
                    GeneratedWorkoutStatus.IN_PROGRESS -> if (isFa) "ادامه تمرین" else "Resume Workout"
                    GeneratedWorkoutStatus.COMPLETED -> if (isFa) "تکرار این تمرین" else "Repeat Workout"
                    else -> if (isFa) "شروع تمرین" else "Start Workout"
                },
                icon = Icons.Default.PlayArrow,
                onClick = { onStartWorkout(workout) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("home_start_today_workout")
            )

            // Expand/Collapse Header for full exercise list
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAllExercises = !showAllExercises }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "تمرین‌های این برنامه (${toLocaleDigits(workout.exercises.size, true)})"
                        else "Exercises in This Plan (${workout.exercises.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavyText
                    )
                    Text(
                        text = if (isFa) DemoFidelityStatus.PROCEDURAL_ARTICULATED.badgeFa + " • برای نمای سه‌بعدی کامل لمس کنید"
                        else DemoFidelityStatus.PROCEDURAL_ARTICULATED.badgeEn + " • Tap any move for full 3D orbit",
                        fontSize = 11.sp,
                        color = MutedNavyText
                    )
                }
                Icon(
                    imageVector = if (showAllExercises) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isFa) "نمایش یا پنهان‌کردن تمرین‌ها" else "Toggle exercises list",
                    tint = PrimaryBlue
                )
            }

            AnimatedVisibility(visible = showAllExercises) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    workout.exercises.forEachIndexed { idx, prescribed ->
                        val item = prescribed.catalogItem ?: return@forEachIndexed
                        PrescribedExerciseCardRow(
                            index = idx + 1,
                            prescribed = prescribed,
                            exercise = item,
                            isFa = isFa,
                            onInspect = { onInspectExercise(item) }
                        )
                    }
                }
            }

            if (isGymMode) {
                Text(
                    text = if (isFa) "حالت باشگاه فعال است؛ می‌توانید حرکات هم‌راستا را با وزنه سبک هم اجرا کنید."
                    else "Gym mode active — you can adapt eligible moves with light external load if comfortable.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedNavyText
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrescribedExerciseCardRow(
    index: Int,
    prescribed: PrescribedExercise,
    exercise: ExerciseItem,
    isFa: Boolean,
    onInspect: () -> Unit
) {
    val spec = remember(exercise.id) { ExerciseDemoCatalog.specFor(exercise) }
    val primaryLabels = remember(exercise.id, isFa) {
        spec.primaryMuscles.take(2).joinToString(" • ") { if (isFa) it.titleFa else it.titleEn }
    }
    val volumeText = if (prescribed.isTimedSeconds) {
        if (isFa) "${toLocaleDigits(prescribed.sets, true)} ست × ${toLocaleDigits(prescribed.repsOrSec, true)} ثانیه"
        else "${prescribed.sets} × ${prescribed.repsOrSec}s"
    } else {
        if (isFa) "${toLocaleDigits(prescribed.sets, true)} ست × ${toLocaleDigits(prescribed.repsOrSec, true)} تکرار"
        else "${prescribed.sets} × ${prescribed.repsOrSec} reps"
    }
    val restText = if (isFa) "استراحت ${toLocaleDigits(prescribed.restSeconds, true)}ث" else "Rest ${prescribed.restSeconds}s"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CanvasOffWhite,
        border = BorderStroke(1.dp, BorderBlueTint),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_workout_exercise_${exercise.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Live Animated 3D Preview Thumbnail (NOT a static image!)
                ExerciseMiniAnimPreview(
                    exercise = exercise,
                    isFa = isFa,
                    onExpandFullPreview = onInspect,
                    modifier = Modifier.width(138.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onInspect),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(PrimaryBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = toLocaleDigits(index, isFa),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = if (isFa) exercise.nameFa else exercise.nameEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = DarkNavyText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SmartFitChip(
                            label = volumeText,
                            containerColor = PrimaryBlueSoft,
                            contentColor = PrimaryBlueDeep
                        )
                        SmartFitChip(
                            label = restText,
                            containerColor = SurfaceWhite,
                            contentColor = MutedNavyText
                        )
                    }

                    Text(
                        text = if (isFa) prescribed.instructionFa else prescribed.instructionEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkNavyText,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = Color(0xFFFF6B35), modifier = Modifier.size(14.dp))
                        Text(
                            text = primaryLabels,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryBlueDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (prescribed.completedSets >= prescribed.sets) {
                        SmartFitChip(
                            label = if (isFa) "انجام‌شده" else "Done",
                            containerColor = GreenSuccess.copy(alpha = 0.14f),
                            contentColor = GreenSuccess
                        )
                    }
                }
            }

            // Safety note strip
            val safetyNote = if (isFa) prescribed.safetyNoteFa else prescribed.safetyNoteEn
            if (safetyNote.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceWhite)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = OrangeWarning, modifier = Modifier.size(15.dp))
                    Text(
                        text = safetyNote,
                        fontSize = 11.sp,
                        color = MutedNavyText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaMiniMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = DarkNavyText)
        Text(label, fontSize = 10.sp, color = MutedNavyText)
    }
}
