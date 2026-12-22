package com.fitpilot.fitness.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.fitpilot.fitness.domain.BodyZone
import com.fitpilot.fitness.domain.ExerciseProp
import com.fitpilot.fitness.domain.MuscleGroup
import com.fitpilot.fitness.domain.PoseKey
import com.fitpilot.fitness.domain.WorkoutCategory
import com.fitpilot.fitness.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

enum class FitoExpression {
    HAPPINESS,
    CONCENTRATION,
    SURPRISE,
    ENCOURAGEMENT
}

enum class FitoCameraAngle(val yawDeg: Float, val pitchDeg: Float, val titleFa: String, val titleEn: String) {
    THREE_QUARTER(32f, 8f, "سه‌بعدی ۳/۴", "3/4 3D"),
    FRONT(0f, 4f, "روبه‌رو", "Front"),
    SIDE(84f, 6f, "جانبی", "Side")
}

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

private fun lerpVec3(a: Vec3, b: Vec3, t: Float): Vec3 =
    Vec3(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t)

data class FitoBodyPose3D(
    val pelvis: Vec3,
    val waist: Vec3,
    val chest: Vec3,
    val neck: Vec3,
    val head: Vec3,
    val shoulderL: Vec3,
    val elbowL: Vec3,
    val wristL: Vec3,
    val shoulderR: Vec3,
    val elbowR: Vec3,
    val wristR: Vec3,
    val hipL: Vec3,
    val kneeL: Vec3,
    val ankleL: Vec3,
    val toeL: Vec3,
    val hipR: Vec3,
    val kneeR: Vec3,
    val ankleR: Vec3,
    val toeR: Vec3,
    val facePitchRad: Float = 0f
)

fun lerpPose(a: FitoBodyPose3D, b: FitoBodyPose3D, t: Float): FitoBodyPose3D = FitoBodyPose3D(
    pelvis = lerpVec3(a.pelvis, b.pelvis, t),
    waist = lerpVec3(a.waist, b.waist, t),
    chest = lerpVec3(a.chest, b.chest, t),
    neck = lerpVec3(a.neck, b.neck, t),
    head = lerpVec3(a.head, b.head, t),
    shoulderL = lerpVec3(a.shoulderL, b.shoulderL, t),
    elbowL = lerpVec3(a.elbowL, b.elbowL, t),
    wristL = lerpVec3(a.wristL, b.wristL, t),
    shoulderR = lerpVec3(a.shoulderR, b.shoulderR, t),
    elbowR = lerpVec3(a.elbowR, b.elbowR, t),
    wristR = lerpVec3(a.wristR, b.wristR, t),
    hipL = lerpVec3(a.hipL, b.hipL, t),
    kneeL = lerpVec3(a.kneeL, b.kneeL, t),
    ankleL = lerpVec3(a.ankleL, b.ankleL, t),
    toeL = lerpVec3(a.toeL, b.toeL, t),
    hipR = lerpVec3(a.hipR, b.hipR, t),
    kneeR = lerpVec3(a.kneeR, b.kneeR, t),
    ankleR = lerpVec3(a.ankleR, b.ankleR, t),
    toeR = lerpVec3(a.toeR, b.toeR, t),
    facePitchRad = a.facePitchRad + (b.facePitchRad - a.facePitchRad) * t
)

data class SportswearPalette(
    val topLight: Color,
    val topMid: Color,
    val topDeep: Color,
    val bottomLight: Color,
    val bottomDeep: Color,
    val trim: Color,
    val shoeMain: Color,
    val shoeAccent: Color,
    val isSleeveless: Boolean,
    val isFullLeggings: Boolean,
    val isBarefootStudio: Boolean
)

fun sportswearForCategory(category: WorkoutCategory): SportswearPalette = when (category) {
    WorkoutCategory.CARDIO -> SportswearPalette(
        topLight = Color(0xFF38BDF8),
        topMid = Color(0xFF0284C7),
        topDeep = Color(0xFF0369A1),
        bottomLight = Color(0xFF1D4ED8),
        bottomDeep = Color(0xFF1E3A8A),
        trim = Color(0xFFFFFFFF),
        shoeMain = Color(0xFF0EA5E9),
        shoeAccent = Color(0xFFFFFFFF),
        isSleeveless = true,
        isFullLeggings = false,
        isBarefootStudio = false
    )
    WorkoutCategory.YOGA, WorkoutCategory.STRETCHING -> SportswearPalette(
        topLight = Color(0xFF6366F1),
        topMid = Color(0xFF4F46E5),
        topDeep = Color(0xFF3730A3),
        bottomLight = Color(0xFF1E40AF),
        bottomDeep = Color(0xFF172554),
        trim = Color(0xFFE0F2FE),
        shoeMain = Color(0xFF38BDF8),
        shoeAccent = Color(0xFFFFFFFF),
        isSleeveless = true,
        isFullLeggings = true,
        isBarefootStudio = true
    )
    WorkoutCategory.CORE -> SportswearPalette(
        topLight = Color(0xFF2563EB),
        topMid = Color(0xFF1D4ED8),
        topDeep = Color(0xFF1E3A8A),
        bottomLight = Color(0xFF0F172A),
        bottomDeep = Color(0xFF020617),
        trim = Color(0xFF93C5FD),
        shoeMain = Color(0xFF2563EB),
        shoeAccent = Color(0xFFFFFFFF),
        isSleeveless = false,
        isFullLeggings = false,
        isBarefootStudio = false
    )
    WorkoutCategory.LIGHT -> SportswearPalette(
        topLight = Color(0xFF60A5FA),
        topMid = Color(0xFF3B82F6),
        topDeep = Color(0xFF1D4ED8),
        bottomLight = Color(0xFF334155),
        bottomDeep = Color(0xFF1E293B),
        trim = Color(0xFFFFFFFF),
        shoeMain = Color(0xFF60A5FA),
        shoeAccent = Color(0xFFFFFFFF),
        isSleeveless = false,
        isFullLeggings = true,
        isBarefootStudio = false
    )
    WorkoutCategory.STRENGTH -> SportswearPalette(
        topLight = Color(0xFF4FA3F7),
        topMid = Color(0xFF1E6CE0),
        topDeep = Color(0xFF1049A8),
        bottomLight = Color(0xFF1E6CE0),
        bottomDeep = Color(0xFF0E3C8C),
        trim = Color(0xFFFFFFFF),
        shoeMain = Color(0xFF1E88E5),
        shoeAccent = Color(0xFFFFFFFF),
        isSleeveless = false,
        isFullLeggings = false,
        isBarefootStudio = false
    )
}

/** Proportional body parameters for Fito's 3D coach rig. */
data class FitoProportions(
    val heightScale: Float,
    val limbLengthScale: Float,
    val limbThicknessScale: Float,
    val shoulderWidthScale: Float,
    val waistWidthScale: Float,
    val headRadiusRatio: Float,
    val muscleDefinition: Float
) {
    companion object {
        val ADULT_FITO = FitoProportions(
            heightScale = 1.0f,
            limbLengthScale = 1.0f,
            limbThicknessScale = 0.89f, // Lean, natural human athletic proportions (no superhero bulk)
            shoulderWidthScale = 0.94f,
            waistWidthScale = 1.04f,
            headRadiusRatio = 0.126f,
            muscleDefinition = 0.95f
        )
    }
}

/**
 * Scales a Fito 3D pose while preserving foot grounding and natural proportions.
 */
fun scalePoseForProportions(pose: FitoBodyPose3D, proportions: FitoProportions): FitoBodyPose3D {
    if (proportions == FitoProportions.ADULT_FITO) return pose
    val hs = proportions.heightScale
    val ls = proportions.limbLengthScale
    val sw = proportions.shoulderWidthScale
    val floorY = minOf(
        pose.ankleL.y, pose.toeL.y, pose.ankleR.y, pose.toeR.y,
        pose.wristL.y, pose.wristR.y, pose.pelvis.y
    ).coerceAtMost(0.05f)

    fun sp(v: Vec3, widthScale: Float = sw): Vec3 = Vec3(
        x = v.x * widthScale,
        y = floorY + (v.y - floorY) * hs,
        z = v.z * ls
    )

    val scaledNeck = sp(pose.neck, sw)
    val neckToHead = pose.head - pose.neck
    val headScale = (proportions.headRadiusRatio / FitoProportions.ADULT_FITO.headRadiusRatio).coerceIn(1f, 1.72f)
    val scaledHead = scaledNeck + Vec3(
        x = neckToHead.x * sw,
        y = neckToHead.y * hs * (0.65f + 0.35f * headScale),
        z = neckToHead.z * ls
    )

    return FitoBodyPose3D(
        pelvis = sp(pose.pelvis, sw),
        waist = sp(pose.waist, sw),
        chest = sp(pose.chest, sw),
        neck = scaledNeck,
        head = scaledHead,
        shoulderL = sp(pose.shoulderL, sw),
        elbowL = sp(pose.elbowL, sw),
        wristL = sp(pose.wristL, sw),
        shoulderR = sp(pose.shoulderR, sw),
        elbowR = sp(pose.elbowR, sw),
        wristR = sp(pose.wristR, sw),
        hipL = sp(pose.hipL, sw),
        kneeL = sp(pose.kneeL, sw),
        ankleL = sp(pose.ankleL, sw),
        toeL = sp(pose.toeL, sw),
        hipR = sp(pose.hipR, sw),
        kneeR = sp(pose.kneeR, sw),
        ankleR = sp(pose.ankleR, sw),
        toeR = sp(pose.toeR, sw),
        facePitchRad = pose.facePitchRad
    )
}

fun computeFitoExercisePose(poseKey: PoseKey, phase: Float, isMistake: Boolean): FitoBodyPose3D =
    solveArticulatedExercisePose(poseKey, phase, isMistake)

internal data class ProjectedPoint3D(val sx: Float, val sy: Float, val depth: Float)

private class RenderPrimitive(val depth: Float, val draw: DrawScope.() -> Unit)

/**
 * Renders the articulated volumetric 3D-shaded human Fito character onto a clean Compose Canvas.
 * Uses depth-sorted anatomical tapered limbs, smooth muscle shading matching the reference
 * blue/porcelain material, glowing blue expressive eyes, category sportswear, and natural expressions.
 */
fun DrawScope.drawFito3DCharacter(
    pose: FitoBodyPose3D,
    category: WorkoutCategory,
    cameraAngle: FitoCameraAngle,
    expression: FitoExpression,
    isMistake: Boolean,
    isBlinking: Boolean,
    highlightMuscles: Boolean,
    affectedZones: List<BodyZone>,
    customYawDeg: Float? = null,
    customPitchDeg: Float? = null,
    proportions: FitoProportions = FitoProportions.ADULT_FITO,
    customKit: SportswearPalette? = null,
    fixedWorldSpanY: Float? = null,
    showWristWatch: Boolean = false,
    monochromaticDemo: Boolean = true,
    primaryMuscles: List<MuscleGroup> = emptyList(),
    secondaryMuscles: List<MuscleGroup> = emptyList(),
    exerciseProp: ExerciseProp = ExerciseProp.NONE,
    isDarkStage: Boolean = false,
    contractionPulse: Float = 0.5f,
    showStudioGrid: Boolean = true
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    val activeYawDeg = customYawDeg ?: cameraAngle.yawDeg
    val activePitchDeg = customPitchDeg ?: cameraAngle.pitchDeg
    val yawRad = activeYawDeg * (PI.toFloat() / 180f)
    val pitchRad = activePitchDeg * (PI.toFloat() / 180f)
    val cosYaw = cos(yawRad)
    val sinYaw = sin(yawRad)
    val cosPitch = cos(pitchRad)
    val sinPitch = sin(pitchRad)

    // Bounding calculation across all joints so standing AND floor exercises both fill the viewport nicely
    val allJoints = listOf(
        pose.pelvis, pose.waist, pose.chest, pose.neck, pose.head,
        pose.shoulderL, pose.elbowL, pose.wristL,
        pose.shoulderR, pose.elbowR, pose.wristR,
        pose.hipL, pose.kneeL, pose.ankleL, pose.toeL,
        pose.hipR, pose.kneeR, pose.ankleR, pose.toeR
    )
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    val rawRotated = ArrayList<Vec3>(allJoints.size)
    for (pt in allJoints) {
        val rx = pt.x * cosYaw + pt.z * sinYaw
        val rz = -pt.x * sinYaw + pt.z * cosYaw
        val ry = pt.y * cosPitch - rz * sinPitch
        val finalZ = pt.y * sinPitch + rz * cosPitch
        rawRotated.add(Vec3(rx, ry, finalZ))
        if (ry < minY) minY = ry
        if (ry > maxY) maxY = ry
        if (rx < minX) minX = rx
        if (rx > maxX) maxX = rx
    }

    val spanY = fixedWorldSpanY ?: (maxY - minY + proportions.headRadiusRatio * 2.15f).coerceAtLeast(0.75f)
    val spanX = if (fixedWorldSpanY != null) fixedWorldSpanY * 0.72f else (maxX - minX + 0.45f).coerceAtLeast(0.75f)
    val scale = minOf((h * 0.76f) / spanY, (w * 0.78f) / spanX)
    val centerX = (minX + maxX) * 0.5f
    val floorBaselineY = h * 0.88f

    fun project(v: Vec3): ProjectedPoint3D {
        val rx = v.x * cosYaw + v.z * sinYaw
        val rz = -v.x * sinYaw + v.z * cosYaw
        val ry = v.y * cosPitch - rz * sinPitch
        val depth = v.y * sinPitch + rz * cosPitch
        val persp = (1f + depth * 0.14f).coerceIn(0.84f, 1.18f)
        val sx = w * 0.5f + (rx - centerX) * scale * persp
        val sy = floorBaselineY - (ry - minY.coerceAtMost(0.03f)) * scale * persp
        return ProjectedPoint3D(sx, sy, depth)
    }

    // Studio floor grid + optional mat / wall prop for clear grounding & spatial orientation
    if (showStudioGrid || exerciseProp != ExerciseProp.NONE) {
        drawStudioFloorAndProp(
            prop = exerciseProp,
            isDarkStage = isDarkStage,
            project = ::project
        )
    }

    // Studio floor ambient occlusion shadow directly beneath Fito's body footprint
    val pelvisProj = project(pose.pelvis)
    val floorL = project(pose.ankleL)
    val floorR = project(pose.ankleR)
    val shadowCx = (pelvisProj.sx * 0.5f + (floorL.sx + floorR.sx) * 0.25f)
    val shadowWidth = (abs(floorL.sx - floorR.sx) + scale * 0.42f).coerceIn(w * 0.28f, w * 0.74f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x28102A5C), Color(0x0A102A5C), Color.Transparent),
            center = Offset(shadowCx, floorBaselineY + scale * 0.02f),
            radius = shadowWidth * 0.55f
        ),
        topLeft = Offset(shadowCx - shadowWidth * 0.5f, floorBaselineY - scale * 0.035f),
        size = Size(shadowWidth, scale * 0.085f)
    )

    val kit = customKit ?: sportswearForCategory(category)
    val lt = proportions.limbThicknessScale * (0.72f + 0.28f * proportions.heightScale)
    // Smooth monochromatic 3D studio blue material across entire figure (matches official fitness reference)
    val skinLight = Color(0xFF8CC8FF)
    val skinMid = Color(0xFF428FF7)
    val skinShade = Color(0xFF174BB0)
    val monoMid = Color(0xFF337EEB)
    val monoDeep = Color(0xFF1545A3)
    val prims = ArrayList<RenderPrimitive>(24)

    fun addLimbSegment(
        pA: Vec3,
        pB: Vec3,
        rStart: Float,
        rEnd: Float,
        colorLight: Color,
        colorDeep: Color,
        cuffFraction: Float? = null,
        cuffColor: Color = kit.trim
    ) {
        val a = project(pA)
        val b = project(pB)
        val depth = (a.depth + b.depth) * 0.5f
        val rA = rStart * lt * scale
        val rB = rEnd * lt * scale
        prims.add(RenderPrimitive(depth) {
            drawVolumetricLimb(Offset(a.sx, a.sy), Offset(b.sx, b.sy), rA, rB, colorLight, colorDeep, cuffFraction, cuffColor)
        })
    }

    // Legs (natural athletic quads & calves in smooth monochromatic blue)
    val thighLight = if (monochromaticDemo) skinLight else kit.bottomLight
    val thighDeep = if (monochromaticDemo) skinShade else kit.bottomDeep
    val calfLight = if (monochromaticDemo || !kit.isFullLeggings) skinLight else kit.bottomLight
    val calfDeep = if (monochromaticDemo || !kit.isFullLeggings) skinShade else kit.bottomDeep

    if (monochromaticDemo) {
        addLimbSegment(pose.hipL, pose.kneeL, 0.066f, 0.049f, thighLight, thighDeep)
        addLimbSegment(pose.hipR, pose.kneeR, 0.066f, 0.049f, thighLight, thighDeep)
        addLimbSegment(pose.kneeL, pose.ankleL, 0.047f, 0.031f, calfLight, calfDeep)
        addLimbSegment(pose.kneeR, pose.ankleR, 0.047f, 0.031f, calfLight, calfDeep)
    } else if (kit.isFullLeggings) {
        addLimbSegment(pose.hipL, pose.kneeL, 0.070f, 0.050f, kit.bottomLight, kit.bottomDeep)
        addLimbSegment(pose.hipR, pose.kneeR, 0.070f, 0.050f, kit.bottomLight, kit.bottomDeep)
        addLimbSegment(pose.kneeL, pose.ankleL, 0.048f, 0.032f, calfLight, calfDeep)
        addLimbSegment(pose.kneeR, pose.ankleR, 0.048f, 0.032f, calfLight, calfDeep)
    } else {
        val shortsHemL = lerpVec3(pose.hipL, pose.kneeL, 0.56f)
        val shortsHemR = lerpVec3(pose.hipR, pose.kneeR, 0.56f)
        addLimbSegment(pose.hipL, shortsHemL, 0.072f, 0.060f, kit.bottomLight, kit.bottomDeep, cuffFraction = 0.92f, cuffColor = kit.trim)
        addLimbSegment(pose.hipR, shortsHemR, 0.072f, 0.060f, kit.bottomLight, kit.bottomDeep, cuffFraction = 0.92f, cuffColor = kit.trim)
        addLimbSegment(shortsHemL, pose.kneeL, 0.056f, 0.047f, skinLight, skinShade)
        addLimbSegment(shortsHemR, pose.kneeR, 0.056f, 0.047f, skinLight, skinShade)
        addLimbSegment(pose.kneeL, pose.ankleL, 0.048f, 0.032f, calfLight, calfDeep)
        addLimbSegment(pose.kneeR, pose.ankleR, 0.048f, 0.032f, calfLight, calfDeep)
    }

    // Sleek anatomical feet (no chunky sneakers/accessories in monochromatic demonstration mode)
    val barefootFoot = monochromaticDemo || kit.isBarefootStudio
    listOf(pose.ankleL to pose.toeL, pose.ankleR to pose.toeR).forEach { (ank, toe) ->
        val pAnk = project(ank)
        val pToe = project(toe)
        val d = (pAnk.depth + pToe.depth) * 0.5f + 0.01f
        prims.add(RenderPrimitive(d) {
            drawAthleticFoot(
                ankle = Offset(pAnk.sx, pAnk.sy),
                toe = Offset(pToe.sx, pToe.sy),
                footRadius = scale * 0.035f * lt,
                shoeColor = if (barefootFoot) skinMid else kit.shoeMain,
                soleColor = if (barefootFoot) skinShade else kit.shoeAccent,
                isBarefoot = barefootFoot
            )
        })
    }

    // Arms (lean natural deltoids + biceps + forearms + monochromatic hands)
    val upperArmLight = if (monochromaticDemo || kit.isSleeveless) skinLight else kit.topLight
    val upperArmDeep = if (monochromaticDemo || kit.isSleeveless) skinShade else kit.topDeep
    addLimbSegment(pose.shoulderL, pose.elbowL, 0.048f, 0.037f, upperArmLight, upperArmDeep)
    addLimbSegment(pose.shoulderR, pose.elbowR, 0.048f, 0.037f, upperArmLight, upperArmDeep)
    if (!monochromaticDemo && !kit.isSleeveless) {
        addLimbSegment(lerpVec3(pose.shoulderL, pose.elbowL, 0.42f), pose.elbowL, 0.044f, 0.036f, skinLight, skinShade)
        addLimbSegment(lerpVec3(pose.shoulderR, pose.elbowR, 0.42f), pose.elbowR, 0.044f, 0.036f, skinLight, skinShade)
    }
    addLimbSegment(pose.elbowL, pose.wristL, 0.036f, 0.026f, skinLight, skinShade)
    addLimbSegment(pose.elbowR, pose.wristR, 0.036f, 0.026f, skinLight, skinShade)

    // Smooth monochromatic hands (zero extra accessories/watches unless requested)
    val pWristL = project(pose.wristL)
    val pElbowL = project(pose.elbowL)
    prims.add(RenderPrimitive(pWristL.depth + 0.01f) {
        drawRoundedHand(Offset(pWristL.sx, pWristL.sy), Offset(pElbowL.sx, pElbowL.sy), scale * 0.039f * lt, skinLight, skinShade)
        if (showWristWatch) {
            drawCircle(color = Color(0xFF1E3A8A), radius = scale * 0.030f * lt, center = Offset(pWristL.sx, pWristL.sy))
            drawCircle(color = Color(0xFF38BDF8), radius = scale * 0.015f * lt, center = Offset(pWristL.sx, pWristL.sy))
        }
    })
    val pWristR = project(pose.wristR)
    val pElbowR = project(pose.elbowR)
    prims.add(RenderPrimitive(pWristR.depth + 0.01f) {
        drawRoundedHand(Offset(pWristR.sx, pWristR.sy), Offset(pElbowR.sx, pElbowR.sy), scale * 0.039f * lt, skinLight, skinShade)
    })

    // Sculpted Athletic Torso (clean monochromatic blue anatomy OR blue-and-white coach outfit)
    val pPelvis = project(pose.pelvis)
    val pWaist = project(pose.waist)
    val pChest = project(pose.chest)
    val pNeck = project(pose.neck)
    val pShL = project(pose.shoulderL)
    val pShR = project(pose.shoulderR)
    val pHipL = project(pose.hipL)
    val pHipR = project(pose.hipR)
    val torsoDepth = (pChest.depth + pPelvis.depth) * 0.5f
    val activeTorsoKit = if (monochromaticDemo) {
        SportswearPalette(
            topLight = skinLight,
            topMid = skinMid,
            topDeep = monoDeep,
            bottomLight = monoMid,
            bottomDeep = monoDeep,
            trim = Color.Transparent,
            shoeMain = skinMid,
            shoeAccent = skinShade,
            isSleeveless = true,
            isFullLeggings = false,
            isBarefootStudio = true
        )
    } else kit
    prims.add(RenderPrimitive(torsoDepth) {
        drawSculptedTorso(
            shL = Offset(pShL.sx, pShL.sy),
            shR = Offset(pShR.sx, pShR.sy),
            chest = Offset(pChest.sx, pChest.sy),
            waist = Offset(pWaist.sx, pWaist.sy),
            hipL = Offset(pHipL.sx, pHipL.sy),
            hipR = Offset(pHipR.sx, pHipR.sy),
            pelvis = Offset(pPelvis.sx, pPelvis.sy),
            neck = Offset(pNeck.sx, pNeck.sy),
            scale = scale * lt,
            kit = activeTorsoKit,
            skinLight = skinLight,
            skinShade = skinShade,
            waistWidthScale = proportions.waistWidthScale,
            muscleDefinition = proportions.muscleDefinition,
            monochromaticDemo = monochromaticDemo
        )
    })

    // Sculpted 3D Head & Simplified Friendly Face (smooth blue material matching body)
    val pHead = project(pose.head)
    val gazeOffset = (sin(yawRad) * 0.60f).coerceIn(-0.60f, 0.60f)
    prims.add(RenderPrimitive(pHead.depth + 0.04f) {
        drawFito3DHead(
            center = Offset(pHead.sx, pHead.sy),
            radius = scale * proportions.headRadiusRatio,
            gazeX = gazeOffset,
            facePitch = pose.facePitchRad,
            expression = if (isMistake) FitoExpression.SURPRISE else expression,
            isBlinking = isBlinking,
            isMistakeTint = isMistake
        )
    })

    // Add spherical joint caps so shoulders, elbows, and knees remain smooth at all 3D orbit angles
    listOf(
        Triple(pose.shoulderL, 0.048f, upperArmLight to upperArmDeep),
        Triple(pose.shoulderR, 0.048f, upperArmLight to upperArmDeep),
        Triple(pose.elbowL, 0.035f, skinLight to skinShade),
        Triple(pose.elbowR, 0.035f, skinLight to skinShade),
        Triple(pose.kneeL, 0.046f, calfLight to calfDeep),
        Triple(pose.kneeR, 0.046f, calfLight to calfDeep)
    ).forEach { (joint, radiusWorld, colors) ->
        val jp = project(joint)
        val jr = radiusWorld * lt * scale
        prims.add(RenderPrimitive(jp.depth + 0.002f) {
            drawJointSphereCap(Offset(jp.sx, jp.sy), jr, colors.first, colors.second)
        })
    }

    // Execute painter's algorithm depth-sorted rendering
    prims.sortBy { it.depth }
    prims.forEach { it.draw(this) }

    // Anatomically aligned Primary vs Secondary muscle overlays (or mistake joint alerts)
    if (highlightMuscles) {
        drawAnatomicalMuscleOverlays(
            pose = pose,
            primaryMuscles = primaryMuscles,
            secondaryMuscles = secondaryMuscles,
            affectedZones = affectedZones,
            isMistake = isMistake,
            contractionPulse = contractionPulse,
            scale = scale * lt,
            project = ::project
        )
    }
}

private fun DrawScope.drawVolumetricLimb(
    start: Offset,
    end: Offset,
    rStart: Float,
    rEnd: Float,
    colorLight: Color,
    colorDeep: Color,
    cuffFraction: Float?,
    cuffColor: Color
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val midX = (start.x + end.x) * 0.5f
    val midY = (start.y + end.y) * 0.5f
    val bellyR = maxOf(rStart, rEnd) * 1.07f

    val path = Path().apply {
        moveTo(start.x + nx * rStart, start.y + ny * rStart)
        quadraticTo(midX + nx * bellyR, midY + ny * bellyR, end.x + nx * rEnd, end.y + ny * rEnd)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(end.x - rEnd, end.y - rEnd, end.x + rEnd, end.y + rEnd),
            startAngleDegrees = (kotlin.math.atan2(ny, nx) * 180f / PI.toFloat()),
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        quadraticTo(midX - nx * bellyR, midY - ny * bellyR, start.x - nx * rStart, start.y - ny * rStart)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(start.x - rStart, start.y - rStart, start.x + rStart, start.y + rStart),
            startAngleDegrees = (kotlin.math.atan2(-ny, -nx) * 180f / PI.toFloat()),
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        close()
    }

    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(colorLight, colorLight.copy(alpha = 0.85f), colorDeep),
            start = Offset(midX - nx * bellyR, midY - ny * bellyR),
            end = Offset(midX + nx * bellyR, midY + ny * bellyR)
        )
    )
    // Specular 3D rim highlight along muscle ridge
    drawLine(
        color = Color.White.copy(alpha = 0.35f),
        start = Offset(start.x - nx * rStart * 0.35f, start.y - ny * rStart * 0.35f),
        end = Offset(end.x - nx * rEnd * 0.35f, end.y - ny * rEnd * 0.35f),
        strokeWidth = (rEnd * 0.38f).coerceAtLeast(1.5f),
        cap = StrokeCap.Round
    )

    if (cuffFraction != null) {
        val cx = start.x + dx * cuffFraction
        val cy = start.y + dy * cuffFraction
        val rCuff = rStart + (rEnd - rStart) * cuffFraction
        drawLine(
            color = cuffColor,
            start = Offset(cx - nx * rCuff, cy - ny * rCuff),
            end = Offset(cx + nx * rCuff, cy + ny * rCuff),
            strokeWidth = (rCuff * 0.32f).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawAthleticFoot(
    ankle: Offset,
    toe: Offset,
    footRadius: Float,
    shoeColor: Color,
    soleColor: Color,
    isBarefoot: Boolean
) {
    val dx = toe.x - ankle.x
    val dy = toe.y - ankle.y
    val len = hypot(dx, dy).coerceAtLeast(footRadius * 1.4f)
    val ux = dx / len
    val uy = dy / len
    val topCenter = Offset(ankle.x + ux * (len * 0.45f), ankle.y + uy * (len * 0.45f))

    // White athletic midsole
    if (!isBarefoot) {
        drawLine(
            color = soleColor,
            start = Offset(ankle.x - ux * footRadius * 0.3f, ankle.y + footRadius * 0.55f),
            end = Offset(toe.x + ux * footRadius * 0.4f, toe.y + footRadius * 0.45f),
            strokeWidth = footRadius * 0.9f,
            cap = StrokeCap.Round
        )
    }
    // Shoe upper / foot contour
    drawLine(
        color = shoeColor,
        start = ankle,
        end = topCenter,
        strokeWidth = footRadius * 1.45f,
        cap = StrokeCap.Round
    )
    drawCircle(color = shoeColor, radius = footRadius * 0.72f, center = toe)
    if (!isBarefoot) {
        // White laces detail
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(ankle.x + ux * (len * 0.25f), ankle.y - footRadius * 0.25f),
            end = Offset(ankle.x + ux * (len * 0.62f), ankle.y - footRadius * 0.05f),
            strokeWidth = (footRadius * 0.22f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRoundedHand(
    wrist: Offset,
    elbow: Offset,
    handRadius: Float,
    skinLight: Color,
    skinShade: Color
) {
    val dx = wrist.x - elbow.x
    val dy = wrist.y - elbow.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val handCenter = Offset(wrist.x + (dx / len) * handRadius * 0.45f, wrist.y + (dy / len) * handRadius * 0.45f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFB8E0FF), skinLight, skinShade),
            center = Offset(handCenter.x - handRadius * 0.2f, handCenter.y - handRadius * 0.2f),
            radius = handRadius * 1.25f
        ),
        radius = handRadius * 0.85f,
        center = handCenter
    )
}

private fun DrawScope.drawSculptedTorso(
    shL: Offset,
    shR: Offset,
    chest: Offset,
    waist: Offset,
    hipL: Offset,
    hipR: Offset,
    pelvis: Offset,
    neck: Offset,
    scale: Float,
    kit: SportswearPalette,
    skinLight: Color,
    skinShade: Color,
    waistWidthScale: Float = 1f,
    muscleDefinition: Float = 1f,
    monochromaticDemo: Boolean = true
) {
    // Smooth neck cylinder connecting head and shoulders
    drawVolumetricLimb(neck, chest, scale * 0.048f, scale * 0.064f, skinLight, skinShade, null, Color.Transparent)

    // Natural athletic shoulder-to-waist taper (clean human proportions, not exaggerated bulk)
    val shWidth = hypot(shR.x - shL.x, shR.y - shL.y).coerceAtLeast(scale * 0.18f)
    val waistHalf = shWidth * 0.37f * waistWidthScale
    val shDirX = if (shWidth > 1f) (shR.x - shL.x) / shWidth else 1f
    val shDirY = if (shWidth > 1f) (shR.y - shL.y) / shWidth else 0f

    val waistL = Offset(waist.x - shDirX * waistHalf, waist.y - shDirY * waistHalf)
    val waistR = Offset(waist.x + shDirX * waistHalf, waist.y + shDirY * waistHalf)
    val outerHipL = Offset(hipL.x - shDirX * scale * 0.048f, hipL.y - shDirY * scale * 0.048f)
    val outerHipR = Offset(hipR.x + shDirX * scale * 0.048f, hipR.y + shDirY * scale * 0.048f)

    // Pelvis / lower torso seamless wrap
    val shortsPath = Path().apply {
        moveTo(waistL.x, waistL.y)
        lineTo(waistR.x, waistR.y)
        lineTo(outerHipR.x, outerHipR.y)
        lineTo(pelvis.x, pelvis.y + scale * 0.04f)
        lineTo(outerHipL.x, outerHipL.y)
        close()
    }
    drawPath(
        path = shortsPath,
        brush = Brush.verticalGradient(listOf(kit.bottomLight, kit.bottomDeep))
    )

    // Sculpted upper torso (monochromatic smooth blue clay/skin or blue-and-white coach kit)
    val topPath = Path().apply {
        moveTo(shL.x, shL.y - scale * 0.018f)
        quadraticTo(neck.x, neck.y + scale * 0.02f, shR.x, shR.y - scale * 0.018f)
        lineTo(waistR.x, waistR.y)
        quadraticTo(waist.x, waist.y + scale * 0.02f, waistL.x, waistL.y)
        close()
    }
    drawPath(
        path = topPath,
        brush = Brush.linearGradient(
            colors = listOf(kit.topLight, kit.topMid, kit.topDeep),
            start = Offset(shL.x, shL.y),
            end = Offset(waistR.x, waistR.y)
        )
    )

    if (!monochromaticDemo && kit.trim != Color.Transparent) {
        drawLine(
            color = kit.trim.copy(alpha = 0.85f),
            start = Offset(lerpF(shL.x, chest.x, 0.16f), lerpF(shL.y, chest.y, 0.16f) + scale * 0.02f),
            end = Offset(waistL.x + shDirX * scale * 0.01f, waistL.y),
            strokeWidth = (scale * 0.015f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = kit.trim.copy(alpha = 0.85f),
            start = Offset(lerpF(shR.x, chest.x, 0.16f), lerpF(shR.y, chest.y, 0.16f) + scale * 0.02f),
            end = Offset(waistR.x - shDirX * scale * 0.01f, waistR.y),
            strokeWidth = (scale * 0.015f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }

    // Defined but natural athletic muscles (pectorals, serratus/abs specular & soft shadow line)
    if (muscleDefinition > 0.05f) {
        val m = muscleDefinition.coerceIn(0f, 1f)
        val pecOffset = shWidth * 0.17f
        val pecRadius = scale * 0.052f
        drawCircle(
            color = Color.White.copy(alpha = 0.16f * m),
            radius = pecRadius,
            center = Offset(chest.x - pecOffset * abs(shDirX).coerceAtLeast(0.35f), chest.y)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.12f * m),
            radius = pecRadius,
            center = Offset(chest.x + pecOffset * abs(shDirX).coerceAtLeast(0.35f), chest.y)
        )
        val abMid = Offset((chest.x + waist.x) * 0.5f, (chest.y + waist.y) * 0.5f)
        drawLine(
            color = kit.topDeep.copy(alpha = 0.36f * m),
            start = Offset(chest.x, chest.y + scale * 0.028f),
            end = Offset(waist.x, waist.y - scale * 0.02f),
            strokeWidth = (scale * 0.011f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
        drawCircle(color = Color.White.copy(alpha = 0.11f * m), radius = scale * 0.022f, center = abMid)
    }
}

/**
 * Shared sculptural 3D Fito head renderer:
 * Consistent smooth monochromatic blue 3D material, luminous blue eyes,
 * and simplified, friendly facial expressions across all exercise screens.
 */
fun DrawScope.drawFito3DHead(
    center: Offset,
    radius: Float,
    gazeX: Float = 0f,
    facePitch: Float = 0f,
    expression: FitoExpression = FitoExpression.HAPPINESS,
    isBlinking: Boolean = false,
    isMistakeTint: Boolean = false
) {
    // 1. Subtle anatomical ear contours matching smooth blue material
    val earVisibilityL = (1f - gazeX).coerceIn(0.2f, 1f)
    val earVisibilityR = (1f + gazeX).coerceIn(0.2f, 1f)
    if (earVisibilityL > 0.3f) {
        drawCircle(
            color = Color(0xFF4B95F6),
            radius = radius * 0.18f * earVisibilityL,
            center = Offset(center.x - radius * (0.93f - gazeX * 0.16f), center.y + radius * 0.06f)
        )
    }
    if (earVisibilityR > 0.3f) {
        drawCircle(
            color = Color(0xFF2871D8),
            radius = radius * 0.18f * earVisibilityR,
            center = Offset(center.x + radius * (0.93f + gazeX * 0.16f), center.y + radius * 0.06f)
        )
    }

    // 2. Smooth 3D monochromatic blue cranium & jawline
    val baseShadow = if (isMistakeTint) Color(0xFFE58C73) else Color(0xFF1A52B8)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFB5DEFF), Color(0xFF69B2FF), Color(0xFF3982F0), baseShadow),
            center = Offset(center.x - radius * 0.24f + gazeX * radius * 0.18f, center.y - radius * 0.34f),
            radius = radius * 1.48f
        ),
        topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 1.02f),
        size = Size(radius * 1.84f, radius * 2.02f)
    )

    val shiftX = gazeX * radius * 0.40f
    val pitchY = facePitch * radius * 0.35f

    // 3. Simplified, friendly luminous blue eyes + clean brows
    val eyeSpread = radius * 0.33f * (1f - abs(gazeX) * 0.28f)
    val eyeY = center.y + pitchY - radius * 0.04f
    val eyeR = when (expression) {
        FitoExpression.SURPRISE -> radius * 0.23f
        FitoExpression.CONCENTRATION -> radius * 0.19f
        else -> radius * 0.215f
    }
    val leftEyeX = center.x + shiftX - eyeSpread
    val rightEyeX = center.x + shiftX + eyeSpread
    val eyesToDraw = if (abs(gazeX) > 0.5f) listOf(rightEyeX) else listOf(leftEyeX, rightEyeX)

    eyesToDraw.forEachIndexed { idx, ex ->
        val browRaise = when (expression) {
            FitoExpression.SURPRISE -> -radius * 0.09f
            FitoExpression.CONCENTRATION -> radius * 0.04f
            FitoExpression.ENCOURAGEMENT -> -radius * 0.03f
            FitoExpression.HAPPINESS -> -radius * 0.02f
        }
        val browTilt = when (expression) {
            FitoExpression.CONCENTRATION -> if (idx == 0 && eyesToDraw.size == 2) radius * 0.04f else -radius * 0.04f
            else -> 0f
        }
        val browY = eyeY - eyeR * 1.35f + browRaise
        val browPath = Path().apply {
            moveTo(ex - eyeR * 0.80f, browY + browTilt * 0.4f)
            quadraticTo(ex, browY - radius * 0.07f, ex + eyeR * 0.80f, browY - browTilt * 0.4f)
        }
        drawPath(
            browPath,
            color = Color(0xFF0E337D),
            style = Stroke(width = (radius * 0.095f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        )

        if (isBlinking) {
            val blinkPath = Path().apply {
                moveTo(ex - eyeR * 0.82f, eyeY)
                quadraticTo(ex, eyeY + eyeR * 0.30f, ex + eyeR * 0.82f, eyeY)
            }
            drawPath(
                blinkPath,
                color = Color(0xFF0E337D),
                style = Stroke(width = (radius * 0.085f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            )
        } else {
            // Soft luminous cyan-blue eye glow + crisp clean eye
            drawCircle(
                color = Color(0xFF7DD3FC).copy(alpha = 0.32f),
                radius = eyeR * 1.24f,
                center = Offset(ex, eyeY)
            )
            drawOval(
                color = Color.White,
                topLeft = Offset(ex - eyeR, eyeY - eyeR * 0.92f),
                size = Size(eyeR * 2f, eyeR * 1.84f)
            )
            val irisX = ex + gazeX * eyeR * 0.16f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF67E8F9), Color(0xFF0284C7), Color(0xFF1D4ED8)),
                    center = Offset(irisX, eyeY),
                    radius = eyeR * 0.76f
                ),
                radius = eyeR * 0.76f,
                center = Offset(irisX, eyeY)
            )
            drawCircle(
                color = Color(0xFF091B42),
                radius = eyeR * 0.37f,
                center = Offset(irisX, eyeY)
            )
            drawCircle(
                color = Color.White,
                radius = eyeR * 0.24f,
                center = Offset(irisX - eyeR * 0.22f, eyeY - eyeR * 0.24f)
            )
        }
    }

    // 4. Simplified gentle nose contour
    drawOval(
        color = Color(0x2E0B2D7A),
        topLeft = Offset(center.x + shiftX - radius * 0.07f, center.y + pitchY + radius * 0.15f),
        size = Size(radius * 0.14f, radius * 0.09f)
    )

    // 5. Simplified friendly mouth (clean subtle curves, never cartoonish)
    val mouthCx = center.x + shiftX
    val mouthY = center.y + pitchY + radius * 0.44f
    val strokeMouth = (radius * 0.075f).coerceAtLeast(1.8f)
    when (expression) {
        FitoExpression.SURPRISE -> {
            drawOval(
                color = Color(0xFF0E295E),
                topLeft = Offset(mouthCx - radius * 0.095f, mouthY - radius * 0.075f),
                size = Size(radius * 0.19f, radius * 0.20f)
            )
        }
        FitoExpression.CONCENTRATION -> {
            val path = Path().apply {
                moveTo(mouthCx - radius * 0.20f, mouthY)
                quadraticTo(mouthCx, mouthY + radius * 0.05f, mouthCx + radius * 0.20f, mouthY - radius * 0.01f)
            }
            drawPath(path, color = Color(0xFF0E295E), style = Stroke(width = strokeMouth, cap = StrokeCap.Round))
        }
        FitoExpression.ENCOURAGEMENT, FitoExpression.HAPPINESS -> {
            val smile = Path().apply {
                moveTo(mouthCx - radius * 0.25f, mouthY - radius * 0.02f)
                quadraticTo(mouthCx, mouthY + radius * 0.20f, mouthCx + radius * 0.25f, mouthY - radius * 0.03f)
            }
            drawPath(smile, color = Color(0xFF0E295E), style = Stroke(width = strokeMouth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
