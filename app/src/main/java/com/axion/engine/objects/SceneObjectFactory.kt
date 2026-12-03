package com.axion.engine.objects

import com.axion.engine.core.ProjectTemplate
import com.axion.engine.core.TransformData
import com.axion.engine.core.Vec3
import java.util.UUID

object SceneObjectFactory {

    fun generateId(): String = UUID.randomUUID().toString()

    fun uniqueName(baseName: String, existingNames: Set<String>): String {
        if (baseName !in existingNames) return baseName
        var idx = 1
        while ("$baseName ($idx)" in existingNames) {
            idx++
        }
        return "$baseName ($idx)"
    }

    fun createObject(
        type: SceneObjectType,
        existingNames: Set<String>,
        spawnPosition: Vec3? = null
    ): SceneObject {
        val name = uniqueName(type.displayName, existingNames)
        return when (type) {
            SceneObjectType.CUBE -> SceneObject(
                id = generateId(),
                name = name,
                type = SceneObjectType.CUBE,
                transform = TransformData(position = spawnPosition ?: Vec3(0f, 0.5f, 0f)),
                material = MaterialProperties(
                    baseColorHex = "#38BDF8",
                    metallic = 0.15f,
                    roughness = 0.38f,
                    visible = true
                )
            )
            SceneObjectType.SPHERE -> SceneObject(
                id = generateId(),
                name = name,
                type = SceneObjectType.SPHERE,
                transform = TransformData(position = spawnPosition ?: Vec3(1.6f, 0.5f, 0f)),
                material = MaterialProperties(
                    baseColorHex = "#F59E0B",
                    metallic = 0.35f,
                    roughness = 0.25f,
                    visible = true
                )
            )
            SceneObjectType.PLANE -> SceneObject(
                id = generateId(),
                name = name,
                type = SceneObjectType.PLANE,
                transform = TransformData(
                    position = spawnPosition ?: Vec3(0f, 0f, 0f),
                    scale = Vec3(2.2f, 1f, 2.2f)
                ),
                material = MaterialProperties(
                    baseColorHex = "#334155",
                    metallic = 0.05f,
                    roughness = 0.78f,
                    visible = true
                )
            )
            SceneObjectType.DIRECTIONAL_LIGHT -> SceneObject(
                id = generateId(),
                name = name,
                type = SceneObjectType.DIRECTIONAL_LIGHT,
                transform = TransformData(
                    position = spawnPosition ?: Vec3(3.5f, 5.5f, 3.5f),
                    rotation = Vec3(-48f, 36f, 0f)
                ),
                material = MaterialProperties(baseColorHex = "#FDE047", metallic = 0f, roughness = 0.5f),
                light = LightProperties(
                    colorHex = "#FFF7EA",
                    intensityLux = 95_000f,
                    castShadows = false
                )
            )
            SceneObjectType.CAMERA -> SceneObject(
                id = generateId(),
                name = name,
                type = SceneObjectType.CAMERA,
                transform = TransformData(
                    position = spawnPosition ?: Vec3(0f, 2.4f, 6.2f),
                    rotation = Vec3(-18f, 0f, 0f)
                ),
                material = MaterialProperties(baseColorHex = "#94A3B8", metallic = 0.2f, roughness = 0.5f),
                camera = CameraProperties(
                    fovDegrees = 60f,
                    nearClip = 0.1f,
                    farClip = 150f,
                    isMainCamera = false
                )
            )
        }
    }

    fun duplicate(source: SceneObject, existingNames: Set<String>): SceneObject {
        val base = source.name.replace(Regex(" \\(\\d+\\)$"), "")
        val newName = uniqueName(base, existingNames)
        return source.copy(
            id = generateId(),
            name = newName,
            transform = source.transform.copy(
                position = source.transform.position + Vec3(0.8f, 0f, 0.8f)
            ),
            camera = source.camera?.copy(isMainCamera = false)
        )
    }

    fun createTemplateObjects(template: ProjectTemplate): List<SceneObject> {
        val mainLight = SceneObject(
            id = generateId(),
            name = "Sun Light",
            type = SceneObjectType.DIRECTIONAL_LIGHT,
            transform = TransformData(
                position = Vec3(4f, 6f, 4f),
                rotation = Vec3(-48f, 38f, 0f)
            ),
            material = MaterialProperties(baseColorHex = "#FDE047"),
            light = LightProperties(colorHex = "#FFF6E6", intensityLux = 100_000f, castShadows = false)
        )
        val mainCamera = SceneObject(
            id = generateId(),
            name = "Main Camera",
            type = SceneObjectType.CAMERA,
            transform = TransformData(
                position = Vec3(0f, 2.2f, 6.5f),
                rotation = Vec3(-16f, 0f, 0f)
            ),
            material = MaterialProperties(baseColorHex = "#CBD5E1"),
            camera = CameraProperties(fovDegrees = 58f, nearClip = 0.1f, farClip = 150f, isMainCamera = true)
        )

        return when (template) {
            ProjectTemplate.EMPTY -> listOf(mainLight, mainCamera)
            ProjectTemplate.STARTER_SCENE -> listOf(
                mainLight,
                mainCamera,
                SceneObject(
                    id = generateId(),
                    name = "Ground Plane",
                    type = SceneObjectType.PLANE,
                    transform = TransformData(position = Vec3(0f, 0f, 0f), scale = Vec3(2.4f, 1f, 2.4f)),
                    material = MaterialProperties(baseColorHex = "#293242", metallic = 0.05f, roughness = 0.82f)
                ),
                SceneObject(
                    id = generateId(),
                    name = "Hero Cube",
                    type = SceneObjectType.CUBE,
                    transform = TransformData(
                        position = Vec3(-0.9f, 0.5f, 0f),
                        rotation = Vec3(0f, 24f, 0f),
                        scale = Vec3.ONE
                    ),
                    material = MaterialProperties(baseColorHex = "#38BDF8", metallic = 0.2f, roughness = 0.35f)
                ),
                SceneObject(
                    id = generateId(),
                    name = "Accent Sphere",
                    type = SceneObjectType.SPHERE,
                    transform = TransformData(
                        position = Vec3(1.1f, 0.55f, 0.4f),
                        scale = Vec3(1.1f, 1.1f, 1.1f)
                    ),
                    material = MaterialProperties(baseColorHex = "#F59E0B", metallic = 0.65f, roughness = 0.22f)
                )
            )
            ProjectTemplate.LIGHTING_STUDIO -> listOf(
                mainLight,
                mainCamera,
                SceneObject(
                    id = generateId(),
                    name = "Studio Floor",
                    type = SceneObjectType.PLANE,
                    transform = TransformData(position = Vec3(0f, 0f, 0f), scale = Vec3(2.8f, 1f, 2.8f)),
                    material = MaterialProperties(baseColorHex = "#1E2430", metallic = 0.15f, roughness = 0.55f)
                ),
                SceneObject(
                    id = generateId(),
                    name = "Chrome Sphere",
                    type = SceneObjectType.SPHERE,
                    transform = TransformData(position = Vec3(-1.5f, 0.6f, 0f), scale = Vec3(1.2f, 1.2f, 1.2f)),
                    material = MaterialProperties(baseColorHex = "#E2E8F0", metallic = 0.95f, roughness = 0.12f)
                ),
                SceneObject(
                    id = generateId(),
                    name = "Gold Sphere",
                    type = SceneObjectType.SPHERE,
                    transform = TransformData(position = Vec3(0f, 0.6f, 0f), scale = Vec3(1.2f, 1.2f, 1.2f)),
                    material = MaterialProperties(baseColorHex = "#FBBF24", metallic = 0.92f, roughness = 0.22f)
                ),
                SceneObject(
                    id = generateId(),
                    name = "Matte Clay Cube",
                    type = SceneObjectType.CUBE,
                    transform = TransformData(
                        position = Vec3(1.55f, 0.5f, 0f),
                        rotation = Vec3(0f, -30f, 0f)
                    ),
                    material = MaterialProperties(baseColorHex = "#E06D53", metallic = 0.0f, roughness = 0.85f)
                )
            )
        }
    }
}
