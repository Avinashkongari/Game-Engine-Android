package com.axion.engine.rendering

import android.view.TextureView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.axion.engine.camera.PlayCameraState
import com.axion.engine.core.TransformTool
import com.axion.engine.scene.SceneData
import kotlin.math.abs

/**
 * Composable bridge hosting the live Filament SurfaceView with multi-touch editor gestures:
 * - Tap -> 3D RayPicker object selection
 * - 1-finger drag -> Orbit camera (Select mode) or Move/Rotate/Scale selected object
 * - 2-finger pinch/drag -> Zoom & Pan camera
 * - Play Mode -> 1-finger drag looks around with the active Game Camera
 */
@Composable
fun FilamentViewportSurface(
    sceneData: SceneData,
    selectedObjectId: String?,
    activeTool: TransformTool,
    isPlayMode: Boolean,
    playCamera: PlayCameraState,
    onTapViewport: (touchX: Float, touchY: Float, width: Float, height: Float) -> Unit,
    onOrbitCamera: (dx: Float, dy: Float) -> Unit,
    onPanCamera: (dx: Float, dy: Float) -> Unit,
    onZoomCamera: (zoomFactor: Float) -> Unit,
    onTransformDragStart: () -> Unit,
    onTransformDragDelta: (dx: Float, dy: Float) -> Unit,
    onPlayLookDelta: (dx: Float, dy: Float) -> Unit,
    onFpsUpdated: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var engineHolder by remember { mutableStateOf<FilamentViewportEngine?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    val latestTool by rememberUpdatedState(activeTool)
    val latestSelectedId by rememberUpdatedState(selectedObjectId)
    val latestPlayMode by rememberUpdatedState(isPlayMode)
    val latestTap by rememberUpdatedState(onTapViewport)
    val latestOrbit by rememberUpdatedState(onOrbitCamera)
    val latestPan by rememberUpdatedState(onPanCamera)
    val latestZoom by rememberUpdatedState(onZoomCamera)
    val latestDragStart by rememberUpdatedState(onTransformDragStart)
    val latestDragDelta by rememberUpdatedState(onTransformDragDelta)
    val latestPlayLook by rememberUpdatedState(onPlayLookDelta)

    // Keep Filament synchronized immediately whenever scene, selection, or camera changes
    LaunchedEffect(engineHolder, sceneData, selectedObjectId, isPlayMode, playCamera) {
        engineHolder?.syncScene(
            sceneData = sceneData,
            selectedObjectId = selectedObjectId,
            isPlayMode = isPlayMode,
            playCamera = playCamera
        )
    }

    // Bind engine render loop to Activity/Fragment lifecycle
    DisposableEffect(lifecycleOwner, engineHolder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> engineHolder?.start()
                Lifecycle.Event.ON_PAUSE -> engineHolder?.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            engineHolder?.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            engineHolder?.destroy()
            engineHolder = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("viewport_3d_surface")
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    var totalTravel = 0f
                    var multiTouchUsed = false
                    var dragStartedTransform = false
                    var lastCentroid = downPos

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) {
                            // Gesture finished — check if it was a clean tap for 3D picking
                            if (!multiTouchUsed && totalTravel < 14f && !latestPlayMode) {
                                latestTap(
                                    downPos.x,
                                    downPos.y,
                                    viewportSize.width.toFloat(),
                                    viewportSize.height.toFloat()
                                )
                            }
                            break
                        }

                        if (pressedChanges.size >= 2) {
                            multiTouchUsed = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (!latestPlayMode) {
                                if (abs(zoom - 1f) > 0.002f) {
                                    latestZoom(zoom)
                                }
                                if (pan.x != 0f || pan.y != 0f) {
                                    latestPan(pan.x, pan.y)
                                }
                            }
                            lastCentroid = event.calculateCentroid(useCurrent = true)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (!multiTouchUsed) {
                            val change = pressedChanges.first()
                            val delta = change.position - lastCentroid
                            lastCentroid = change.position
                            totalTravel += abs(delta.x) + abs(delta.y)

                            if (totalTravel > 6f && (delta.x != 0f || delta.y != 0f)) {
                                if (latestPlayMode) {
                                    latestPlayLook(delta.x, delta.y)
                                } else if (latestTool != TransformTool.SELECT && latestSelectedId != null) {
                                    if (!dragStartedTransform) {
                                        dragStartedTransform = true
                                        latestDragStart()
                                    }
                                    latestDragDelta(delta.x, delta.y)
                                } else {
                                    latestOrbit(delta.x, delta.y)
                                }
                                change.consume()
                            }
                        }
                    }
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    tv.isOpaque = true
                    val newEngine = FilamentViewportEngine(
                        textureView = tv,
                        onFpsUpdated = onFpsUpdated
                    )
                    newEngine.syncScene(
                        sceneData = sceneData,
                        selectedObjectId = selectedObjectId,
                        isPlayMode = isPlayMode,
                        playCamera = playCamera
                    )
                    newEngine.start()
                    engineHolder = newEngine
                }
            }
        )
    }
}
