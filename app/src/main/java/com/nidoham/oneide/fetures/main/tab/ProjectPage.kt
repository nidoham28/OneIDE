package com.nidoham.oneide.fetures.main.tab

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nidoham.oneide.R
import android.content.Context
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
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


@Composable
fun ProjectPage(onOpenEditor: (String, String, String) -> Unit) {
    var actionsExpanded by rememberSaveable { mutableStateOf(false) }
    var languageDialogVisible by rememberSaveable { mutableStateOf(false) }
    var projectDetailsDialogVisible by rememberSaveable { mutableStateOf(false) }
    var openProjectDialogVisible by rememberSaveable { mutableStateOf(false) }
    var existingProjects by remember { mutableStateOf(emptyList<File>()) }
    var loadingProjects by remember { mutableStateOf(false) }
    var openProjectsError by remember { mutableStateOf<String?>(null) }
    var installedLanguages by remember { mutableStateOf(emptyList<ProjectLanguage>()) }
    var selectedLanguage by rememberSaveable { mutableStateOf<Int?>(null) }
    var projectName by rememberSaveable { mutableStateOf("") }
    var projectCreationError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current.applicationContext
    val projectsDirectory = remember(context) { File(context.filesDir, "projects") }
    val selectedLanguageName = selectedLanguage?.let { stringResource(it) }
    val projectsReadError = stringResource(R.string.project_open_error)
    val pythonLanguageName = stringResource(R.string.project_language_python)
    val normalizedProjectName = projectName.trim()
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
                        openProjectsError = null
                        openProjectDialogVisible = true
                    },
                )
                ProjectAction(
                    label = stringResource(R.string.project_action_clone),
                    icon = Icons.Filled.ContentCopy,
                    onClick = { actionsExpanded = false },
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

    LaunchedEffect(openProjectDialogVisible, projectsDirectory) {
        if (openProjectDialogVisible) {
            loadingProjects = true
            openProjectsError = null
            val projects = try {
                withContext(Dispatchers.IO) {
                    if (!projectsDirectory.exists()) {
                        emptyList()
                    } else {
                        projectsDirectory.listFiles()
                            ?.filter { it.isDirectory }
                            ?.sortedBy { it.name.lowercase() }
                            ?: throw IOException("Could not list project folders.")
                    }
                }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
            if (projects == null) {
                openProjectsError = projectsReadError
            } else {
                existingProjects = projects
            }
            loadingProjects = false
        }
    }

    if (openProjectDialogVisible) {
        AlertDialog(
            onDismissRequest = { openProjectDialogVisible = false },
            title = { Text(stringResource(R.string.project_open_title)) },
            text = {
                when {
                    loadingProjects -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text(stringResource(R.string.project_open_loading))
                    }
                    openProjectsError != null -> Text(
                        text = openProjectsError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                    )
                    existingProjects.isEmpty() -> Text(
                        stringResource(R.string.project_open_empty),
                    )
                    else -> Column(
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        existingProjects.forEach { project ->
                            TextButton(
                                onClick = {
                                    openProjectDialogVisible = false
                                    onOpenEditor(
                                        project.name,
                                        project.absolutePath,
                                        pythonLanguageName,
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = project.name,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { openProjectDialogVisible = false }) {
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
                                        onOpenEditor(
                                            normalizedProjectName,
                                            projectDirectory.absolutePath,
                                            languageName,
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