package com.fitpilot.fitness.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitpilot.fitness.domain.DemoFidelityStatus
import com.fitpilot.fitness.domain.MovementPhase
import com.fitpilot.fitness.domain.MuscleGroup
import com.fitpilot.fitness.ui.theme.*

/**
 * Available playback speeds including ultra-slow 0.25x & 0.5x slow motion.
 */
val DemoPlaybackSpeeds = listOf(0.25f, 0.5f, 1.0f, 1.25f)

fun formatSpeedLabel(speed: Float): String = when (speed) {
    0.25f -> "0.25x"
    0.5f -> "0.5x"
    1.25f -> "1.25x"
    else -> "1.0x"
}

/**
 * Live 4-phase indicator strip (Start -> Execution -> Peak -> Return).
 */
@Composable
fun MovementPhaseStrip(
    activePhase: MovementPhase,
    isFa: Boolean,
    isDarkStage: Boolean,
    modifier: Modifier = Modifier
) {
    val activeBg = if (isDarkStage) PrimaryBlue else PrimaryBlueSoft
    val activeText = if (isDarkStage) Color.White else PrimaryBlueDeep
    val idleBg = if (isDarkStage) PlayerDarkSurfaceHigh else Color(0xFFF1F5F9)
    val idleText = if (isDarkStage) PlayerTextMuted else MutedNavyText

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("demo_phase_strip"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MovementPhase.entries.forEach { phase ->
            val selected = phase == activePhase
            Surface(
                color = if (selected) activeBg else idleBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("demo_phase_${phase.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) phase.shortFa else phase.shortEn,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) activeText else idleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Distinct Primary vs Secondary muscle visualization legend.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleLegendBar(
    primaryMuscles: List<MuscleGroup>,
    secondaryMuscles: List<MuscleGroup>,
    isMistakeDemo: Boolean,
    isFa: Boolean,
    isDarkStage: Boolean,
    modifier: Modifier = Modifier
) {
    val surfaceBg = if (isDarkStage) PlayerDarkSurfaceHigh else Color(0xFFF8FAFC)
    val borderColor = if (isDarkStage) PlayerDarkBorder else BorderBlueTint
    val textColor = if (isDarkStage) PlayerTextPrimary else DarkNavyText
    val mutedColor = if (isDarkStage) PlayerTextMuted else MutedNavyText

    if (isMistakeDemo) {
        Surface(
            color = MuscleHighlightColors.MistakeAlert.copy(alpha = if (isDarkStage) 0.18f else 0.12f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MuscleHighlightColors.MistakeAlert.copy(alpha = 0.4f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("demo_muscle_legend")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MuscleHighlightColors.MistakeAlert)
                )
                Text(
                    text = if (isFa) "نواحی تحت فشار در فرم نادرست" else "Joints under stress in common mistake",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor
                )
            }
        }
        return
    }

    if (primaryMuscles.isEmpty() && secondaryMuscles.isEmpty()) return

    Surface(
        color = surfaceBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("demo_muscle_legend")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (primaryMuscles.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MuscleHighlightColors.PrimaryCore)
                    )
                    Text(
                        text = (if (isFa) "اصلی: " else "Primary: ") +
                            primaryMuscles.joinToString(if (isFa) "، " else ", ") { if (isFa) it.titleFa else it.titleEn },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (secondaryMuscles.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MuscleHighlightColors.SecondaryCore)
                    )
                    Text(
                        text = (if (isFa) "کمکی: " else "Secondary: ") +
                            secondaryMuscles.joinToString(if (isFa) "، " else ", ") { if (isFa) it.titleFa else it.titleEn },
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Compact honest fidelity badge noting that the animation is a procedural articulated 3D guide.
 */
@Composable
fun DemoFidelityBadge(
    status: DemoFidelityStatus,
    isFa: Boolean,
    isDarkStage: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDarkStage) PlayerDarkSurfaceHigh else Color(0xFFEFF6FF),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (isDarkStage) PlayerDarkBorder else BorderBlueTint),
        modifier = modifier.testTag("demo_fidelity_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = if (isDarkStage) PrimaryBlueLight else PrimaryBlue,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isFa) status.badgeFa else status.badgeEn,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDarkStage) PlayerTextMuted else PrimaryBlueDeep,
                maxLines = 1
            )
        }
    }
}

/**
 * Camera angle presets + orbit reset control bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraPresetRow(
    cameraAngle: FitoCameraAngle,
    hasCustomOrbit: Boolean,
    isFa: Boolean,
    chipColors: SelectableChipColors,
    onSelectAngle: (FitoCameraAngle) -> Unit,
    onResetOrbit: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FitoCameraAngle.entries.forEach { angle ->
            FilterChip(
                selected = !hasCustomOrbit && cameraAngle == angle,
                onClick = { onSelectAngle(angle) },
                colors = chipColors,
                leadingIcon = if (angle == FitoCameraAngle.THREE_QUARTER) {
                    { Icon(Icons.Default.Cameraswitch, contentDescription = null, modifier = Modifier.size(15.dp)) }
                } else null,
                label = {
                    Text(
                        text = if (isFa) angle.titleFa else angle.titleEn,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("camera_angle_${angle.name.lowercase()}")
            )
        }
        if (hasCustomOrbit) {
            FilterChip(
                selected = false,
                onClick = onResetOrbit,
                colors = chipColors,
                leadingIcon = {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                label = {
                    Text(
                        text = if (isFa) "بازنشانی زاویه" else "Reset",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("demo_reset_camera")
            )
        }
    }
}

/**
 * Playback speed selector chips (0.25x, 0.5x slow-mo, 1.0x, 1.25x).
 */
@Composable
fun PlaybackSpeedChipsRow(
    playbackSpeed: Float,
    chipColors: SelectableChipColors,
    onSelectSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DemoPlaybackSpeeds.forEach { speed ->
            val tag = if (speed == 0.5f) "demo_slowmo" else "demo_speed_${speed.toString().replace('.', '_')}"
            FilterChip(
                selected = playbackSpeed == speed,
                onClick = { onSelectSpeed(speed) },
                colors = chipColors,
                leadingIcon = if (speed == 0.5f || speed == 0.25f) {
                    {
                        Icon(
                            imageVector = Icons.Default.SlowMotionVideo,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else null,
                label = {
                    Text(
                        text = formatSpeedLabel(speed),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(tag)
            )
        }
    }
}
