package com.axion.engine.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.axion.engine.core.EngineConstants
import java.io.File
import java.io.IOException

/**
 * Handles atomic local project directory storage and Android Storage Access Framework (SAF)
 * import/export operations without requiring broad legacy storage permissions.
 */
class ProjectStorageProvider private constructor(
    private val context: Context?,
    private val baseDir: File
) {
    constructor(context: Context) : this(context, context.filesDir)

    /** Pure-JVM constructor for deterministic local file-system tests without Android runtime. */
    constructor(baseDir: File) : this(null, baseDir)

    val projectsRootDir: File
        get() = File(baseDir, EngineConstants.PROJECTS_ROOT_DIR).apply {
            if (!exists()) mkdirs()
        }

    val recoveryStateFile: File
        get() = File(baseDir, EngineConstants.ENGINE_STATE_FILE)

    fun projectDirectory(directoryName: String): File = File(projectsRootDir, directoryName)

    fun metadataFile(projectDir: File): File = File(projectDir, EngineConstants.PROJECT_META_FILE)

    fun mainSceneFile(projectDir: File): File {
        val scenesDir = File(projectDir, EngineConstants.SCENES_SUBDIR)
        if (!scenesDir.exists()) scenesDir.mkdirs()
        return File(scenesDir, EngineConstants.MAIN_SCENE_FILE)
    }

    fun sanitizeDirectoryName(name: String, idSuffix: String): String {
        val slug = name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "project" }
        return "${slug}_${idSuffix.take(8)}"
    }

    /** Atomic write via temp file + rename to protect saved scenes from mid-write corruption. */
    fun writeTextAtomic(targetFile: File, content: String) {
        targetFile.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        tmpFile.writeText(content, Charsets.UTF_8)
        if (targetFile.exists() && !targetFile.delete()) {
            // Fallback direct overwrite if atomic delete fails on unusual FS
            targetFile.writeText(content, Charsets.UTF_8)
            tmpFile.delete()
            return
        }
        if (!tmpFile.renameTo(targetFile)) {
            targetFile.writeText(content, Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    fun readTextOrNull(file: File): String? {
        if (!file.exists() || !file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun deleteDirectoryRecursively(dir: File): Boolean {
        if (!dir.exists()) return true
        return dir.deleteRecursively()
    }

    /** Write JSON content to a user-chosen SAF document URI (CreateDocument). */
    fun writeJsonToSafUri(uri: Uri, jsonContent: String): Result<Unit> = runCatching {
        val ctx = context ?: throw IllegalStateException("Android Context required for SAF")
        val stream = ctx.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Unable to open SAF output stream")
        stream.use { out ->
            out.write(jsonContent.toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }

    /** Read JSON content from a user-chosen SAF document URI (OpenDocument). */
    fun readJsonFromSafUri(uri: Uri): Result<String> = runCatching {
        val ctx = context ?: throw IllegalStateException("Android Context required for SAF")
        val stream = ctx.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open SAF input stream")
        stream.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        }
    }

    /**
     * Export an entire project directory (project.json + scenes/main_scene.json) into a
     * user-selected SAF folder via ACTION_OPEN_DOCUMENT_TREE.
     */
    fun exportProjectToSafTree(
        treeUri: Uri,
        folderName: String,
        projectMetaJson: String,
        sceneJson: String
    ): Result<String> = runCatching {
        val ctx = context ?: throw IllegalStateException("Android Context required for SAF")
        val rootDoc = DocumentFile.fromTreeUri(ctx, treeUri)
            ?: throw IOException("Invalid SAF folder URI")
        val existingProj = rootDoc.findFile(folderName)
        val projectDoc = existingProj?.takeIf { it.isDirectory }
            ?: rootDoc.createDirectory(folderName)
            ?: throw IOException("Failed to create project folder in selected storage")

        writeSafChildJson(projectDoc, EngineConstants.PROJECT_META_FILE, projectMetaJson)

        val scenesDoc = projectDoc.findFile(EngineConstants.SCENES_SUBDIR)?.takeIf { it.isDirectory }
            ?: projectDoc.createDirectory(EngineConstants.SCENES_SUBDIR)
            ?: throw IOException("Failed to create scenes subfolder")

        writeSafChildJson(scenesDoc, EngineConstants.MAIN_SCENE_FILE, sceneJson)
        folderName
    }

    private fun writeSafChildJson(parent: DocumentFile, fileName: String, content: String) {
        parent.findFile(fileName)?.delete()
        val fileDoc = parent.createFile("application/json", fileName)
            ?: throw IOException("Failed to create $fileName in SAF folder")
        writeJsonToSafUri(fileDoc.uri, content).getOrThrow()
    }
}
