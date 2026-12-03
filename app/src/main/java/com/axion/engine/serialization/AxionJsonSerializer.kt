package com.axion.engine.serialization

import com.axion.engine.projects.EngineRecoveryState
import com.axion.engine.projects.ProjectMetadata
import com.axion.engine.scene.SceneData
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Deterministic, indented JSON serialization for Axion 3D projects and scenes using Moshi.
 */
class AxionJsonSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val sceneAdapter = moshi.adapter(SceneData::class.java).indent("  ")
    private val projectAdapter = moshi.adapter(ProjectMetadata::class.java).indent("  ")
    private val recoveryAdapter = moshi.adapter(EngineRecoveryState::class.java).indent("  ")

    fun encodeScene(scene: SceneData): String = sceneAdapter.toJson(scene)

    fun decodeScene(json: String): Result<SceneData> = runCatching {
        sceneAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Scene JSON decoded to null")
    }

    fun encodeProjectMetadata(meta: ProjectMetadata): String = projectAdapter.toJson(meta)

    fun decodeProjectMetadata(json: String): Result<ProjectMetadata> = runCatching {
        projectAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Project metadata JSON decoded to null")
    }

    fun encodeRecoveryState(state: EngineRecoveryState): String = recoveryAdapter.toJson(state)

    fun decodeRecoveryState(json: String): Result<EngineRecoveryState> = runCatching {
        recoveryAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Recovery state JSON decoded to null")
    }
}
