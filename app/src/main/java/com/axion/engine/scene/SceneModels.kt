package com.axion.engine.scene

import com.axion.engine.core.EngineConstants
import com.axion.engine.core.Vec3
import com.axion.engine.objects.SceneObject
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class EditorCameraState(
    val target: Vec3 = Vec3(0f, 0.4f, 0f),
    val distance: Float = 7.5f,
    val yawDegrees: Float = 38f,
    val pitchDegrees: Float = 26f,
    val fovDegrees: Float = 52f
)

@JsonClass(generateAdapter = true)
data class SceneSettings(
    val skyColorHex: String = "#141821",
    val ambientIntensity: Float = 28_000f,
    val showGrid: Boolean = true,
    val showAxes: Boolean = true,
    val enableShadows: Boolean = false,
    val autosaveEnabled: Boolean = true,
    val autosaveIntervalSec: Int = 20
)

@JsonClass(generateAdapter = true)
data class SceneData(
    val schemaVersion: Int = EngineConstants.SCENE_SCHEMA_VERSION,
    val sceneId: String,
    val sceneName: String = "Main Scene",
    val objects: List<SceneObject> = emptyList(),
    val editorCamera: EditorCameraState = EditorCameraState(),
    val settings: SceneSettings = SceneSettings(),
    val lastModifiedMs: Long = System.currentTimeMillis()
)
