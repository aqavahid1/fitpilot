package com.fitpilot.fitness.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpilot.fitness.domain.ExerciseDemoCatalog
import com.fitpilot.fitness.domain.ExerciseItem
import com.fitpilot.fitness.domain.MovementPhase
import com.fitpilot.fitness.domain.RecommendedCamera
import com.fitpilot.fitness.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos

/**
 * Genuine live procedural articulated 3D exercise animation preview for the Home workout card.
 * Never uses static placeholder images: renders real-time FK+IK motion for each exercise's unique PoseKey.
 * Supports play/pause, slow-motion (0.5x), repeat toggle, Front/Side camera view toggle, and start/end phase indicator.
 */
@Composable
fun ExerciseMiniAnimPreview(
    exercise: ExerciseItem,
    isFa: Boolean,
    onExpandFullPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = remember(exercise.id) { ExerciseDemoCatalog.specFor(exercise) }
    var isPlaying by remember(exercise.id) { mutableStateOf(true) }
    var isSlowMo by remember(exercise.id) { mutableStateOf(false) }
    var isRepeat by remember(exercise.id) { mutableStateOf(true) }
    var cameraAngle by remember(exercise.id) {
        mutableStateOf(
            when (spec.recommendedCamera) {
                RecommendedCamera.FRONT -> FitoCameraAngle.FRONT
                RecommendedCamera.SIDE -> FitoCameraAngle.SIDE
                RecommendedCamera.THREE_QUARTER -> FitoCameraAngle.FRONT
            }
        )
    }
    var progress by remember(exercise.id) { mutableFloatStateOf(0f) }

    val cycleDurationMs = spec.cycleDurationMs.coerceIn(1400, 6000)

    LaunchedEffect(isPlaying, isSlowMo, isRepeat, exercise.id, cycleDurationMs) {
        val frameMs = 36L
        val speed = if (isSlowMo) 0.5f else 1.0f
        while (isPlaying) {
            progress += (frameMs.toFloat() / cycleDurationMs.toFloat()) * speed
            if (progress >= 1f) {
                if (isRepeat) {
                    progress -= 1f
                } else {
                    progress = 1f
                    isPlaying = false
                }
            }
            delay(frameMs)
        }
    }

    val animatedYaw by animateFloatAsState(
        targetValue = cameraAngle.yawDeg,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "mini_cam_yaw"
    )
    val animatedPitch by animateFloatAsState(
        targetValue = cameraAngle.pitchDeg,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "mini_cam_pitch"
    )

    val activePhase = MovementPhase.fromCycleProgress(progress)
    val kinematicPhase = when {
        progress < 0.14f -> 0f
        progress < 0.44f -> {
            val t = (progress - 0.14f) / 0.30f
            ((1f - cos(t * PI)) * 0.5f).toFloat()
        }
        progress < 0.62f -> 1f
        else -> {
            val t = (progress - 0.62f) / 0.38f
            ((1f + cos(t * PI)) * 0.5f).toFloat()
        }
    }.coerceIn(0f, 1f)

    val pose = ProceduralCanvasRigProvider.solveExercisePose(
        poseKey = exercise.poseKey,
        phase = kinematicPhase,
        isMistake = false,
        proportions = FitoProportions.ADULT_FITO
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF6F9FF), Color(0xFFE9F2FF))))
                .clickable(onClick = onExpandFullPreview)
                .testTag("mini_anim_${exercise.id}")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawFito3DCharacter(
                    pose = pose,
                    category = exercise.category,
                    cameraAngle = cameraAngle,
                    expression = if (kinematicPhase > 0.6f) FitoExpression.CONCENTRATION else FitoExpression.HAPPINESS,
                    isMistake = false,
                    isBlinking = false,
                    highlightMuscles = true,
                    affectedZones = exercise.affectedZones,
                    customYawDeg = animatedYaw,
                    customPitchDeg = animatedPitch,
                    proportions = FitoProportions.ADULT_FITO,
                    showWristWatch = false,
                    monochromaticDemo = true,
                    primaryMuscles = spec.primaryMuscles,
                    secondaryMuscles = spec.secondaryMuscles,
                    exerciseProp = spec.prop,
                    isDarkStage = false,
                    contractionPulse = kinematicPhase,
                    showStudioGrid = true
                )
            }

            // Phase chip (Start / Move / Peak / Return)
            Surface(
                color = SurfaceWhite.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, BorderBlueTint),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = if (isFa) activePhase.shortFa else activePhase.shortEn,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlueDeep,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            // Camera angle badge (Front / Side)
            Surface(
                color = InkDarkPill.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = when (cameraAngle) {
                        FitoCameraAngle.SIDE -> if (isFa) "پهلو" else "Side"
                        else -> if (isFa) "روبه‌رو" else "Front"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            // Compact linear progress bar inside bottom of stage
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(PrimaryBlueSoft)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .background(PrimaryBlue)
                )
            }
        }

        // Compact interactive controls row (all touch targets >= 48.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (!isPlaying && progress >= 0.99f) progress = 0f
                    isPlaying = !isPlaying
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .testTag("mini_anim_play_${exercise.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) PrimaryBlueSoft else PrimaryBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) {
                            if (isFa) "مکث انیمیشن" else "Pause animation"
                        } else {
                            if (isFa) "پخش انیمیشن" else "Play animation"
                        },
                        tint = if (isPlaying) PrimaryBlue else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = { isSlowMo = !isSlowMo },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .testTag("mini_anim_slow_${exercise.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (isSlowMo) PrimaryBlue else BackgroundSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SlowMotionVideo,
                        contentDescription = if (isFa) "حرکت آهسته" else "Slow motion",
                        tint = if (isSlowMo) Color.White else MutedNavyText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = { isRepeat = !isRepeat },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .testTag("mini_anim_repeat_${exercise.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (isRepeat) PrimaryBlueSoft else BackgroundSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = if (isFa) "تکرار خودکار" else "Repeat loop",
                        tint = if (isRepeat) PrimaryBlue else MutedNavyText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = {
                    cameraAngle = if (cameraAngle == FitoCameraAngle.SIDE) FitoCameraAngle.FRONT else FitoCameraAngle.SIDE
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .testTag("mini_anim_cam_${exercise.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(BackgroundSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = if (isFa) "تغییر زاویه دوربین" else "Toggle front/side view",
                        tint = DarkNavyText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
