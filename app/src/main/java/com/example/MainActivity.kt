package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.axion.engine.ui.screens.EditorScreen
import com.axion.engine.ui.screens.ProjectManagerScreen
import com.axion.engine.ui.theme.AxionColors
import com.axion.engine.ui.theme.AxionTheme
import com.axion.engine.ui.viewmodel.AppScreen
import com.axion.engine.ui.viewmodel.AxionViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            AxionTheme {
                AxionAppRoot()
            }
        }
    }
}

@Composable
fun AxionAppRoot(viewModel: AxionViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Android Storage Access Framework (SAF) Launchers
    val exportSceneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportSceneToSaf(uri)
    }

    val importSceneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importSceneFromSaf(uri)
    }

    val exportFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) viewModel.exportProjectFolderToSaf(treeUri)
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short
        )
        viewModel.clearStatusMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState.screen) {
            AppScreen.PROJECT_MANAGER -> {
                ProjectManagerScreen(
                    projects = uiState.projects,
                    recoverableProject = uiState.recoverableProject,
                    onCreateProject = { name, desc, template ->
                        viewModel.createProject(name, desc, template)
                    },
                    onOpenProject = { id -> viewModel.openProject(id) },
                    onRenameProject = { meta, name, desc -> viewModel.renameProject(meta, name, desc) },
                    onDeleteProject = { meta -> viewModel.deleteProject(meta) },
                    onImportSceneSaf = {
                        importSceneLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                )
            }
            AppScreen.SCENE_EDITOR -> {
                EditorScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onExportSceneSaf = {
                        val slug = uiState.activeProject?.directoryName ?: "axion_scene"
                        exportSceneLauncher.launch("${slug}_scene.json")
                    },
                    onImportSceneSaf = {
                        importSceneLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onExportFolderSaf = {
                        exportFolderLauncher.launch(null)
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 58.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = AxionColors.ControlElevated,
                contentColor = AxionColors.TextPrimary
            )
        }
    }
}
