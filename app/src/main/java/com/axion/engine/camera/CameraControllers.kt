package com.axion.engine.camera

import com.axion.engine.core.CameraPreset
import com.axion.engine.core.Mat4Math
import com.axion.engine.core.Vec3
import com.axion.engine.scene.EditorCameraState
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure Kotlin orbital camera controller for smooth touch-driven orbiting, panning, zooming,
 * and camera-relative vector computation in the 3D editor viewport.
 */
object OrbitCameraController {
    private const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()
    private const val MIN_DISTANCE = 1.4f
    private const val MAX_DISTANCE = 60f
    private const val MIN_PITCH = -85f
    private const val MAX_PITCH = 85f

    fun computeEyePosition(state: EditorCameraState): Vec3 {
        val yawRad = state.yawDegrees * DEG_TO_RAD
        val pitchRad = state.pitchDegrees * DEG_TO_RAD
        val cosPitch = cos(pitchRad)
        val x = state.target.x + state.distance * cosPitch * sin(yawRad)
        val y = state.target.y + state.distance * sin(pitchRad)
        val z = state.target.z + state.distance * cosPitch * cos(yawRad)
        return Vec3(x, y, z)
    }

    fun computeBasisVectors(state: EditorCameraState): Triple<Vec3, Vec3, Vec3> {
        val eye = computeEyePosition(state)
        val forward = (state.target - eye).normalized()
        var right = forward.cross(Vec3.UP)
        if (right.lengthSquared() < 1e-5f) {
            right = Vec3.RIGHT
        } else {
            right = right.normalized()
        }
        val up = right.cross(forward).normalized()
        return Triple(right, up, forward)
    }

    fun orbit(state: EditorCameraState, deltaXPx: Float, deltaYPx: Float): EditorCameraState {
        val sensitivity = 0.28f
        val newYaw = (state.yawDegrees - deltaXPx * sensitivity) % 360f
        val newPitch = (state.pitchDegrees + deltaYPx * sensitivity).coerceIn(MIN_PITCH, MAX_PITCH)
        return state.copy(yawDegrees = newYaw, pitchDegrees = newPitch)
    }

    fun pan(state: EditorCameraState, deltaXPx: Float, deltaYPx: Float): EditorCameraState {
        val (right, up, _) = computeBasisVectors(state)
        val panSpeed = state.distance * 0.0022f
        val offset = right * (-deltaXPx * panSpeed) + up * (deltaYPx * panSpeed)
        return state.copy(target = state.target + offset)
    }

    fun zoom(state: EditorCameraState, zoomFactor: Float): EditorCameraState {
        if (zoomFactor <= 0.01f) return state
        val newDist = (state.distance / zoomFactor).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        return state.copy(distance = newDist)
    }

    fun focusOn(state: EditorCameraState, targetPoint: Vec3): EditorCameraState {
        return state.copy(target = targetPoint, distance = state.distance.coerceIn(3.5f, 10f))
    }

    fun applyPreset(state: EditorCameraState, preset: CameraPreset): EditorCameraState {
        return state.copy(
            yawDegrees = preset.yawDeg,
            pitchDegrees = preset.pitchDeg
        )
    }
}

/**
 * Runtime game-camera state used inside Play Mode so the user can move and look around
 * using the actual scene Game Camera without mutating the editor scene transform.
 */
data class PlayCameraState(
    val position: Vec3 = Vec3(0f, 2.2f, 6.5f),
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = -15f,
    val fovDegrees: Float = 58f,
    val nearClip: Float = 0.1f,
    val farClip: Float = 150f,
    val cameraName: String = "Main Camera"
) {
    fun forwardVector(): Vec3 = Mat4Math.forwardFromEuler(Vec3(pitchDegrees, yawDegrees, 0f))

    fun rightVector(): Vec3 = Mat4Math.rightFromEuler(Vec3(pitchDegrees, yawDegrees, 0f))

    fun lookTarget(): Vec3 = position + forwardVector()

    fun look(deltaXPx: Float, deltaYPx: Float): PlayCameraState {
        val sensitivity = 0.22f
        return copy(
            yawDegrees = (yawDegrees - deltaXPx * sensitivity) % 360f,
            pitchDegrees = (pitchDegrees - deltaYPx * sensitivity).coerceIn(-82f, 82f)
        )
    }

    fun moveLocal(forwardDelta: Float, rightDelta: Float, upDelta: Float = 0f): PlayCameraState {
        val fwd = forwardVector()
        val flatFwd = Vec3(fwd.x, 0f, fwd.z).let { if (it.lengthSquared() > 1e-4f) it.normalized() else Vec3.FORWARD }
        val right = rightVector()
        val flatRight = Vec3(right.x, 0f, right.z).let { if (it.lengthSquared() > 1e-4f) it.normalized() else Vec3.RIGHT }
        val delta = flatFwd * forwardDelta + flatRight * rightDelta + Vec3.UP * upDelta
        return copy(position = position + delta)
    }
}
