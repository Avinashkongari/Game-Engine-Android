package com.axion.engine.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.axion.engine.camera.PlayCameraState
import com.axion.engine.ui.theme.AxionColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Full-screen Play Mode / Game Preview HUD overlay.
 * Hides all editor panels, grid, and gizmos while rendering the real scene through the active Game Camera
 * with responsive touch movement and look controls plus a Stop button to return to the editor.
 */
@Composable
fun PlayModeOverlay(
    playCamera: PlayCameraState,
    cameraCount: Int,
    fps: Int,
    onMoveCamera: (forward: Float, right: Float, up: Float) -> Unit,
    onSwitchCamera: () -> Unit,
    onStopPlayMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp)
            .testTag("play_mode_overlay")
    ) {
        // Top Bar: Live Play Badge + Camera Info + Stop Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = AxionColors.CanvasDark.copy(alpha = 0.82f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AxionColors.AccentGreen.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AxionColors.AccentGreen, CircleShape)
                    )
                    Text(
                        text = "PLAY MODE · ${playCamera.cameraName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AxionColors.TextPrimary
                    )
                    Text(
                        text = "$fps FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = AxionColors.AccentCyan
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cameraCount > 1) {
                    Surface(
                        color = AxionColors.CanvasDark.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AxionColors.BorderHairline),
                        onClick = onSwitchCamera,
                        modifier = Modifier.height(40.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Cameraswitch,
                                contentDescription = "Switch Game Camera",
                                tint = AxionColors.AccentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Cam", style = MaterialTheme.typography.labelMedium, color = AxionColors.TextPrimary)
                        }
                    }
                }

                Button(
                    onClick = onStopPlayMode,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AxionColors.AccentRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("stop_play_mode_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop Play Mode", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Bottom Left: Touch Movement D-Pad (Forward / Back / Strafe)
        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HoldMoveButton(
                icon = Icons.Filled.KeyboardArrowUp,
                contentDesc = "Move Forward",
                tag = "play_move_forward",
                onTick = { onMoveCamera(0.14f, 0f, 0f) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HoldMoveButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDesc = "Strafe Left",
                    tag = "play_move_left",
                    onTick = { onMoveCamera(0f, -0.14f, 0f) }
                )
                HoldMoveButton(
                    icon = Icons.Filled.KeyboardArrowDown,
                    contentDesc = "Move Back",
                    tag = "play_move_back",
                    onTick = { onMoveCamera(-0.14f, 0f, 0f) }
                )
                HoldMoveButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDesc = "Strafe Right",
                    tag = "play_move_right",
                    onTick = { onMoveCamera(0f, 0.14f, 0f) }
                )
            }
        }

        // Bottom Right: Vertical Elevation + Look Hint
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = AxionColors.CanvasDark.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Drag screen to look",
                    style = MaterialTheme.typography.labelSmall,
                    color = AxionColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HoldMoveButton(
                    icon = Icons.Filled.KeyboardArrowUp,
                    contentDesc = "Move Up",
                    tag = "play_move_up",
                    label = "UP",
                    onTick = { onMoveCamera(0f, 0f, 0.11f) }
                )
                HoldMoveButton(
                    icon = Icons.Filled.KeyboardArrowDown,
                    contentDesc = "Move Down",
                    tag = "play_move_down",
                    label = "DN",
                    onTick = { onMoveCamera(0f, 0f, -0.11f) }
                )
            }
        }
    }
}

@Composable
private fun HoldMoveButton(
    icon: ImageVector,
    contentDesc: String,
    tag: String,
    label: String? = null,
    onTick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    Surface(
        color = AxionColors.CanvasDark.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AxionColors.BorderHairline),
        modifier = Modifier
            .size(50.dp)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitFirstDown(requireUnconsumed = false)
                        val job = scope.launch {
                            while (isActive) {
                                onTick()
                                delay(24L)
                            }
                        }
                        waitForUpOrCancellation()
                        job.cancel()
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label != null) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = AxionColors.TextPrimary)
            } else {
                Icon(icon, contentDescription = contentDesc, tint = AxionColors.TextPrimary, modifier = Modifier.size(26.dp))
            }
        }
    }
}
