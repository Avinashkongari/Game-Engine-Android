package com.axion.engine.projects

import android.net.Uri
import com.axion.engine.core.ProjectTemplate
import com.axion.engine.objects.SceneObjectFactory
import com.axion.engine.scene.SceneData
import com.axion.engine.serialization.AxionJsonSerializer
import com.axion.engine.storage.ProjectStorageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

data class LoadedProject(
    val metadata: ProjectMetadata,
    val scene: SceneData
)

/**
 * Manages Axion 3D project directories, metadata, JSON scenes, autosave, and restart recovery.
 */
class ProjectManager(
    private val storage: ProjectStorageProvider,
    private val serializer: AxionJsonSerializer = AxionJsonSerializer()
) {

    suspend fun listProjects(): List<ProjectMetadata> = withContext(Dispatchers.IO) {
        val root = storage.projectsRootDir
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return@withContext emptyList()
        dirs.mapNotNull { dir ->
            val raw = storage.readTextOrNull(storage.metadataFile(dir)) ?: return@mapNotNull null
            serializer.decodeProjectMetadata(raw).getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    suspend fun createProject(
        name: String,
        description: String = "",
        template: ProjectTemplate = ProjectTemplate.STARTER_SCENE
    ): Result<LoadedProject> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedName = name.trim().ifBlank { "Untitled 3D Project" }
            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            val dirName = storage.sanitizeDirectoryName(trimmedName, id)
            val projectDir = storage.projectDirectory(dirName)
            projectDir.mkdirs()

            val objects = SceneObjectFactory.createTemplateObjects(template)
            val scene = SceneData(
                sceneId = UUID.randomUUID().toString(),
                sceneName = "Main Scene",
                objects = objects,
                lastModifiedMs = now
            )
            val metadata = ProjectMetadata(
                id = id,
                name = trimmedName,
                description = description.trim(),
                directoryName = dirName,
                createdAtMs = now,
                updatedAtMs = now,
                objectCount = objects.size
            )

            storage.writeTextAtomic(
                storage.metadataFile(projectDir),
                serializer.encodeProjectMetadata(metadata)
            )
            storage.writeTextAtomic(
                storage.mainSceneFile(projectDir),
                serializer.encodeScene(scene)
            )
            saveRecoveryState(id)
            LoadedProject(metadata, scene)
        }
    }

    suspend fun openProject(projectId: String): Result<LoadedProject> = withContext(Dispatchers.IO) {
        runCatching {
            val all = listProjects()
            val meta = all.firstOrNull { it.id == projectId }
                ?: throw IllegalArgumentException("Project not found: $projectId")
            val projectDir = storage.projectDirectory(meta.directoryName)
            val sceneJson = storage.readTextOrNull(storage.mainSceneFile(projectDir))
                ?: throw IllegalStateException("Scene file missing for project ${meta.name}")
            val scene = serializer.decodeScene(sceneJson).getOrThrow()
            saveRecoveryState(meta.id)
            LoadedProject(meta, scene)
        }
    }

    suspend fun saveProject(
        metadata: ProjectMetadata,
        scene: SceneData
    ): Result<ProjectMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val updatedScene = scene.copy(lastModifiedMs = now)
            val updatedMeta = metadata.copy(
                updatedAtMs = now,
                objectCount = updatedScene.objects.size
            )
            val projectDir = storage.projectDirectory(updatedMeta.directoryName)
            if (!projectDir.exists()) projectDir.mkdirs()

            storage.writeTextAtomic(
                storage.mainSceneFile(projectDir),
                serializer.encodeScene(updatedScene)
            )
            storage.writeTextAtomic(
                storage.metadataFile(projectDir),
                serializer.encodeProjectMetadata(updatedMeta)
            )
            saveRecoveryState(updatedMeta.id)
            updatedMeta
        }
    }

    suspend fun renameProject(
        metadata: ProjectMetadata,
        newName: String,
        newDescription: String = metadata.description
    ): Result<ProjectMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = newName.trim().ifBlank {
                throw IllegalArgumentException("Project name cannot be empty")
            }
            val updated = metadata.copy(
                name = cleaned,
                description = newDescription.trim(),
                updatedAtMs = System.currentTimeMillis()
            )
            val projectDir = storage.projectDirectory(updated.directoryName)
            storage.writeTextAtomic(
                storage.metadataFile(projectDir),
                serializer.encodeProjectMetadata(updated)
            )
            updated
        }
    }

    suspend fun deleteProject(metadata: ProjectMetadata): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val projectDir = storage.projectDirectory(metadata.directoryName)
            storage.deleteDirectoryRecursively(projectDir)
            val recovery = readRecoveryState()
            if (recovery?.lastOpenedProjectId == metadata.id) {
                clearRecoveryState()
            }
        }
    }

    suspend fun recoverLastOpenedProject(): LoadedProject? = withContext(Dispatchers.IO) {
        val recovery = readRecoveryState() ?: return@withContext null
        val id = recovery.lastOpenedProjectId ?: return@withContext null
        openProject(id).getOrNull()
    }

    suspend fun clearLastOpenedProject() = withContext(Dispatchers.IO) {
        clearRecoveryState()
    }

    suspend fun exportSceneToSaf(uri: Uri, scene: SceneData): Result<Unit> = withContext(Dispatchers.IO) {
        val json = serializer.encodeScene(scene)
        storage.writeJsonToSafUri(uri, json)
    }

    suspend fun importSceneFromSaf(uri: Uri): Result<SceneData> = withContext(Dispatchers.IO) {
        storage.readJsonFromSafUri(uri).mapCatching { json ->
            serializer.decodeScene(json).getOrThrow()
        }
    }

    suspend fun exportProjectFolderToSaf(
        treeUri: Uri,
        metadata: ProjectMetadata,
        scene: SceneData
    ): Result<String> = withContext(Dispatchers.IO) {
        val metaJson = serializer.encodeProjectMetadata(metadata)
        val sceneJson = serializer.encodeScene(scene)
        storage.exportProjectToSafTree(
            treeUri = treeUri,
            folderName = metadata.directoryName,
            projectMetaJson = metaJson,
            sceneJson = sceneJson
        )
    }

    private fun saveRecoveryState(projectId: String) {
        val state = EngineRecoveryState(
            lastOpenedProjectId = projectId,
            lastOpenedAtMs = System.currentTimeMillis()
        )
        storage.writeTextAtomic(
            storage.recoveryStateFile,
            serializer.encodeRecoveryState(state)
        )
    }

    private fun readRecoveryState(): EngineRecoveryState? {
        val raw = storage.readTextOrNull(storage.recoveryStateFile) ?: return null
        return serializer.decodeRecoveryState(raw).getOrNull()
    }

    private fun clearRecoveryState() {
        storage.writeTextAtomic(
            storage.recoveryStateFile,
            serializer.encodeRecoveryState(EngineRecoveryState(null, 0L))
        )
    }
}
