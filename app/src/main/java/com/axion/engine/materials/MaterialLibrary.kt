package com.axion.engine.materials

import com.axion.engine.objects.MaterialProperties
import com.google.android.filament.Engine
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.VertexBuffer
import com.google.android.filament.filamat.MaterialBuilder

data class MaterialPreset(
    val id: String,
    val name: String,
    val properties: MaterialProperties
)

object MaterialLibrary {
    val presets: List<MaterialPreset> = listOf(
        MaterialPreset(
            id = "sky_alloy",
            name = "Sky Alloy",
            properties = MaterialProperties("#38BDF8", metallic = 0.25f, roughness = 0.32f)
        ),
        MaterialPreset(
            id = "brushed_steel",
            name = "Brushed Steel",
            properties = MaterialProperties("#CBD5E1", metallic = 0.92f, roughness = 0.24f)
        ),
        MaterialPreset(
            id = "polished_gold",
            name = "Polished Gold",
            properties = MaterialProperties("#FBBF24", metallic = 0.95f, roughness = 0.18f)
        ),
        MaterialPreset(
            id = "matte_clay",
            name = "Matte Clay",
            properties = MaterialProperties("#E06D53", metallic = 0.0f, roughness = 0.88f)
        ),
        MaterialPreset(
            id = "emerald_ceramic",
            name = "Emerald Gloss",
            properties = MaterialProperties("#10B981", metallic = 0.08f, roughness = 0.16f)
        ),
        MaterialPreset(
            id = "obsidian_slate",
            name = "Obsidian Slate",
            properties = MaterialProperties("#2A3140", metallic = 0.12f, roughness = 0.65f)
        ),
        MaterialPreset(
            id = "cobalt_chrome",
            name = "Cobalt Metal",
            properties = MaterialProperties("#3B82F6", metallic = 0.85f, roughness = 0.28f)
        ),
        MaterialPreset(
            id = "chalk_white",
            name = "Studio Chalk",
            properties = MaterialProperties("#F1F5F9", metallic = 0.0f, roughness = 0.78f)
        )
    )

    val quickColorSwatches: List<String> = listOf(
        "#38BDF8", "#3B82F6", "#6366F1", "#10B981",
        "#F59E0B", "#EF4444", "#EC4899", "#E2E8F0",
        "#64748B", "#293242"
    )
}

/**
 * Compiles and caches two shared lightweight Filament materials once per engine lifecycle:
 *  1) litPbrMaterial: PBR baseColor, metallic, roughness, and selection emissive highlight.
 *  2) unlitVertexColorMaterial: Vertex-colored lines/wireframes for grid, axes, gizmo & indicators.
 */
class FilamentMaterialSystem(private val engine: Engine) {
    val litPbrMaterial: Material
    val unlitVertexColorMaterial: Material
    val sharedUnlitInstance: MaterialInstance

    init {
        MaterialBuilder.init()
        try {
            litPbrMaterial = buildLitPbrMaterial()
            unlitVertexColorMaterial = buildUnlitColorMaterial()
            sharedUnlitInstance = unlitVertexColorMaterial.createInstance()
        } finally {
            MaterialBuilder.shutdown()
        }
    }

    private fun buildLitPbrMaterial(): Material {
        val pkg = MaterialBuilder()
            .name("axion_pbr_lit")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.LIT)
            .doubleSided(true)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT4, "baseColor")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "metallic")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "roughness")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT3, "emissiveColor")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = materialParams.baseColor;
                    material.metallic = materialParams.metallic;
                    material.roughness = materialParams.roughness;
                    material.emissive = float4(materialParams.emissiveColor, 0.0);
                }
                """.trimIndent()
            )
            .build()

        check(pkg.isValid) { "Failed to compile Axion PBR lit material" }
        val buffer = pkg.buffer
        return Material.Builder()
            .payload(buffer, buffer.remaining())
            .build(engine)
    }

    private fun buildUnlitColorMaterial(): Material {
        val pkg = MaterialBuilder()
            .name("axion_unlit_vertex_color")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.UNLIT)
            .doubleSided(true)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = getColor();
                }
                """.trimIndent()
            )
            .build()

        check(pkg.isValid) { "Failed to compile Axion unlit vertex color material" }
        val buffer = pkg.buffer
        return Material.Builder()
            .payload(buffer, buffer.remaining())
            .build(engine)
    }

    fun createPbrInstance(): MaterialInstance = litPbrMaterial.createInstance()

    fun destroy() {
        engine.destroyMaterialInstance(sharedUnlitInstance)
        engine.destroyMaterial(litPbrMaterial)
        engine.destroyMaterial(unlitVertexColorMaterial)
    }
}
