package com.axion.engine.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.axion.engine.core.EngineConstants
import com.axion.engine.core.ProjectTemplate
import com.axion.engine.projects.ProjectMetadata
import com.axion.engine.ui.theme.AxionColors
import com.axion.engine.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectManagerScreen(
    projects: List<ProjectMetadata>,
    recoverableProject: ProjectMetadata?,
    onCreateProject: (name: String, description: String, template: ProjectTemplate) -> Unit,
    onOpenProject: (String) -> Unit,
    onRenameProject: (ProjectMetadata, String, String) -> Unit,
    onDeleteProject: (ProjectMetadata) -> Unit,
    onImportSceneSaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var projectToRename by remember { mutableStateOf<ProjectMetadata?>(null) }
    var projectToDelete by remember { mutableStateOf<ProjectMetadata?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AxionColors.CanvasDark)
            .drawBehind {
                // Subtle technical drafting grid background
                val step = 36.dp.toPx()
                val lineColor = Color(0xFF1A1F2B)
                var x = 0f
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                // Soft cyan top-right studio glow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1E38BDF8), Color.Transparent),
                        center = Offset(size.width * 0.85f, 0f),
                        radius = size.width * 0.85f
                    )
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            // Engine Studio Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = AxionColors.AccentCyanDim,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AxionColors.AccentCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ViewInAr,
                                contentDescription = "Axion 3D Logo",
                                tint = AxionColors.AccentCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AXION 3D ENGINE",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AxionColors.TextPrimary
                        )
                        Text(
                            text = "v${EngineConstants.ENGINE_VERSION} · Filament PBR Mobile Editor",
                            style = MaterialTheme.typography.labelSmall,
                            color = AxionColors.AccentCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("create_project_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AxionColors.AccentCyan,
                            contentColor = Color(0xFF071924)
                        )
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Project", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onImportSceneSaf,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("import_scene_saf_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AxionColors.BorderHairline)
                    ) {
                        Icon(
                            Icons.Outlined.FileOpen,
                            contentDescription = "Import Scene JSON via SAF",
                            tint = AxionColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import", color = AxionColors.TextPrimary)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Recovery Banner if a previous session exists
                if (recoverableProject != null) {
                    item(key = "recovery_banner") {
                        Surface(
                            color = AxionColors.AccentAmberDim.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AxionColors.AccentAmber.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenProject(recoverableProject.id) }
                                .testTag("resume_project_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = "Recover last session",
                                    tint = AxionColors.AccentAmber
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "RESUME LAST SESSION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AxionColors.AccentAmber
                                    )
                                    Text(
                                        text = recoverableProject.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AxionColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Open recovered project",
                                    tint = AxionColors.AccentAmber
                                )
                            }
                        }
                    }
                }

                item(key = "recent_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT PROJECTS",
                            style = MaterialTheme.typography.labelMedium,
                            color = AxionColors.TextSecondary
                        )
                        Text(
                            text = "${projects.size} total",
                            style = MaterialTheme.typography.labelSmall,
                            color = AxionColors.TextMuted
                        )
                    }
                }

                if (projects.isEmpty()) {
                    item(key = "empty_projects") {
                        Surface(
                            color = AxionColors.PanelSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AxionColors.BorderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = null,
                                    tint = AxionColors.TextMuted,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No 3D Projects Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AxionColors.TextPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap New Project to initialize a dedicated project folder with JSON scene persistence and live Filament 3D rendering.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AxionColors.TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(projects, key = { it.id }) { project ->
                        ProjectCard(
                            project = project,
                            onOpen = { onOpenProject(project.id) },
                            onRenameClick = { projectToRename = project },
                            onDeleteClick = { projectToDelete = project }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, template ->
                showCreateDialog = false
                onCreateProject(name, desc, template)
            }
        )
    }

    projectToRename?.let { target ->
        RenameProjectDialog(
            project = target,
            onDismiss = { projectToRename = null },
            onConfirm = { newName, newDesc ->
                projectToRename = null
                onRenameProject(target, newName, newDesc)
            }
        )
    }

    projectToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            containerColor = AxionColors.PanelSurface,
            title = { Text("Delete Project?", color = AxionColors.TextPrimary) },
            text = {
                Text(
                    "Permanently delete \"${target.name}\" and its scene files from storage? This cannot be undone.",
                    color = AxionColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        projectToDelete = null
                        onDeleteProject(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AxionColors.AccentRed),
                    modifier = Modifier.testTag("confirm_delete_project_button")
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) {
                    Text("Cancel", color = AxionColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectMetadata,
    onOpen: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateLabel = remember(project.updatedAtMs) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(project.updatedAtMs))
    }

    Surface(
        color = AxionColors.PanelSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AxionColors.BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = AxionColors.CardSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AxionColors.BorderHairline),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.ViewInAr,
                        contentDescription = null,
                        tint = AxionColors.AccentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = AxionColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (project.description.isNotBlank()) {
                    Text(
                        text = project.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = AxionColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = null,
                            tint = AxionColors.TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${project.objectCount} objects",
                            style = MaterialTheme.typography.labelSmall,
                            color = AxionColors.TextMuted
                        )
                    }
                    Text(
                        text = "· $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = AxionColors.TextMuted,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("project_menu_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Project options",
                        tint = AxionColors.TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = AxionColors.CardSurface
                ) {
                    DropdownMenuItem(
                        text = { Text("Open Editor", color = AxionColors.TextPrimary) },
                        leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = AxionColors.AccentCyan) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename", color = AxionColors.TextPrimary) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = AxionColors.TextSecondary) },
                        onClick = { menuExpanded = false; onRenameClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = AxionColors.AccentRed) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = AxionColors.AccentRed) },
                        onClick = { menuExpanded = false; onDeleteClick() }
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, template: ProjectTemplate) -> Unit
) {
    var name by remember { mutableStateOf("My 3D World") }
    var description by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.STARTER_SCENE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AxionColors.PanelSurface,
        title = {
            Text(
                "Create New Project",
                style = MaterialTheme.typography.titleMedium,
                color = AxionColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "SCENE TEMPLATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = AxionColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                ProjectTemplate.entries.forEach { tpl ->
                    val isSelected = tpl == selectedTemplate
                    Surface(
                        color = if (isSelected) AxionColors.AccentCyanDim.copy(alpha = 0.6f) else AxionColors.CardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) AxionColors.AccentCyan else AxionColors.BorderHairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedTemplate = tpl }
                            .testTag("template_${tpl.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) AxionColors.AccentCyan else AxionColors.TextPrimary
                            )
                            Text(
                                text = tpl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = AxionColors.TextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, description, selectedTemplate) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AxionColors.AccentCyan,
                    contentColor = Color(0xFF071924)
                ),
                modifier = Modifier.testTag("confirm_create_project_button")
            ) {
                Text("Create", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AxionColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun RenameProjectDialog(
    project: ProjectMetadata,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember(project.id) { mutableStateOf(project.name) }
    var desc by remember(project.id) { mutableStateOf(project.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AxionColors.PanelSurface,
        title = { Text("Rename Project", color = AxionColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, desc) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AxionColors.AccentCyan,
                    contentColor = Color(0xFF071924)
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AxionColors.TextSecondary)
            }
        }
    )
}
