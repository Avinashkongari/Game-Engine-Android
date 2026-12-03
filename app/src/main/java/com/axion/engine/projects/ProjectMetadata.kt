package com.axion.engine.projects

import com.axion.engine.core.EngineConstants
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ProjectMetadata(
    val id: String,
    val name: String,
    val description: String = "",
    val directoryName: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val objectCount: Int = 0,
    val schemaVersion: Int = EngineConstants.PROJECT_SCHEMA_VERSION
)

@JsonClass(generateAdapter = true)
data class EngineRecoveryState(
    val lastOpenedProjectId: String? = null,
    val lastOpenedAtMs: Long = 0L
)
