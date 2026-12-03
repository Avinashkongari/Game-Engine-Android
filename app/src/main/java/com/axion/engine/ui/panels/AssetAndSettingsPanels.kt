package com.axion.engine.ui.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.axion.engine.core.ColorRgb
import com.axion.engine.materials.MaterialLibrary
import com.axion.engine.objects.MaterialProperties
import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.projects.ProjectMetadata
import com.axion.engine.scene.SceneSettings
import com.axion.engine.ui.theme.AxionColors

@Composable
fun AssetPanel(
    selectedObject: SceneObject?,
    onAddObject: (SceneObjectType) -> Unit,
    onApplyMaterialPreset: (MaterialProperties) -> Unit,
    onExportSceneSaf: () -> Unit,
    onImportSceneSaf: () -> Unit,
    onExportFolderSaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "3D PRIMITIVES & SCENE ACTORS",
            style = MaterialTheme.typography.labelSmall,
            color = AxionColors.TextSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssetTile("Cube", "1m Box", Icons.Filled.ViewInAr, AxionColors.AccentCyan, "asset_cube", { onAddObject(SceneObjectType.CUBE) }, Modifier.weight(1f))
                AssetTile("Sphere", "UV Sphere", Icons.Filled.Public, AxionColors.AccentAmber, "asset_sphere", { onAddObject(SceneObjectType.SPHERE) }, Modifier.weight(1f))
                AssetTile("Plane", "5m Floor", Icons.Filled.GridOn, AxionColors.AccentGreen, "asset_plane", { onAddObject(SceneObjectType.PLANE) }, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssetTile("Sun Light", "Directional", Icons.Filled.WbSunny, Color(0xFFFDE047), "asset_light", { onAddObject(SceneObjectType.DIRECTIONAL_LIGHT) }, Modifier.weight(1f))
                AssetTile("Camera", "Play View", Icons.Filled.Videocam, Color(0xFF93C5FD), "asset_camera", { onAddObject(SceneObjectType.CAMERA) }, Modifier.weight(1f))
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        Text(
            text = if (selectedObject?.type?.isRenderableMesh == true) {
                "PBR MATERIAL PRESETS (apply to ${selectedObject.name})"
            } else {
                "PBR MATERIAL PRESETS (select a mesh to apply)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = AxionColors.TextSecondary
        )

        val rows = MaterialLibrary.presets.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { preset ->
                        val rgb = ColorRgb.fromHex(preset.properties.baseColorHex)
                        val enabled = selectedObject?.type?.isRenderableMesh == true
                        Surface(
                            color = AxionColors.CardSurface,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, AxionColors.BorderHairline),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = enabled) { onApplyMaterialPreset(preset.properties) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(rgb.r, rgb.g, rgb.b))
                                )
                                Column {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (enabled) AxionColors.TextPrimary else AxionColors.TextMuted
                                    )
                                    Text(
                                        text = "M:${(preset.properties.metallic * 100).toInt()}% R:${(preset.properties.roughness * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AxionColors.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "STORAGE ACCESS FRAMEWORK (SAF)",
            style = MaterialTheme.typography.labelSmall,
            color = AxionColors.TextSecondary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onExportSceneSaf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline)
            ) {
                Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Export JSON", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onImportSceneSaf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline)
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Import JSON", style = MaterialTheme.typography.labelMedium)
            }
        }
        OutlinedButton(
            onClick = onExportFolderSaf,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, AxionColors.BorderHairline)
        ) {
            Icon(Icons.Filled.FolderCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Export Full Project Folder via SAF", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AssetTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AxionColors.CardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AxionColors.BorderHairline),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = AxionColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = AxionColors.TextMuted)
        }
    }
}

@Composable
fun ProjectSettingsPanel(
    project: ProjectMetadata?,
    settings: SceneSettings,
    onRenameProject: (String, String) -> Unit,
    onUpdateSettings: (SceneSettings) -> Unit,
    onExportProjectFolderSaf: () -> Unit,
    onExportSceneSaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    var projectName by remember(project?.id, project?.name) { mutableStateOf(project?.name ?: "") }
    var projectDesc by remember(project?.id, project?.description) { mutableStateOf(project?.description ?: "") }

    val skySwatches = listOf("#141821", "#0D1117", "#1B263B", "#262322", "#0F292F", "#1E1B2E")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = AxionColors.CardSurface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AxionColors.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PROJECT METADATA", style = MaterialTheme.typography.labelSmall, color = AxionColors.TextSecondary)
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = projectDesc,
                    onValueChange = { projectDesc = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onRenameProject(projectName, projectDesc) },
                    enabled = projectName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AxionColors.AccentCyan,
                        contentColor = Color(0xFF071924)
                    ),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Update Metadata")
                }
            }
        }

        Surface(
            color = AxionColors.CardSurface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AxionColors.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VIEWPORT & PERFORMANCE (6GB RAM OPTIMIZED)", style = MaterialTheme.typography.labelSmall, color = AxionColors.TextSecondary)

                Text("Backdrop Color", style = MaterialTheme.typography.bodySmall, color = AxionColors.TextSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    skySwatches.forEach { hex ->
                        val c = ColorRgb.fromHex(hex)
                        val isSel = hex.equals(settings.skyColorHex, ignoreCase = true)
                        Surface(
                            color = Color(c.r, c.g, c.b),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(
                                if (isSel) 2.dp else 1.dp,
                                if (isSel) AxionColors.AccentCyan else AxionColors.BorderHairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .clickable { onUpdateSettings(settings.copy(skyColorHex = hex)) }
                        ) {}
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Studio Ambient Light", style = MaterialTheme.typography.bodySmall, color = AxionColors.TextSecondary)
                    Text("${(settings.ambientIntensity / 1000f).toInt()}k", style = MaterialTheme.typography.labelSmall, color = AxionColors.TextPrimary)
                }
                Slider(
                    value = settings.ambientIntensity.coerceIn(5_000f, 70_000f),
                    onValueChange = { onUpdateSettings(settings.copy(ambientIntensity = it)) },
                    valueRange = 5_000f..70_000f,
                    colors = SliderDefaults.colors(
                        thumbColor = AxionColors.AccentCyan,
                        activeTrackColor = AxionColors.AccentCyan
                    ),
                    modifier = Modifier.height(28.dp)
                )

                SettingsToggleRow("Show 3D Grid", settings.showGrid) {
                    onUpdateSettings(settings.copy(showGrid = it))
                }
                SettingsToggleRow("Show Coordinate Axes", settings.showAxes) {
                    onUpdateSettings(settings.copy(showAxes = it))
                }
                SettingsToggleRow("Real-Time Shadows (Higher GPU cost)", settings.enableShadows) {
                    onUpdateSettings(settings.copy(enableShadows = it))
                }
                SettingsToggleRow("Autosave Scene (${settings.autosaveIntervalSec}s)", settings.autosaveEnabled) {
                    onUpdateSettings(settings.copy(autosaveEnabled = it))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onExportSceneSaf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline)
            ) {
                Text("Export Scene JSON", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onExportProjectFolderSaf,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline)
            ) {
                Text("Export Folder (SAF)", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AxionColors.TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AxionColors.CanvasDark,
                checkedTrackColor = AxionColors.AccentCyan
            )
        )
    }
}
