package com.axion.engine.core

enum class TransformTool(val label: String) {
    SELECT("Select"),
    MOVE("Move"),
    ROTATE("Rotate"),
    SCALE("Scale")
}

enum class AxisConstraint(val label: String) {
    FREE("Free"),
    X("X"),
    Y("Y"),
    Z("Z")
}

enum class EditorTab(val label: String) {
    HIERARCHY("Hierarchy"),
    INSPECTOR("Inspector"),
    ASSETS("Assets"),
    SETTINGS("Settings")
}

enum class CameraPreset(val label: String, val yawDeg: Float, val pitchDeg: Float) {
    PERSPECTIVE("Persp", 38f, 28f),
    TOP("Top", 0f, 85f),
    FRONT("Front", 0f, 4f),
    RIGHT("Right", 90f, 4f)
}

enum class ProjectTemplate(val title: String, val subtitle: String) {
    STARTER_SCENE("Starter Scene", "Cube, Sphere, Ground Plane, Sun Light & Game Camera"),
    LIGHTING_STUDIO("PBR Studio", "Metallic & Matte Spheres with Studio Lighting"),
    EMPTY("Empty Scene", "Sun Light & Main Camera only")
}

object EngineConstants {
    const val ENGINE_VERSION = "0.1.0"
    const val SCENE_SCHEMA_VERSION = 1
    const val PROJECT_SCHEMA_VERSION = 1
    const val MAX_UNDO_HISTORY = 50
    const val PROJECTS_ROOT_DIR = "axion_projects"
    const val ENGINE_STATE_FILE = "axion_engine_state.json"
    const val PROJECT_META_FILE = "project.json"
    const val SCENES_SUBDIR = "scenes"
    const val MAIN_SCENE_FILE = "main_scene.json"
}
