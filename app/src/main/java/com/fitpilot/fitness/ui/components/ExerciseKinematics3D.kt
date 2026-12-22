package com.fitpilot.fitness.ui.components

import com.fitpilot.fitness.domain.PoseKey
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fixed anatomical bone lengths (meters, ~1.72m adult human proportions).
 * Enforced strictly by the FK spine builder and analytical 2-bone IK limb solver
 * so limbs never stretch, shrink, or distort across any animation frame.
 */
object RigBoneLengths {
    const val PELVIS_TO_WAIST = 0.165f
    const val WAIST_TO_CHEST = 0.215f
    const val CHEST_TO_NECK = 0.160f
    const val NECK_TO_HEAD = 0.145f

    const val SHOULDER_HALF_W = 0.195f
    const val SHOULDER_OFFSET_Y = 0.055f
    const val HIP_HALF_W = 0.105f

    const val UPPER_ARM = 0.285f
    const val FOREARM = 0.255f

    const val THIGH = 0.420f
    const val SHIN = 0.405f
    const val FOOT_LEN = 0.145f

    const val ANKLE_GROUND_CLEARANCE = 0.065f
    const val WRIST_GROUND_CLEARANCE = 0.032f
    const val KNEE_GROUND_CLEARANCE = 0.050f
    const val TOE_GROUND_CLEARANCE = 0.028f
}

private fun Vec3.dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

private fun Vec3.cross(o: Vec3): Vec3 = Vec3(
    y * o.z - z * o.y,
    z * o.x - x * o.z,
    x * o.y - y * o.x
)

internal fun Vec3.length(): Float = sqrt(x * x + y * y + z * z)

internal fun Vec3.normalized(fallback: Vec3 = Vec3(0f, 1f, 0f)): Vec3 {
    val l = length()
    return if (l > 1e-5f) Vec3(x / l, y / l, z / l) else fallback
}

private fun lerpF3(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpV(a: Vec3, b: Vec3, t: Float): Vec3 = Vec3(
    a.x + (b.x - a.x) * t,
    a.y + (b.y - a.y) * t,
    a.z + (b.z - a.z) * t
)

private fun smoothStep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/**
 * Exact 3D analytical two-bone inverse kinematics solver (law of cosines).
 * Guarantees that |mid - root| == l1 and |end - mid| == l2 on every frame.
 */
private fun solveTwoBoneIK(
    root: Vec3,
    target: Vec3,
    l1: Float,
    l2: Float,
    poleHint: Vec3
): Pair<Vec3, Vec3> {
    val delta = target - root
    val minReach = abs(l1 - l2) + 0.015f
    val maxReach = (l1 + l2) - 0.008f
    val rawDist = delta.length()
    val dir = if (rawDist > 1e-5f) delta * (1f / rawDist) else Vec3(0f, -1f, 0f)
    val d = rawDist.coerceIn(minReach, maxReach)

    val end = root + dir * d
    val cosAngle = ((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f)
    val along = l1 * cosAngle
    val perpLen = sqrt((l1 * l1 - along * along).coerceAtLeast(0f))

    // Project poleHint onto plane orthogonal to bone axis
    val poleProj = poleHint - dir * poleHint.dot(dir)
    val fallback = if (abs(dir.y) < 0.9f) Vec3(0f, 1f, 0f) else Vec3(0f, 0f, 1f)
    val ortho = if (poleProj.length() > 1e-4f) {
        poleProj.normalized()
    } else {
        dir.cross(fallback).normalized(Vec3(1f, 0f, 0f))
    }

    val mid = root + dir * along + ortho * perpLen
    return mid to end
}

/**
 * Places a foot toe segment strictly of length [RigBoneLengths.FOOT_LEN] from the ankle.
 */
private fun placeFootToe(ankle: Vec3, forwardDir: Vec3, groundClampY: Float? = RigBoneLengths.TOE_GROUND_CLEARANCE): Vec3 {
    val dir = forwardDir.normalized(Vec3(0f, 0f, 1f))
    val rawToe = ankle + dir * RigBoneLengths.FOOT_LEN
    return if (groundClampY != null && rawToe.y < groundClampY) {
        // Re-project horizontally keeping exact FOOT_LEN
        val dy = groundClampY - ankle.y
        val clampedDy = dy.coerceIn(-RigBoneLengths.FOOT_LEN + 0.005f, RigBoneLengths.FOOT_LEN - 0.005f)
        val horizLen = sqrt((RigBoneLengths.FOOT_LEN * RigBoneLengths.FOOT_LEN - clampedDy * clampedDy).coerceAtLeast(0f))
        val hDir = Vec3(dir.x, 0f, dir.z).normalized(Vec3(0f, 0f, 1f))
        Vec3(ankle.x + hDir.x * horizLen, ankle.y + clampedDy, ankle.z + hDir.z * horizLen)
    } else {
        rawToe
    }
}

private data class TorsoFrame(
    val pelvis: Vec3,
    val waist: Vec3,
    val chest: Vec3,
    val neck: Vec3,
    val head: Vec3,
    val shoulderL: Vec3,
    val shoulderR: Vec3,
    val hipL: Vec3,
    val hipR: Vec3
)

/**
 * Builds the axial torso + constant-width hip & shoulder mounts using fixed segment lengths.
 */
private fun buildTorsoFrame(
    pelvis: Vec3,
    lowerDir: Vec3,
    upperDir: Vec3,
    neckDir: Vec3,
    headDir: Vec3,
    rightAxisHint: Vec3 = Vec3(1f, 0f, 0f)
): TorsoFrame {
    val dLower = lowerDir.normalized(Vec3(0f, 1f, 0f))
    val dUpper = upperDir.normalized(dLower)
    val dNeck = neckDir.normalized(dUpper)
    val dHead = headDir.normalized(dNeck)

    val waist = pelvis + dLower * RigBoneLengths.PELVIS_TO_WAIST
    val chest = waist + dUpper * RigBoneLengths.WAIST_TO_CHEST
    val neck = chest + dNeck * RigBoneLengths.CHEST_TO_NECK
    val head = neck + dHead * RigBoneLengths.NECK_TO_HEAD

    // Orthogonal right axes for fixed-width pelvis and shoulders
    val hipRight = (rightAxisHint - dLower * rightAxisHint.dot(dLower)).normalized(Vec3(1f, 0f, 0f))
    val shRight = (rightAxisHint - dUpper * rightAxisHint.dot(dUpper)).normalized(Vec3(1f, 0f, 0f))

    val shoulderMid = waist + dUpper * (RigBoneLengths.WAIST_TO_CHEST + RigBoneLengths.SHOULDER_OFFSET_Y)
    val shoulderL = shoulderMid - shRight * RigBoneLengths.SHOULDER_HALF_W
    val shoulderR = shoulderMid + shRight * RigBoneLengths.SHOULDER_HALF_W
    val hipL = pelvis - hipRight * RigBoneLengths.HIP_HALF_W
    val hipR = pelvis + hipRight * RigBoneLengths.HIP_HALF_W

    return TorsoFrame(
        pelvis = pelvis,
        waist = waist,
        chest = chest,
        neck = neck,
        head = head,
        shoulderL = shoulderL,
        shoulderR = shoulderR,
        hipL = hipL,
        hipR = hipR
    )
}

private fun assemblePose(
    torso: TorsoFrame,
    targetWristL: Vec3,
    poleElbowL: Vec3,
    targetWristR: Vec3,
    poleElbowR: Vec3,
    targetAnkleL: Vec3,
    poleKneeL: Vec3,
    footDirL: Vec3,
    targetAnkleR: Vec3,
    poleKneeR: Vec3,
    footDirR: Vec3,
    facePitchRad: Float = 0f,
    clampToesToFloor: Boolean = true,
    groundMinY: Float? = null
): FitoBodyPose3D {
    val (elbowL, wristL) = solveTwoBoneIK(
        torso.shoulderL, targetWristL, RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, poleElbowL
    )
    val (elbowR, wristR) = solveTwoBoneIK(
        torso.shoulderR, targetWristR, RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, poleElbowR
    )
    val (kneeL, ankleL) = solveTwoBoneIK(
        torso.hipL, targetAnkleL, RigBoneLengths.THIGH, RigBoneLengths.SHIN, poleKneeL
    )
    val (kneeR, ankleR) = solveTwoBoneIK(
        torso.hipR, targetAnkleR, RigBoneLengths.THIGH, RigBoneLengths.SHIN, poleKneeR
    )

    val toeFloor = if (clampToesToFloor) RigBoneLengths.TOE_GROUND_CLEARANCE else null
    val toeL = placeFootToe(ankleL, footDirL, toeFloor)
    val toeR = placeFootToe(ankleR, footDirR, toeFloor)

    val raw = FitoBodyPose3D(
        pelvis = torso.pelvis,
        waist = torso.waist,
        chest = torso.chest,
        neck = torso.neck,
        head = torso.head,
        shoulderL = torso.shoulderL,
        elbowL = elbowL,
        wristL = wristL,
        shoulderR = torso.shoulderR,
        elbowR = elbowR,
        wristR = wristR,
        hipL = torso.hipL,
        kneeL = kneeL,
        ankleL = ankleL,
        toeL = toeL,
        hipR = torso.hipR,
        kneeR = kneeR,
        ankleR = ankleR,
        toeR = toeR,
        facePitchRad = facePitchRad
    )

    if (groundMinY == null) return raw

    val lowestY = minOf(
        raw.toeL.y, raw.toeR.y,
        raw.ankleL.y - 0.03f, raw.ankleR.y - 0.03f,
        raw.wristL.y, raw.wristR.y,
        raw.elbowL.y, raw.elbowR.y,
        raw.kneeL.y, raw.kneeR.y,
        raw.pelvis.y
    )
    val shiftY = groundMinY - lowestY
    if (abs(shiftY) < 0.002f) return raw
    return shiftPoseY(raw, shiftY)
}

private fun shiftPoseY(p: FitoBodyPose3D, dy: Float): FitoBodyPose3D = FitoBodyPose3D(
    pelvis = p.pelvis + Vec3(0f, dy, 0f),
    waist = p.waist + Vec3(0f, dy, 0f),
    chest = p.chest + Vec3(0f, dy, 0f),
    neck = p.neck + Vec3(0f, dy, 0f),
    head = p.head + Vec3(0f, dy, 0f),
    shoulderL = p.shoulderL + Vec3(0f, dy, 0f),
    elbowL = p.elbowL + Vec3(0f, dy, 0f),
    wristL = p.wristL + Vec3(0f, dy, 0f),
    shoulderR = p.shoulderR + Vec3(0f, dy, 0f),
    elbowR = p.elbowR + Vec3(0f, dy, 0f),
    wristR = p.wristR + Vec3(0f, dy, 0f),
    hipL = p.hipL + Vec3(0f, dy, 0f),
    kneeL = p.kneeL + Vec3(0f, dy, 0f),
    ankleL = p.ankleL + Vec3(0f, dy, 0f),
    toeL = p.toeL + Vec3(0f, dy, 0f),
    hipR = p.hipR + Vec3(0f, dy, 0f),
    kneeR = p.kneeR + Vec3(0f, dy, 0f),
    ankleR = p.ankleR + Vec3(0f, dy, 0f),
    toeR = p.toeR + Vec3(0f, dy, 0f),
    facePitchRad = p.facePitchRad
)

private fun uprightStandingTorso(pelvisPos: Vec3 = Vec3(0f, 0.89f, 0f), leanZ: Float = 0.03f): TorsoFrame =
    buildTorsoFrame(
        pelvis = pelvisPos,
        lowerDir = Vec3(0f, 1f, leanZ),
        upperDir = Vec3(0f, 1f, leanZ * 0.6f),
        neckDir = Vec3(0f, 1f, 0f),
        headDir = Vec3(0f, 1f, 0.04f)
    )

/**
 * Primary fixed-bone articulated kinematic solver for all 17 exercises.
 *
 * @param poseKey distinct pose key (including INCLINE_PUSHUP & STEP_TOUCH)
 * @param phase normalized movement phase 0f (Starting position) .. 1f (Peak / End position)
 * @param isMistake highlights common biomechanical fault when true
 */
fun solveArticulatedExercisePose(
    poseKey: PoseKey,
    phase: Float,
    isMistake: Boolean
): FitoBodyPose3D {
    val p = smoothStep(phase)
    val rawPhase = phase.coerceIn(0f, 1f)

    return when (poseKey) {
        PoseKey.SQUAT -> {
            // Feet remain planted shoulder-width apart; pelvis hinges back and down
            val pelvisY = lerpF3(0.885f, 0.495f, p)
            val pelvisZ = lerpF3(0.0f, -0.22f, p)
            val torsoLeanZ = lerpF3(0.02f, if (isMistake) 0.72f else 0.48f, p)
            val torso = buildTorsoFrame(
                pelvis = Vec3(0f, pelvisY, pelvisZ),
                lowerDir = Vec3(0f, 1f, torsoLeanZ),
                upperDir = Vec3(0f, 1f, torsoLeanZ * 0.9f),
                neckDir = Vec3(0f, 1f, torsoLeanZ * 0.5f),
                headDir = Vec3(0f, 1f, 0.12f)
            )
            // Mistake: heels lift + knees cave inward (valgus)
            val heelLift = if (isMistake) 0.065f * p else 0f
            val kneePoleX = if (isMistake) 0.55f * p else -0.22f * p
            val wristTargetL = lerpV(
                Vec3(-0.26f, 0.85f, 0.04f),
                Vec3(-0.18f, torso.chest.y + 0.04f, torso.chest.z + 0.46f),
                p
            )
            val wristTargetR = lerpV(
                Vec3(0.26f, 0.85f, 0.04f),
                Vec3(0.18f, torso.chest.y + 0.04f, torso.chest.z + 0.46f),
                p
            )
            assemblePose(
                torso = torso,
                targetWristL = wristTargetL,
                poleElbowL = Vec3(-0.35f, -0.8f, 0.1f),
                targetWristR = wristTargetR,
                poleElbowR = Vec3(0.35f, -0.8f, 0.1f),
                targetAnkleL = Vec3(-0.16f, RigBoneLengths.ANKLE_GROUND_CLEARANCE + heelLift, 0.0f),
                poleKneeL = Vec3(kneePoleX, 0.1f, 1f),
                footDirL = Vec3(-0.18f, -0.15f, 1f),
                targetAnkleR = Vec3(0.16f, RigBoneLengths.ANKLE_GROUND_CLEARANCE + heelLift, 0.0f),
                poleKneeR = Vec3(-kneePoleX, 0.1f, 1f),
                footDirR = Vec3(0.18f, -0.15f, 1f),
                facePitchRad = -0.05f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.WALL_SIT -> {
            // Back pressed upright against rear wall (z = -0.28f), vertical shins over planted feet
            val slide = 0.72f + 0.28f * p
            val breath = sin(rawPhase * PI.toFloat()) * 0.01f
            val pelvisY = lerpF3(0.84f, 0.485f, slide) + breath
            val pelvisZ = -0.23f
            val upperLean = if (isMistake) 0.42f else 0.0f
            val torso = buildTorsoFrame(
                pelvis = Vec3(0f, pelvisY, pelvisZ),
                lowerDir = Vec3(0f, 1f, 0.0f),
                upperDir = Vec3(0f, 1f, upperLean),
                neckDir = Vec3(0f, 1f, upperLean * 0.4f),
                headDir = Vec3(0f, 1f, 0.08f)
            )
            // Mistake: knees drift forward past toes
            val footZ = if (isMistake) 0.04f else 0.18f
            assemblePose(
                torso = torso,
                targetWristL = Vec3(-0.20f, pelvisY + 0.14f, pelvisZ + 0.18f),
                poleElbowL = Vec3(-0.4f, -0.6f, -0.3f),
                targetWristR = Vec3(0.20f, pelvisY + 0.14f, pelvisZ + 0.18f),
                poleElbowR = Vec3(0.4f, -0.6f, -0.3f),
                targetAnkleL = Vec3(-0.15f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ),
                poleKneeL = Vec3(-0.08f, 0.1f, 1f),
                footDirL = Vec3(-0.08f, -0.1f, 1f),
                targetAnkleR = Vec3(0.15f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ),
                poleKneeR = Vec3(0.08f, 0.1f, 1f),
                footDirR = Vec3(0.08f, -0.1f, 1f),
                facePitchRad = 0f,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.INCLINE_PUSHUP -> {
            // Distinct upright wall/incline push-up leaning toward front wall at z = +0.52f
            val wallZ = 0.50f
            val bodyLeanDeg = lerpF3(18f, 34f, p)
            val rad = bodyLeanDeg * (PI.toFloat() / 180f)
            val footZ = -0.36f
            val hipDist = RigBoneLengths.THIGH + RigBoneLengths.SHIN - 0.02f
            val sagOffset = if (isMistake) 0.10f * p else 0f
            val pelvis = Vec3(0f, RigBoneLengths.ANKLE_GROUND_CLEARANCE + cos(rad) * hipDist, footZ + sin(rad) * hipDist + sagOffset)
            val spineDir = if (isMistake) Vec3(0f, cos(rad - 0.18f), sin(rad - 0.18f)) else Vec3(0f, cos(rad), sin(rad))
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = spineDir,
                upperDir = Vec3(0f, cos(rad), sin(rad)),
                neckDir = Vec3(0f, cos(rad), sin(rad)),
                headDir = Vec3(0f, cos(rad * 0.7f), sin(rad * 0.7f))
            )
            val handY = (torso.shoulderL.y - 0.02f).coerceIn(1.05f, 1.32f)
            val elbowFlareX = if (isMistake) 0.95f else 0.48f
            assemblePose(
                torso = torso,
                targetWristL = Vec3(-0.24f, handY, wallZ),
                poleElbowL = Vec3(-elbowFlareX, -0.65f, -0.25f),
                targetWristR = Vec3(0.24f, handY, wallZ),
                poleElbowR = Vec3(elbowFlareX, -0.65f, -0.25f),
                targetAnkleL = Vec3(-0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ),
                poleKneeL = Vec3(-0.02f, 0.15f, 1f),
                footDirL = Vec3(0f, -0.25f, 1f),
                targetAnkleR = Vec3(0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ),
                poleKneeR = Vec3(0.02f, 0.15f, 1f),
                footDirR = Vec3(0f, -0.25f, 1f),
                facePitchRad = -0.18f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.PUSHUP -> {
            // Horizontal floor plank push-up: palms anchored on mat, feet anchored at rear
            val footZ = -0.84f
            val hipDist = RigBoneLengths.THIGH + RigBoneLengths.SHIN - 0.02f
            val highAngle = 0.25f // radians above horizontal
            val lowAngle = 0.09f
            val angle = lerpF3(highAngle, lowAngle, p)
            val sagY = if (isMistake) -0.13f * (0.4f + 0.6f * p) else 0f
            val pelvis = Vec3(0f, RigBoneLengths.ANKLE_GROUND_CLEARANCE + sin(angle) * hipDist + sagY, footZ + cos(angle) * hipDist)
            val lowerDir = if (isMistake) Vec3(0f, sin(angle + 0.22f), cos(angle + 0.22f)) else Vec3(0f, sin(angle), cos(angle))
            val upperDir = Vec3(0f, sin(angle), cos(angle))
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = lowerDir,
                upperDir = upperDir,
                neckDir = Vec3(0f, sin(angle + 0.05f), cos(angle + 0.05f)),
                headDir = Vec3(0f, sin(if (isMistake) angle - 0.25f else angle + 0.05f), cos(angle))
            )
            val palmZ = torso.shoulderL.z + 0.02f
            val elbowFlare = if (isMistake) 1.0f else 0.52f
            assemblePose(
                torso = torso,
                targetWristL = Vec3(-0.24f, RigBoneLengths.WRIST_GROUND_CLEARANCE, palmZ),
                poleElbowL = Vec3(-elbowFlare, 0.35f, -0.78f),
                targetWristR = Vec3(0.24f, RigBoneLengths.WRIST_GROUND_CLEARANCE, palmZ),
                poleElbowR = Vec3(elbowFlare, 0.35f, -0.78f),
                targetAnkleL = Vec3(-0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ),
                poleKneeL = Vec3(0f, 1f, 0f),
                footDirL = Vec3(0f, -1f, 0.2f),
                targetAnkleR = Vec3(0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ),
                poleKneeR = Vec3(0f, 1f, 0f),
                footDirR = Vec3(0f, -1f, 0.2f),
                facePitchRad = -0.35f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.PLANK -> {
            // Forearm isometric plank: elbows directly beneath shoulders, forearms flat on mat
            val breath = sin(rawPhase * PI.toFloat()) * 0.012f
            val sagY = if (isMistake) -0.13f else 0f
            val footZ = -0.86f
            val hipDist = RigBoneLengths.THIGH + RigBoneLengths.SHIN - 0.02f
            val baseAngle = 0.14f
            val pelvis = Vec3(0f, RigBoneLengths.ANKLE_GROUND_CLEARANCE + sin(baseAngle) * hipDist + sagY + breath, footZ + cos(baseAngle) * hipDist)
            val lowerDir = if (isMistake) Vec3(0f, 0.22f, 0.97f) else Vec3(0f, 0.08f, 0.99f)
            val upperDir = Vec3(0f, 0.04f, 1f)
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = lowerDir,
                upperDir = upperDir,
                neckDir = Vec3(0f, 0.08f, 1f),
                headDir = Vec3(0f, 0.10f, 1f)
            )
            // Solve forearms flat on the mat straight ahead of elbows beneath shoulders
            val shL = torso.shoulderL
            val shR = torso.shoulderR
            val elL = Vec3(shL.x, RigBoneLengths.WRIST_GROUND_CLEARANCE + 0.012f, shL.z)
            val elR = Vec3(shR.x, RigBoneLengths.WRIST_GROUND_CLEARANCE + 0.012f, shR.z)
            // Enforce exact UPPER_ARM & FOREARM lengths strictly from shoulder->elbow->wrist
            val dirUL = (elL - shL).normalized(Vec3(0f, -1f, 0f))
            val fixedElL = shL + dirUL * RigBoneLengths.UPPER_ARM
            val fixedWrL = fixedElL + Vec3(0.08f, 0f, 1f).normalized() * RigBoneLengths.FOREARM
            val dirUR = (elR - shR).normalized(Vec3(0f, -1f, 0f))
            val fixedElR = shR + dirUR * RigBoneLengths.UPPER_ARM
            val fixedWrR = fixedElR + Vec3(-0.08f, 0f, 1f).normalized() * RigBoneLengths.FOREARM

            val (kneeL, ankleL) = solveTwoBoneIK(torso.hipL, Vec3(-0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, 1f, 0f))
            val (kneeR, ankleR) = solveTwoBoneIK(torso.hipR, Vec3(0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footZ), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, 1f, 0f))
            val raw = FitoBodyPose3D(
                pelvis = torso.pelvis, waist = torso.waist, chest = torso.chest, neck = torso.neck, head = torso.head,
                shoulderL = shL, elbowL = fixedElL, wristL = fixedWrL,
                shoulderR = shR, elbowR = fixedElR, wristR = fixedWrR,
                hipL = torso.hipL, kneeL = kneeL, ankleL = ankleL, toeL = placeFootToe(ankleL, Vec3(0f, -1f, 0.2f)),
                hipR = torso.hipR, kneeR = kneeR, ankleR = ankleR, toeR = placeFootToe(ankleR, Vec3(0f, -1f, 0.2f)),
                facePitchRad = -0.30f
            )
            val lowest = minOf(raw.elbowL.y, raw.elbowR.y, raw.wristL.y, raw.wristR.y, raw.toeL.y, raw.toeR.y)
            shiftPoseY(raw, RigBoneLengths.TOE_GROUND_CLEARANCE - lowest)
        }

        PoseKey.GLUTE_BRIDGE -> {
            // Supine on mat: shoulders grounded, feet planted flat, hips lift into diagonal line
            val lift = p * (if (isMistake) 0.34f else 0.25f)
            val pelvis = Vec3(0f, 0.085f + lift, -0.02f)
            val anchorChestZ = 0.34f
            val torsoVec = Vec3(0f, 0.09f - pelvis.y, anchorChestZ - pelvis.z).normalized(Vec3(0f, 0f, 1f))
            val lowerDir = if (isMistake) {
                Vec3(0f, torsoVec.y + 0.24f, torsoVec.z).normalized()
            } else {
                torsoVec
            }
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = lowerDir,
                upperDir = Vec3(0f, 0.04f, 1f),
                neckDir = Vec3(0f, 0.08f, 1f),
                headDir = Vec3(0f, 0.16f, 0.98f)
            )
            assemblePose(
                torso = torso,
                targetWristL = Vec3(-0.24f, 0.04f, -0.06f),
                poleElbowL = Vec3(-0.5f, 0.1f, 0.4f),
                targetWristR = Vec3(0.24f, 0.04f, -0.06f),
                poleElbowR = Vec3(0.5f, 0.1f, 0.4f),
                targetAnkleL = Vec3(-0.12f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, -0.52f),
                poleKneeL = Vec3(-0.08f, 1f, -0.2f),
                footDirL = Vec3(0f, -0.2f, -1f),
                targetAnkleR = Vec3(0.12f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, -0.52f),
                poleKneeR = Vec3(0.08f, 1f, -0.2f),
                footDirR = Vec3(0f, -0.2f, -1f),
                facePitchRad = 0.35f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.CRUNCH -> {
            // Supine knees bent, feet planted; upper thoracic curl while pelvis stays anchored
            val curl = p * 0.48f
            val pelvis = Vec3(0f, 0.075f, -0.02f)
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = Vec3(0f, 0.08f + curl * 0.35f, 1f),
                upperDir = Vec3(0f, 0.18f + curl * 1.1f, 0.9f),
                neckDir = Vec3(0f, 0.25f + curl * (if (isMistake) 1.8f else 1.0f), 0.85f),
                headDir = Vec3(0f, 0.38f + curl * (if (isMistake) 2.1f else 1.0f), 0.82f)
            )
            // Hands rest gently near temples
            val templeL = torso.head + Vec3(-0.10f, 0.01f, -0.02f)
            val templeR = torso.head + Vec3(0.10f, 0.01f, -0.02f)
            assemblePose(
                torso = torso,
                targetWristL = templeL,
                poleElbowL = Vec3(-1f, 0.4f, 0.2f),
                targetWristR = templeR,
                poleElbowR = Vec3(1f, 0.4f, 0.2f),
                targetAnkleL = Vec3(-0.12f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, -0.52f),
                poleKneeL = Vec3(-0.08f, 1f, -0.15f),
                footDirL = Vec3(0f, -0.2f, -1f),
                targetAnkleR = Vec3(0.12f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, -0.52f),
                poleKneeR = Vec3(0.08f, 1f, -0.15f),
                footDirR = Vec3(0f, -0.2f, -1f),
                facePitchRad = 0.25f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.BIRD_DOG -> {
            // Tabletop start (hands under shoulders, knees under hips), extends R arm forward & L leg straight back
            val pelvis = Vec3(0f, 0.455f, -0.22f)
            val archMistake = if (isMistake) -0.22f * p else 0f
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = Vec3(0f, archMistake, 1f),
                upperDir = Vec3(0f, -archMistake * 0.4f, 1f),
                neckDir = Vec3(0f, 0.14f, 1f),
                headDir = Vec3(0f, 0.16f, 1f)
            )
            // Right arm transitions from planted on floor straight forward to shoulder height
            val rWrist = lerpV(
                Vec3(torso.shoulderR.x, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderR.z),
                Vec3(torso.shoulderR.x - 0.03f, torso.shoulderR.y + 0.02f, torso.shoulderR.z + RigBoneLengths.UPPER_ARM + RigBoneLengths.FOREARM - 0.02f),
                p
            )
            // Left leg transitions from bent knee under hip straight back to hip height
            val legLift = if (isMistake) 0.18f else 0.0f
            val lAnklePos = lerpV(
                Vec3(torso.hipL.x, RigBoneLengths.ANKLE_GROUND_CLEARANCE, torso.hipL.z - RigBoneLengths.SHIN),
                Vec3(torso.hipL.x, torso.hipL.y + legLift, torso.hipL.z - (RigBoneLengths.THIGH + RigBoneLengths.SHIN - 0.02f)),
                p
            )
            // Keep exact knee/ankle bones for left leg via IK with rear-facing target
            val (elL, wrL) = solveTwoBoneIK(torso.shoulderL, Vec3(torso.shoulderL.x, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderL.z), RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, Vec3(-0.25f, 0f, -1f))
            val (elR, wrR) = solveTwoBoneIK(torso.shoulderR, rWrist, RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, Vec3(0.25f, -0.5f, -0.5f))
            val (knL, anL) = solveTwoBoneIK(torso.hipL, lAnklePos, RigBoneLengths.THIGH, RigBoneLengths.SHIN, lerpV(Vec3(0f, -1f, 0f), Vec3(0f, -0.2f, 0f), p))
            val (knR, anR) = solveTwoBoneIK(torso.hipR, Vec3(torso.hipR.x, RigBoneLengths.ANKLE_GROUND_CLEARANCE, torso.hipR.z - RigBoneLengths.SHIN), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, -1f, 0.25f))
            val toeLDir = lerpV(Vec3(0f, -0.1f, -1f), Vec3(0f, -0.8f, -0.5f), p)
            val raw = FitoBodyPose3D(
                pelvis = torso.pelvis, waist = torso.waist, chest = torso.chest, neck = torso.neck, head = torso.head,
                shoulderL = torso.shoulderL, elbowL = elL, wristL = wrL,
                shoulderR = torso.shoulderR, elbowR = elR, wristR = wrR,
                hipL = torso.hipL, kneeL = knL, ankleL = anL, toeL = placeFootToe(anL, toeLDir, null),
                hipR = torso.hipR, kneeR = knR, ankleR = anR, toeR = placeFootToe(anR, Vec3(0f, -0.1f, -1f), RigBoneLengths.TOE_GROUND_CLEARANCE),
                facePitchRad = -0.20f
            )
            // Ground on planted left wrist & right knee
            val minSupportY = minOf(raw.wristL.y, raw.kneeR.y - 0.02f, raw.toeR.y)
            shiftPoseY(raw, RigBoneLengths.TOE_GROUND_CLEARANCE - minSupportY)
        }

        PoseKey.LUNGE -> {
            // Reverse lunge: left leg planted forward, right leg steps smoothly back into ~90° bend
            val pelvisY = lerpF3(0.885f, 0.56f, p)
            val pelvisZ = lerpF3(0.0f, -0.03f, p)
            val leanZ = if (isMistake) 0.52f * p else 0.08f * p
            val torso = buildTorsoFrame(
                pelvis = Vec3(0f, pelvisY, pelvisZ),
                lowerDir = Vec3(0f, 1f, leanZ),
                upperDir = Vec3(0f, 1f, leanZ),
                neckDir = Vec3(0f, 1f, 0f),
                headDir = Vec3(0f, 1f, 0.05f)
            )
            val frontFootZ = lerpF3(0.0f, 0.30f, p)
            val backFootZ = lerpF3(0.0f, -0.60f, p)
            val backAnkleY = lerpF3(RigBoneLengths.ANKLE_GROUND_CLEARANCE, 0.145f, p)
            val kneeCave = if (isMistake) 0.45f * p else -0.06f * p
            assemblePose(
                torso = torso,
                targetWristL = lerpV(Vec3(-0.26f, 0.85f, 0.04f), Vec3(-0.22f, torso.waist.y + 0.05f, torso.waist.z + 0.10f), p),
                poleElbowL = Vec3(-0.6f, -0.4f, -0.6f),
                targetWristR = lerpV(Vec3(0.26f, 0.85f, 0.04f), Vec3(0.22f, torso.waist.y + 0.05f, torso.waist.z + 0.10f), p),
                poleElbowR = Vec3(0.6f, -0.4f, -0.6f),
                targetAnkleL = Vec3(-0.115f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, frontFootZ),
                poleKneeL = Vec3(kneeCave, 0.1f, 1f),
                footDirL = Vec3(0f, -0.2f, 1f),
                targetAnkleR = Vec3(0.115f, backAnkleY, backFootZ),
                poleKneeR = Vec3(0.04f, -0.35f, 0.9f),
                footDirR = lerpV(Vec3(0f, -0.2f, 1f), Vec3(0f, -0.85f, 0.45f), p),
                facePitchRad = 0f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.JUMPING_JACK -> {
            // Explosive light hop with wide leg abduction and full sweeping overhead arm arc
            val airArc = sin(p * PI.toFloat()).coerceAtLeast(0f)
            val jumpLift = airArc * 0.125f
            val legSpread = lerpF3(0.11f, 0.35f, p)
            val pelvis = Vec3(0f, 0.88f + jumpLift, 0f)
            val torso = uprightStandingTorso(pelvis, leanZ = 0.01f)
            // Arms arc laterally from thighs (-78°) cleanly overhead (+74°)
            val armAngle = lerpF3(-1.34f, 1.28f, p)
            val armReach = RigBoneLengths.UPPER_ARM + RigBoneLengths.FOREARM - 0.03f
            val wristL = torso.shoulderL + Vec3(-cos(armAngle) * armReach, sin(armAngle) * armReach, 0.04f)
            val wristR = torso.shoulderR + Vec3(cos(armAngle) * armReach, sin(armAngle) * armReach, 0.04f)
            val stiffKnee = if (isMistake) 0f else airArc * 0.08f
            assemblePose(
                torso = torso,
                targetWristL = wristL,
                poleElbowL = Vec3(-0.35f, 0.0f, -0.4f),
                targetWristR = wristR,
                poleElbowR = Vec3(0.35f, 0.0f, -0.4f),
                targetAnkleL = Vec3(-legSpread, RigBoneLengths.ANKLE_GROUND_CLEARANCE + jumpLift * 0.82f, 0f),
                poleKneeL = Vec3(-0.1f, 0.1f, 1f - stiffKnee),
                footDirL = Vec3(-0.22f, -0.35f, 1f),
                targetAnkleR = Vec3(legSpread, RigBoneLengths.ANKLE_GROUND_CLEARANCE + jumpLift * 0.82f, 0f),
                poleKneeR = Vec3(0.1f, 0.1f, 1f - stiffKnee),
                footDirR = Vec3(0.22f, -0.35f, 1f),
                facePitchRad = 0f,
                clampToesToFloor = false,
                groundMinY = null
            )
        }

        PoseKey.STEP_TOUCH -> {
            // Distinct ZERO-JUMP low-impact lateral step-touch! Feet remain grounded; smooth lateral shift.
            val shiftX = lerpF3(-0.08f, 0.22f, p)
            val sway = sin(p * PI.toFloat())
            val bobY = -sway * 0.03f
            val leanZ = if (isMistake) 0.36f else 0.03f
            val pelvis = Vec3(shiftX, 0.875f + bobY, 0f)
            val torso = uprightStandingTorso(pelvis, leanZ = leanZ)
            // Lead foot steps smoothly right; trailing foot follows gently toward tap without hopping
            val rightFootX = lerpF3(0.115f, 0.35f, p)
            val leftFootX = lerpF3(-0.115f, 0.12f, p * p)
            val armSwing = p
            val wristL = lerpV(Vec3(-0.26f, 0.86f, 0.05f), Vec3(-0.46f, torso.chest.y - 0.02f, 0.18f), armSwing)
            val wristR = lerpV(Vec3(0.26f, 0.86f, 0.05f), Vec3(0.56f, torso.chest.y - 0.02f, 0.18f), armSwing)
            assemblePose(
                torso = torso,
                targetWristL = wristL,
                poleElbowL = Vec3(-0.45f, -0.65f, -0.25f),
                targetWristR = wristR,
                poleElbowR = Vec3(0.45f, -0.65f, -0.25f),
                targetAnkleL = Vec3(leftFootX, RigBoneLengths.ANKLE_GROUND_CLEARANCE, 0.0f),
                poleKneeL = Vec3(-0.06f, 0.15f, 1f),
                footDirL = Vec3(-0.1f, -0.15f, 1f),
                targetAnkleR = Vec3(rightFootX, RigBoneLengths.ANKLE_GROUND_CLEARANCE, 0.0f),
                poleKneeR = Vec3(0.06f, 0.15f, 1f),
                footDirR = Vec3(0.14f, -0.15f, 1f),
                facePitchRad = 0f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.MOUNTAIN_CLIMBER -> {
            // High plank with anchored hands; alternating knee drives smoothly straight toward chest
            val footBackZ = -0.82f
            val hipPike = if (isMistake) 0.22f else 0.0f
            val pelvis = Vec3(0f, 0.42f + hipPike, -0.18f)
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = Vec3(0f, if (isMistake) -0.15f else 0.16f, 1f),
                upperDir = Vec3(0f, 0.16f, 1f),
                neckDir = Vec3(0f, 0.18f, 1f),
                headDir = Vec3(0f, 0.15f, 1f)
            )
            val palmZ = torso.shoulderL.z + 0.03f
            val lAnkleTarget = lerpV(
                Vec3(-0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footBackZ),
                Vec3(-0.11f, 0.16f, -0.02f),
                p
            )
            val rAnkleTarget = lerpV(
                Vec3(0.11f, 0.16f, -0.08f),
                Vec3(0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, footBackZ),
                p
            )
            assemblePose(
                torso = torso,
                targetWristL = Vec3(-0.21f, RigBoneLengths.WRIST_GROUND_CLEARANCE, palmZ),
                poleElbowL = Vec3(-0.35f, 0.2f, -0.8f),
                targetWristR = Vec3(0.21f, RigBoneLengths.WRIST_GROUND_CLEARANCE, palmZ),
                poleElbowR = Vec3(0.35f, 0.2f, -0.8f),
                targetAnkleL = lAnkleTarget,
                poleKneeL = Vec3(0f, 1f, 0.2f),
                footDirL = Vec3(0f, -0.85f, -0.3f),
                targetAnkleR = rAnkleTarget,
                poleKneeR = Vec3(0f, 1f, 0.2f),
                footDirR = Vec3(0f, -0.85f, -0.3f),
                facePitchRad = -0.35f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.CAT_COW -> {
            // Tabletop mobility wave: p=0 Cow (gentle arch), p=1 Cat (rounded thoracic spine)
            val wave = (p - 0.5f) * 2f // -1 cow .. +1 cat
            val pelvis = Vec3(0f, 0.45f, -0.22f)
            val lowerY = wave * 0.42f
            val upperY = -wave * 0.36f
            val headDirY = if (isMistake && wave < 0f) 0.95f else -wave * 0.42f
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = Vec3(0f, lowerY, 1f),
                upperDir = Vec3(0f, upperY, 1f),
                neckDir = Vec3(0f, upperY * 1.1f, 1f),
                headDir = Vec3(0f, headDirY, 1f)
            )
            val (knL, anL) = solveTwoBoneIK(torso.hipL, Vec3(-0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, pelvis.z - RigBoneLengths.SHIN), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, -1f, 0.25f))
            val (knR, anR) = solveTwoBoneIK(torso.hipR, Vec3(0.11f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, pelvis.z - RigBoneLengths.SHIN), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, -1f, 0.25f))
            val (elL, wrL) = solveTwoBoneIK(torso.shoulderL, Vec3(torso.shoulderL.x, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderL.z), RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, Vec3(-0.2f, 0f, -1f))
            val (elR, wrR) = solveTwoBoneIK(torso.shoulderR, Vec3(torso.shoulderR.x, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderR.z), RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, Vec3(0.2f, 0f, -1f))
            val raw = FitoBodyPose3D(
                pelvis = torso.pelvis, waist = torso.waist, chest = torso.chest, neck = torso.neck, head = torso.head,
                shoulderL = torso.shoulderL, elbowL = elL, wristL = wrL,
                shoulderR = torso.shoulderR, elbowR = elR, wristR = wrR,
                hipL = torso.hipL, kneeL = knL, ankleL = anL, toeL = placeFootToe(anL, Vec3(0f, -0.1f, -1f)),
                hipR = torso.hipR, kneeR = knR, ankleR = anR, toeR = placeFootToe(anR, Vec3(0f, -0.1f, -1f)),
                facePitchRad = -wave * 0.35f
            )
            val minSupportY = minOf(raw.wristL.y, raw.wristR.y, raw.kneeL.y - 0.02f, raw.toeL.y)
            shiftPoseY(raw, RigBoneLengths.TOE_GROUND_CLEARANCE - minSupportY)
        }

        PoseKey.DOWNWARD_DOG -> {
            // Smooth transition from elevated tabletop into inverted-V pose
            val pelvis = lerpV(Vec3(0f, 0.56f, -0.18f), Vec3(0f, 0.80f, -0.08f), p)
            val spinePitch = lerpF3(-0.45f, if (isMistake) -0.58f else -0.82f, p)
            val lowerDir = Vec3(0f, sin(spinePitch), cos(spinePitch))
            val upperDir = Vec3(0f, sin(spinePitch * (if (isMistake) 1.35f else 1.0f)), cos(spinePitch))
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = lowerDir,
                upperDir = upperDir,
                neckDir = upperDir,
                headDir = Vec3(0f, sin(spinePitch - 0.2f), cos(spinePitch - 0.2f))
            )
            val heelY = if (isMistake) 0.14f else lerpF3(0.11f, 0.068f, p)
            assemblePose(
                torso = torso,
                targetWristL = Vec3(-0.20f, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderL.z + 0.34f),
                poleElbowL = Vec3(-0.3f, 0.2f, 0.8f),
                targetWristR = Vec3(0.20f, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderR.z + 0.34f),
                poleElbowR = Vec3(0.3f, 0.2f, 0.8f),
                targetAnkleL = Vec3(-0.12f, heelY, -0.52f),
                poleKneeL = Vec3(0f, 0.2f, 1f),
                footDirL = Vec3(0f, -0.3f, 1f),
                targetAnkleR = Vec3(0.12f, heelY, -0.52f),
                poleKneeR = Vec3(0f, 0.2f, 1f),
                footDirR = Vec3(0f, -0.3f, 1f),
                facePitchRad = -0.45f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.WARRIOR_TWO -> {
            // Wide perpendicular stance; front knee bends over front ankle; arms horizontal shoulder-height
            val bend = 0.65f + 0.35f * p
            val pelvisY = lerpF3(0.84f, 0.635f, bend)
            val shoulderShrug = if (isMistake) 0.08f else 0f
            val torso = buildTorsoFrame(
                pelvis = Vec3(0f, pelvisY, 0f),
                lowerDir = Vec3(0f, 1f, 0f),
                upperDir = Vec3(0f, 1f, 0f),
                neckDir = Vec3(0f, 1f, 0f),
                headDir = Vec3(-0.18f, 1f, 0.12f)
            )
            val frontAnkleX = -0.46f
            val backAnkleX = 0.56f
            val armSpan = RigBoneLengths.UPPER_ARM + RigBoneLengths.FOREARM - 0.015f
            val kneeCaveZ = if (isMistake) -0.45f else 0.35f
            assemblePose(
                torso = torso,
                targetWristL = torso.shoulderL + Vec3(-armSpan, shoulderShrug, 0f),
                poleElbowL = Vec3(0f, 0f, -1f),
                targetWristR = torso.shoulderR + Vec3(armSpan, shoulderShrug, 0f),
                poleElbowR = Vec3(0f, 0f, -1f),
                targetAnkleL = Vec3(frontAnkleX, RigBoneLengths.ANKLE_GROUND_CLEARANCE, 0f),
                poleKneeL = Vec3(-0.6f, 0.25f, kneeCaveZ),
                footDirL = Vec3(-1f, -0.18f, 0.08f),
                targetAnkleR = Vec3(backAnkleX, RigBoneLengths.ANKLE_GROUND_CLEARANCE, 0f),
                poleKneeR = Vec3(0.1f, 0.2f, 1f),
                footDirR = Vec3(0.25f, -0.18f, 1f),
                facePitchRad = 0f,
                clampToesToFloor = true,
                groundMinY = RigBoneLengths.TOE_GROUND_CLEARANCE
            )
        }

        PoseKey.CHILD_POSE -> {
            // Kneeling fold back onto heels, torso low, arms extended smoothly overhead on mat
            val reach = p * 0.06f
            val pelvis = Vec3(0f, 0.19f, -0.34f)
            val lowerDir = if (isMistake) Vec3(0f, 0.25f, 1f) else Vec3(0f, -0.05f, 1f)
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = lowerDir,
                upperDir = Vec3(0f, -0.04f, 1f),
                neckDir = Vec3(0f, -0.08f, 1f),
                headDir = Vec3(0f, -0.12f, 1f)
            )
            val (knL, anL) = solveTwoBoneIK(torso.hipL, Vec3(-0.10f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, -0.44f), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(-0.25f, -0.8f, 0.8f))
            val (knR, anR) = solveTwoBoneIK(torso.hipR, Vec3(0.10f, RigBoneLengths.ANKLE_GROUND_CLEARANCE, -0.44f), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0.25f, -0.8f, 0.8f))
            val (elL, wrL) = solveTwoBoneIK(torso.shoulderL, Vec3(-0.18f, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderL.z + RigBoneLengths.UPPER_ARM + RigBoneLengths.FOREARM - 0.04f + reach), RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, Vec3(-0.3f, 0.1f, 0f))
            val (elR, wrR) = solveTwoBoneIK(torso.shoulderR, Vec3(0.18f, RigBoneLengths.WRIST_GROUND_CLEARANCE, torso.shoulderR.z + RigBoneLengths.UPPER_ARM + RigBoneLengths.FOREARM - 0.04f + reach), RigBoneLengths.UPPER_ARM, RigBoneLengths.FOREARM, Vec3(0.3f, 0.1f, 0f))
            val raw = FitoBodyPose3D(
                pelvis = torso.pelvis, waist = torso.waist, chest = torso.chest, neck = torso.neck, head = torso.head,
                shoulderL = torso.shoulderL, elbowL = elL, wristL = wrL,
                shoulderR = torso.shoulderR, elbowR = elR, wristR = wrR,
                hipL = torso.hipL, kneeL = knL, ankleL = anL, toeL = placeFootToe(anL, Vec3(0f, -0.1f, -1f)),
                hipR = torso.hipR, kneeR = knR, ankleR = anR, toeR = placeFootToe(anR, Vec3(0f, -0.1f, -1f)),
                facePitchRad = -0.5f
            )
            val lowest = minOf(raw.kneeL.y - 0.02f, raw.wristL.y, raw.toeL.y)
            shiftPoseY(raw, RigBoneLengths.TOE_GROUND_CLEARANCE - lowest)
        }

        PoseKey.COBRA_STRETCH -> {
            // Prone sphinx/cobra stretch: pelvis & legs relaxed long on mat, chest gently lifted
            val liftAngle = lerpF3(0.14f, if (isMistake) 0.92f else 0.56f, p)
            val pelvis = Vec3(0f, 0.075f, -0.16f)
            val torso = buildTorsoFrame(
                pelvis = pelvis,
                lowerDir = Vec3(0f, sin(liftAngle * 0.45f), cos(liftAngle * 0.45f)),
                upperDir = Vec3(0f, sin(liftAngle), cos(liftAngle)),
                neckDir = Vec3(0f, sin(liftAngle + 0.25f), cos(liftAngle + 0.25f)),
                headDir = Vec3(0f, sin(liftAngle + 0.3f), cos(liftAngle + 0.3f))
            )
            val elbowZ = torso.shoulderL.z + 0.04f
            val shL = torso.shoulderL
            val shR = torso.shoulderR
            val elLTarget = Vec3(shL.x, RigBoneLengths.WRIST_GROUND_CLEARANCE + 0.015f, elbowZ)
            val elRTarget = Vec3(shR.x, RigBoneLengths.WRIST_GROUND_CLEARANCE + 0.015f, elbowZ)
            val fixedElL = shL + (elLTarget - shL).normalized(Vec3(0f, -1f, 0f)) * RigBoneLengths.UPPER_ARM
            val fixedWrL = fixedElL + Vec3(0f, 0f, 1f) * RigBoneLengths.FOREARM
            val fixedElR = shR + (elRTarget - shR).normalized(Vec3(0f, -1f, 0f)) * RigBoneLengths.UPPER_ARM
            val fixedWrR = fixedElR + Vec3(0f, 0f, 1f) * RigBoneLengths.FOREARM

            val legEndZ = pelvis.z - (RigBoneLengths.THIGH + RigBoneLengths.SHIN - 0.015f)
            val (knL, anL) = solveTwoBoneIK(torso.hipL, Vec3(-0.105f, 0.06f, legEndZ), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, 0.5f, 0f))
            val (knR, anR) = solveTwoBoneIK(torso.hipR, Vec3(0.105f, 0.06f, legEndZ), RigBoneLengths.THIGH, RigBoneLengths.SHIN, Vec3(0f, 0.5f, 0f))
            val raw = FitoBodyPose3D(
                pelvis = torso.pelvis, waist = torso.waist, chest = torso.chest, neck = torso.neck, head = torso.head,
                shoulderL = shL, elbowL = fixedElL, wristL = fixedWrL,
                shoulderR = shR, elbowR = fixedElR, wristR = fixedWrR,
                hipL = torso.hipL, kneeL = knL, ankleL = anL, toeL = placeFootToe(anL, Vec3(0f, -0.15f, -1f)),
                hipR = torso.hipR, kneeR = knR, ankleR = anR, toeR = placeFootToe(anR, Vec3(0f, -0.15f, -1f)),
                facePitchRad = 0.1f
            )
            val lowest = minOf(raw.pelvis.y - 0.03f, raw.elbowL.y, raw.wristL.y, raw.toeL.y)
            shiftPoseY(raw, RigBoneLengths.TOE_GROUND_CLEARANCE - lowest)
        }
    }
}
