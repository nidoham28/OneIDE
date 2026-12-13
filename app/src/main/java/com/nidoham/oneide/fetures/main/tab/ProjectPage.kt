package com.nidoham.oneide.fetures.main.tab

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nidoham.oneide.R
import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ProjectLanguage(
    val name: Int,
    val description: Int,
    val category: Int,
    val logo: Int,
)

private val pythonLanguage = ProjectLanguage(
    name = R.string.project_language_python,
    description = R.string.project_language_python_description,
    category = R.string.project_language_category,
    logo = R.drawable.lang_python,
)

private val javaLanguage = ProjectLanguage(
    name = R.string.project_language_java,
    description = R.string.project_language_java_description,
    category = R.string.project_language_category,
    logo = R.drawable.lang_java,
)

private data class RecentProject(
    val name: String,
    val path: String,
    val language: String,
)

private const val RECENT_PROJECTS_PREFERENCES = "recent_projects"
private const val RECENT_PROJECTS_KEY = "projects"
private const val MAX_RECENT_PROJECTS = 10


@Composable
fun ProjectPage(onOpenEditor: (String, String, String) -> Unit) {
    var actionsExpanded by rememberSaveable { mutableStateOf(false) }
    var languageDialogVisible by rememberSaveable { mutableStateOf(false) }
    var projectDetailsDialogVisible by rememberSaveable { mutableStateOf(false) }
    var projectToRename by remember { mutableStateOf<RecentProject?>(null) }
    var projectToDelete by remember { mutableStateOf<RecentProject?>(null) }
    var projectToImport by remember { mutableStateOf<Uri?>(null) }
    var projectImportError by remember { mutableStateOf<String?>(null) }
    var importingProject by remember { mutableStateOf(false) }
    var renameProjectName by rememberSaveable { mutableStateOf("") }
    var projectOperationError by remember { mutableStateOf<String?>(null) }
    var projectOperationInProgress by remember { mutableStateOf(false) }
    var recentProjects by remember { mutableStateOf(emptyList<RecentProject>()) }
    var existingProjects by remember { mutableStateOf(emptyList<RecentProject>()) }
    var loadingRecentProjects by remember { mutableStateOf(true) }
    var recentProjectsError by remember { mutableStateOf(false) }
    var installedLanguages by remember { mutableStateOf(emptyList<ProjectLanguage>()) }
    var selectedLanguage by rememberSaveable { mutableStateOf<Int?>(null) }
    var projectName by rememberSaveable { mutableStateOf("") }
    var projectCreationError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current.applicationContext
    val projectsDirectory = remember(context) { File(context.filesDir, "projects") }
    val selectedLanguageName = selectedLanguage?.let { stringResource(it) }
    val normalizedProjectName = projectName.trim()
    val normalizedRenameName = renameProjectName.trim()
    val scope = rememberCoroutineScope()
    val renameNameIsValid = normalizedRenameName.isNotEmpty() &&
        normalizedRenameName != "." &&
        normalizedRenameName != ".." &&
        '/' !in normalizedRenameName &&
        '\\' !in normalizedRenameName
    val otherProjects = remember(recentProjects, existingProjects) {
        existingProjects.filterNot { file ->
            recentProjects.any { recent -> recent.path == file.path }
        }
    }

    fun openProject(project: RecentProject) {
        try {
            recentProjects = recordRecentProject(context, project)
            recentProjectsError = false
        } catch (_: JSONException) {
            recentProjectsError = true
        } catch (_: SecurityException) {
            recentProjectsError = true
        }
        onOpenEditor(project.name, project.path, project.language)
    }

    val projectFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri -> projectToImport = uri },
    )

    val projectNameIsValid = normalizedProjectName.isNotEmpty() &&
        normalizedProjectName != "." &&
        normalizedProjectName != ".." &&
        '/' !in normalizedProjectName &&
        '\\' !in normalizedProjectName

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = 24.dp,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.project_recent_title),
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            when {
                loadingRecentProjects -> item {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                recentProjectsError -> item {
                    Text(
                        text = stringResource(R.string.project_recent_error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                recentProjects.isEmpty() -> item {
                    Text(
                        text = stringResource(R.string.project_recent_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                else -> items(recentProjects, key = { it.path }) { project ->
                    ProjectListItem(
                        project = project,
                        onClick = { openProject(project) },
                        onRename = {
                            projectToRename = project
                            renameProjectName = project.name
                            projectOperationError = null
                        },
                        onDelete = {
                            projectToDelete = project
                            projectOperationError = null
                        },
                    )
                }
            }
            if (otherProjects.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.project_all_title),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                    )
                }
                items(otherProjects, key = { it.path }) { project ->
                    ProjectListItem(
                        project = project,
                        onClick = { openProject(project) },
                        onRename = {
                            projectToRename = project
                            renameProjectName = project.name
                            projectOperationError = null
                        },
                        onDelete = {
                            projectToDelete = project
                            projectOperationError = null
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (actionsExpanded) {
                ProjectAction(
                    label = stringResource(R.string.project_action_new),
                    icon = Icons.Filled.CreateNewFolder,
                    onClick = {
                        val pluginPreferences = context.getSharedPreferences(
                            PLUGIN_PREFERENCES,
                            Context.MODE_PRIVATE,
                        )
                        installedLanguages = buildList {
                            if (pluginPreferences.getBoolean(PYTHON_INSTALLED_KEY, false)) {
                                add(pythonLanguage)
                            }
                            if (pluginPreferences.getBoolean(JAVA_INSTALLED_KEY, false)) {
                                add(javaLanguage)
                            }
                        }
                        selectedLanguage = null
                        languageDialogVisible = true
                        actionsExpanded = false
                    },
                )
                ProjectAction(
                    label = stringResource(R.string.project_action_open),
                    icon = Icons.Filled.FolderOpen,
                    onClick = {
                        actionsExpanded = false
                        projectImportError = null
                        projectFolderPicker.launch(null)
                    },
                )
            }

            FloatingActionButton(
                onClick = { actionsExpanded = !actionsExpanded },
                shape = RoundedCornerShape(percent = 30),
            ) {
                Icon(
                    imageVector = if (actionsExpanded) Icons.Filled.Close else Icons.Filled.Add,
                    contentDescription = stringResource(
                        if (actionsExpanded) {
                            R.string.project_actions_close
                        } else {
                            R.string.project_actions_open
                        },
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    LaunchedEffect(projectsDirectory) {
        try {
            val projects = withContext(Dispatchers.IO) {
                val recent = readRecentProjects(context).filter { File(it.path).isDirectory }
                val existing = if (!projectsDirectory.exists()) {
                    emptyList()
                } else {
                    projectsDirectory.listFiles()
                        ?.filter { it.isDirectory && !it.name.startsWith(".import-") }
                        ?.sortedBy { it.name.lowercase() }
                        ?.map { project ->
                            RecentProject(
                                project.name,
                                project.absolutePath,
                                inferProjectLanguage(project),
                            )
                        }
                        ?: throw IOException("Could not list project folders.")
                }
                recent to existing
            }
            recentProjects = projects.first
            existingProjects = projects.second
            recentProjectsError = false
        } catch (_: IOException) {
            recentProjectsError = true
        } catch (_: JSONException) {
            recentProjectsError = true
        } catch (_: SecurityException) {
            recentProjectsError = true
        }
        loadingRecentProjects = false
    }

    if (importingProject) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.project_import_title)) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(stringResource(R.string.project_import_progress))
                }
            },
            confirmButton = {},
        )
    }

    projectToImport?.let { selectedUri ->
        AlertDialog(
            onDismissRequest = { projectToImport = null },
            title = { Text(stringResource(R.string.project_import_confirm_title)) },
            text = { Text(stringResource(R.string.project_import_copy_note)) },
            confirmButton = {
                TextButton(
                    enabled = !importingProject,
                    onClick = {
                        projectToImport = null
                        projectImportError = null
                        scope.launch {
                            importingProject = true
                            try {
                                val importedProject = withContext(Dispatchers.IO) {
                                    importProjectFromStorage(
                                        context,
                                        selectedUri,
                                        projectsDirectory,
                                    )
                                }
                                existingProjects = (existingProjects.filterNot {
                                    it.path == importedProject.path
                                } + importedProject).sortedBy { it.name.lowercase() }
                                openProject(importedProject)
                            } catch (_: ProjectAlreadyExistsException) {
                                projectImportError =
                                    context.getString(R.string.project_import_exists_error)
                            } catch (_: IOException) {
                                projectImportError =
                                    context.getString(R.string.project_import_error)
                            } catch (_: SecurityException) {
                                projectImportError =
                                    context.getString(R.string.project_import_error)
                            } catch (_: IllegalArgumentException) {
                                projectImportError =
                                    context.getString(R.string.project_import_error)
                            } finally {
                                importingProject = false
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.project_action_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToImport = null }) {
                    Text(stringResource(R.string.project_dialog_cancel))
                }
            },
        )
    }

    projectImportError?.let { error ->
        AlertDialog(
            onDismissRequest = { projectImportError = null },
            title = { Text(stringResource(R.string.project_import_title)) },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { projectImportError = null }) {
                    Text(stringResource(R.string.project_dialog_cancel))
                }
            },
        )
    }

    projectToRename?.let { project ->
        AlertDialog(
            onDismissRequest = {
                if (!projectOperationInProgress) projectToRename = null
            },
            title = { Text(stringResource(R.string.project_rename_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = renameProjectName,
                        onValueChange = {
                            renameProjectName = it
                            projectOperationError = null
                        },
                        label = { Text(stringResource(R.string.project_name_label)) },
                        singleLine = true,
                        enabled = !projectOperationInProgress,
                    )
                    projectOperationError?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = renameNameIsValid && !projectOperationInProgress,
                    onClick = {
                        if (!renameNameIsValid) return@TextButton
                        if (normalizedRenameName == project.name) {
                            projectToRename = null
                            return@TextButton
                        }
                        scope.launch {
                            projectOperationInProgress = true
                            try {
                                val renamedProject = withContext(Dispatchers.IO) {
                                    renameProjectDirectory(project, normalizedRenameName)
                                }
                                recentProjects = recentProjects.map {
                                    if (it.path == project.path) renamedProject else it
                                }
                                existingProjects = existingProjects
                                    .map { if (it.path == project.path) renamedProject else it }
                                    .sortedBy { it.name.lowercase() }
                                projectToRename = null
                                try {
                                    withContext(Dispatchers.IO) {
                                        replaceRecentProject(context, project.path, renamedProject)
                                    }
                                } catch (_: JSONException) {
                                    recentProjectsError = true
                                } catch (_: SecurityException) {
                                    recentProjectsError = true
                                }
                            } catch (_: ProjectAlreadyExistsException) {
                                projectOperationError =
                                    context.getString(R.string.project_exists_error)
                            } catch (_: IOException) {
                                projectOperationError =
                                    context.getString(R.string.project_rename_error)
                            } catch (_: SecurityException) {
                                projectOperationError =
                                    context.getString(R.string.project_rename_error)
                            } finally {
                                projectOperationInProgress = false
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.project_rename_action))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !projectOperationInProgress,
                    onClick = { projectToRename = null },
                ) {
                    Text(stringResource(R.string.project_dialog_cancel))
                }
            },
        )
    }

    projectToDelete?.let { project ->
        AlertDialog(
            onDismissRequest = {
                if (!projectOperationInProgress) projectToDelete = null
            },
            title = { Text(stringResource(R.string.project_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.project_delete_message, project.name))
                    projectOperationError?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !projectOperationInProgress,
                    onClick = {
                        scope.launch {
                            projectOperationInProgress = true
                            try {
                                val deleted = withContext(Dispatchers.IO) {
                                    deleteProjectDirectory(project)
                                }
                                if (!deleted) {
                                    projectOperationError =
                                        context.getString(R.string.project_delete_error)
                                    return@launch
                                }
                                recentProjects = recentProjects.filterNot {
                                    it.path == project.path
                                }
                                existingProjects = existingProjects.filterNot {
                                    it.path == project.path
                                }
                                projectToDelete = null
                                try {
                                    withContext(Dispatchers.IO) {
                                        removeRecentProject(context, project.path)
                                    }
                                } catch (_: JSONException) {
                                    recentProjectsError = true
                                } catch (_: SecurityException) {
                                    recentProjectsError = true
                                }
                            } catch (_: SecurityException) {
                                projectOperationError =
                                    context.getString(R.string.project_delete_error)
                            } finally {
                                projectOperationInProgress = false
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.project_delete_action))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !projectOperationInProgress,
                    onClick = { projectToDelete = null },
                ) {
                    Text(stringResource(R.string.project_dialog_cancel))
                }
            },
        )
    }

    if (languageDialogVisible) {
        AlertDialog(
            onDismissRequest = { languageDialogVisible = false },
            title = { Text(stringResource(R.string.project_select_language)) },
            text = {
                if (installedLanguages.isEmpty()) {
                    Text(stringResource(R.string.project_no_installed_languages))
                } else {
                    Column {
                        installedLanguages.forEach { language ->
                            ProjectLanguageItem(
                                language = language,
                                selected = selectedLanguage == language.name,
                                onClick = { selectedLanguage = language.name },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedLanguage != null) {
                            projectName = ""
                            projectCreationError = null
                            languageDialogVisible = false
                            projectDetailsDialogVisible = true
                        }
                    },
                    enabled = selectedLanguage != null,
                ) {
                    Text(stringResource(R.string.project_dialog_select))
                }
            },
            dismissButton = {
                TextButton(onClick = { languageDialogVisible = false }) {
                    Text(stringResource(R.string.project_dialog_cancel))
                }
            },
        )
    }

    if (projectDetailsDialogVisible) {
        AlertDialog(
            onDismissRequest = { projectDetailsDialogVisible = false },
            title = { Text(stringResource(R.string.project_details_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = projectName,
                        onValueChange = {
                            projectName = it
                            projectCreationError = null
                        },
                        label = { Text(stringResource(R.string.project_name_label)) },
                        singleLine = true,
                    )
                    Text(
                        text = stringResource(
                            R.string.project_default_location,
                            projectsDirectory.absolutePath,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    projectCreationError?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                }
            },
            confirmButton = {
                TextButton(
                    enabled = projectNameIsValid && selectedLanguageName != null,
                    onClick = {
                        val languageName = selectedLanguageName
                        if (projectNameIsValid && languageName != null) {
                            try {
                                if (!projectsDirectory.exists() && !projectsDirectory.mkdirs()) {
                                    projectCreationError =
                                        context.getString(R.string.project_create_error)
                                } else {
                                    val projectDirectory =
                                        File(projectsDirectory, normalizedProjectName)
                                    if (projectDirectory.exists()) {
                                        projectCreationError =
                                            context.getString(R.string.project_exists_error)
                                    } else if (!projectDirectory.mkdir()) {
                                        projectCreationError =
                                            context.getString(R.string.project_create_error)
                                    } else {
                                        projectDetailsDialogVisible = false
                                        openProject(
                                            RecentProject(
                                                normalizedProjectName,
                                                projectDirectory.absolutePath,
                                                languageName,
                                            ),
                                        )
                                    }

                                }
                            } catch (_: SecurityException) {
                                projectCreationError =
                                    context.getString(R.string.project_create_error)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.project_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { projectDetailsDialogVisible = false }) {
                    Text(stringResource(R.string.project_dialog_cancel))
                }
            },
        )
    }
}

private fun readRecentProjects(context: Context): List<RecentProject> {
    val serializedProjects = context.getSharedPreferences(
        RECENT_PROJECTS_PREFERENCES,
        Context.MODE_PRIVATE,
    ).getString(RECENT_PROJECTS_KEY, null) ?: return emptyList()
    val projects = JSONArray(serializedProjects)
    return buildList(projects.length()) {
        for (index in 0 until projects.length()) {
            val project = projects.getJSONObject(index)
            add(
                RecentProject(
                    name = project.getString("name"),
                    path = project.getString("path"),
                    language = project.getString("language"),
                ),
            )
        }
    }
}

private fun recordRecentProject(context: Context, project: RecentProject): List<RecentProject> {
    val projects = (listOf(project) + readRecentProjects(context)
        .filterNot { it.path == project.path })
        .take(MAX_RECENT_PROJECTS)
    saveRecentProjects(context, projects)
    return projects
}

private fun replaceRecentProject(
    context: Context,
    oldPath: String,
    updatedProject: RecentProject,
) {
    val projects = readRecentProjects(context).map {
        if (it.path == oldPath) updatedProject else it
    }
    saveRecentProjects(context, projects)
}

private fun removeRecentProject(context: Context, path: String) {
    saveRecentProjects(context, readRecentProjects(context).filterNot { it.path == path })
}

private fun saveRecentProjects(context: Context, projects: List<RecentProject>) {
    val serializedProjects = JSONArray().apply {
        projects.forEach { recentProject ->
            put(
                JSONObject()
                    .put("name", recentProject.name)
                    .put("path", recentProject.path)
                    .put("language", recentProject.language),
            )
        }
    }
    context.getSharedPreferences(RECENT_PROJECTS_PREFERENCES, Context.MODE_PRIVATE)
        .edit()
        .putString(RECENT_PROJECTS_KEY, serializedProjects.toString())
        .apply()
}

private class ProjectAlreadyExistsException : Exception()

private fun renameProjectDirectory(project: RecentProject, newName: String): RecentProject {
    val source = File(project.path)
    val parent = source.parentFile ?: throw IOException("Project has no parent directory.")
    val destination = File(parent, newName)
    if (destination.exists()) throw ProjectAlreadyExistsException()
    if (!source.renameTo(destination)) throw IOException("Could not rename project directory.")
    return project.copy(name = newName, path = destination.absolutePath)
}

private fun deleteProjectDirectory(project: RecentProject): Boolean {
    val directory = File(project.path)
    return !directory.exists() || directory.deleteRecursively()
}

private data class StorageDocument(
    val name: String,
    val mimeType: String?,
)

private fun importProjectFromStorage(
    context: Context,
    treeUri: Uri,
    projectsDirectory: File,
): RecentProject {
    val rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
    val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocumentId)
    val root = readStorageDocument(context, rootUri)
    if (root.mimeType != DocumentsContract.Document.MIME_TYPE_DIR) {
        throw IOException("Selected storage item is not a folder.")
    }

    val projectName = validateStorageName(root.name)
    if (!projectsDirectory.exists() && !projectsDirectory.mkdirs()) {
        throw IOException("Could not create the projects folder.")
    }
    val destination = File(projectsDirectory, projectName)
    if (destination.exists()) throw ProjectAlreadyExistsException()

    var stagingDirectory: File
    do {
        stagingDirectory = File(projectsDirectory, ".import-${UUID.randomUUID()}")
    } while (stagingDirectory.exists())
    if (!stagingDirectory.mkdir()) throw IOException("Could not prepare project import.")

    try {
        copyStorageDirectory(
            context = context,
            treeUri = treeUri,
            documentId = rootDocumentId,
            destination = stagingDirectory,
            visitedDocumentIds = mutableSetOf(),
        )
        val language = inferProjectLanguage(stagingDirectory)
        if (destination.exists()) throw ProjectAlreadyExistsException()
        if (!stagingDirectory.renameTo(destination)) {
            throw IOException("Could not finish importing the project.")
        }
        return RecentProject(projectName, destination.absolutePath, language)
    } catch (exception: ProjectAlreadyExistsException) {
        stagingDirectory.deleteRecursively()
        throw exception
    } catch (exception: IOException) {
        stagingDirectory.deleteRecursively()
        throw exception
    } catch (exception: SecurityException) {
        stagingDirectory.deleteRecursively()
        throw exception
    } catch (exception: IllegalArgumentException) {
        stagingDirectory.deleteRecursively()
        throw IOException("Could not read the selected project.", exception)
    }
}

private fun copyStorageDirectory(
    context: Context,
    treeUri: Uri,
    documentId: String,
    destination: File,
    visitedDocumentIds: MutableSet<String>,
) {
    if (!visitedDocumentIds.add(documentId)) {
        throw IOException("The selected folder contains a document cycle.")
    }
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
    val cursor = context.contentResolver.query(
        childrenUri,
        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
        null,
        null,
        null,
    ) ?: throw IOException("Could not read the selected folder.")

    cursor.use { children ->
        while (children.moveToNext()) {
            val childId = children.getString(0)
                ?: throw IOException("A selected document has no identifier.")
            val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
            val child = readStorageDocument(context, childUri)
            val childName = validateStorageName(child.name)
            val target = File(destination, childName)
            if (target.exists()) throw IOException("The selected folder has duplicate names.")

            if (child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                if (!target.mkdir()) throw IOException("Could not create a project subfolder.")
                copyStorageDirectory(
                    context,
                    treeUri,
                    childId,
                    target,
                    visitedDocumentIds,
                )
            } else {
                val input = context.contentResolver.openInputStream(childUri)
                    ?: throw IOException("Could not read a project file.")
                input.use { source ->
                    FileOutputStream(target).use { output -> source.copyTo(output) }
                }
            }
        }
    }
}

private fun readStorageDocument(context: Context, documentUri: Uri): StorageDocument {
    val cursor = context.contentResolver.query(
        documentUri,
        arrayOf(
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        ),
        null,
        null,
        null,
    ) ?: throw IOException("Could not read the selected project.")

    return cursor.use { document ->
        if (!document.moveToFirst()) throw IOException("The selected project is unavailable.")
        StorageDocument(
            name = document.getString(0)
                ?: throw IOException("The selected project has no name."),
            mimeType = document.getString(1),
        )
    }
}

private fun validateStorageName(name: String): String {
    if (
        name.isBlank() ||
        name == "." ||
        name == ".." ||
        '/' in name ||
        '\\' in name
    ) {
        throw IOException("The selected project contains an invalid name.")
    }
    return name
}

private fun inferProjectLanguage(projectDirectory: File): String {
    val sourceFiles = projectDirectory.walkTopDown()
        .maxDepth(3)
        .filter { it.isFile }
        .take(100)
        .toList()
    return when {
        sourceFiles.any { it.extension.equals("py", ignoreCase = true) } -> "Python"
        sourceFiles.any { it.extension.equals("kt", ignoreCase = true) } -> "Kotlin"
        sourceFiles.any { it.extension.equals("java", ignoreCase = true) } -> "Java"
        sourceFiles.any { it.extension.equals("ts", ignoreCase = true) } -> "TypeScript"
        sourceFiles.any { it.extension.equals("js", ignoreCase = true) } -> "JavaScript"
        else -> "Text"
    }
}

private fun projectLanguageLogo(language: String): Int? = when (language.lowercase()) {
    "python" -> R.drawable.lang_python
    "java" -> R.drawable.lang_java
    else -> null
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ProjectListItem(
    project: RecentProject,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true },
            ),
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val languageLogo = projectLanguageLogo(project.language)
                if (languageLogo != null) {
                    Image(
                        painter = painterResource(languageLogo),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = project.path,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                }
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.project_rename_action)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.project_delete_action)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun ProjectLanguageItem(
    language: ProjectLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        modifier = Modifier.size(45.dp),
                        painter = painterResource(language.logo),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(language.name),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(language.description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(language.category),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.project_language_selected),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ProjectAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.width(12.dp))
        SmallFloatingActionButton(
            onClick = onClick,
            modifier = Modifier.size(45.dp),
            shape = RoundedCornerShape(percent = 30),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
            )
        }

    }
}