package com.axion.engine.objects

import com.axion.engine.core.TransformData
import com.squareup.moshi.JsonClass

enum class SceneObjectType(val displayName: String, val isRenderableMesh: Boolean) {
    CUBE("Cube", true),
    SPHERE("Sphere", true),
    PLANE("Plane", true),
    DIRECTIONAL_LIGHT("Directional Light", false),
    CAMERA("Camera", false)
}

@JsonClass(generateAdapter = true)
data class MaterialProperties(
    val baseColorHex: String = "#5C9CE6",
    val metallic: Float = 0.1f,
    val roughness: Float = 0.45f,
    val visible: Boolean = true
)

@JsonClass(generateAdapter = true)
data class LightProperties(
    val colorHex: String = "#FFF7EA",
    val intensityLux: Float = 95_000f,
    val castShadows: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CameraProperties(
    val fovDegrees: Float = 60f,
    val nearClip: Float = 0.1f,
    val farClip: Float = 150f,
    val isMainCamera: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SceneObject(
    val id: String,
    val name: String,
    val type: SceneObjectType,
    val transform: TransformData = TransformData.IDENTITY,
    val material: MaterialProperties = MaterialProperties(),
    val light: LightProperties? = null,
    val camera: CameraProperties? = null,
    val visible: Boolean = true
)
