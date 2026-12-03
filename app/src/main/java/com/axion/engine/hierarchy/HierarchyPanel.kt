package com.axion.engine.hierarchy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.axion.engine.core.ColorRgb
import com.axion.engine.objects.SceneObject
import com.axion.engine.objects.SceneObjectType
import com.axion.engine.ui.theme.AxionColors

@Composable
fun HierarchyPanel(
    objects: List<SceneObject>,
    selectedObjectId: String?,
    onSelectObject: (String) -> Unit,
    onAddObject: (SceneObjectType) -> Unit,
    onRenameObject: (String, String) -> Unit,
    onDuplicateObject: (String) -> Unit,
    onDeleteObject: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var renamingObject by remember { mutableStateOf<SceneObject?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Quick Spawn Primitive Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickSpawnChip("Cube", SceneObjectType.CUBE, Icons.Filled.ViewInAr, onAddObject)
            QuickSpawnChip("Sphere", SceneObjectType.SPHERE, Icons.Filled.Public, onAddObject)
            QuickSpawnChip("Plane", SceneObjectType.PLANE, Icons.Filled.GridOn, onAddObject)
            QuickSpawnChip("Light", SceneObjectType.DIRECTIONAL_LIGHT, Icons.Filled.WbSunny, onAddObject)
            QuickSpawnChip("Camera", SceneObjectType.CAMERA, Icons.Filled.Videocam, onAddObject)
        }

        if (objects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Scene is empty. Tap + Cube or + Sphere above to spawn 3D objects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AxionColors.TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(objects, key = { it.id }) { obj ->
                    val isSelected = obj.id == selectedObjectId
                    HierarchyRow(
                        sceneObject = obj,
                        isSelected = isSelected,
                        onSelect = { onSelectObject(obj.id) },
                        onToggleVisibility = { onToggleVisibility(obj.id) },
                        onRename = { renamingObject = obj },
                        onDuplicate = { onDuplicateObject(obj.id) },
                        onDelete = { onDeleteObject(obj.id) }
                    )
                }
            }
        }
    }

    renamingObject?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingObject = null },
            containerColor = AxionColors.PanelSurface,
            title = { Text("Rename Object", color = AxionColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Object Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_object_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameObject(target.id, text)
                        renamingObject = null
                    },
                    enabled = text.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AxionColors.AccentCyan,
                        contentColor = Color(0xFF071924)
                    )
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingObject = null }) {
                    Text("Cancel", color = AxionColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun QuickSpawnChip(
    label: String,
    type: SceneObjectType,
    icon: ImageVector,
    onAddObject: (SceneObjectType) -> Unit
) {
    Surface(
        color = AxionColors.ControlElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, AxionColors.BorderHairline),
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onAddObject(type) }
            .testTag("quick_add_${type.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = AxionColors.AccentCyan,
                modifier = Modifier.size(14.dp)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AxionColors.TextPrimary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = AxionColors.TextPrimary
            )
        }
    }
}

@Composable
private fun HierarchyRow(
    sceneObject: SceneObject,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = sceneObjectTypeIcon(sceneObject.type)
    val swatch = remember(sceneObject.material.baseColorHex) {
        val rgb = ColorRgb.fromHex(sceneObject.material.baseColorHex)
        Color(rgb.r, rgb.g, rgb.b)
    }

    Surface(
        color = if (isSelected) AxionColors.AccentCyanDim.copy(alpha = 0.55f) else AxionColors.CardSurface,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) AxionColors.AccentCyan else AxionColors.BorderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onSelect)
            .testTag("hierarchy_item_${sceneObject.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = sceneObject.type.displayName,
                tint = if (isSelected) AxionColors.AccentCyan else AxionColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            if (sceneObject.type.isRenderableMesh) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(swatch)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sceneObject.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (sceneObject.visible) AxionColors.TextPrimary else AxionColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(sceneObject.type.displayName)
                        if (sceneObject.camera?.isMainCamera == true) append(" · Main")
                        if (!sceneObject.visible) append(" · Hidden")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = AxionColors.TextMuted
                )
            }

            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (sceneObject.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = "Toggle visibility",
                    tint = if (sceneObject.visible) AxionColors.TextSecondary else AxionColors.TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(
                onClick = onRename,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Rename ${sceneObject.name}",
                    tint = AxionColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onDuplicate,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Duplicate ${sceneObject.name}",
                    tint = AxionColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete ${sceneObject.name}",
                    tint = AxionColors.AccentRed.copy(alpha = 0.9f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

fun sceneObjectTypeIcon(type: SceneObjectType): ImageVector = when (type) {
    SceneObjectType.CUBE -> Icons.Filled.ViewInAr
    SceneObjectType.SPHERE -> Icons.Filled.Public
    SceneObjectType.PLANE -> Icons.Filled.GridOn
    SceneObjectType.DIRECTIONAL_LIGHT -> Icons.Filled.WbSunny
    SceneObjectType.CAMERA -> Icons.Filled.Videocam
}
