package com.fitpilot.fitness.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.R
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.domain.DemoFidelityStatus
import com.fitpilot.fitness.domain.ExerciseDemoSpec
import com.fitpilot.fitness.domain.ExerciseProp
import com.fitpilot.fitness.domain.MovementPhase
import com.fitpilot.fitness.domain.PoseKey
import com.fitpilot.fitness.domain.RecommendedCamera
import com.fitpilot.fitness.domain.WorkoutCategory
import com.fitpilot.fitness.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos

enum class FitoMood {
    HAPPY_WAVE,
    COACHING,
    EMPATHETIC,
    CHEERING
}

/**
 * Animated 3D-shaded athletic Fito coach avatar matching the official monochromatic blue design:
 * lean natural athletic musculature, smooth blue 3D clay/skin material across entire body,
 * luminous blue eyes with natural blink, simplified friendly facial expressions, zero clutter.
 */
@Composable
fun FitoAnimatedAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    mood: FitoMood = FitoMood.HAPPY_WAVE,
    animateJumpWave: Boolean = true,
    expressionOverride: FitoExpression? = null
) {
    val infinite = rememberInfiniteTransition(label = "fito_3d_idle")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val blinkCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blink"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave"
    )

    var jumpHeightM by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animateJumpWave) {
        if (animateJumpWave) {
            animate(
                initialValue = 0f,
                targetValue = 0.14f,
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            ) { v, _ -> jumpHeightM = v }
            animate(
                initialValue = 0.14f,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ) { v, _ -> jumpHeightM = v }
        }
    }

    val isBlinking = blinkCycle in 0.92f..0.97f
    val expression = expressionOverride ?: when (mood) {
        FitoMood.HAPPY_WAVE -> FitoExpression.HAPPINESS
        FitoMood.CHEERING -> FitoExpression.ENCOURAGEMENT
        FitoMood.COACHING -> FitoExpression.CONCENTRATION
        FitoMood.EMPATHETIC -> FitoExpression.SURPRISE
    }

    Canvas(modifier = modifier.size(size)) {
        if (this.size.height < 46.dp.toPx()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            // Smooth monochromatic blue upper shoulders close-up
            drawOval(
                brush = Brush.verticalGradient(listOf(Color(0xFF8CC8FF), Color(0xFF174BB0))),
                topLeft = Offset(cx - w * 0.36f, h * 0.66f),
                size = Size(w * 0.72f, h * 0.44f)
            )
            drawFito3DHead(
                center = Offset(cx, h * 0.42f + breath * h * 0.02f),
                radius = w * 0.37f,
                gazeX = 0.08f,
                expression = expression,
                isBlinking = isBlinking
            )
            return@Canvas
        }

        val j = jumpHeightM
        val b = breath * 0.014f
        val waveRoll = (wavePhase - 0.5f) * 0.14f

        val rightElbow = when (mood) {
            FitoMood.HAPPY_WAVE, FitoMood.CHEERING -> Vec3(0.36f, 1.46f + j + b, 0.09f)
            FitoMood.COACHING -> Vec3(0.31f, 1.24f + j + b, 0.14f)
            FitoMood.EMPATHETIC -> Vec3(0.28f, 1.12f + j + b, 0.06f)
        }
        val rightWrist = when (mood) {
            FitoMood.HAPPY_WAVE, FitoMood.CHEERING -> Vec3(0.42f + waveRoll, 1.67f + j + b, 0.14f)
            FitoMood.COACHING -> Vec3(0.26f, 1.38f + j + b, 0.30f)
            FitoMood.EMPATHETIC -> Vec3(0.18f, 1.26f + j + b, 0.22f)
        }
        val leftElbow = when (mood) {
            FitoMood.CHEERING -> Vec3(-0.34f, 1.42f + j + b, 0.08f)
            else -> Vec3(-0.28f, 1.07f + j + b, 0.02f)
        }
        val leftWrist = when (mood) {
            FitoMood.CHEERING -> Vec3(-0.39f - waveRoll * 0.7f, 1.63f + j + b, 0.12f)
            else -> Vec3(-0.24f, 0.87f + j + b, 0.14f)
        }

        val avatarPose = FitoBodyPose3D(
            pelvis = Vec3(0f, 0.90f + j, 0f),
            waist = Vec3(0f, 1.06f + j + b * 0.4f, 0f),
            chest = Vec3(0f, 1.28f + j + b, 0.01f),
            neck = Vec3(0f, 1.44f + j + b, 0f),
            head = Vec3(0f, 1.60f + j + b, 0.02f),
            shoulderL = Vec3(-0.22f, 1.34f + j + b, 0f),
            elbowL = leftElbow,
            wristL = leftWrist,
            shoulderR = Vec3(0.22f, 1.34f + j + b, 0f),
            elbowR = rightElbow,
            wristR = rightWrist,
            hipL = Vec3(-0.105f, 0.88f + j, 0f),
            kneeL = Vec3(-0.125f, 0.48f + j * 0.65f, 0.02f),
            ankleL = Vec3(-0.135f, 0.07f + j * 0.45f, 0f),
            toeL = Vec3(-0.155f, 0.03f + j * 0.45f, 0.14f),
            hipR = Vec3(0.105f, 0.88f + j, 0f),
            kneeR = Vec3(0.125f, 0.48f + j * 0.65f, 0.02f),
            ankleR = Vec3(0.135f, 0.07f + j * 0.45f, 0f),
            toeR = Vec3(0.155f, 0.03f + j * 0.45f, 0.14f)
        )

        drawFito3DCharacter(
            pose = avatarPose,
            category = WorkoutCategory.STRENGTH,
            cameraAngle = FitoCameraAngle.THREE_QUARTER,
            customYawDeg = 14f,
            customPitchDeg = 6f,
            expression = expression,
            isMistake = false,
            isBlinking = isBlinking,
            highlightMuscles = false,
            affectedZones = emptyList(),
            showWristWatch = false,
            monochromaticDemo = true
        )
    }
}

private fun RecommendedCamera.toFitoCameraAngle(): FitoCameraAngle = when (this) {
    RecommendedCamera.FRONT -> FitoCameraAngle.FRONT
    RecommendedCamera.SIDE -> FitoCameraAngle.SIDE
    RecommendedCamera.THREE_QUARTER -> FitoCameraAngle.THREE_QUARTER
}

/**
 * Interactive 3D Exercise Demonstration Stage featuring SmartFit's fixed-bone articulated Fito rig:
 * - Drag anywhere on the 3D stage to orbit yaw/pitch freely around the figure
 * - Camera presets (Front / Side / 3/4) + instant reset
 * - Full 4-phase cycle (Start -> Execution -> Peak/Hold -> Controlled Return) with scrubber
 * - Multi-speed playback (0.25x, 0.5x slow-mo, 1.0x, 1.25x), Replay, Loop & Pause/Play
 * - Anatomically aligned Primary vs. Secondary muscle highlight overlays + color-coded legend
 * - Honest Procedural 3D Guide badge (never falsely claimed as clinical motion capture)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseDemoStage(
    poseKey: PoseKey,
    affectedZones: List<BodyZone>,
    isMistakeDemo: Boolean,
    isFa: Boolean,
    modifier: Modifier = Modifier,
    category: WorkoutCategory = WorkoutCategory.STRENGTH,
    expressionOverride: FitoExpression? = null,
    viewportHeight: Dp = 296.dp,
    minimalistMode: Boolean = false,
    externalPlaying: Boolean = true,
    proportions: FitoProportions = FitoProportions.ADULT_FITO,
    customKit: SportswearPalette? = null,
    monochromaticDemo: Boolean = true,
    isDarkStage: Boolean = false,
    exerciseSpec: ExerciseDemoSpec? = null
) {
    val defaultCamera = exerciseSpec?.recommendedCamera?.toFitoCameraAngle() ?: FitoCameraAngle.THREE_QUARTER
    var isPlaying by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isRepeat by remember { mutableStateOf(true) }
    var highlightMuscles by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }
    var cameraAngle by remember(exerciseSpec?.exerciseId, poseKey) { mutableStateOf(defaultCamera) }
    var orbitYawOffset by remember(exerciseSpec?.exerciseId, poseKey) { mutableFloatStateOf(0f) }
    var orbitPitchOffset by remember(exerciseSpec?.exerciseId, poseKey) { mutableFloatStateOf(0f) }
    val hasCustomOrbit = kotlin.math.abs(orbitYawOffset) > 2f || kotlin.math.abs(orbitPitchOffset) > 2f

    val primaryMuscles = exerciseSpec?.primaryMuscles.orEmpty()
    val secondaryMuscles = exerciseSpec?.secondaryMuscles.orEmpty()
    val prop = exerciseSpec?.prop ?: ExerciseProp.NONE
    val fidelityStatus = exerciseSpec?.fidelityStatus ?: DemoFidelityStatus.PROCEDURAL_ARTICULATED
    val cycleDurationMs = (exerciseSpec?.cycleDurationMs ?: 3000).coerceIn(1200, 6000)

    // Reset animation cleanly when switching exercises
    LaunchedEffect(poseKey, exerciseSpec?.exerciseId) {
        progress = 0f
        isPlaying = true
    }

    // Smooth camera preset transitions; interactive drag applies directly on top
    val animatedPresetYaw by animateFloatAsState(
        targetValue = cameraAngle.yawDeg,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "fito_cam_yaw"
    )
    val animatedPresetPitch by animateFloatAsState(
        targetValue = cameraAngle.pitchDeg,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "fito_cam_pitch"
    )
    val effectiveYaw = animatedPresetYaw + orbitYawOffset
    val effectivePitch = (animatedPresetPitch + orbitPitchOffset).coerceIn(-12f, 44f)

    // Smooth pose transition when changing exercise or mistake mode
    var previousPoseKey by remember { mutableStateOf(poseKey) }
    var previousMistake by remember { mutableStateOf(isMistakeDemo) }
    var activePoseKey by remember { mutableStateOf(poseKey) }
    var activeMistake by remember { mutableStateOf(isMistakeDemo) }
    val transitionFactor = remember { Animatable(1f) }

    LaunchedEffect(poseKey, isMistakeDemo) {
        if (poseKey != activePoseKey || isMistakeDemo != activeMistake) {
            previousPoseKey = activePoseKey
            previousMistake = activeMistake
            activePoseKey = poseKey
            activeMistake = isMistakeDemo
            transitionFactor.snapTo(0f)
            transitionFactor.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }

    val infinite = rememberInfiniteTransition(label = "fito_demo_blink")
    val blinkTick by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3900, easing = LinearEasing), RepeatMode.Restart),
        label = "demo_blink"
    )
    val isBlinking = blinkTick in 0.93f..0.97f

    LaunchedEffect(isPlaying, externalPlaying, playbackSpeed, isRepeat, poseKey, isMistakeDemo, cycleDurationMs) {
        val frameMs = 32L
        while (isPlaying && externalPlaying) {
            val step = (frameMs.toFloat() / cycleDurationMs.toFloat()) * playbackSpeed
            progress += step
            if (progress >= 1f) {
                if (isRepeat) {
                    progress -= 1f
                } else {
                    progress = 1f
                    isPlaying = false
                }
            }
            kotlinx.coroutines.delay(frameMs)
        }
    }

    // Raised-cosine 4-phase cycle: Start (0..0.14) -> Execute (0.14..0.44) -> Peak/Hold (0.44..0.62) -> Return (0.62..1.0)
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

    val resolvedExpression = expressionOverride ?: when {
        isMistakeDemo -> FitoExpression.SURPRISE
        kinematicPhase > 0.62f -> FitoExpression.CONCENTRATION
        progress > 0.80f -> FitoExpression.ENCOURAGEMENT
        else -> FitoExpression.HAPPINESS
    }

    val targetPose = ProceduralCanvasRigProvider.solveExercisePose(activePoseKey, kinematicPhase, activeMistake, proportions)
    val blendedPose = if (transitionFactor.value < 0.995f) {
        val fromPose = ProceduralCanvasRigProvider.solveExercisePose(previousPoseKey, kinematicPhase, previousMistake, proportions)
        lerpPose(fromPose, targetPose, transitionFactor.value)
    } else {
        targetPose
    }

    val chipContainer = if (isDarkStage) PlayerDarkSurfaceHigh else Color(0xFFF1F3F6)
    val chipText = if (isDarkStage) PlayerTextPrimary else DarkNavyText
    val chipSelectedBg = if (isDarkStage) PlayerAccentBlue else PrimaryBlueSoft
    val chipSelectedText = if (isDarkStage) Color.White else PrimaryBlueDeep
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = chipContainer,
        labelColor = chipText,
        iconColor = chipText,
        selectedContainerColor = chipSelectedBg,
        selectedLabelColor = chipSelectedText,
        selectedLeadingIconColor = chipSelectedText
    )

    val stageBg = if (isDarkStage) {
        Brush.radialGradient(colors = listOf(PlayerDarkSurfaceHigh, PlayerDarkBg))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFAFBFD), Color(0xFFF1F5FA)))
    }

    @Composable
    fun OrbitViewport(cornerRadius: Dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeight)
                .clip(RoundedCornerShape(cornerRadius))
                .background(stageBg)
                .pointerInput(poseKey, exerciseSpec?.exerciseId) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        orbitYawOffset = (orbitYawOffset - dragAmount.x * 0.45f).coerceIn(-180f, 180f)
                        orbitPitchOffset = (orbitPitchOffset + dragAmount.y * 0.25f).coerceIn(-18f, 34f)
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showControls = !showControls }
                .testTag("fito_3d_stage_viewport"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawFito3DCharacter(
                    pose = blendedPose,
                    category = category,
                    cameraAngle = cameraAngle,
                    expression = resolvedExpression,
                    isMistake = isMistakeDemo,
                    isBlinking = isBlinking,
                    highlightMuscles = highlightMuscles,
                    affectedZones = affectedZones,
                    customYawDeg = effectiveYaw,
                    customPitchDeg = effectivePitch,
                    proportions = proportions,
                    customKit = customKit,
                    showWristWatch = false,
                    monochromaticDemo = monochromaticDemo,
                    primaryMuscles = primaryMuscles,
                    secondaryMuscles = secondaryMuscles,
                    exerciseProp = prop,
                    isDarkStage = isDarkStage,
                    contractionPulse = kinematicPhase,
                    showStudioGrid = true
                )
            }

            // Subtle honest fidelity badge (top start)
            DemoFidelityBadge(
                status = fidelityStatus,
                isFa = isFa,
                isDarkStage = isDarkStage,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            )

            // Interactive orbit hint (top end)
            Surface(
                color = if (isDarkStage) Color(0x8813151A) else Color(0xCCF8FAFC),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = if (isFa) "چرخش سه‌بعدی با کشیدن انگشت" else "Drag to rotate 3D",
                        tint = if (isDarkStage) PlayerTextMuted else MutedNavyText,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isFa) "۳۶۰°" else "3D",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDarkStage) PlayerTextMuted else MutedNavyText
                    )
                }
            }
        }
    }

    if (minimalistMode) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrbitViewport(cornerRadius = if (isDarkStage) 28.dp else 18.dp)

            MovementPhaseStrip(
                activePhase = activePhase,
                isFa = isFa,
                isDarkStage = isDarkStage
            )

            if (highlightMuscles) {
                MuscleLegendBar(
                    primaryMuscles = primaryMuscles,
                    secondaryMuscles = secondaryMuscles,
                    isMistakeDemo = isMistakeDemo,
                    isFa = isFa,
                    isDarkStage = isDarkStage
                )
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("demo_playback_controls"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = { isPlaying = !isPlaying },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = chipContainer,
                                contentColor = chipText
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("demo_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isPlaying && externalPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause animation" else "Play animation"
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                progress = 0f
                                isPlaying = true
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = chipContainer,
                                contentColor = chipText
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("demo_replay")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = if (isFa) "پخش مجدد" else "Replay"
                            )
                        }
                        FilterChip(
                            selected = playbackSpeed <= 0.5f,
                            onClick = {
                                playbackSpeed = when (playbackSpeed) {
                                    1.0f -> 0.5f
                                    0.5f -> 0.25f
                                    0.25f -> 1.25f
                                    else -> 1.0f
                                }
                            },
                            colors = chipColors,
                            leadingIcon = {
                                Icon(Icons.Default.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(formatSpeedLabel(playbackSpeed), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("demo_slowmo")
                        )
                        FilterChip(
                            selected = highlightMuscles,
                            onClick = { highlightMuscles = !highlightMuscles },
                            colors = chipColors,
                            label = {
                                Text(
                                    if (isFa) "عضلات" else "Muscles",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("demo_muscles_toggle")
                        )
                    }

                    CameraPresetRow(
                        cameraAngle = cameraAngle,
                        hasCustomOrbit = hasCustomOrbit,
                        isFa = isFa,
                        chipColors = chipColors,
                        onSelectAngle = {
                            cameraAngle = it
                            orbitYawOffset = 0f
                            orbitPitchOffset = 0f
                        },
                        onResetOrbit = {
                            orbitYawOffset = 0f
                            orbitPitchOffset = 0f
                        }
                    )
                }
            }
        }
        return
    }

    // Framed demonstration stage (used inside ExerciseTutorialDialog)
    val cardBg = if (isDarkStage) PlayerDarkSurface else Color.White
    val cardBorder = if (isDarkStage) PlayerDarkBorder else BorderBlueTint

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isMistakeDemo) MuscleHighlightColors.MistakeAlert.copy(alpha = 0.16f) else PrimaryBlueSoft.copy(alpha = if (isDarkStage) 0.22f else 1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isMistakeDemo) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (isMistakeDemo) MuscleHighlightColors.MistakeAlert else PrimaryBlueLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isMistakeDemo) {
                            if (isFa) "فرم نادرست" else "Mistake Check"
                        } else {
                            if (isFa) "اجرای صحیح فیتو" else "Fito Correct Form"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMistakeDemo) {
                            if (isDarkStage) Color(0xFFFCA5A5) else MuscleHighlightColors.MistakeAlert
                        } else {
                            if (isDarkStage) Color.White else PrimaryBlue
                        }
                    )
                }
            }

            FilterChip(
                selected = highlightMuscles,
                onClick = { highlightMuscles = !highlightMuscles },
                colors = chipColors,
                label = {
                    Text(
                        if (isFa) "عضلات هدف" else "Muscles",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("demo_muscles_toggle")
            )
        }

        OrbitViewport(cornerRadius = 18.dp)

        MovementPhaseStrip(
            activePhase = activePhase,
            isFa = isFa,
            isDarkStage = isDarkStage
        )

        if (highlightMuscles) {
            MuscleLegendBar(
                primaryMuscles = primaryMuscles,
                secondaryMuscles = secondaryMuscles,
                isMistakeDemo = isMistakeDemo,
                isFa = isFa,
                isDarkStage = isDarkStage
            )
        }

        AnimatedVisibility(visible = showControls) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CameraPresetRow(
                    cameraAngle = cameraAngle,
                    hasCustomOrbit = hasCustomOrbit,
                    isFa = isFa,
                    chipColors = chipColors,
                    onSelectAngle = {
                        cameraAngle = it
                        orbitYawOffset = 0f
                        orbitPitchOffset = 0f
                    },
                    onResetOrbit = {
                        orbitYawOffset = 0f
                        orbitPitchOffset = 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Slider(
                    value = progress,
                    onValueChange = {
                        isPlaying = false
                        progress = it
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("demo_phase_scrubber")
                )

                PlaybackSpeedChipsRow(
                    playbackSpeed = playbackSpeed,
                    chipColors = chipColors,
                    onSelectSpeed = { playbackSpeed = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(PrimaryBlue)
                            .testTag("demo_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            progress = 0f
                            isPlaying = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isDarkStage) PlayerDarkSurfaceHigh else PrimaryBlueSoft)
                            .testTag("demo_replay")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = if (isFa) "پخش مجدد" else "Replay",
                            tint = if (isDarkStage) Color.White else PrimaryBlue
                        )
                    }
                    FilterChip(
                        selected = isRepeat,
                        onClick = { isRepeat = !isRepeat },
                        colors = chipColors,
                        leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isFa) "تکرار" else "Loop") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("demo_loop_toggle")
                    )
                }
            }
        }
    }
}


