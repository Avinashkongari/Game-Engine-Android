# AXION 3D Engine (v0.1)

Mobile-first Android 3D Game Development Engine built with **Kotlin**, **Jetpack Compose**, **Google Filament (PBR)**, and **Android Storage Access Framework (SAF)**.

## Key Features (v0.1)

- **Project Manager**: Dedicated per-project directory storage (`project.json` + `scenes/main_scene.json`), Create/Open/Rename/Delete (with confirmation), Recent Projects list, templates (`Starter Scene`, `PBR Studio`, `Empty Scene`), and last-session recovery on restart.
- **Interactive 3D Scene Editor (Google Filament)**:
  - Real-time OpenGL ES 3.0 PBR viewport with procedural shared meshes (`Cube`, `Sphere`, `Plane`), `Directional Light`, and `Camera` actors.
  - Visible 3D ground grid, RGB coordinate axes, cyan selection wireframe, and transform gizmo axes.
  - Touch controls: 1-finger orbit (or Move/Rotate/Scale gizmo drag when a transform tool is active), 2-finger pinch zoom & pan, and 3D ray-cast tap picking.
- **Hierarchy Panel**: Synchronized scene tree with quick primitive spawning, selection, visibility toggle, rename, duplicate, and delete.
- **Inspector Panel**: Numeric inputs, touch nudge steppers, and drag-scrubbing for Position/Rotation/Scale (X, Y, Z), plus PBR Material editing (base color swatches + RGB sliders, metallic, roughness, material visibility) and Light/Camera component settings.
- **Play Mode / Game Preview**: Hides editor controls, grid, and gizmos; renders the live 3D scene through the scene's Game Camera with touch movement D-pad, elevation controls, drag-to-look, camera switching, and a Stop button to return to editing.
- **JSON Persistence, Autosave & SAF**: Atomic JSON saves, configurable autosave timer, Undo/Redo history, and Storage Access Framework export/import for scene JSON files and full project folders.
- **6GB RAM Performance Design**: Shared GPU `VertexBuffer`/`IndexBuffer` geometry reuse across instances, 2 compiled Filament materials reused via `MaterialInstance`s, lightweight FXAA, shadows disabled by default (user-toggleable), and deterministic native resource cleanup on lifecycle teardown.

## Package Architecture

```text
com.axion.engine
├── core           # Vec3, TransformData, Mat4Math, RayPicker, UndoRedoManager
├── objects        # SceneObject models & SceneObjectFactory
├── scene          # SceneData, SceneSettings, EditorCameraState
├── materials      # Material presets & Filament MaterialBuilder system
├── rendering      # ProceduralMeshFactory, FilamentViewportEngine, FilamentViewportSurface
├── camera         # OrbitCameraController & PlayCameraState
├── projects       # ProjectMetadata & ProjectManager
├── serialization  # Moshi JSON serializer
├── storage        # Atomic local storage & Android SAF exporter/importer
├── hierarchy      # HierarchyPanel UI
├── inspector      # InspectorPanel UI (Transform, PBR Material, Light, Camera)
├── preview        # PlayModeOverlay UI
└── ui             # Theme, AxionViewModel, ProjectManagerScreen, EditorScreen, Asset/Settings panels
```

## Setup & Build Instructions

### Requirements
- Android Studio Ladybug / Meerkat or newer
- JDK 17+
- Android SDK 36 (Min SDK 26 — Android 8.0+)
- Android device or emulator with OpenGL ES 3.0+ and 6GB+ RAM recommended

### Build Commands (Gradle)

Build a Debug APK:
```bash
./gradlew :app:assembleDebug
```
*(In cloud environments using global Gradle, run `gradle :app:assembleDebug`.)*

Run local JVM & Robolectric acceptance tests:
```bash
./gradlew :app:testDebugUnitTest
```

Output Debug APK path:
```text
app/build/outputs/apk/debug/app-debug.apk
```

## GitHub Actions CI/CD

The workflow at `.github/workflows/android-build.yml` runs automatically on pushes to `main`, pull requests, and manual `workflow_dispatch` triggers:

1. Sets up JDK 17, Gradle wrapper caching, and Android SDK licenses.
2. Generates an ephemeral CI debug keystore (no private signing keys are stored in Git).
3. Runs `AxionEngineAcceptanceTest` and `./gradlew --no-daemon assembleDebug`.
4. Verifies `app/build/outputs/apk/debug/app-debug.apk` and uploads it as the `AXION-3D-ENGINE-DEBUG-APK` artifact (30-day retention).
5. Publishes/updates the `v0.1.0` GitHub Release with the verified Debug APK attached on `main` pushes and manual runs.

