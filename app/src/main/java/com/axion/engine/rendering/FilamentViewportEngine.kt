package com.axion.engine.rendering

import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.axion.engine.camera.OrbitCameraController
import com.axion.engine.camera.PlayCameraState
import com.axion.engine.core.ColorRgb
import com.axion.engine.core.Mat4Math
import com.axion.engine.core.TransformData
import com.axion.engine.core.Vec3
import com.axion.engine.materials.FilamentMaterialSystem
import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.scene.EditorCameraState
import com.axion.engine.scene.SceneData
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper

private data class ManagedRenderEntity(
    val entityId: Int,
    val type: SceneObjectType,
    val materialInstance: MaterialInstance?,
    var inScene: Boolean
)

/**
 * Interactive Google Filament 3D rendering engine for Axion 3D Engine.
 * Designed for 6GB RAM Android devices:
 *  - Reuses shared GPU geometry buffers across all scene objects.
 *  - Reuses 2 compiled Filament materials across all MaterialInstances.
 *  - Zero per-frame Kotlin allocations inside the Choreographer render loop.
 *  - Deterministic teardown of all native Filament handles on lifecycle release.
 */
class FilamentViewportEngine(
    private val textureView: TextureView,
    private val onFpsUpdated: (Int) -> Unit = {}
) {
    companion object {
        private const val TAG = "AxionFilamentEngine"

        @Volatile
        private var nativeInitialized = false

        fun ensureInitialized() {
            if (!nativeInitialized) {
                synchronized(this) {
                    if (!nativeInitialized) {
                        Filament.init()
                        nativeInitialized = true
                    }
                }
            }
        }

        // Neutral studio 3-band spherical harmonics irradiance (sky bounce + warm floor fill)
        private val STUDIO_IRRADIANCE_SH = floatArrayOf(
            0.78f, 0.82f, 0.90f,
            0.14f, 0.16f, 0.22f,
            0.05f, 0.05f, 0.06f,
            0.04f, 0.04f, 0.05f,
            0.02f, 0.02f, 0.03f,
            -0.02f, -0.02f, -0.02f,
            0.03f, 0.03f, 0.04f,
            -0.01f, -0.01f, -0.01f,
            0.02f, 0.02f, 0.02f
        )
    }

    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val cameraEntity: Int
    private val camera: Camera
    private val uiHelper: UiHelper
    private val displayHelper: DisplayHelper
    private val materialSystem: FilamentMaterialSystem

    private val cubeMesh: SharedMesh
    private val sphereMesh: SharedMesh
    private val planeMesh: SharedMesh
    private val gridMesh: SharedMesh
    private val axesMesh: SharedMesh
    private val selectionMesh: SharedMesh
    private val gizmoMesh: SharedMesh
    private val cameraIndicatorMesh: SharedMesh
    private val lightIndicatorMesh: SharedMesh

    private val gridEntity: Int
    private val axesEntity: Int
    private val selectionEntity: Int
    private val gizmoEntity: Int
    private val fallbackLightEntity: Int

    private var gridAttached = false
    private var axesAttached = false
    private var selectionAttached = false
    private var gizmoAttached = false
    private var fallbackLightAttached = false

    private var swapChain: SwapChain? = null
    private var skybox: Skybox? = null
    private var indirectLight: IndirectLight? = null
    private var lastSkyHex: String = ""
    private var lastAmbientIntensity: Float = -1f

    private val managedEntities = LinkedHashMap<String, ManagedRenderEntity>()
    private val reusableTransform = FloatArray(16)

    private var viewportWidth = 1
    private var viewportHeight = 1
    private var isDestroyed = false
    private var isRunning = false

    // FPS tracking (zero allocations per frame)
    private var fpsFrameCount = 0
    private var fpsLastSampleNanos = 0L

    // Cached camera parameters for live frame application
    private var currentIsPlayMode = false
    private var currentEditorCamera = EditorCameraState()
    private var currentPlayCamera = PlayCameraState()
    private var cameraDirty = true

    private val choreographer = Choreographer.getInstance()
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning || isDestroyed) return
            choreographer.postFrameCallback(this)

            if (cameraDirty) {
                applyActiveCamera()
                cameraDirty = false
            }

            val chain = swapChain
            if (uiHelper.isReadyToRender && chain != null) {
                if (renderer.beginFrame(chain, frameTimeNanos)) {
                    renderer.render(view)
                    renderer.endFrame()
                    trackFps(frameTimeNanos)
                }
            }
        }
    }

    init {
        ensureInitialized()
        engine = Engine.create(Engine.Backend.OPENGL)
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()

        val em = EntityManager.get()
        cameraEntity = em.create()
        camera = engine.createCamera(cameraEntity)
        camera.setExposure(16f, 1f / 125f, 100f)

        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.FXAA
        view.setShadowingEnabled(false)

        materialSystem = FilamentMaterialSystem(engine)

        cubeMesh = ProceduralMeshFactory.createCubeMesh(engine)
        sphereMesh = ProceduralMeshFactory.createSphereMesh(engine)
        planeMesh = ProceduralMeshFactory.createPlaneMesh(engine)
        gridMesh = ProceduralMeshFactory.createGridLinesMesh(engine)
        axesMesh = ProceduralMeshFactory.createAxesLinesMesh(engine)
        selectionMesh = ProceduralMeshFactory.createSelectionWireframeMesh(engine)
        gizmoMesh = ProceduralMeshFactory.createGizmoAxesMesh(engine)
        cameraIndicatorMesh = ProceduralMeshFactory.createCameraIndicatorMesh(engine)
        lightIndicatorMesh = ProceduralMeshFactory.createLightIndicatorMesh(engine)

        gridEntity = createStaticLineEntity(gridMesh)
        axesEntity = createStaticLineEntity(axesMesh)
        selectionEntity = createStaticLineEntity(selectionMesh)
        gizmoEntity = createStaticLineEntity(gizmoMesh)

        fallbackLightEntity = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.95f, 0.97f, 1.0f)
            .intensity(75_000f)
            .direction(-0.4f, -0.85f, -0.35f)
            .castShadows(false)
            .build(engine, fallbackLightEntity)

        updateEnvironment(skyColorHex = "#141821", ambientIntensity = 28_000f)

        displayHelper = DisplayHelper(textureView.context)
        uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
            isOpaque = true
            renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    swapChain?.let {
                        engine.destroySwapChain(it)
                        engine.flushAndWait()
                    }
                    swapChain = engine.createSwapChain(surface)
                    textureView.display?.let { display ->
                        displayHelper.attach(renderer, display)
                    }
                }

                override fun onDetachedFromSurface() {
                    displayHelper.detach()
                    swapChain?.let {
                        engine.destroySwapChain(it)
                        engine.flushAndWait()
                    }
                    swapChain = null
                }

                override fun onResized(width: Int, height: Int) {
                    viewportWidth = width.coerceAtLeast(1)
                    viewportHeight = height.coerceAtLeast(1)
                    view.viewport = Viewport(0, 0, viewportWidth, viewportHeight)
                    cameraDirty = true
                }
            }
            attachTo(textureView)
        }
    }

    private fun createStaticLineEntity(mesh: SharedMesh): Int {
        val entity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(mesh.boundingBox)
            .geometry(0, mesh.primitiveType, mesh.vertexBuffer, mesh.indexBuffer)
            .material(0, materialSystem.sharedUnlitInstance)
            .culling(false)
            .receiveShadows(false)
            .castShadows(false)
            .build(engine, entity)
        return entity
    }

    fun start() {
        if (isDestroyed || isRunning) return
        isRunning = true
        fpsFrameCount = 0
        fpsLastSampleNanos = 0L
        choreographer.postFrameCallback(frameCallback)
    }

    fun pause() {
        isRunning = false
        choreographer.removeFrameCallback(frameCallback)
    }

    fun syncScene(
        sceneData: SceneData,
        selectedObjectId: String?,
        isPlayMode: Boolean,
        playCamera: PlayCameraState
    ) {
        if (isDestroyed) return

        currentIsPlayMode = isPlayMode
        currentEditorCamera = sceneData.editorCamera
        currentPlayCamera = playCamera
        cameraDirty = true

        view.setShadowingEnabled(sceneData.settings.enableShadows)
        updateEnvironment(
            skyColorHex = sceneData.settings.skyColorHex,
            ambientIntensity = sceneData.settings.ambientIntensity
        )

        // Toggle editor-only Grid and Coordinate Axes (hidden during Play Mode)
        setEntityAttached(gridEntity, !isPlayMode && sceneData.settings.showGrid, gridAttached) {
            gridAttached = it
        }
        setEntityAttached(axesEntity, !isPlayMode && sceneData.settings.showAxes, axesAttached) {
            axesAttached = it
        }

        // Remove deleted scene objects
        val incomingIds = sceneData.objects.mapTo(HashSet(sceneData.objects.size)) { it.id }
        val iterator = managedEntities.entries.iterator()
        while (iterator.hasNext()) {
            val (id, managed) = iterator.next()
            if (id !in incomingIds) {
                destroyManagedEntity(managed)
                iterator.remove()
            }
        }

        var hasActiveDirectionalLight = false
        val tm = engine.transformManager
        val lm = engine.lightManager
        val rm = engine.renderableManager

        for (obj in sceneData.objects) {
            var managed = managedEntities[obj.id]
            if (managed != null && managed.type != obj.type) {
                destroyManagedEntity(managed)
                managed = null
            }
            if (managed == null) {
                managed = createManagedEntity(obj)
                managedEntities[obj.id] = managed
            }

            val isSelected = !isPlayMode && obj.id == selectedObjectId
            val shouldBeVisible = when (obj.type) {
                SceneObjectType.CUBE, SceneObjectType.SPHERE, SceneObjectType.PLANE ->
                    obj.visible && obj.material.visible
                SceneObjectType.DIRECTIONAL_LIGHT -> {
                    if (obj.visible) hasActiveDirectionalLight = true
                    // Keep directional light entity attached so it illuminates Play Mode;
                    // hide its editor wireframe indicator in Play Mode via layer/renderable swap
                    obj.visible
                }
                SceneObjectType.CAMERA -> obj.visible && !isPlayMode
            }

            if (managed.inScene != shouldBeVisible) {
                if (shouldBeVisible) scene.addEntity(managed.entityId) else scene.removeEntity(managed.entityId)
                managed.inScene = shouldBeVisible
            }

            // Update transform matrix
            val effectiveTransform = when (obj.type) {
                SceneObjectType.DIRECTIONAL_LIGHT, SceneObjectType.CAMERA ->
                    obj.transform.copy(scale = Vec3.ONE)
                else -> obj.transform
            }
            Mat4Math.composeTrs(effectiveTransform, reusableTransform)
            val tInst = tm.getInstance(managed.entityId)
            if (tInst != 0) {
                tm.setTransform(tInst, reusableTransform)
            }

            // Update PBR material parameters
            if (obj.type.isRenderableMesh && managed.materialInstance != null) {
                val rgb = ColorRgb.fromHex(obj.material.baseColorHex).toLinear()
                managed.materialInstance.setParameter("baseColor", rgb[0], rgb[1], rgb[2], 1.0f)
                managed.materialInstance.setParameter("metallic", obj.material.metallic.coerceIn(0f, 1f))
                managed.materialInstance.setParameter("roughness", obj.material.roughness.coerceIn(0.04f, 1f))
                if (isSelected) {
                    managed.materialInstance.setParameter("emissiveColor", 0.04f, 0.16f, 0.24f)
                } else {
                    managed.materialInstance.setParameter("emissiveColor", 0f, 0f, 0f)
                }

                val rInst = rm.getInstance(managed.entityId)
                if (rInst != 0) {
                    rm.setCastShadows(rInst, sceneData.settings.enableShadows && obj.type != SceneObjectType.PLANE)
                }
            }

            // Update Directional Light component & toggle editor-only light icon in Play Mode
            if (obj.type == SceneObjectType.DIRECTIONAL_LIGHT) {
                val lightProps = obj.light
                val lInst = lm.getInstance(managed.entityId)
                if (lInst != 0 && lightProps != null) {
                    val lRgb = ColorRgb.fromHex(lightProps.colorHex).toLinear()
                    lm.setColor(lInst, lRgb[0], lRgb[1], lRgb[2])
                    lm.setIntensity(lInst, lightProps.intensityLux.coerceIn(5_000f, 250_000f))
                    val dir = Mat4Math.forwardFromEuler(obj.transform.rotation)
                    lm.setDirection(lInst, dir.x, dir.y, dir.z)
                    lm.setShadowCaster(lInst, sceneData.settings.enableShadows && lightProps.castShadows)
                }
                val rInst = rm.getInstance(managed.entityId)
                if (rInst != 0) {
                    rm.setLayerMask(rInst, 0xFF, if (isPlayMode) 0x00 else 0xFF)
                }
            }
        }

        // Attach subtle fallback directional light only when scene has no visible directional lights
        setEntityAttached(fallbackLightEntity, !hasActiveDirectionalLight, fallbackLightAttached) {
            fallbackLightAttached = it
        }

        // Update Selection Wireframe & Transform Gizmo on selected object
        val selectedObj = if (!isPlayMode && selectedObjectId != null) {
            sceneData.objects.firstOrNull { it.id == selectedObjectId && it.visible }
        } else null

        if (selectedObj != null) {
            val boxTransform = when (selectedObj.type) {
                SceneObjectType.PLANE -> selectedObj.transform.copy(
                    scale = Vec3(
                        selectedObj.transform.scale.x * 5f,
                        0.12f,
                        selectedObj.transform.scale.z * 5f
                    )
                )
                SceneObjectType.DIRECTIONAL_LIGHT, SceneObjectType.CAMERA ->
                    selectedObj.transform.copy(scale = Vec3(1.1f, 1.1f, 1.1f))
                else -> selectedObj.transform
            }
            Mat4Math.composeTrs(boxTransform, reusableTransform)
            tm.setTransform(tm.getInstance(selectionEntity), reusableTransform)

            val gizmoTransform = TransformData(
                position = selectedObj.transform.position,
                rotation = Vec3.ZERO,
                scale = Vec3.ONE
            )
            Mat4Math.composeTrs(gizmoTransform, reusableTransform)
            tm.setTransform(tm.getInstance(gizmoEntity), reusableTransform)

            setEntityAttached(selectionEntity, true, selectionAttached) { selectionAttached = it }
            setEntityAttached(gizmoEntity, true, gizmoAttached) { gizmoAttached = it }
        } else {
            setEntityAttached(selectionEntity, false, selectionAttached) { selectionAttached = it }
            setEntityAttached(gizmoEntity, false, gizmoAttached) { gizmoAttached = it }
        }
    }

    private fun createManagedEntity(obj: SceneObject): ManagedRenderEntity {
        val entity = EntityManager.get().create()
        var matInstance: MaterialInstance? = null

        when (obj.type) {
            SceneObjectType.CUBE, SceneObjectType.SPHERE, SceneObjectType.PLANE -> {
                val mesh = when (obj.type) {
                    SceneObjectType.CUBE -> cubeMesh
                    SceneObjectType.SPHERE -> sphereMesh
                    SceneObjectType.PLANE -> planeMesh
                    else -> cubeMesh
                }
                matInstance = materialSystem.createPbrInstance()
                RenderableManager.Builder(1)
                    .boundingBox(mesh.boundingBox)
                    .geometry(0, mesh.primitiveType, mesh.vertexBuffer, mesh.indexBuffer)
                    .material(0, matInstance)
                    .culling(true)
                    .receiveShadows(true)
                    .castShadows(false)
                    .build(engine, entity)
            }
            SceneObjectType.DIRECTIONAL_LIGHT -> {
                val lp = obj.light
                val dir = Mat4Math.forwardFromEuler(obj.transform.rotation)
                val rgb = ColorRgb.fromHex(lp?.colorHex ?: "#FFF7EA").toLinear()
                LightManager.Builder(LightManager.Type.DIRECTIONAL)
                    .color(rgb[0], rgb[1], rgb[2])
                    .intensity(lp?.intensityLux ?: 95_000f)
                    .direction(dir.x, dir.y, dir.z)
                    .castShadows(false)
                    .build(engine, entity)

                RenderableManager.Builder(1)
                    .boundingBox(lightIndicatorMesh.boundingBox)
                    .geometry(
                        0,
                        lightIndicatorMesh.primitiveType,
                        lightIndicatorMesh.vertexBuffer,
                        lightIndicatorMesh.indexBuffer
                    )
                    .material(0, materialSystem.sharedUnlitInstance)
                    .culling(false)
                    .receiveShadows(false)
                    .castShadows(false)
                    .build(engine, entity)
            }
            SceneObjectType.CAMERA -> {
                RenderableManager.Builder(1)
                    .boundingBox(cameraIndicatorMesh.boundingBox)
                    .geometry(
                        0,
                        cameraIndicatorMesh.primitiveType,
                        cameraIndicatorMesh.vertexBuffer,
                        cameraIndicatorMesh.indexBuffer
                    )
                    .material(0, materialSystem.sharedUnlitInstance)
                    .culling(false)
                    .receiveShadows(false)
                    .castShadows(false)
                    .build(engine, entity)
            }
        }

        engine.transformManager.create(entity)
        return ManagedRenderEntity(
            entityId = entity,
            type = obj.type,
            materialInstance = matInstance,
            inScene = false
        )
    }

    private fun destroyManagedEntity(managed: ManagedRenderEntity) {
        if (managed.inScene) {
            scene.removeEntity(managed.entityId)
            managed.inScene = false
        }
        engine.destroyEntity(managed.entityId)
        managed.materialInstance?.let { engine.destroyMaterialInstance(it) }
        EntityManager.get().destroy(managed.entityId)
    }

    private fun setEntityAttached(
        entity: Int,
        shouldAttach: Boolean,
        currentlyAttached: Boolean,
        updateFlag: (Boolean) -> Unit
    ) {
        if (shouldAttach == currentlyAttached) return
        if (shouldAttach) scene.addEntity(entity) else scene.removeEntity(entity)
        updateFlag(shouldAttach)
    }

    private fun updateEnvironment(skyColorHex: String, ambientIntensity: Float) {
        if (skyColorHex != lastSkyHex) {
            lastSkyHex = skyColorHex
            skybox?.let { engine.destroySkybox(it) }
            val rgb = ColorRgb.fromHex(skyColorHex, ColorRgb(0.08f, 0.095f, 0.13f)).toLinear()
            skybox = Skybox.Builder()
                .color(rgb[0], rgb[1], rgb[2], 1.0f)
                .build(engine)
            scene.skybox = skybox
        }

        if (kotlin.math.abs(ambientIntensity - lastAmbientIntensity) > 1f) {
            lastAmbientIntensity = ambientIntensity
            indirectLight?.let { engine.destroyIndirectLight(it) }
            indirectLight = IndirectLight.Builder()
                .irradiance(3, STUDIO_IRRADIANCE_SH)
                .intensity(ambientIntensity.coerceIn(2_000f, 90_000f))
                .build(engine)
            scene.indirectLight = indirectLight
        }
    }

    private fun applyActiveCamera() {
        val aspect = viewportWidth.toDouble() / viewportHeight.coerceAtLeast(1).toDouble()
        if (currentIsPlayMode) {
            camera.setProjection(
                currentPlayCamera.fovDegrees.toDouble().coerceIn(25.0, 110.0),
                aspect,
                currentPlayCamera.nearClip.toDouble().coerceAtLeast(0.05),
                currentPlayCamera.farClip.toDouble().coerceAtLeast(20.0),
                Camera.Fov.VERTICAL
            )
            val eye = currentPlayCamera.position
            val center = currentPlayCamera.lookTarget()
            camera.lookAt(
                eye.x.toDouble(), eye.y.toDouble(), eye.z.toDouble(),
                center.x.toDouble(), center.y.toDouble(), center.z.toDouble(),
                0.0, 1.0, 0.0
            )
        } else {
            camera.setProjection(
                currentEditorCamera.fovDegrees.toDouble(),
                aspect,
                0.1,
                200.0,
                Camera.Fov.VERTICAL
            )
            val eye = OrbitCameraController.computeEyePosition(currentEditorCamera)
            val target = currentEditorCamera.target
            camera.lookAt(
                eye.x.toDouble(), eye.y.toDouble(), eye.z.toDouble(),
                target.x.toDouble(), target.y.toDouble(), target.z.toDouble(),
                0.0, 1.0, 0.0
            )
        }
    }

    private fun trackFps(frameTimeNanos: Long) {
        fpsFrameCount++
        if (fpsLastSampleNanos == 0L) {
            fpsLastSampleNanos = frameTimeNanos
            return
        }
        val elapsed = frameTimeNanos - fpsLastSampleNanos
        if (elapsed >= 500_000_000L) {
            val fps = ((fpsFrameCount * 1_000_000_000.0) / elapsed).toInt().coerceIn(0, 120)
            fpsFrameCount = 0
            fpsLastSampleNanos = frameTimeNanos
            onFpsUpdated(fps)
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        pause()

        try {
            uiHelper.detach()
            displayHelper.detach()

            for (managed in managedEntities.values) {
                destroyManagedEntity(managed)
            }
            managedEntities.clear()

            val em = EntityManager.get()
            listOf(gridEntity, axesEntity, selectionEntity, gizmoEntity, fallbackLightEntity).forEach { ent ->
                scene.removeEntity(ent)
                engine.destroyEntity(ent)
                em.destroy(ent)
            }

            cubeMesh.destroy(engine)
            sphereMesh.destroy(engine)
            planeMesh.destroy(engine)
            gridMesh.destroy(engine)
            axesMesh.destroy(engine)
            selectionMesh.destroy(engine)
            gizmoMesh.destroy(engine)
            cameraIndicatorMesh.destroy(engine)
            lightIndicatorMesh.destroy(engine)

            materialSystem.destroy()
            skybox?.let { engine.destroySkybox(it) }
            indirectLight?.let { engine.destroyIndirectLight(it) }
            swapChain?.let { engine.destroySwapChain(it) }

            engine.destroyCameraComponent(cameraEntity)
            em.destroy(cameraEntity)
            engine.destroyView(view)
            engine.destroyScene(scene)
            engine.destroyRenderer(renderer)
            engine.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing Filament resources", e)
        }
    }
}
