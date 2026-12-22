package com.fitpilot.fitness.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.domain.ExerciseProp
import com.fitpilot.fitness.domain.MuscleGroup
import com.fitpilot.fitness.ui.theme.OrangeWarning
import kotlin.math.hypot

/**
 * Distinct high-contrast colors for muscle visualization against Fito's blue articulated body.
 */
object MuscleHighlightColors {
    val PrimaryCore = Color(0xFFFF5A36)
    val PrimaryGlow = Color(0xFFFF8A65)
    val SecondaryCore = Color(0xFFF59E0B)
    val SecondaryGlow = Color(0xFFFDE047)
    val MistakeAlert = Color(0xFFEF4444)
}

internal fun DrawScope.drawStudioFloorAndProp(
    prop: ExerciseProp,
    isDarkStage: Boolean,
    project: (Vec3) -> ProjectedPoint3D
) {
    val gridColor = if (isDarkStage) Color(0x2893C5FD) else Color(0x1C1E40AF)
    val matFill = if (isDarkStage) Color(0x442563EB) else Color(0x242563EB)
    val matBorder = if (isDarkStage) Color(0x6660A5FA) else Color(0x441D4ED8)
    val wallFill = if (isDarkStage) Color(0x3660A5FA) else Color(0x281D4ED8)
    val wallEdge = if (isDarkStage) Color(0x8860A5FA) else Color(0x662563EB)

    // Subtle 3D perspective studio floor grid for clear spatial depth & grounding perception
    for (i in -2..2) {
        val x = i * 0.42f
        val p1 = project(Vec3(x, 0.0f, -1.05f))
        val p2 = project(Vec3(x, 0.0f, 0.85f))
        drawLine(gridColor, Offset(p1.sx, p1.sy), Offset(p2.sx, p2.sy), strokeWidth = 1.2f)
    }
    for (j in -2..2) {
        val z = j * 0.42f - 0.1f
        val p1 = project(Vec3(-0.84f, 0.0f, z))
        val p2 = project(Vec3(0.84f, 0.0f, z))
        drawLine(gridColor, Offset(p1.sx, p1.sy), Offset(p2.sx, p2.sy), strokeWidth = 1.2f)
    }

    when (prop) {
        ExerciseProp.MAT -> {
            val c1 = project(Vec3(-0.46f, 0.008f, -1.06f))
            val c2 = project(Vec3(0.46f, 0.008f, -1.06f))
            val c3 = project(Vec3(0.46f, 0.008f, 0.78f))
            val c4 = project(Vec3(-0.46f, 0.008f, 0.78f))
            val matPath = Path().apply {
                moveTo(c1.sx, c1.sy)
                lineTo(c2.sx, c2.sy)
                lineTo(c3.sx, c3.sy)
                lineTo(c4.sx, c4.sy)
                close()
            }
            drawPath(matPath, color = matFill)
            drawPath(matPath, color = matBorder, style = Stroke(width = 2.2f))
        }

        ExerciseProp.WALL_FRONT -> {
            val z = 0.54f
            val w1 = project(Vec3(-0.56f, 0.0f, z))
            val w2 = project(Vec3(0.56f, 0.0f, z))
            val w3 = project(Vec3(0.56f, 1.62f, z))
            val w4 = project(Vec3(-0.56f, 1.62f, z))
            val wallPath = Path().apply {
                moveTo(w1.sx, w1.sy)
                lineTo(w2.sx, w2.sy)
                lineTo(w3.sx, w3.sy)
                lineTo(w4.sx, w4.sy)
                close()
            }
            drawPath(wallPath, color = wallFill)
            drawPath(wallPath, color = wallEdge, style = Stroke(width = 2.6f))
            // Subtle architectural stripe indicating solid support wall
            for (yStep in listOf(0.4f, 0.8f, 1.2f)) {
                val a = project(Vec3(-0.52f, yStep, z))
                val b = project(Vec3(0.52f, yStep, z))
                drawLine(wallEdge.copy(alpha = 0.35f), Offset(a.sx, a.sy), Offset(b.sx, b.sy), strokeWidth = 1.4f)
            }
        }

        ExerciseProp.WALL_BACK -> {
            val z = -0.34f
            val w1 = project(Vec3(-0.54f, 0.0f, z))
            val w2 = project(Vec3(0.54f, 0.0f, z))
            val w3 = project(Vec3(0.54f, 1.60f, z))
            val w4 = project(Vec3(-0.54f, 1.60f, z))
            val wallPath = Path().apply {
                moveTo(w1.sx, w1.sy)
                lineTo(w2.sx, w2.sy)
                lineTo(w3.sx, w3.sy)
                lineTo(w4.sx, w4.sy)
                close()
            }
            drawPath(wallPath, color = wallFill)
            drawPath(wallPath, color = wallEdge, style = Stroke(width = 2.6f))
            for (yStep in listOf(0.4f, 0.8f, 1.2f)) {
                val a = project(Vec3(-0.50f, yStep, z))
                val b = project(Vec3(0.50f, yStep, z))
                drawLine(wallEdge.copy(alpha = 0.35f), Offset(a.sx, a.sy), Offset(b.sx, b.sy), strokeWidth = 1.4f)
            }
        }

        ExerciseProp.NONE -> Unit
    }
}

/**
 * Draws anatomically aligned muscle overlays distinguishing Primary vs Secondary groups
 * (or compromised joint alerts when demonstrating a common mistake).
 */
internal fun DrawScope.drawAnatomicalMuscleOverlays(
    pose: FitoBodyPose3D,
    primaryMuscles: List<MuscleGroup>,
    secondaryMuscles: List<MuscleGroup>,
    affectedZones: List<BodyZone>,
    isMistake: Boolean,
    contractionPulse: Float,
    scale: Float,
    project: (Vec3) -> ProjectedPoint3D
) {
    val pulse = (0.72f + 0.28f * contractionPulse.coerceIn(0f, 1f))

    fun drawCapsuleHighlight(pA: Vec3, pB: Vec3, radiusWorld: Float, core: Color, glow: Color, alphaScale: Float) {
        val a = project(pA)
        val b = project(pB)
        val r = (radiusWorld * scale).coerceAtLeast(3f)
        val s = Offset(a.sx, a.sy)
        val e = Offset(b.sx, b.sy)
        drawLine(
            color = glow.copy(alpha = (0.34f * alphaScale * pulse).coerceIn(0f, 0.65f)),
            start = s,
            end = e,
            strokeWidth = r * 2.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = core.copy(alpha = (0.58f * alphaScale * pulse).coerceIn(0f, 0.88f)),
            start = s,
            end = e,
            strokeWidth = r * 1.45f,
            cap = StrokeCap.Round
        )
    }

    fun drawBlobHighlight(pos: Vec3, radiusWorld: Float, core: Color, glow: Color, alphaScale: Float) {
        val p = project(pos)
        val r = (radiusWorld * scale).coerceAtLeast(4f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    core.copy(alpha = (0.64f * alphaScale * pulse).coerceIn(0f, 0.88f)),
                    glow.copy(alpha = (0.28f * alphaScale * pulse).coerceIn(0f, 0.55f)),
                    Color.Transparent
                ),
                center = Offset(p.sx, p.sy),
                radius = r * 1.7f
            ),
            radius = r * 1.7f,
            center = Offset(p.sx, p.sy)
        )
    }

    fun lerp3(a: Vec3, b: Vec3, t: Float) = Vec3(
        a.x + (b.x - a.x) * t,
        a.y + (b.y - a.y) * t,
        a.z + (b.z - a.z) * t
    )

    if (isMistake) {
        // Highlight compromised joint zones in unmistakable alert red/orange
        val core = MuscleHighlightColors.MistakeAlert
        val glow = OrangeWarning
        if (BodyZone.KNEES in affectedZones) {
            drawBlobHighlight(pose.kneeL, 0.085f, core, glow, 1.0f)
            drawBlobHighlight(pose.kneeR, 0.085f, core, glow, 1.0f)
        }
        if (BodyZone.LOWER_BACK in affectedZones) {
            drawCapsuleHighlight(pose.pelvis, pose.waist, 0.072f, core, glow, 1.0f)
        }
        if (BodyZone.SHOULDERS in affectedZones) {
            drawBlobHighlight(pose.shoulderL, 0.072f, core, glow, 0.9f)
            drawBlobHighlight(pose.shoulderR, 0.072f, core, glow, 0.9f)
        }
        if (BodyZone.WRISTS in affectedZones) {
            drawBlobHighlight(pose.wristL, 0.055f, core, glow, 0.9f)
            drawBlobHighlight(pose.wristR, 0.055f, core, glow, 0.9f)
        }
        if (BodyZone.NECK in affectedZones) {
            drawCapsuleHighlight(pose.chest, pose.neck, 0.055f, core, glow, 0.9f)
        }
        if (BodyZone.ANKLES in affectedZones && BodyZone.KNEES !in affectedZones) {
            drawBlobHighlight(pose.ankleL, 0.058f, core, glow, 0.9f)
            drawBlobHighlight(pose.ankleR, 0.058f, core, glow, 0.9f)
        }
        return
    }

    fun renderGroup(group: MuscleGroup, isPrimary: Boolean) {
        val core = if (isPrimary) MuscleHighlightColors.PrimaryCore else MuscleHighlightColors.SecondaryCore
        val glow = if (isPrimary) MuscleHighlightColors.PrimaryGlow else MuscleHighlightColors.SecondaryGlow
        val strength = if (isPrimary) 1.0f else 0.72f

        when (group) {
            MuscleGroup.QUADS -> {
                drawCapsuleHighlight(lerp3(pose.hipL, pose.kneeL, 0.22f), lerp3(pose.hipL, pose.kneeL, 0.78f), 0.055f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.hipR, pose.kneeR, 0.22f), lerp3(pose.hipR, pose.kneeR, 0.78f), 0.055f, core, glow, strength)
            }
            MuscleGroup.HAMSTRINGS -> {
                drawCapsuleHighlight(lerp3(pose.hipL, pose.kneeL, 0.28f), lerp3(pose.hipL, pose.kneeL, 0.85f), 0.048f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.hipR, pose.kneeR, 0.28f), lerp3(pose.hipR, pose.kneeR, 0.85f), 0.048f, core, glow, strength)
            }
            MuscleGroup.GLUTES -> {
                drawBlobHighlight(pose.hipL, 0.085f, core, glow, strength)
                drawBlobHighlight(pose.hipR, 0.085f, core, glow, strength)
            }
            MuscleGroup.CALVES -> {
                drawCapsuleHighlight(lerp3(pose.kneeL, pose.ankleL, 0.18f), lerp3(pose.kneeL, pose.ankleL, 0.72f), 0.042f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.kneeR, pose.ankleR, 0.18f), lerp3(pose.kneeR, pose.ankleR, 0.72f), 0.042f, core, glow, strength)
            }
            MuscleGroup.CHEST -> {
                drawCapsuleHighlight(lerp3(pose.shoulderL, pose.chest, 0.25f), lerp3(pose.shoulderR, pose.chest, 0.25f), 0.068f, core, glow, strength)
            }
            MuscleGroup.ANTERIOR_DELT, MuscleGroup.SHOULDERS -> {
                drawBlobHighlight(pose.shoulderL, 0.062f, core, glow, strength)
                drawBlobHighlight(pose.shoulderR, 0.062f, core, glow, strength)
            }
            MuscleGroup.TRICEPS -> {
                drawCapsuleHighlight(lerp3(pose.shoulderL, pose.elbowL, 0.24f), lerp3(pose.shoulderL, pose.elbowL, 0.82f), 0.040f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.shoulderR, pose.elbowR, 0.24f), lerp3(pose.shoulderR, pose.elbowR, 0.82f), 0.040f, core, glow, strength)
            }
            MuscleGroup.CORE -> {
                drawCapsuleHighlight(lerp3(pose.waist, pose.chest, 0.12f), lerp3(pose.waist, pose.chest, 0.75f), 0.072f, core, glow, strength)
            }
            MuscleGroup.OBLIQUES -> {
                val sideL = lerp3(pose.hipL, pose.shoulderL, 0.42f)
                val sideR = lerp3(pose.hipR, pose.shoulderR, 0.42f)
                drawBlobHighlight(sideL, 0.056f, core, glow, strength)
                drawBlobHighlight(sideR, 0.056f, core, glow, strength)
            }
            MuscleGroup.LOWER_BACK -> {
                drawCapsuleHighlight(pose.pelvis, pose.waist, 0.068f, core, glow, strength)
            }
            MuscleGroup.UPPER_BACK -> {
                drawCapsuleHighlight(lerp3(pose.waist, pose.chest, 0.55f), pose.neck, 0.068f, core, glow, strength)
            }
            MuscleGroup.HIP_FLEXORS -> {
                drawCapsuleHighlight(lerp3(pose.pelvis, pose.hipL, 0.8f), lerp3(pose.hipL, pose.kneeL, 0.25f), 0.046f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.pelvis, pose.hipR, 0.8f), lerp3(pose.hipR, pose.kneeR, 0.25f), 0.046f, core, glow, strength)
            }
            MuscleGroup.ADDUCTORS -> {
                drawCapsuleHighlight(lerp3(pose.pelvis, pose.kneeL, 0.22f), lerp3(pose.pelvis, pose.kneeL, 0.65f), 0.040f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.pelvis, pose.kneeR, 0.22f), lerp3(pose.pelvis, pose.kneeR, 0.65f), 0.040f, core, glow, strength)
            }
            MuscleGroup.WRISTS_FOREARMS -> {
                drawCapsuleHighlight(lerp3(pose.elbowL, pose.wristL, 0.35f), pose.wristL, 0.032f, core, glow, strength)
                drawCapsuleHighlight(lerp3(pose.elbowR, pose.wristR, 0.35f), pose.wristR, 0.032f, core, glow, strength)
            }
        }
    }

    // Draw secondary first so primary highlights always read crisply on top
    secondaryMuscles.forEach { renderGroup(it, isPrimary = false) }
    primaryMuscles.forEach { renderGroup(it, isPrimary = true) }
}

/**
 * Draws a subtle anatomical spherical joint cap so elbows, knees, and shoulders
 * stay continuous and rounded from every 3D orbit angle.
 */
internal fun DrawScope.drawJointSphereCap(
    center: Offset,
    radius: Float,
    colorLight: Color,
    colorDeep: Color
) {
    if (radius <= 0.5f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(colorLight, colorDeep),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.4f
        ),
        radius = radius,
        center = center
    )
}

internal fun projectionDistance(a: Offset, b: Offset): Float = hypot(b.x - a.x, b.y - a.y)
