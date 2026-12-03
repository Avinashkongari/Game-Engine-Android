package com.axion.engine.inspector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axion.engine.core.ColorRgb
import com.axion.engine.core.TransformData
import com.axion.engine.core.Vec3
import com.axion.engine.hierarchy.sceneObjectTypeIcon
import com.axion.engine.materials.MaterialLibrary
import com.axion.engine.objects.CameraProperties
import com.axion.engine.objects.LightProperties
import com.axion.engine.objects.MaterialProperties
import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.ui.theme.AxionColors
import com.axion.engine.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun InspectorPanel(
    selectedObject: SceneObject?,
    onUpdateTransform: (String, TransformData) -> Unit,
    onUpdateMaterial: (String, MaterialProperties) -> Unit,
    onUpdateLight: (String, LightProperties) -> Unit,
    onUpdateCamera: (String, CameraProperties) -> Unit,
    onResetTransform: (String) -> Unit,
    onDuplicateObject: (String) -> Unit,
    onDeleteObject: (String) -> Unit,
    onFocusObject: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedObject == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = null,
                    tint = AxionColors.TextMuted,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No Object Selected",
                    style = MaterialTheme.typography.titleSmall,
                    color = AxionColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap any 3D object in the viewport or select one in the Hierarchy panel to edit its transform and material.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AxionColors.TextSecondary
                )
            }
        }
        return
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Object Header + Quick Actions
        Surface(
            color = AxionColors.CardSurface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AxionColors.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = sceneObjectTypeIcon(selectedObject.type),
                        contentDescription = null,
                        tint = AxionColors.AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedObject.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = AxionColors.TextPrimary
                        )
                        Text(
                            text = selectedObject.type.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = AxionColors.TextMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InspectorActionChip(
                        label = "Focus",
                        icon = Icons.Filled.CenterFocusStrong,
                        tint = AxionColors.AccentCyan,
                        onClick = onFocusObject,
                        modifier = Modifier.weight(1f)
                    )
                    InspectorActionChip(
                        label = "Reset",
                        icon = Icons.Filled.Refresh,
                        tint = AxionColors.TextPrimary,
                        onClick = { onResetTransform(selectedObject.id) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_reset_transform")
                    )
                    InspectorActionChip(
                        label = "Clone",
                        icon = Icons.Filled.ContentCopy,
                        tint = AxionColors.TextPrimary,
                        onClick = { onDuplicateObject(selectedObject.id) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_duplicate")
                    )
                    InspectorActionChip(
                        label = "Delete",
                        icon = Icons.Filled.Delete,
                        tint = AxionColors.AccentRed,
                        onClick = { onDeleteObject(selectedObject.id) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_delete")
                    )
                }
            }
        }

        // Transform Card
        InspectorSectionCard(title = "TRANSFORM (drag X/Y/Z or type)") {
            Vec3EditorRow(
                label = "Position",
                value = selectedObject.transform.position,
                step = 0.25f,
                scrubScale = 0.02f,
                tagPrefix = "pos",
                onValueChange = { nextPos ->
                    onUpdateTransform(selectedObject.id, selectedObject.transform.copy(position = nextPos))
                }
            )
            HorizontalDivider(color = AxionColors.BorderHairline, modifier = Modifier.padding(vertical = 6.dp))
            Vec3EditorRow(
                label = "Rotation (°)",
                value = selectedObject.transform.rotation,
                step = 15f,
                scrubScale = 0.5f,
                tagPrefix = "rot",
                onValueChange = { nextRot ->
                    onUpdateTransform(selectedObject.id, selectedObject.transform.copy(rotation = nextRot))
                }
            )
            HorizontalDivider(color = AxionColors.BorderHairline, modifier = Modifier.padding(vertical = 6.dp))
            Vec3EditorRow(
                label = "Scale",
                value = selectedObject.transform.scale,
                step = 0.1f,
                scrubScale = 0.01f,
                tagPrefix = "scale",
                onValueChange = { nextScale ->
                    onUpdateTransform(selectedObject.id, selectedObject.transform.copy(scale = nextScale))
                }
            )
        }

        // Material Editor for 3D Meshes
        if (selectedObject.type.isRenderableMesh) {
            MaterialEditorCard(
                material = selectedObject.material,
                onMaterialChange = { updated -> onUpdateMaterial(selectedObject.id, updated) }
            )
        }

        // Light Inspector for Directional Light
        if (selectedObject.type == SceneObjectType.DIRECTIONAL_LIGHT && selectedObject.light != null) {
            LightEditorCard(
                light = selectedObject.light,
                onLightChange = { updated -> onUpdateLight(selectedObject.id, updated) }
            )
        }

        // Camera Inspector for Camera
        if (selectedObject.type == SceneObjectType.CAMERA && selectedObject.camera != null) {
            CameraEditorCard(
                camera = selectedObject.camera,
                onCameraChange = { updated -> onUpdateCamera(selectedObject.id, updated) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun InspectorActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AxionColors.ControlElevated,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, AxionColors.BorderHairline),
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun InspectorSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = AxionColors.CardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AxionColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = AxionColors.TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            content()
        }
    }
}

@Composable
private fun Vec3EditorRow(
    label: String,
    value: Vec3,
    step: Float,
    scrubScale: Float,
    tagPrefix: String,
    onValueChange: (Vec3) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = AxionColors.TextPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AxisFloatField(
                axisLabel = "X",
                axisColor = AxionColors.AxisX,
                value = value.x,
                step = step,
                scrubScale = scrubScale,
                testTag = "${tagPrefix}_x",
                onValueChange = { onValueChange(value.copy(x = it)) },
                modifier = Modifier.weight(1f)
            )
            AxisFloatField(
                axisLabel = "Y",
                axisColor = AxionColors.AxisY,
                value = value.y,
                step = step,
                scrubScale = scrubScale,
                testTag = "${tagPrefix}_y",
                onValueChange = { onValueChange(value.copy(y = it)) },
                modifier = Modifier.weight(1f)
            )
            AxisFloatField(
                axisLabel = "Z",
                axisColor = AxionColors.AxisZ,
                value = value.z,
                step = step,
                scrubScale = scrubScale,
                testTag = "${tagPrefix}_z",
                onValueChange = { onValueChange(value.copy(z = it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AxisFloatField(
    axisLabel: String,
    axisColor: Color,
    value: Float,
    step: Float,
    scrubScale: Float,
    testTag: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf(formatFloat(value)) }
    LaunchedEffect(value) {
        val parsed = text.toFloatOrNull()
        if (parsed == null || kotlin.math.abs(parsed - value) > 0.005f) {
            text = formatFloat(value)
        }
    }

    Column(modifier = modifier) {
        Surface(
            color = AxionColors.CanvasDark,
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, AxionColors.BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Scrubbable color-coded axis tag
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(24.dp)
                        .height(34.dp)
                        .background(axisColor.copy(alpha = 0.2f))
                        .pointerInput(value) {
                            var runningVal = value
                            detectHorizontalDragGestures { _, dragAmount ->
                                runningVal += dragAmount * scrubScale
                                onValueChange(runningVal)
                            }
                        }
                ) {
                    Text(
                        text = axisLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = axisColor,
                        fontWeight = FontWeight.Bold
                    )
                }

                BasicTextField(
                    value = text,
                    onValueChange = { raw ->
                        text = raw
                        raw.toFloatOrNull()?.let { parsed ->
                            if (parsed.isFinite()) onValueChange(parsed)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = AxionColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(AxionColors.AccentCyan),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .testTag("input_$testTag")
                )
            }
        }

        // Compact touch nudge steppers (- / +)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NudgeMiniButton(
                label = "−",
                onClick = { onValueChange(value - step) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dec_$testTag")
            )
            NudgeMiniButton(
                label = "+",
                onClick = { onValueChange(value + step) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("inc_$testTag")
            )
        }
    }
}

@Composable
private fun NudgeMiniButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AxionColors.ControlElevated,
        shape = RoundedCornerShape(5.dp),
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AxionColors.TextSecondary
            )
        }
    }
}

@Composable
private fun MaterialEditorCard(
    material: MaterialProperties,
    onMaterialChange: (MaterialProperties) -> Unit
) {
    val rgb = remember(material.baseColorHex) { ColorRgb.fromHex(material.baseColorHex) }

    InspectorSectionCard(title = "PBR MATERIAL") {
        // Visibility switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Material Visible", style = MaterialTheme.typography.bodyMedium, color = AxionColors.TextPrimary)
            Switch(
                checked = material.visible,
                onCheckedChange = { onMaterialChange(material.copy(visible = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AxionColors.CanvasDark,
                    checkedTrackColor = AxionColors.AccentCyan
                ),
                modifier = Modifier.testTag("material_visibility_switch")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Color header + hex pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Base Color", style = MaterialTheme.typography.bodyMedium, color = AxionColors.TextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(rgb.r, rgb.g, rgb.b))
                )
                Text(
                    text = material.baseColorHex.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = AxionColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick Color Swatches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MaterialLibrary.quickColorSwatches.forEach { hex ->
                val c = ColorRgb.fromHex(hex)
                val selected = hex.equals(material.baseColorHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(c.r, c.g, c.b))
                        .clickable { onMaterialChange(material.copy(baseColorHex = hex)) }
                        .then(
                            if (selected) Modifier.padding(2.dp) else Modifier
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // RGB Fine-Tuning Sliders
        CompactSliderRow(
            label = "R",
            value = rgb.r,
            valueLabel = "${(rgb.r * 255).toInt()}",
            accentColor = AxionColors.AxisX,
            onValueChange = { onMaterialChange(material.copy(baseColorHex = rgb.copy(r = it).toHex())) }
        )
        CompactSliderRow(
            label = "G",
            value = rgb.g,
            valueLabel = "${(rgb.g * 255).toInt()}",
            accentColor = AxionColors.AxisY,
            onValueChange = { onMaterialChange(material.copy(baseColorHex = rgb.copy(g = it).toHex())) }
        )
        CompactSliderRow(
            label = "B",
            value = rgb.b,
            valueLabel = "${(rgb.b * 255).toInt()}",
            accentColor = AxionColors.AxisZ,
            onValueChange = { onMaterialChange(material.copy(baseColorHex = rgb.copy(b = it).toHex())) }
        )

        HorizontalDivider(color = AxionColors.BorderHairline, modifier = Modifier.padding(vertical = 6.dp))

        CompactSliderRow(
            label = "Metallic",
            value = material.metallic,
            valueLabel = String.format(Locale.US, "%.2f", material.metallic),
            accentColor = AxionColors.AccentCyan,
            onValueChange = { onMaterialChange(material.copy(metallic = it)) }
        )
        CompactSliderRow(
            label = "Roughness",
            value = material.roughness,
            valueLabel = String.format(Locale.US, "%.2f", material.roughness),
            accentColor = AxionColors.AccentAmber,
            range = 0.04f..1f,
            onValueChange = { onMaterialChange(material.copy(roughness = it)) }
        )
    }
}

@Composable
private fun LightEditorCard(
    light: LightProperties,
    onLightChange: (LightProperties) -> Unit
) {
    InspectorSectionCard(title = "DIRECTIONAL LIGHT") {
        CompactSliderRow(
            label = "Intensity",
            value = light.intensityLux,
            valueLabel = "${(light.intensityLux / 1000f).toInt()}k lux",
            accentColor = AxionColors.AccentAmber,
            range = 10_000f..200_000f,
            onValueChange = { onLightChange(light.copy(intensityLux = it)) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Cast Shadows", style = MaterialTheme.typography.bodyMedium, color = AxionColors.TextPrimary)
            Switch(
                checked = light.castShadows,
                onCheckedChange = { onLightChange(light.copy(castShadows = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AxionColors.CanvasDark,
                    checkedTrackColor = AxionColors.AccentAmber
                )
            )
        }
    }
}

@Composable
private fun CameraEditorCard(
    camera: CameraProperties,
    onCameraChange: (CameraProperties) -> Unit
) {
    InspectorSectionCard(title = "GAME CAMERA") {
        CompactSliderRow(
            label = "Field of View",
            value = camera.fovDegrees,
            valueLabel = "${camera.fovDegrees.toInt()}°",
            accentColor = AxionColors.AccentCyan,
            range = 30f..100f,
            onValueChange = { onCameraChange(camera.copy(fovDegrees = it)) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Primary Play Camera", style = MaterialTheme.typography.bodyMedium, color = AxionColors.TextPrimary)
            Switch(
                checked = camera.isMainCamera,
                onCheckedChange = { onCameraChange(camera.copy(isMainCamera = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AxionColors.CanvasDark,
                    checkedTrackColor = AxionColors.AccentCyan
                )
            )
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    value: Float,
    valueLabel: String,
    accentColor: Color,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = AxionColors.TextSecondary)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = AxionColors.TextPrimary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = AxionColors.ControlElevated
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

private fun formatFloat(v: Float): String {
    val clean = if (kotlin.math.abs(v) < 0.0005f) 0f else v
    return String.format(Locale.US, "%.2f", clean)
}
