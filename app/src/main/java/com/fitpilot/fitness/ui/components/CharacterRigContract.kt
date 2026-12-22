package com.fitpilot.fitness.ui.components

import com.fitpilot.fitness.domain.DemoFidelityStatus
import com.fitpilot.fitness.domain.PoseKey
import com.fitpilot.fitness.domain.WorkoutCategory

/**
 * Modular 3D character & animation asset contract.
 * Currently backed by [ProceduralCanvasRigProvider] (zero-dependency 60fps Jetpack Compose
 * fixed-bone FK+IK articulated 3D renderer). External GLTF/Filament/Sceneform rigged meshes
 * and skeletal motion-captured animation clips can be swapped in behind this contract
 * without changing any UI screens.
 */
enum class CharacterActorId {
    FITO_COACH
}

data class CharacterAssetDescriptor(
    val actorId: CharacterActorId,
    val growthStage: Int,
    val activityCategory: WorkoutCategory,
    val proportions: FitoProportions,
    val isGltfMeshBacked: Boolean = false,
    val fidelityStatus: DemoFidelityStatus = DemoFidelityStatus.PROCEDURAL_ARTICULATED
)

interface CharacterRigAssetProvider {
    fun describeAsset(
        actorId: CharacterActorId,
        growthStage: Int,
        activityCategory: WorkoutCategory
    ): CharacterAssetDescriptor

    fun solveExercisePose(
        poseKey: PoseKey,
        phase: Float,
        isMistake: Boolean,
        proportions: FitoProportions
    ): FitoBodyPose3D
}

object ProceduralCanvasRigProvider : CharacterRigAssetProvider {
    override fun describeAsset(
        actorId: CharacterActorId,
        growthStage: Int,
        activityCategory: WorkoutCategory
    ): CharacterAssetDescriptor {
        val props = FitoProportions.ADULT_FITO
        return CharacterAssetDescriptor(
            actorId = actorId,
            growthStage = growthStage.coerceIn(1, 5),
            activityCategory = activityCategory,
            proportions = props,
            isGltfMeshBacked = false,
            fidelityStatus = DemoFidelityStatus.PROCEDURAL_ARTICULATED
        )
    }

    override fun solveExercisePose(
        poseKey: PoseKey,
        phase: Float,
        isMistake: Boolean,
        proportions: FitoProportions
    ): FitoBodyPose3D {
        val adultPose = solveArticulatedExercisePose(poseKey, phase, isMistake)
        return scalePoseForProportions(adultPose, proportions)
    }
}
