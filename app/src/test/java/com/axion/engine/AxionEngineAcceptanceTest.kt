package com.axion.engine

import com.axion.engine.camera.OrbitCameraController
import com.axion.engine.camera.PlayCameraState
import com.axion.engine.core.ProjectTemplate
import com.axion.engine.core.RayPicker
import com.axion.engine.core.TransformData
import com.axion.engine.core.UndoRedoManager
import com.axion.engine.core.Vec3
import com.axion.engine.objects.MaterialProperties
import com.axion.engine.objects.SceneObjectFactory
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.projects.ProjectManager
import com.axion.engine.scene.EditorCameraState
import com.axion.engine.scene.SceneData
import com.axion.engine.serialization.AxionJsonSerializer
import com.axion.engine.storage.ProjectStorageProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AxionEngineAcceptanceTest {

    private lateinit var tempDir: File
    private lateinit var storage: ProjectStorageProvider
    private lateinit var projectManager: ProjectManager

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("axion_engine_test").toFile()
        storage = ProjectStorageProvider(tempDir)
        projectManager = ProjectManager(storage, AxionJsonSerializer())
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun acceptance_createProject_addObjects_transform_save_and_reopenAfterRestart() = runTest {
        // 2. Create a new project with dedicated directory & JSON metadata
        val created = projectManager.createProject(
            name = "Space Arena",
            description = "Acceptance test scene",
            template = ProjectTemplate.EMPTY
        ).getOrThrow()

        assertEquals("Space Arena", created.metadata.name)
        assertEquals(2, created.scene.objects.size) // Sun Light + Main Camera
        assertTrue(storage.projectDirectory(created.metadata.directoryName).isDirectory)

        // 3 & 4. Add Cube, Sphere, and Plane to the 3D scene
        val existingNames = created.scene.objects.map { it.name }.toMutableSet()
        val cube = SceneObjectFactory.createObject(SceneObjectType.CUBE, existingNames, Vec3(0f, 0.5f, 0f))
        existingNames.add(cube.name)
        val sphere = SceneObjectFactory.createObject(SceneObjectType.SPHERE, existingNames, Vec3(2.5f, 0.5f, 0f))
        existingNames.add(sphere.name)
        val plane = SceneObjectFactory.createObject(SceneObjectType.PLANE, existingNames, Vec3(0f, 0f, 0f))

        var scene = created.scene.copy(objects = created.scene.objects + listOf(cube, sphere, plane))
        assertTrue(scene.objects.any { it.type == SceneObjectType.CUBE })
        assertTrue(scene.objects.any { it.type == SceneObjectType.SPHERE })
        assertTrue(scene.objects.any { it.type == SceneObjectType.PLANE })

        // 5. Select object via 3D RayPicker
        val camState = EditorCameraState(target = Vec3(0f, 0.5f, 0f), distance = 6f, yawDegrees = 0f, pitchDegrees = 0f)
        val eye = OrbitCameraController.computeEyePosition(camState)
        val centerRay = RayPicker.screenPointToRay(
            touchX = 500f,
            touchY = 500f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            eyePosition = eye,
            targetPosition = camState.target,
            fovYDegrees = camState.fovDegrees
        )
        assertNotNull(centerRay)
        val picked = RayPicker.pickObject(centerRay!!, scene.objects)
        assertEquals(cube.id, picked?.id)

        // 6 & 7. Modify position, rotation, scale and PBR material
        val modifiedCube = cube.copy(
            transform = TransformData(
                position = Vec3(1.25f, 2.0f, -0.75f),
                rotation = Vec3(15f, 45f, 30f),
                scale = Vec3(1.5f, 1.5f, 1.5f)
            ),
            material = MaterialProperties(
                baseColorHex = "#EF4444",
                metallic = 0.85f,
                roughness = 0.2f,
                visible = true
            )
        )
        scene = scene.copy(objects = scene.objects.map { if (it.id == cube.id) modifiedCube else it })

        // 8. Duplicate & Delete + Undo/Redo verification
        val undoRedo = UndoRedoManager<SceneData>()
        undoRedo.recordBeforeChange(scene)
        val dupSphere = SceneObjectFactory.duplicate(sphere, scene.objects.map { it.name }.toSet())
        scene = scene.copy(objects = scene.objects + dupSphere)
        assertEquals(6, scene.objects.size)

        undoRedo.recordBeforeChange(scene)
        scene = scene.copy(objects = scene.objects.filterNot { it.id == sphere.id })
        assertEquals(5, scene.objects.size)

        val undone = undoRedo.undo(scene)
        assertNotNull(undone)
        assertEquals(6, undone!!.objects.size)
        val redone = undoRedo.redo(undone)
        assertNotNull(redone)
        assertEquals(5, redone!!.objects.size)
        scene = redone

        // 9. Save Scene to JSON in project directory
        val savedMeta = projectManager.saveProject(created.metadata, scene).getOrThrow()
        assertEquals(5, savedMeta.objectCount)

        // 10. Simulate full app restart with fresh ProjectManager instance & recover saved scene
        val restartedManager = ProjectManager(ProjectStorageProvider(tempDir), AxionJsonSerializer())
        val recovered = restartedManager.recoverLastOpenedProject()
        assertNotNull(recovered)
        assertEquals("Space Arena", recovered!!.metadata.name)
        assertEquals(5, recovered.scene.objects.size)

        val reloadedCube = recovered.scene.objects.first { it.id == cube.id }
        assertEquals(1.25f, reloadedCube.transform.position.x, 0.001f)
        assertEquals(45f, reloadedCube.transform.rotation.y, 0.001f)
        assertEquals(1.5f, reloadedCube.transform.scale.z, 0.001f)
        assertEquals("#EF4444", reloadedCube.material.baseColorHex)
        assertEquals(0.85f, reloadedCube.material.metallic, 0.001f)

        // Verify rename and delete project lifecycle
        val renamed = restartedManager.renameProject(recovered.metadata, "Space Arena Remastered").getOrThrow()
        assertEquals("Space Arena Remastered", renamed.name)
        restartedManager.deleteProject(renamed).getOrThrow()
        assertTrue(restartedManager.listProjects().isEmpty())
        assertNull(restartedManager.recoverLastOpenedProject())
    }

    @Test
    fun acceptance_playModeCameraMovement_doesNotMutateEditorScene() {
        val objects = SceneObjectFactory.createTemplateObjects(ProjectTemplate.STARTER_SCENE)
        val mainCam = objects.first { it.type == SceneObjectType.CAMERA }
        val initialPos = mainCam.transform.position

        var playCam = PlayCameraState(
            position = mainCam.transform.position,
            yawDegrees = mainCam.transform.rotation.y,
            pitchDegrees = mainCam.transform.rotation.x,
            fovDegrees = mainCam.camera!!.fovDegrees,
            cameraName = mainCam.name
        )

        // 11 & 12. Move and look in Play Mode without mutating the editable scene camera
        playCam = playCam.moveLocal(forwardDelta = 2.0f, rightDelta = 0.5f, upDelta = 0.3f)
        playCam = playCam.look(deltaXPx = 25f, deltaYPx = -10f)

        assertFalse(playCam.position == initialPos)
        assertEquals(initialPos, mainCam.transform.position)
    }
}
