package com.axion.engine.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.axion.engine.camera.OrbitCameraController
import com.axion.engine.camera.PlayCameraState
import com.axion.engine.core.AxisConstraint
import com.axion.engine.core.CameraPreset
import com.axion.engine.core.EditorTab
import com.axion.engine.core.ProjectTemplate
import com.axion.engine.core.RayPicker
import com.axion.engine.core.TransformData
import com.axion.engine.core.TransformTool
import com.axion.engine.core.UndoRedoManager
import com.axion.engine.core.Vec3
import com.axion.engine.objects.CameraProperties
import com.axion.engine.objects.LightProperties
import com.axion.engine.objects.MaterialProperties
import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectFactory
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.projects.ProjectManager
import com.axion.engine.projects.ProjectMetadata
import com.axion.engine.scene.EditorCameraState
import com.axion.engine.scene.SceneData
import com.axion.engine.scene.SceneSettings
import com.axion.engine.storage.ProjectStorageProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppScreen {
    PROJECT_MANAGER,
    SCENE_EDITOR
}

data class AxionUiState(
    val screen: AppScreen = AppScreen.PROJECT_MANAGER,
    val isLoading: Boolean = true,
    val projects: List<ProjectMetadata> = emptyList(),
    val recoverableProject: ProjectMetadata? = null,
    val activeProject: ProjectMetadata? = null,
    val sceneData: SceneData? = null,
    val selectedObjectId: String? = null,
    val activeTool: TransformTool = TransformTool.SELECT,
    val axisConstraint: AxisConstraint = AxisConstraint.FREE,
    val activeTab: EditorTab = EditorTab.HIERARCHY,
    val isPanelExpanded: Boolean = true,
    val isPlayMode: Boolean = false,
    val playCamera: PlayCameraState = PlayCameraState(),
    val activePlayCameraIndex: Int = 0,
    val hasUnsavedChanges: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val fps: Int = 60,
    val lastSavedAtMs: Long? = null,
    val statusMessage: String? = null
) {
    val selectedObject: SceneObject?
        get() = sceneData?.objects?.firstOrNull { it.id == selectedObjectId }
}

class AxionViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = ProjectStorageProvider(application.applicationContext)
    private val projectManager = ProjectManager(storage)
    private val undoRedo = UndoRedoManager<SceneData>()

    private val _uiState = MutableStateFlow(AxionUiState())
    val uiState: StateFlow<AxionUiState> = _uiState.asStateFlow()

    private var autosaveJob: Job? = null

    init {
        refreshProjectsAndRecovery()
    }

    fun refreshProjectsAndRecovery() {
        viewModelScope.launch {
            val list = projectManager.listProjects()
            val recovered = projectManager.recoverLastOpenedProject()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    projects = list,
                    recoverableProject = recovered?.metadata
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    // -------------------------------------------------------------------------
    // Project Manager Operations
    // -------------------------------------------------------------------------

    fun createProject(name: String, description: String, template: ProjectTemplate) {
        viewModelScope.launch {
            projectManager.createProject(name, description, template)
                .onSuccess { loaded ->
                    undoRedo.clear()
                    val all = projectManager.listProjects()
                    val defaultSelected = loaded.scene.objects.firstOrNull { it.type.isRenderableMesh }?.id
                    _uiState.update {
                        it.copy(
                            screen = AppScreen.SCENE_EDITOR,
                            projects = all,
                            recoverableProject = loaded.metadata,
                            activeProject = loaded.metadata,
                            sceneData = loaded.scene,
                            selectedObjectId = defaultSelected,
                            activeTool = TransformTool.SELECT,
                            axisConstraint = AxisConstraint.FREE,
                            activeTab = EditorTab.HIERARCHY,
                            isPanelExpanded = true,
                            isPlayMode = false,
                            hasUnsavedChanges = false,
                            canUndo = false,
                            canRedo = false,
                            lastSavedAtMs = loaded.metadata.updatedAtMs,
                            statusMessage = "Created \"${loaded.metadata.name}\""
                        )
                    }
                    restartAutosaveLoop()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Failed to create project: ${err.message}") }
                }
        }
    }

    fun openProject(projectId: String) {
        viewModelScope.launch {
            projectManager.openProject(projectId)
                .onSuccess { loaded ->
                    undoRedo.clear()
                    val firstObj = loaded.scene.objects.firstOrNull { it.type.isRenderableMesh }?.id
                        ?: loaded.scene.objects.firstOrNull()?.id
                    _uiState.update {
                        it.copy(
                            screen = AppScreen.SCENE_EDITOR,
                            recoverableProject = loaded.metadata,
                            activeProject = loaded.metadata,
                            sceneData = loaded.scene,
                            selectedObjectId = firstObj,
                            activeTool = TransformTool.SELECT,
                            axisConstraint = AxisConstraint.FREE,
                            isPlayMode = false,
                            hasUnsavedChanges = false,
                            canUndo = false,
                            canRedo = false,
                            lastSavedAtMs = loaded.metadata.updatedAtMs,
                            statusMessage = "Opened \"${loaded.metadata.name}\""
                        )
                    }
                    restartAutosaveLoop()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Could not open project: ${err.message}") }
                }
        }
    }

    fun renameProject(metadata: ProjectMetadata, newName: String, newDescription: String = metadata.description) {
        viewModelScope.launch {
            projectManager.renameProject(metadata, newName, newDescription)
                .onSuccess { updated ->
                    val all = projectManager.listProjects()
                    _uiState.update { state ->
                        state.copy(
                            projects = all,
                            activeProject = if (state.activeProject?.id == updated.id) updated else state.activeProject,
                            recoverableProject = if (state.recoverableProject?.id == updated.id) updated else state.recoverableProject,
                            statusMessage = "Renamed project to \"${updated.name}\""
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Rename failed: ${err.message}") }
                }
        }
    }

    fun deleteProject(metadata: ProjectMetadata) {
        viewModelScope.launch {
            projectManager.deleteProject(metadata)
                .onSuccess {
                    val all = projectManager.listProjects()
                    _uiState.update { state ->
                        val wasActive = state.activeProject?.id == metadata.id
                        state.copy(
                            projects = all,
                            recoverableProject = if (state.recoverableProject?.id == metadata.id) null else state.recoverableProject,
                            activeProject = if (wasActive) null else state.activeProject,
                            sceneData = if (wasActive) null else state.sceneData,
                            screen = if (wasActive) AppScreen.PROJECT_MANAGER else state.screen,
                            statusMessage = "Deleted \"${metadata.name}\""
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Delete failed: ${err.message}") }
                }
        }
    }

    fun closeEditorToProjectManager() {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.hasUnsavedChanges && state.activeProject != null && state.sceneData != null) {
                projectManager.saveProject(state.activeProject, state.sceneData)
            }
            autosaveJob?.cancel()
            val all = projectManager.listProjects()
            _uiState.update {
                it.copy(
                    screen = AppScreen.PROJECT_MANAGER,
                    isPlayMode = false,
                    projects = all,
                    hasUnsavedChanges = false
                )
            }
        }
    }

    fun saveActiveScene(silent: Boolean = false) {
        val state = _uiState.value
        val project = state.activeProject ?: return
        val scene = state.sceneData ?: return
        viewModelScope.launch {
            projectManager.saveProject(project, scene)
                .onSuccess { updatedMeta ->
                    val all = projectManager.listProjects()
                    _uiState.update {
                        it.copy(
                            projects = all,
                            activeProject = updatedMeta,
                            recoverableProject = updatedMeta,
                            hasUnsavedChanges = false,
                            lastSavedAtMs = updatedMeta.updatedAtMs,
                            statusMessage = if (silent) it.statusMessage else "Scene saved"
                        )
                    }
                }
                .onFailure { err ->
                    if (!silent) {
                        _uiState.update { it.copy(statusMessage = "Save failed: ${err.message}") }
                    }
                }
        }
    }

    private fun restartAutosaveLoop() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            while (isActive) {
                val intervalSec = _uiState.value.sceneData?.settings?.autosaveIntervalSec?.coerceIn(5, 120) ?: 20
                delay(intervalSec * 1000L)
                val current = _uiState.value
                if (
                    current.screen == AppScreen.SCENE_EDITOR &&
                    current.hasUnsavedChanges &&
                    current.sceneData?.settings?.autosaveEnabled == true
                ) {
                    saveActiveScene(silent = true)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // SAF Export & Import
    // -------------------------------------------------------------------------

    fun exportSceneToSaf(uri: Uri) {
        val scene = _uiState.value.sceneData ?: return
        viewModelScope.launch {
            projectManager.exportSceneToSaf(uri, scene)
                .onSuccess { _uiState.update { it.copy(statusMessage = "Scene JSON exported via SAF") } }
                .onFailure { err -> _uiState.update { it.copy(statusMessage = "Export failed: ${err.message}") } }
        }
    }

    fun exportProjectFolderToSaf(treeUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        val scene = _uiState.value.sceneData ?: return
        viewModelScope.launch {
            projectManager.exportProjectFolderToSaf(treeUri, project, scene)
                .onSuccess { folder ->
                    _uiState.update { it.copy(statusMessage = "Exported folder \"$folder\" via SAF") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Folder export failed: ${err.message}") }
                }
        }
    }

    fun importSceneFromSaf(uri: Uri) {
        viewModelScope.launch {
            projectManager.importSceneFromSaf(uri)
                .onSuccess { importedScene ->
                    val currentState = _uiState.value
                    if (currentState.screen == AppScreen.SCENE_EDITOR && currentState.sceneData != null) {
                        mutateScene(recordUndo = true) { importedScene.copy(lastModifiedMs = System.currentTimeMillis()) }
                        _uiState.update { it.copy(statusMessage = "Imported scene (${importedScene.objects.size} objects)") }
                    } else {
                        // Create a new project populated with the imported SAF scene
                        projectManager.createProject(
                            name = importedScene.sceneName.ifBlank { "Imported Scene" },
                            description = "Imported via Storage Access Framework",
                            template = ProjectTemplate.EMPTY
                        ).onSuccess { created ->
                            projectManager.saveProject(created.metadata, importedScene)
                            openProject(created.metadata.id)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = "Import failed: ${err.message}") }
                }
        }
    }

    // -------------------------------------------------------------------------
    // Scene Object Mutations & Undo/Redo
    // -------------------------------------------------------------------------

    private fun mutateScene(
        recordUndo: Boolean = true,
        selectIdAfter: String? = null,
        keepExistingSelection: Boolean = true,
        transform: (SceneData) -> SceneData
    ) {
        _uiState.update { state ->
            val currentScene = state.sceneData ?: return@update state
            if (recordUndo) {
                undoRedo.recordBeforeChange(currentScene)
            }
            val nextScene = transform(currentScene).copy(lastModifiedMs = System.currentTimeMillis())
            val nextSelection = when {
                selectIdAfter != null -> selectIdAfter
                keepExistingSelection && nextScene.objects.any { it.id == state.selectedObjectId } -> state.selectedObjectId
                else -> null
            }
            state.copy(
                sceneData = nextScene,
                selectedObjectId = nextSelection,
                hasUnsavedChanges = true,
                canUndo = undoRedo.canUndo,
                canRedo = undoRedo.canRedo
            )
        }
    }

    fun undo() {
        val current = _uiState.value.sceneData ?: return
        val restored = undoRedo.undo(current) ?: return
        _uiState.update { state ->
            val validSelection = state.selectedObjectId?.takeIf { id -> restored.objects.any { it.id == id } }
            state.copy(
                sceneData = restored,
                selectedObjectId = validSelection,
                hasUnsavedChanges = true,
                canUndo = undoRedo.canUndo,
                canRedo = undoRedo.canRedo,
                statusMessage = "Undo"
            )
        }
    }

    fun redo() {
        val current = _uiState.value.sceneData ?: return
        val restored = undoRedo.redo(current) ?: return
        _uiState.update { state ->
            val validSelection = state.selectedObjectId?.takeIf { id -> restored.objects.any { it.id == id } }
            state.copy(
                sceneData = restored,
                selectedObjectId = validSelection,
                hasUnsavedChanges = true,
                canUndo = undoRedo.canUndo,
                canRedo = undoRedo.canRedo,
                statusMessage = "Redo"
            )
        }
    }

    fun addObject(type: SceneObjectType) {
        val current = _uiState.value.sceneData ?: return
        val existingNames = current.objects.map { it.name }.toSet()
        // Slight offset so multiple added objects don't stack invisibly at the exact same spot
        val meshCount = current.objects.count { it.type == type }
        val spawnPos = when (type) {
            SceneObjectType.CUBE -> Vec3((meshCount % 4) * 0.6f, 0.5f, (meshCount / 4) * 0.6f)
            SceneObjectType.SPHERE -> Vec3(1.2f + (meshCount % 4) * 0.6f, 0.5f, (meshCount / 4) * 0.6f)
            SceneObjectType.PLANE -> Vec3(0f, 0f, 0f)
            SceneObjectType.DIRECTIONAL_LIGHT -> Vec3(3.5f, 5.5f, 3.5f)
            SceneObjectType.CAMERA -> Vec3(0f, 2.2f, 6.5f)
        }
        val created = SceneObjectFactory.createObject(type, existingNames, spawnPos)
        mutateScene(recordUndo = true, selectIdAfter = created.id) { scene ->
            scene.copy(objects = scene.objects + created)
        }
        _uiState.update { it.copy(statusMessage = "Added ${created.name}") }
    }

    fun selectObject(objectId: String?) {
        _uiState.update { it.copy(selectedObjectId = objectId) }
    }

    fun renameObject(objectId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        mutateScene(recordUndo = true) { scene ->
            scene.copy(objects = scene.objects.map { obj ->
                if (obj.id == objectId) obj.copy(name = trimmed) else obj
            })
        }
    }

    fun deleteObject(objectId: String) {
        val removedName = _uiState.value.sceneData?.objects?.firstOrNull { it.id == objectId }?.name
        mutateScene(recordUndo = true, keepExistingSelection = true) { scene ->
            scene.copy(objects = scene.objects.filterNot { it.id == objectId })
        }
        if (removedName != null) {
            _uiState.update { it.copy(statusMessage = "Deleted $removedName") }
        }
    }

    fun duplicateObject(objectId: String) {
        val current = _uiState.value.sceneData ?: return
        val source = current.objects.firstOrNull { it.id == objectId } ?: return
        val dup = SceneObjectFactory.duplicate(source, current.objects.map { it.name }.toSet())
        mutateScene(recordUndo = true, selectIdAfter = dup.id) { scene ->
            scene.copy(objects = scene.objects + dup)
        }
        _uiState.update { it.copy(statusMessage = "Duplicated as ${dup.name}") }
    }

    fun toggleObjectVisibility(objectId: String) {
        mutateScene(recordUndo = true) { scene ->
            scene.copy(objects = scene.objects.map { obj ->
                if (obj.id == objectId) obj.copy(visible = !obj.visible) else obj
            })
        }
    }

    fun updateObjectTransform(objectId: String, newTransform: TransformData, recordUndo: Boolean = true) {
        val safeScale = Vec3(
            newTransform.scale.x.coerceIn(0.05f, 50f),
            newTransform.scale.y.coerceIn(0.05f, 50f),
            newTransform.scale.z.coerceIn(0.05f, 50f)
        )
        mutateScene(recordUndo = recordUndo) { scene ->
            scene.copy(objects = scene.objects.map { obj ->
                if (obj.id == objectId) obj.copy(transform = newTransform.copy(scale = safeScale)) else obj
            })
        }
    }

    fun resetObjectTransform(objectId: String) {
        val obj = _uiState.value.sceneData?.objects?.firstOrNull { it.id == objectId } ?: return
        val defaultPos = when (obj.type) {
            SceneObjectType.CUBE, SceneObjectType.SPHERE -> Vec3(0f, 0.5f, 0f)
            SceneObjectType.PLANE -> Vec3.ZERO
            SceneObjectType.DIRECTIONAL_LIGHT -> Vec3(3.5f, 5.5f, 3.5f)
            SceneObjectType.CAMERA -> Vec3(0f, 2.2f, 6.5f)
        }
        val defaultRot = when (obj.type) {
            SceneObjectType.DIRECTIONAL_LIGHT -> Vec3(-48f, 36f, 0f)
            SceneObjectType.CAMERA -> Vec3(-16f, 0f, 0f)
            else -> Vec3.ZERO
        }
        updateObjectTransform(
            objectId = objectId,
            newTransform = TransformData(position = defaultPos, rotation = defaultRot, scale = Vec3.ONE),
            recordUndo = true
        )
        _uiState.update { it.copy(statusMessage = "Reset transform") }
    }

    fun updateObjectMaterial(objectId: String, material: MaterialProperties, recordUndo: Boolean = true) {
        mutateScene(recordUndo = recordUndo) { scene ->
            scene.copy(objects = scene.objects.map { obj ->
                if (obj.id == objectId) obj.copy(material = material) else obj
            })
        }
    }

    fun updateObjectLight(objectId: String, light: LightProperties, recordUndo: Boolean = true) {
        mutateScene(recordUndo = recordUndo) { scene ->
            scene.copy(objects = scene.objects.map { obj ->
                if (obj.id == objectId) obj.copy(light = light) else obj
            })
        }
    }

    fun updateObjectCamera(objectId: String, camera: CameraProperties, recordUndo: Boolean = true) {
        mutateScene(recordUndo = recordUndo) { scene ->
            scene.copy(objects = scene.objects.map { obj ->
                when {
                    obj.id == objectId -> obj.copy(camera = camera)
                    camera.isMainCamera && obj.camera != null -> obj.copy(camera = obj.camera.copy(isMainCamera = false))
                    else -> obj
                }
            })
        }
    }

    fun updateSceneSettings(settings: SceneSettings) {
        mutateScene(recordUndo = true) { scene ->
            scene.copy(settings = settings)
        }
        restartAutosaveLoop()
    }

    // -------------------------------------------------------------------------
    // Editor Toolbars, Camera & Viewport Gestures
    // -------------------------------------------------------------------------

    fun setActiveTool(tool: TransformTool) {
        _uiState.update { it.copy(activeTool = tool) }
    }

    fun setAxisConstraint(axis: AxisConstraint) {
        _uiState.update { it.copy(axisConstraint = axis) }
    }

    fun setActiveTab(tab: EditorTab) {
        _uiState.update { state ->
            val expand = if (state.activeTab == tab && state.isPanelExpanded) false else true
            state.copy(activeTab = tab, isPanelExpanded = expand)
        }
    }

    fun setPanelExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isPanelExpanded = expanded) }
    }

    fun updateFps(fps: Int) {
        if (_uiState.value.fps != fps) {
            _uiState.update { it.copy(fps = fps) }
        }
    }

    fun onTapViewport(touchX: Float, touchY: Float, width: Float, height: Float) {
        val scene = _uiState.value.sceneData ?: return
        val eye = OrbitCameraController.computeEyePosition(scene.editorCamera)
        val ray = RayPicker.screenPointToRay(
            touchX = touchX,
            touchY = touchY,
            viewportWidth = width,
            viewportHeight = height,
            eyePosition = eye,
            targetPosition = scene.editorCamera.target,
            fovYDegrees = scene.editorCamera.fovDegrees
        ) ?: return

        val picked = RayPicker.pickObject(ray, scene.objects)
        _uiState.update { state ->
            state.copy(
                selectedObjectId = picked?.id,
                activeTab = if (picked != null && state.activeTab == EditorTab.ASSETS) EditorTab.INSPECTOR else state.activeTab
            )
        }
    }

    fun onOrbitCamera(dx: Float, dy: Float) {
        _uiState.update { state ->
            val scene = state.sceneData ?: return@update state
            state.copy(
                sceneData = scene.copy(
                    editorCamera = OrbitCameraController.orbit(scene.editorCamera, dx, dy)
                )
            )
        }
    }

    fun onPanCamera(dx: Float, dy: Float) {
        _uiState.update { state ->
            val scene = state.sceneData ?: return@update state
            state.copy(
                sceneData = scene.copy(
                    editorCamera = OrbitCameraController.pan(scene.editorCamera, dx, dy)
                )
            )
        }
    }

    fun onZoomCamera(zoomFactor: Float) {
        _uiState.update { state ->
            val scene = state.sceneData ?: return@update state
            state.copy(
                sceneData = scene.copy(
                    editorCamera = OrbitCameraController.zoom(scene.editorCamera, zoomFactor)
                )
            )
        }
    }

    fun resetEditorCamera() {
        _uiState.update { state ->
            val scene = state.sceneData ?: return@update state
            state.copy(sceneData = scene.copy(editorCamera = EditorCameraState()))
        }
    }

    fun focusSelectedObject() {
        val state = _uiState.value
        val targetObj = state.selectedObject ?: return
        val scene = state.sceneData ?: return
        _uiState.update {
            it.copy(
                sceneData = scene.copy(
                    editorCamera = OrbitCameraController.focusOn(scene.editorCamera, targetObj.transform.position)
                )
            )
        }
    }

    fun applyCameraPreset(preset: CameraPreset) {
        _uiState.update { state ->
            val scene = state.sceneData ?: return@update state
            state.copy(
                sceneData = scene.copy(
                    editorCamera = OrbitCameraController.applyPreset(scene.editorCamera, preset)
                )
            )
        }
    }

    /** Push one undo snapshot right when a direct viewport gizmo drag begins. */
    fun onTransformDragStart() {
        val current = _uiState.value.sceneData ?: return
        undoRedo.recordBeforeChange(current)
        _uiState.update { it.copy(canUndo = undoRedo.canUndo, canRedo = undoRedo.canRedo) }
    }

    fun onTransformDragDelta(dx: Float, dy: Float) {
        val state = _uiState.value
        val scene = state.sceneData ?: return
        val obj = state.selectedObject ?: return
        val t = obj.transform

        val updatedTransform = when (state.activeTool) {
            TransformTool.SELECT -> return
            TransformTool.MOVE -> {
                val (camRight, camUp, _) = OrbitCameraController.computeBasisVectors(scene.editorCamera)
                val speed = scene.editorCamera.distance * 0.0022f
                val delta = when (state.axisConstraint) {
                    AxisConstraint.FREE -> camRight * (dx * speed) + camUp * (-dy * speed)
                    AxisConstraint.X -> Vec3(dx * speed, 0f, 0f)
                    AxisConstraint.Y -> Vec3(0f, -dy * speed, 0f)
                    AxisConstraint.Z -> Vec3(0f, 0f, dy * speed)
                }
                t.copy(position = t.position + delta)
            }
            TransformTool.ROTATE -> {
                val rotSpeed = 0.42f
                val deltaRot = when (state.axisConstraint) {
                    AxisConstraint.FREE -> Vec3(dy * rotSpeed, dx * rotSpeed, 0f)
                    AxisConstraint.X -> Vec3(dy * rotSpeed, 0f, 0f)
                    AxisConstraint.Y -> Vec3(0f, dx * rotSpeed, 0f)
                    AxisConstraint.Z -> Vec3(0f, 0f, -dx * rotSpeed)
                }
                t.copy(rotation = t.rotation + deltaRot)
            }
            TransformTool.SCALE -> {
                val scaleDelta = (dx - dy) * 0.006f
                val nextScale = when (state.axisConstraint) {
                    AxisConstraint.FREE -> Vec3(
                        t.scale.x + scaleDelta,
                        t.scale.y + scaleDelta,
                        t.scale.z + scaleDelta
                    )
                    AxisConstraint.X -> t.scale.copy(x = t.scale.x + scaleDelta)
                    AxisConstraint.Y -> t.scale.copy(y = t.scale.y + scaleDelta)
                    AxisConstraint.Z -> t.scale.copy(z = t.scale.z + scaleDelta)
                }
                t.copy(scale = nextScale)
            }
        }
        updateObjectTransform(obj.id, updatedTransform, recordUndo = false)
    }

    // -------------------------------------------------------------------------
    // Play Mode / Game Preview
    // -------------------------------------------------------------------------

    fun enterPlayMode() {
        val scene = _uiState.value.sceneData ?: return
        val cameras = scene.objects.filter { it.type == SceneObjectType.CAMERA && it.visible }
        val mainIdx = cameras.indexOfFirst { it.camera?.isMainCamera == true }.coerceAtLeast(0)
        val playCam = buildPlayCameraState(cameras.getOrNull(mainIdx), scene.editorCamera)
        _uiState.update {
            it.copy(
                isPlayMode = true,
                playCamera = playCam,
                activePlayCameraIndex = mainIdx
            )
        }
    }

    fun exitPlayMode() {
        _uiState.update { it.copy(isPlayMode = false) }
    }

    fun switchPlayCamera() {
        val scene = _uiState.value.sceneData ?: return
        val cameras = scene.objects.filter { it.type == SceneObjectType.CAMERA && it.visible }
        if (cameras.size <= 1) return
        val nextIdx = (_uiState.value.activePlayCameraIndex + 1) % cameras.size
        val nextCam = buildPlayCameraState(cameras[nextIdx], scene.editorCamera)
        _uiState.update {
            it.copy(
                playCamera = nextCam,
                activePlayCameraIndex = nextIdx,
                statusMessage = "Camera: ${nextCam.cameraName}"
            )
        }
    }

    fun lookPlayCamera(dx: Float, dy: Float) {
        _uiState.update { state ->
            state.copy(playCamera = state.playCamera.look(dx, dy))
        }
    }

    fun movePlayCamera(forwardDelta: Float, rightDelta: Float, upDelta: Float = 0f) {
        _uiState.update { state ->
            state.copy(playCamera = state.playCamera.moveLocal(forwardDelta, rightDelta, upDelta))
        }
    }

    private fun buildPlayCameraState(
        cameraObj: SceneObject?,
        fallbackEditorCamera: EditorCameraState
    ): PlayCameraState {
        if (cameraObj != null) {
            val props = cameraObj.camera ?: CameraProperties()
            return PlayCameraState(
                position = cameraObj.transform.position,
                yawDegrees = cameraObj.transform.rotation.y,
                pitchDegrees = cameraObj.transform.rotation.x,
                fovDegrees = props.fovDegrees,
                nearClip = props.nearClip,
                farClip = props.farClip,
                cameraName = cameraObj.name
            )
        }
        val eye = OrbitCameraController.computeEyePosition(fallbackEditorCamera)
        return PlayCameraState(
            position = eye,
            yawDegrees = fallbackEditorCamera.yawDegrees + 180f,
            pitchDegrees = -fallbackEditorCamera.pitchDegrees,
            fovDegrees = fallbackEditorCamera.fovDegrees,
            cameraName = "Fallback Preview Cam"
        )
    }

    override fun onCleared() {
        autosaveJob?.cancel()
        super.onCleared()
    }
}
