package com.fitpilot.fitness

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.fitpilot.fitness.domain.DemoFidelityStatus
import com.fitpilot.fitness.domain.ExerciseCatalog
import com.fitpilot.fitness.domain.ExerciseDemoCatalog
import com.fitpilot.fitness.domain.ExerciseProp
import com.fitpilot.fitness.domain.MovementPhase
import com.fitpilot.fitness.domain.PoseKey
import com.fitpilot.fitness.ui.components.RigBoneLengths
import com.fitpilot.fitness.ui.components.Vec3
import com.fitpilot.fitness.ui.components.computeFitoExercisePose
import com.fitpilot.fitness.ui.screens.ExerciseTutorialDialog
import com.fitpilot.fitness.ui.theme.FitPilotTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExerciseDemoRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun dist(a: Vec3, b: Vec3): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        val dz = a.z - b.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    @Test
    fun `all 17 exercises have distinct PoseKeys and complete explicit bilingual demo specs`() {
        val exercises = ExerciseCatalog.all
        assertEquals("Expected 17 exercises in catalog", 17, exercises.size)

        val uniquePoseKeys = exercises.map { it.poseKey }.toSet()
        assertEquals("Every exercise must have a distinct PoseKey", exercises.size, uniquePoseKeys.size)

        exercises.forEach { ex ->
            val explicit = ExerciseDemoCatalog.specForId(ex.id)
            assertNotNull("Missing explicit ExerciseDemoSpec for ${ex.id}", explicit)
            val spec = explicit!!
            assertTrue("Primary muscles empty for ${ex.id}", spec.primaryMuscles.isNotEmpty())
            assertTrue("Start EN blank for ${ex.id}", spec.startPositionEn.isNotBlank())
            assertTrue("Start FA blank for ${ex.id}", spec.startPositionFa.isNotBlank())
            assertTrue("Execution EN blank for ${ex.id}", spec.executionEn.isNotBlank())
            assertTrue("Execution FA blank for ${ex.id}", spec.executionFa.isNotBlank())
            assertTrue("End EN blank for ${ex.id}", spec.endPositionEn.isNotBlank())
            assertTrue("End FA blank for ${ex.id}", spec.endPositionFa.isNotBlank())
            assertTrue("Return EN blank for ${ex.id}", spec.controlledReturnEn.isNotBlank())
            assertTrue("Return FA blank for ${ex.id}", spec.controlledReturnFa.isNotBlank())
            assertTrue("Breathing EN blank for ${ex.id}", spec.breathingCueEn.isNotBlank())
            assertTrue("Breathing FA blank for ${ex.id}", spec.breathingCueFa.isNotBlank())
            assertTrue("Mistake EN blank for ${ex.id}", spec.commonMistakeEn.isNotBlank())
            assertTrue("Mistake FA blank for ${ex.id}", spec.commonMistakeFa.isNotBlank())
            assertTrue("Safety EN blank for ${ex.id}", spec.safetyInstructionsEn.isNotBlank())
            assertTrue("Safety FA blank for ${ex.id}", spec.safetyInstructionsFa.isNotBlank())
            assertEquals(DemoFidelityStatus.PROCEDURAL_ARTICULATED, spec.fidelityStatus)
        }
    }

    @Test
    fun `fixed anatomical bone lengths hold strictly across entire cycle for all exercises`() {
        val tol = 0.012f
        PoseKey.entries.forEach { key ->
            listOf(false, true).forEach { isMistake ->
                for (step in 0..20) {
                    val phase = step / 20f
                    val p = computeFitoExercisePose(key, phase, isMistake)
                    val tag = "$key mistake=$isMistake phase=$phase"

                    assertEquals("Pelvis->Waist $tag", RigBoneLengths.PELVIS_TO_WAIST, dist(p.pelvis, p.waist), tol)
                    assertEquals("Waist->Chest $tag", RigBoneLengths.WAIST_TO_CHEST, dist(p.waist, p.chest), tol)
                    assertEquals("Chest->Neck $tag", RigBoneLengths.CHEST_TO_NECK, dist(p.chest, p.neck), tol)
                    assertEquals("Neck->Head $tag", RigBoneLengths.NECK_TO_HEAD, dist(p.neck, p.head), tol)

                    assertEquals("UpperArm L $tag", RigBoneLengths.UPPER_ARM, dist(p.shoulderL, p.elbowL), tol)
                    assertEquals("UpperArm R $tag", RigBoneLengths.UPPER_ARM, dist(p.shoulderR, p.elbowR), tol)
                    assertEquals("Forearm L $tag", RigBoneLengths.FOREARM, dist(p.elbowL, p.wristL), tol)
                    assertEquals("Forearm R $tag", RigBoneLengths.FOREARM, dist(p.elbowR, p.wristR), tol)

                    assertEquals("Thigh L $tag", RigBoneLengths.THIGH, dist(p.hipL, p.kneeL), tol)
                    assertEquals("Thigh R $tag", RigBoneLengths.THIGH, dist(p.hipR, p.kneeR), tol)
                    assertEquals("Shin L $tag", RigBoneLengths.SHIN, dist(p.kneeL, p.ankleL), tol)
                    assertEquals("Shin R $tag", RigBoneLengths.SHIN, dist(p.kneeR, p.ankleR), tol)

                    assertEquals("Foot L $tag", RigBoneLengths.FOOT_LEN, dist(p.ankleL, p.toeL), tol)
                    assertEquals("Foot R $tag", RigBoneLengths.FOOT_LEN, dist(p.ankleR, p.toeR), tol)

                    assertEquals("Shoulder width $tag", RigBoneLengths.SHOULDER_HALF_W * 2f, dist(p.shoulderL, p.shoulderR), tol)
                    assertEquals("Hip width $tag", RigBoneLengths.HIP_HALF_W * 2f, dist(p.hipL, p.hipR), tol)
                }
            }
        }
    }

    @Test
    fun `grounded exercises maintain floor contact and transitions are smooth without jumps`() {
        PoseKey.entries.forEach { key ->
            var prev = computeFitoExercisePose(key, 0f, false)
            for (step in 1..20) {
                val phase = step / 20f
                val curr = computeFitoExercisePose(key, phase, false)

                // Check smooth frame-to-frame motion (no teleporting joints)
                val pelvisJump = dist(prev.pelvis, curr.pelvis)
                assertTrue("Sudden pelvis jump for $key at phase=$phase: $pelvisJump", pelvisJump < 0.14f)
                prev = curr

                // Check ground contact for all non-jumping exercises
                if (key != PoseKey.JUMPING_JACK) {
                    val minSupportY = minOf(
                        curr.toeL.y, curr.toeR.y,
                        curr.ankleL.y - 0.03f, curr.ankleR.y - 0.03f,
                        curr.wristL.y, curr.wristR.y,
                        curr.elbowL.y, curr.elbowR.y,
                        curr.kneeL.y - 0.02f, curr.kneeR.y - 0.02f,
                        curr.pelvis.y - 0.03f
                    )
                    assertTrue(
                        "Floating or sinking pose for $key at phase=$phase: minSupportY=$minSupportY",
                        abs(minSupportY - RigBoneLengths.TOE_GROUND_CLEARANCE) < 0.045f
                    )
                }
            }
        }
    }

    @Test
    fun `exercise variations are biomechanically distinct`() {
        // Wall / Incline push-up vs Classic floor push-up
        val incline = computeFitoExercisePose(PoseKey.INCLINE_PUSHUP, 0.5f, false)
        val classic = computeFitoExercisePose(PoseKey.PUSHUP, 0.5f, false)
        assertTrue(
            "Incline push-up hands must be elevated on wall (got ${incline.wristL.y})",
            incline.wristL.y > 0.85f
        )
        assertTrue(
            "Classic floor push-up hands must stay on floor (got ${classic.wristL.y})",
            classic.wristL.y < 0.12f
        )
        assertEquals(ExerciseProp.WALL_FRONT, ExerciseDemoCatalog.specForId("wall_incline_pushup")!!.prop)
        assertEquals(ExerciseProp.MAT, ExerciseDemoCatalog.specForId("classic_pushup")!!.prop)
        assertEquals(ExerciseProp.WALL_BACK, ExerciseDemoCatalog.specForId("wall_sit")!!.prop)

        // Low-impact step touch (zero jump) vs Jumping Jacks (overhead arms + hop)
        val jackStart = computeFitoExercisePose(PoseKey.JUMPING_JACK, 0f, false)
        val jackMid = computeFitoExercisePose(PoseKey.JUMPING_JACK, 0.5f, false)
        val jackPeak = computeFitoExercisePose(PoseKey.JUMPING_JACK, 1f, false)
        assertTrue("Jumping jack hops at mid-arc", jackMid.pelvis.y > jackStart.pelvis.y + 0.08f)
        assertTrue("Jumping jack arms sweep overhead", jackPeak.wristL.y > jackPeak.head.y)

        val stepStart = computeFitoExercisePose(PoseKey.STEP_TOUCH, 0f, false)
        val stepPeak = computeFitoExercisePose(PoseKey.STEP_TOUCH, 1f, false)
        assertTrue("Step touch shifts laterally without jumping", stepPeak.pelvis.x > stepStart.pelvis.x + 0.15f)
        assertTrue("Step touch keeps pelvis grounded (no hop)", abs(stepPeak.pelvis.y - stepStart.pelvis.y) < 0.05f)
        assertTrue("Step touch arms stay near chest height, not overhead", stepPeak.wristL.y < stepPeak.head.y)
    }

    @Test
    fun `MovementPhase maps progress cleanly across all 4 cycle stages`() {
        assertEquals(MovementPhase.START, MovementPhase.fromCycleProgress(0.05f))
        assertEquals(MovementPhase.EXECUTION, MovementPhase.fromCycleProgress(0.30f))
        assertEquals(MovementPhase.PEAK_HOLD, MovementPhase.fromCycleProgress(0.52f))
        assertEquals(MovementPhase.RETURN, MovementPhase.fromCycleProgress(0.82f))
    }

    @Test
    fun `ExerciseTutorialDialog renders interactive 3D controls, fidelity badge, legend, and 4-phase steps in Persian RTL`() {
        val incline = ExerciseCatalog.findById("wall_incline_pushup")!!
        composeRule.setContent {
            FitPilotTheme(isRtl = true) {
                ExerciseTutorialDialog(
                    exercise = incline,
                    isFa = true,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_actor_label").assertTextContains("فیتو", substring = true)
        composeRule.onNodeWithTag("demo_fidelity_badge", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("demo_phase_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("demo_muscle_legend").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("camera_angle_front").performScrollTo().performClick()
        composeRule.onNodeWithTag("camera_angle_side").performScrollTo().performClick()
        composeRule.onNodeWithTag("camera_angle_three_quarter").performScrollTo().performClick()
        composeRule.onNodeWithTag("demo_slowmo").performScrollTo().performClick()
        composeRule.onNodeWithTag("demo_play_pause").performScrollTo().performClick()
        composeRule.onNodeWithTag("demo_replay").performScrollTo().performClick()
        composeRule.onNodeWithTag("tutorial_step_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_instruction_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_fidelity_disclaimer").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `ExerciseTutorialDialog renders step touch variation accurately in English LTR`() {
        val stepTouch = ExerciseCatalog.findById("step_touch_cardio")!!
        composeRule.setContent {
            FitPilotTheme(isRtl = false) {
                ExerciseTutorialDialog(
                    exercise = stepTouch,
                    isFa = false,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Zero-Jump Low-Impact Variation", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("demo_muscle_legend").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Primary: Quadriceps, Glutes", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("demo_muscles_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("demo_muscle_legend").assertDoesNotExist()
    }
}
