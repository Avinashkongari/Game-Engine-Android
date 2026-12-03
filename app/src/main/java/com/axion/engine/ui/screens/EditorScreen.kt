package com.axion.engine.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.axion.engine.core.AxisConstraint
import com.axion.engine.core.CameraPreset
import com.axion.engine.core.EditorTab
import com.axion.engine.core.TransformTool
import com.axion.engine.hierarchy.HierarchyPanel
import com.axion.engine.inspector.InspectorPanel
import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.preview.PlayModeOverlay
import com.axion.engine.rendering.FilamentViewportSurface
import com.axion.engine.ui.panels.AssetPanel
import com.axion.engine.ui.panels.ProjectSettingsPanel
import com.axion.engine.ui.theme.AxionColors
import com.axion.engine.ui.viewmodel.AxionUiState
import com.axion.engine.ui.viewmodel.AxionViewModel
import java.util.Locale

@Composable
fun EditorScreen(
    uiState: AxionUiState,
    viewModel: AxionViewModel,
    onExportSceneSaf: () -> Unit,
    onImportSceneSaf: () -> Unit,
    onExportFolderSaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sceneData = uiState.sceneData ?: return
    val project = uiState.activeProject

    BackHandler {
        if (uiState.isPlayMode) {
            viewModel.exitPlayMode()
        } else {
            viewModel.closeEditorToProjectManager()
        }
    }

    if (uiState.isPlayMode) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(AxionColors.CanvasDark)
        ) {
            FilamentViewportSurface(
                sceneData = sceneData,
                selectedObjectId = null,
                activeTool = TransformTool.SELECT,
                isPlayMode = true,
                playCamera = uiState.playCamera,
                onTapViewport = { _, _, _, _ -> },
                onOrbitCamera = { _, _ -> },
                onPanCamera = { _, _ -> },
                onZoomCamera = { },
                onTransformDragStart = { },
                onTransformDragDelta = { _, _ -> },
                onPlayLookDelta = { dx, dy -> viewModel.lookPlayCamera(dx, dy) },
                onFpsUpdated = { viewModel.updateFps(it) }
            )

            PlayModeOverlay(
                playCamera = uiState.playCamera,
                cameraCount = sceneData.objects.count { it.type == SceneObjectType.CAMERA && it.visible },
                fps = uiState.fps,
                onMoveCamera = { fwd, right, up -> viewModel.movePlayCamera(fwd, right, up) },
                onSwitchCamera = { viewModel.switchPlayCamera() },
                onStopPlayMode = { viewModel.exitPlayMode() }
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AxionColors.CanvasDark)
    ) {
        // Main Top Engine Toolbar
        EditorMainToolbar(
            projectName = project?.name ?: "Scene Editor",
            hasUnsavedChanges = uiState.hasUnsavedChanges,
            canUndo = uiState.canUndo,
            canRedo = uiState.canRedo,
            onBackClick = { viewModel.closeEditorToProjectManager() },
            onSaveClick = { viewModel.saveActiveScene(silent = false) },
            onUndoClick = { viewModel.undo() },
            onRedoClick = { viewModel.redo() },
            onPlayClick = { viewModel.enterPlayMode() },
            onSettingsClick = {
                viewModel.setActiveTab(EditorTab.SETTINGS)
                viewModel.setPanelExpanded(true)
            }
        )

        // Responsive Workspace: Side-by-side on wide screens/tablets, collapsible bottom panel on phones
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isWideLayout = maxWidth >= 720.dp

            if (isWideLayout) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ViewportWithOverlays(
                        uiState = uiState,
                        viewModel = viewModel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    VerticalDivider(color = AxionColors.BorderHairline)
                    Column(
                        modifier = Modifier
                            .width(340.dp)
                            .fillMaxHeight()
                            .background(AxionColors.PanelSurface)
                            .navigationBarsPadding()
                    ) {
                        EditorPanelContent(
                            uiState = uiState,
                            viewModel = viewModel,
                            onExportSceneSaf = onExportSceneSaf,
                            onImportSceneSaf = onImportSceneSaf,
                            onExportFolderSaf = onExportFolderSaf,
                            modifier = Modifier.weight(1f)
                        )
                        HorizontalDivider(color = AxionColors.BorderHairline)
                        EditorBottomTabStrip(
                            activeTab = uiState.activeTab,
                            isExpanded = true,
                            showCollapseButton = false,
                            onTabClick = { viewModel.setActiveTab(it); viewModel.setPanelExpanded(true) },
                            onToggleExpand = { }
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    ViewportWithOverlays(
                        uiState = uiState,
                        viewModel = viewModel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    // Collapsible Editor Drawer Panel
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AxionColors.PanelSurface)
                            .navigationBarsPadding()
                    ) {
                        HorizontalDivider(color = AxionColors.BorderHairline)
                        EditorBottomTabStrip(
                            activeTab = uiState.activeTab,
                            isExpanded = uiState.isPanelExpanded,
                            showCollapseButton = true,
                            onTabClick = { viewModel.setActiveTab(it) },
                            onToggleExpand = { viewModel.setPanelExpanded(!uiState.isPanelExpanded) }
                        )

                        AnimatedVisibility(
                            visible = uiState.isPanelExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(276.dp)
                                    .background(AxionColors.PanelSurface)
                            ) {
                                EditorPanelContent(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onExportSceneSaf = onExportSceneSaf,
                                    onImportSceneSaf = onImportSceneSaf,
                                    onExportFolderSaf = onExportFolderSaf
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorMainToolbar(
    projectName: String,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onPlayClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Surface(
        color = AxionColors.PanelSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("toolbar_back_projects")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Projects",
                        tint = AxionColors.TextPrimary
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = projectName,
                        style = MaterialTheme.typography.titleMedium,
                        color = AxionColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (hasUnsavedChanges) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(AxionColors.AccentAmber, CircleShape)
                        )
                    }
                }

                IconButton(
                    onClick = onUndoClick,
                    enabled = canUndo,
                    modifier = Modifier.size(40.dp).testTag("toolbar_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) AxionColors.TextPrimary else AxionColors.TextMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onRedoClick,
                    enabled = canRedo,
                    modifier = Modifier.size(40.dp).testTag("toolbar_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) AxionColors.TextPrimary else AxionColors.TextMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.size(40.dp).testTag("toolbar_save")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = "Save Scene",
                        tint = if (hasUnsavedChanges) AxionColors.AccentCyan else AxionColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    color = AxionColors.AccentGreen,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onPlayClick)
                        .testTag("toolbar_play")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play Mode",
                            tint = Color(0xFF041F0E),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF041F0E),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.size(40.dp).testTag("toolbar_settings")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Project Settings",
                        tint = AxionColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(color = AxionColors.BorderHairline)
        }
    }
}

@Composable
private fun ViewportWithOverlays(
    uiState: AxionUiState,
    viewModel: AxionViewModel,
    modifier: Modifier = Modifier
) {
    val sceneData = uiState.sceneData ?: return
    var presetIndex by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.background(AxionColors.CanvasDark)) {
        FilamentViewportSurface(
            sceneData = sceneData,
            selectedObjectId = uiState.selectedObjectId,
            activeTool = uiState.activeTool,
            isPlayMode = false,
            playCamera = uiState.playCamera,
            onTapViewport = { x, y, w, h -> viewModel.onTapViewport(x, y, w, h) },
            onOrbitCamera = { dx, dy -> viewModel.onOrbitCamera(dx, dy) },
            onPanCamera = { dx, dy -> viewModel.onPanCamera(dx, dy) },
            onZoomCamera = { factor -> viewModel.onZoomCamera(factor) },
            onTransformDragStart = { viewModel.onTransformDragStart() },
            onTransformDragDelta = { dx, dy -> viewModel.onTransformDragDelta(dx, dy) },
            onPlayLookDelta = { _, _ -> },
            onFpsUpdated = { viewModel.updateFps(it) }
        )

        // Left Floating Transform Toolbar (Select / Move / Rotate / Scale + Axis Lock)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = AxionColors.PanelSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline)
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ToolIconButton(
                        icon = Icons.Filled.NearMe,
                        label = "Select",
                        selected = uiState.activeTool == TransformTool.SELECT,
                        tag = "tool_select",
                        onClick = { viewModel.setActiveTool(TransformTool.SELECT) }
                    )
                    ToolIconButton(
                        icon = Icons.Filled.OpenWith,
                        label = "Move",
                        selected = uiState.activeTool == TransformTool.MOVE,
                        tag = "tool_move",
                        onClick = { viewModel.setActiveTool(TransformTool.MOVE) }
                    )
                    ToolIconButton(
                        icon = Icons.Filled.RotateRight,
                        label = "Rotate",
                        selected = uiState.activeTool == TransformTool.ROTATE,
                        tag = "tool_rotate",
                        onClick = { viewModel.setActiveTool(TransformTool.ROTATE) }
                    )
                    ToolIconButton(
                        icon = Icons.Filled.AspectRatio,
                        label = "Scale",
                        selected = uiState.activeTool == TransformTool.SCALE,
                        tag = "tool_scale",
                        onClick = { viewModel.setActiveTool(TransformTool.SCALE) }
                    )
                }
            }

            // Axis constraint chips when Move / Rotate / Scale active
            if (uiState.activeTool != TransformTool.SELECT) {
                Surface(
                    color = AxionColors.PanelSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AxionColors.BorderHairline)
                ) {
                    Column(
                        modifier = Modifier.padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        AxisConstraint.entries.forEach { axis ->
                            val isSelected = uiState.axisConstraint == axis
                            val chipColor = when (axis) {
                                AxisConstraint.FREE -> AxionColors.AccentCyan
                                AxisConstraint.X -> AxionColors.AxisX
                                AxisConstraint.Y -> AxionColors.AxisY
                                AxisConstraint.Z -> AxionColors.AxisZ
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp, 26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) chipColor.copy(alpha = 0.25f) else Color.Transparent)
                                    .clickable { viewModel.setAxisConstraint(axis) }
                                    .testTag("axis_${axis.name.lowercase()}")
                            ) {
                                Text(
                                    text = if (axis == AxisConstraint.FREE) "ALL" else axis.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) chipColor else AxionColors.TextMuted,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-Right Viewport Telemetry & Camera Controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = AxionColors.PanelSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline)
            ) {
                Text(
                    text = "${uiState.fps} FPS · ${sceneData.objects.size} obj",
                    style = MaterialTheme.typography.labelSmall,
                    color = AxionColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            // Cycle camera preset (Persp / Top / Front / Right)
            val currentPreset = CameraPreset.entries[presetIndex % CameraPreset.entries.size]
            Surface(
                color = AxionColors.PanelSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        presetIndex = (presetIndex + 1) % CameraPreset.entries.size
                        viewModel.applyCameraPreset(CameraPreset.entries[presetIndex])
                    }
                    .testTag("viewport_camera_preset")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = "Cycle View", tint = AxionColors.AccentCyan, modifier = Modifier.size(14.dp))
                    Text(currentPreset.label, style = MaterialTheme.typography.labelSmall, color = AxionColors.TextPrimary)
                }
            }

            Surface(
                color = AxionColors.PanelSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        viewModel.updateSceneSettings(sceneData.settings.copy(showGrid = !sceneData.settings.showGrid))
                    }
            ) {
                Icon(
                    imageVector = Icons.Filled.GridOn,
                    contentDescription = "Toggle Grid",
                    tint = if (sceneData.settings.showGrid) AxionColors.AccentCyan else AxionColors.TextMuted,
                    modifier = Modifier.padding(6.dp).size(15.dp)
                )
            }

            Surface(
                color = AxionColors.PanelSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { viewModel.resetEditorCamera() }
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Reset Editor Camera",
                    tint = AxionColors.TextPrimary,
                    modifier = Modifier.padding(6.dp).size(15.dp)
                )
            }
        }

        // Bottom Floating Selected Object Info Pill
        uiState.selectedObject?.let { selected ->
            SelectedObjectHudPill(
                selected = selected,
                activeTool = uiState.activeTool,
                onDuplicate = { viewModel.duplicateObject(selected.id) },
                onDelete = { viewModel.deleteObject(selected.id) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp, start = 56.dp, end = 12.dp)
            )
        }
    }
}

@Composable
private fun SelectedObjectHudPill(
    selected: SceneObject,
    activeTool: TransformTool,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = selected.transform.position
    val coords = String.format(Locale.US, "%.1f, %.1f, %.1f", p.x, p.y, p.z)
    Surface(
        color = AxionColors.PanelSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AxionColors.AccentCyan.copy(alpha = 0.55f)),
        modifier = modifier.testTag("selected_object_hud")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column {
                Text(
                    text = "${selected.name} · ${activeTool.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AxionColors.AccentCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${selected.type.displayName} ($coords)",
                    style = MaterialTheme.typography.labelSmall,
                    color = AxionColors.TextSecondary
                )
            }
            IconButton(onClick = onDuplicate, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate selected", tint = AxionColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete selected", tint = AxionColors.AccentRed, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ToolIconButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) AxionColors.AccentCyanDim else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) AxionColors.AccentCyan else AxionColors.TextSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun EditorBottomTabStrip(
    activeTab: EditorTab,
    isExpanded: Boolean,
    showCollapseButton: Boolean,
    onTabClick: (EditorTab) -> Unit,
    onToggleExpand: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorTabButton(EditorTab.HIERARCHY, Icons.Filled.AccountTree, activeTab == EditorTab.HIERARCHY && isExpanded, { onTabClick(EditorTab.HIERARCHY) }, Modifier.weight(1f))
        EditorTabButton(EditorTab.INSPECTOR, Icons.Filled.Tune, activeTab == EditorTab.INSPECTOR && isExpanded, { onTabClick(EditorTab.INSPECTOR) }, Modifier.weight(1f))
        EditorTabButton(EditorTab.ASSETS, Icons.Filled.Inventory2, activeTab == EditorTab.ASSETS && isExpanded, { onTabClick(EditorTab.ASSETS) }, Modifier.weight(1f))
        EditorTabButton(EditorTab.SETTINGS, Icons.Filled.Settings, activeTab == EditorTab.SETTINGS && isExpanded, { onTabClick(EditorTab.SETTINGS) }, Modifier.weight(1f))

        if (showCollapseButton) {
            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.size(40.dp).testTag("toggle_panel_collapse")
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                    contentDescription = if (isExpanded) "Collapse Editor Panel" else "Expand Editor Panel",
                    tint = AxionColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun EditorTabButton(
    tab: EditorTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) AxionColors.AccentCyan else AxionColors.TextSecondary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("tab_${tab.name.lowercase()}")
    ) {
        Icon(icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun EditorPanelContent(
    uiState: AxionUiState,
    viewModel: AxionViewModel,
    onExportSceneSaf: () -> Unit,
    onImportSceneSaf: () -> Unit,
    onExportFolderSaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sceneData = uiState.sceneData ?: return
    Box(modifier = modifier.fillMaxSize()) {
        when (uiState.activeTab) {
            EditorTab.HIERARCHY -> HierarchyPanel(
                objects = sceneData.objects,
                selectedObjectId = uiState.selectedObjectId,
                onSelectObject = { viewModel.selectObject(it) },
                onAddObject = { viewModel.addObject(it) },
                onRenameObject = { id, name -> viewModel.renameObject(id, name) },
                onDuplicateObject = { viewModel.duplicateObject(it) },
                onDeleteObject = { viewModel.deleteObject(it) },
                onToggleVisibility = { viewModel.toggleObjectVisibility(it) }
            )
            EditorTab.INSPECTOR -> InspectorPanel(
                selectedObject = uiState.selectedObject,
                onUpdateTransform = { id, transform -> viewModel.updateObjectTransform(id, transform) },
                onUpdateMaterial = { id, mat -> viewModel.updateObjectMaterial(id, mat) },
                onUpdateLight = { id, light -> viewModel.updateObjectLight(id, light) },
                onUpdateCamera = { id, cam -> viewModel.updateObjectCamera(id, cam) },
                onResetTransform = { viewModel.resetObjectTransform(it) },
                onDuplicateObject = { viewModel.duplicateObject(it) },
                onDeleteObject = { viewModel.deleteObject(it) },
                onFocusObject = { viewModel.focusSelectedObject() }
            )
            EditorTab.ASSETS -> AssetPanel(
                selectedObject = uiState.selectedObject,
                onAddObject = { viewModel.addObject(it) },
                onApplyMaterialPreset = { preset ->
                    uiState.selectedObjectId?.let { id ->
                        viewModel.updateObjectMaterial(id, preset)
                    }
                },
                onExportSceneSaf = onExportSceneSaf,
                onImportSceneSaf = onImportSceneSaf,
                onExportFolderSaf = onExportFolderSaf
            )
            EditorTab.SETTINGS -> ProjectSettingsPanel(
                project = uiState.activeProject,
                settings = sceneData.settings,
                onRenameProject = { name, desc ->
                    uiState.activeProject?.let { viewModel.renameProject(it, name, desc) }
                },
                onUpdateSettings = { viewModel.updateSceneSettings(it) },
                onExportProjectFolderSaf = onExportFolderSaf,
                onExportSceneSaf = onExportSceneSaf
            )
        }
    }
}
