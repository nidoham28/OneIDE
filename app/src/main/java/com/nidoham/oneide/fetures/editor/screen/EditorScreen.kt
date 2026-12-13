package com.nidoham.oneide.fetures.editor.screen

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nidoham.oneide.R
import com.nidoham.oneide.fetures.project.PackageManagement
import com.unnamed.b.atv.model.TreeNode
import com.unnamed.b.atv.view.AndroidTreeView
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.SymbolInputView
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val editorQuickSymbols = listOf(
    "Tab" to "\t",
    "{" to "{",
    "}" to "}",
    "(" to "(",
    ")" to ")",
    "[" to "[",
    "]" to "]",
    "<" to "<",
    ">" to ">",
    ";" to ";",
    "=" to "=",
    "\"" to "\"",
    "'" to "'",
    "`" to "`",
    "." to ".",
    "," to ",",
    ":" to ":",
    "+" to "+",
    "-" to "-",
    "/" to "/",
    "\\" to "\\",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    projectName: String,
    projectPath: String,
    language: String,
    onBack: () -> Unit,
    onRun: (String, String, String) -> Unit,
) {
    val initialFileName = remember(language) { defaultFileName(language) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val soraEditorReference = remember { SoraEditorReference() }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val drawerMaxWidth = screenWidth * 0.7f
    val imeVisible = WindowInsets.isImeVisible
    val activeEditor = soraEditorReference.editor
    val filesUnavailableMessage = stringResource(R.string.editor_files_unavailable)
    val sourceBuffersSaver = remember {
        listSaver<Map<String, String>, String>(
            save = { buffers -> buffers.flatMap { listOf(it.key, it.value) } },
            restore = { values ->
                values.chunked(2).associate { pair -> pair[0] to pair[1] }
            },
        )
    }
    var activeFileName by rememberSaveable(projectPath) {
        mutableStateOf(initialFileName)
    }
    var openFiles by rememberSaveable(
        projectPath,
        stateSaver = listSaver(
            save = { files -> files },
            restore = { files -> files },
        ),
    ) {
        mutableStateOf(listOf(initialFileName))
    }
    var sourceBuffers by rememberSaveable(projectPath, stateSaver = sourceBuffersSaver) {
        mutableStateOf(emptyMap())
    }
    var dirtyFiles by rememberSaveable(
        projectPath,
        stateSaver = listSaver<Set<String>, String>(
            save = { files -> files.toList() },
            restore = { files -> files.toSet() },
        ),
    ) {
        mutableStateOf(emptySet())
    }
    var treeRefresh by remember(projectPath) { mutableStateOf(0) }
    var building by remember { mutableStateOf(false) }
    var treeActionRequest by remember { mutableStateOf<ProjectTreeActionRequest?>(null) }
    var treeActionName by rememberSaveable(projectPath) { mutableStateOf("") }
    var treeActionError by remember { mutableStateOf<String?>(null) }
    var treeOperationInProgress by remember { mutableStateOf(false) }

    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun requestTreeAction(item: ProjectTreeItem, action: ProjectTreeAction) {
        treeActionName = if (action == ProjectTreeAction.Rename) item.displayName else ""
        treeActionError = null
        treeActionRequest = ProjectTreeActionRequest(item, action)
    }

    fun openProjectFile(relativePath: String) {
        try {
            val root = File(projectPath).canonicalFile
            val file = File(root, relativePath).canonicalFile
            if (!file.toPath().startsWith(root.toPath()) || !file.isFile) {
                showMessage(context.getString(R.string.editor_file_open_error, relativePath))
                return
            }
            if (relativePath !in dirtyFiles) {
                sourceBuffers = sourceBuffers + (relativePath to file.readText())
            }
            if (relativePath !in openFiles) openFiles = openFiles + relativePath
            activeFileName = relativePath
            coroutineScope.launch { drawerState.close() }
        } catch (_: IOException) {
            showMessage(context.getString(R.string.editor_file_open_error, relativePath))
        } catch (_: SecurityException) {
            showMessage(context.getString(R.string.editor_file_open_error, relativePath))
        }
    }

    fun closeOpenFile(fileName: String) {
        val index = openFiles.indexOf(fileName)
        if (index < 0) return

        val remainingFiles = openFiles.toMutableList().apply { removeAt(index) }
        openFiles = remainingFiles
        if (activeFileName == fileName) {
            activeFileName = remainingFiles.getOrNull(index.coerceAtMost(remainingFiles.lastIndex))
                .orEmpty()
        }
    }

    fun saveActiveFile() {
        if (activeFileName.isEmpty()) return
        try {
            val root = File(projectPath).canonicalFile
            val file = File(root, activeFileName).canonicalFile
            if (!file.toPath().startsWith(root.toPath()) || file == root) {
                showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
                return
            }
            val content = soraEditorReference.editor?.text?.toString()
                ?: sourceBuffers[activeFileName].orEmpty()
            sourceBuffers = sourceBuffers + (activeFileName to content)
            file.writeText(content)
            dirtyFiles = dirtyFiles - activeFileName
            treeRefresh += 1
            showMessage(context.getString(R.string.editor_file_save_success, activeFileName))
        } catch (_: IOException) {
            showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
        } catch (_: SecurityException) {
            showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
        }
    }

    fun runActiveFile() {
        if (activeFileName.isEmpty()) return
        try {
            val root = File(projectPath).canonicalFile
            val file = File(root, activeFileName).canonicalFile
            if (!file.toPath().startsWith(root.toPath()) || file == root) {
                showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
                return
            }
            file.writeText(sourceBuffers[activeFileName].orEmpty())
            treeRefresh += 1
            val fileToRun = activeFileName
            building = true
            coroutineScope.launch {
                delay(700)
                onRun(projectPath, language, fileToRun)
            }
        } catch (_: IOException) {
            showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
        } catch (_: SecurityException) {
            showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
        }
    }

    LaunchedEffect(projectPath, activeFileName) {
        if (activeFileName.isNotEmpty() && activeFileName !in dirtyFiles) {
            val fileContent = try {
                val root = File(projectPath).canonicalFile
                val file = File(root, activeFileName).canonicalFile
                if (!file.toPath().startsWith(root.toPath())) {
                    showMessage(context.getString(R.string.editor_file_open_error, activeFileName))
                    ""
                } else if (file.isFile) {
                    file.readText()
                } else {
                    ""
                }
            } catch (_: IOException) {
                showMessage(context.getString(R.string.editor_file_open_error, activeFileName))
                ""
            } catch (_: SecurityException) {
                showMessage(context.getString(R.string.editor_file_open_error, activeFileName))
                ""
            }
            sourceBuffers = sourceBuffers + (activeFileName to fileContent)
        }
    }

    fun executeTreeAction() {
        val request = treeActionRequest ?: return
        val requestedName = treeActionName
        coroutineScope.launch {
            treeOperationInProgress = true
            treeActionError = null
            try {
                val resultPath = withContext(Dispatchers.IO) {
                    performProjectTreeAction(
                        projectRoot = File(projectPath),
                        item = request.item,
                        action = request.action,
                        requestedName = requestedName,
                    )
                }
                val oldPath = request.item.relativePath
                fun isWithinItem(path: String): Boolean =
                    path == oldPath || path.startsWith("$oldPath${File.separator}")
                fun remapPath(path: String): String = when {
                    path == oldPath -> resultPath ?: path
                    path.startsWith("$oldPath${File.separator}") && resultPath != null ->
                        resultPath + path.removePrefix(oldPath)
                    else -> path
                }

                when (request.action) {
                    ProjectTreeAction.NewFile -> {
                        val path = resultPath ?: return@launch
                        sourceBuffers = sourceBuffers + (path to "")
                        openFiles = (openFiles + path).distinct()
                        activeFileName = path
                    }
                    ProjectTreeAction.NewFolder -> Unit
                    ProjectTreeAction.Rename -> {
                        openFiles = openFiles.map(::remapPath).distinct()
                        sourceBuffers = sourceBuffers.entries.associate { (path, content) ->
                            remapPath(path) to content
                        }
                        dirtyFiles = dirtyFiles.map(::remapPath).toSet()
                        activeFileName = remapPath(activeFileName)
                    }
                    ProjectTreeAction.Delete -> {
                        openFiles = openFiles.filterNot(::isWithinItem)
                            .ifEmpty { listOf(initialFileName) }
                        sourceBuffers = sourceBuffers.filterKeys { !isWithinItem(it) }
                        dirtyFiles = dirtyFiles.filterNot(::isWithinItem).toSet()
                        if (activeFileName.isEmpty() || isWithinItem(activeFileName)) {
                            activeFileName = openFiles.first()
                        }
                    }
                }
                treeActionRequest = null
                treeActionError = null
                treeRefresh += 1
            } catch (_: InvalidTreeNameException) {
                treeActionError = context.getString(R.string.editor_tree_invalid_name)
            } catch (_: ExistingTreeItemException) {
                treeActionError = context.getString(R.string.editor_tree_exists_error)
            } catch (_: IOException) {
                treeActionError = context.getString(R.string.editor_tree_operation_error)
            } catch (_: SecurityException) {
                treeActionError = context.getString(R.string.editor_tree_operation_error)
            } finally {
                treeOperationInProgress = false
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = drawerMaxWidth)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(projectName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            projectPath,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    HorizontalDivider()
                    val treeColors = MaterialTheme.colorScheme
                    key(
                        activeFileName,
                        treeRefresh,
                        treeColors.primary,
                        treeColors.onSurface,
                        treeColors.onSurfaceVariant,
                    ) {
                        AndroidView(
                            factory = { treeContext ->
                                createProjectTreeView(
                                    context = treeContext,
                                    projectRoot = File(projectPath),
                                    projectName = projectName,
                                    activeFileName = activeFileName,
                                    primaryColor = treeColors.primary.toArgb(),
                                    textColor = treeColors.onSurface.toArgb(),
                                    mutedColor = treeColors.onSurfaceVariant.toArgb(),
                                    noFilesMessage = context.getString(R.string.editor_no_files),
                                    filesUnavailableMessage = filesUnavailableMessage,
                                    onFileClick = ::openProjectFile,
                                    onItemAction = ::requestTreeAction,
                                    onReadFailure = { showMessage(filesUnavailableMessage) },
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(projectName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                language,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { coroutineScope.launch { drawerState.open() } },
                        ) {
                            Icon(
                                Icons.Filled.Menu,
                                contentDescription = stringResource(R.string.editor_open_drawer),
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            enabled = activeFileName.isNotEmpty(),
                            onClick = ::runActiveFile,
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.editor_run),
                                tint = Color(0xFF2E9D58),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        IconButton(onClick = {}) {
                            Icon(
                                Icons.Filled.FolderOpen,
                                contentDescription = stringResource(R.string.editor_open_project_files),
                            )
                        }
                        IconButton(
                            enabled = activeFileName.isNotEmpty(),
                            onClick = ::saveActiveFile,
                        ) {
                            Icon(
                                Icons.Filled.Save,
                                contentDescription = stringResource(R.string.editor_save),
                            )
                        }
                        IconButton(onClick = {}) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.editor_options),
                            )
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { contentPadding ->
            val layoutDirection = LocalLayoutDirection.current
            val editorContentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateEndPadding(layoutDirection),
                bottom = if (imeVisible) 0.dp else contentPadding.calculateBottomPadding(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(editorContentPadding)
                    .imePadding(),
            ) {
                if (openFiles.isNotEmpty()) {
                    PrimaryScrollableTabRow(
                        selectedTabIndex = openFiles.indexOf(activeFileName).coerceAtLeast(0),
                        containerColor = MaterialTheme.colorScheme.background,
                        edgePadding = 8.dp,
                    ) {
                        openFiles.forEachIndexed { index, fileName ->
                            Tab(
                                selected = index == openFiles.indexOf(activeFileName),
                                onClick = { activeFileName = fileName },
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(fileName, maxLines = 1)
                                        IconButton(
                                            onClick = { closeOpenFile(fileName) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = stringResource(
                                                    R.string.editor_close_tab,
                                                    fileName,
                                                ),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (activeFileName.isEmpty()) {
                        Text(stringResource(R.string.editor_no_open_files))
                    } else {
                        val source = sourceBuffers[activeFileName].orEmpty()
                        SoraEditor(
                            value = source,
                            language = languageForFile(activeFileName, language),
                            onValueChange = {
                                sourceBuffers = sourceBuffers + (activeFileName to it)
                                dirtyFiles = dirtyFiles + activeFileName
                            },
                            editorReference = soraEditorReference,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                if (imeVisible && activeFileName.isNotEmpty()) {
                    activeEditor?.let { editor -> SoraSymbolInputBar(editor) }
                }
            }

        }
    }

    treeActionRequest?.let { request ->
    val isDelete = request.action == ProjectTreeAction.Delete
    val title = when (request.action) {
        ProjectTreeAction.NewFile -> R.string.editor_tree_new_file
        ProjectTreeAction.NewFolder -> R.string.editor_tree_new_folder
        ProjectTreeAction.Rename -> R.string.editor_tree_rename
        ProjectTreeAction.Delete -> R.string.editor_tree_delete_title
    }
    AlertDialog(
        onDismissRequest = {
            if (!treeOperationInProgress) {
                treeActionRequest = null
                treeActionError = null
            }
        },
        title = { Text(stringResource(title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isDelete) {
                    Text(
                        stringResource(
                            R.string.editor_tree_delete_message,
                            request.item.displayName,
                        ),
                    )
                } else {
                    OutlinedTextField(
                        value = treeActionName,
                        onValueChange = {
                            treeActionName = it
                            treeActionError = null
                        },
                        label = { Text(stringResource(R.string.editor_tree_name_label)) },
                        singleLine = true,
                        enabled = !treeOperationInProgress,
                    )
                }
                treeActionError?.let { error ->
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
                enabled = !treeOperationInProgress,
                onClick = ::executeTreeAction,
            ) {
                Text(
                    stringResource(
                        if (isDelete) R.string.editor_tree_delete
                        else if (request.action == ProjectTreeAction.Rename) {
                            R.string.editor_tree_rename
                        } else {
                            R.string.editor_tree_create
                        },
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !treeOperationInProgress,
                onClick = {
                    treeActionRequest = null
                    treeActionError = null
                },
            ) {
                Text(stringResource(R.string.editor_tree_cancel))
            }
        },
    )
    }

    if (building) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.editor_building_title)) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text(stringResource(R.string.editor_building_message))
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun SoraEditor(
    value: String,
    language: String,
    onValueChange: (String) -> Unit,
    editorReference: SoraEditorReference,
    modifier: Modifier = Modifier,
) {
    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val applyingValue = remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val codeLanguage = remember(language) { CodeEditorLanguage(language) }
    val editorColorScheme = remember(
        colors.background,
        colors.onSurface,
        colors.onSurfaceVariant,
        colors.primary,
        colors.primaryContainer,
        colors.surface,
        colors.surfaceVariant,
        isDark,
    ) {
        EditorColorScheme().apply {
            setColor(EditorColorScheme.WHOLE_BACKGROUND, colors.background.toArgb())
            setColor(EditorColorScheme.TEXT_NORMAL, colors.onSurface.toArgb())
            setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, colors.background.toArgb())
            setColor(EditorColorScheme.LINE_NUMBER, colors.onSurfaceVariant.toArgb())
            setColor(EditorColorScheme.LINE_NUMBER_CURRENT, colors.primary.toArgb())
            setColor(EditorColorScheme.CURRENT_LINE, colors.surfaceVariant.toArgb())
            setColor(
                EditorColorScheme.SELECTED_TEXT_BACKGROUND,
                colors.primary.copy(alpha = 0.35f).toArgb(),
            )
            setColor(
                EditorColorScheme.KEYWORD,
                (if (isDark) Color(0xFFC586C0) else Color(0xFFAF00DB)).toArgb(),
            )
            setColor(
                EditorColorScheme.COMMENT,
                (if (isDark) Color(0xFF6A9955) else Color(0xFF008000)).toArgb(),
            )
            setColor(
                EditorColorScheme.LITERAL,
                (if (isDark) Color(0xFFCE9178) else Color(0xFFA31515)).toArgb(),
            )
            setColor(
                EditorColorScheme.OPERATOR,
                (if (isDark) Color(0xFFD4D4D4) else Color(0xFF383A42)).toArgb(),
            )
            setColor(
                EditorColorScheme.FUNCTION_NAME,
                (if (isDark) Color(0xFFDCDCAA) else Color(0xFF795E26)).toArgb(),
            )
            setColor(
                EditorColorScheme.IDENTIFIER_NAME,
                (if (isDark) Color(0xFF4EC9B0) else Color(0xFF267F99)).toArgb(),
            )
            setColor(EditorColorScheme.COMPLETION_WND_BACKGROUND, colors.surface.toArgb())
            setColor(EditorColorScheme.COMPLETION_WND_TEXT_PRIMARY, colors.onSurface.toArgb())
            setColor(EditorColorScheme.COMPLETION_WND_TEXT_SECONDARY, colors.onSurfaceVariant.toArgb())
            setColor(EditorColorScheme.COMPLETION_WND_ITEM_CURRENT, colors.primaryContainer.toArgb())
            setColor(EditorColorScheme.COMPLETION_WND_TEXT_MATCHED, colors.primary.toArgb())
        }
    }

    AndroidView(
        factory = { context ->
            CodeEditor(context).apply {
                typefaceText = Typeface.MONOSPACE
                setTextSize(14f)
                setLineNumberEnabled(true)
                setWordwrap(true)
                colorScheme = editorColorScheme
                setEditorLanguage(codeLanguage)
                subscribeEvent(ContentChangeEvent::class.java) { _, _ ->
                    if (!applyingValue.value) {
                        latestOnValueChange.value(text.toString())
                    }
                }
            }.also { editor ->
                editorReference.editor = editor
            }
        },
        modifier = modifier,
        update = { editor ->
            if (editor.text.toString() != value) {
                applyingValue.value = true
                try {
                    editor.setText(value)
                } finally {
                    applyingValue.value = false
                }
            }
            if (editor.colorScheme !== editorColorScheme) {
                editor.colorScheme = editorColorScheme
            }
            if (editor.editorLanguage !== codeLanguage) {
                editor.setEditorLanguage(codeLanguage)
            }
        },
        onRelease = { editor ->
            if (editorReference.editor === editor) {
                editorReference.editor = null
            }
            editor.release()
        },
    )
}

@Composable
private fun SoraSymbolInputBar(editor: CodeEditor) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    AndroidView(
        factory = {
            val symbolInputView = SymbolInputView(context).apply {
                bindEditor(editor)
                setBackgroundColor(colors.surfaceVariant.toArgb())
                setTextColor(colors.onSurface.toArgb())
                addSymbols(
                    editorQuickSymbols.map { it.first }.toTypedArray(),
                    editorQuickSymbols.map { it.second }.toTypedArray(),
                )
                forEachButton { button ->
                    button.contentDescription =
                        context.getString(R.string.editor_insert_symbol, button.text)
                    button.isAllCaps = false
                    button.minimumWidth = 0
                    val horizontalPadding = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        2f,
                        context.resources.displayMetrics,
                    ).toInt()
                    button.setPadding(horizontalPadding, 0, horizontalPadding, 0)
                    button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                }
            }
            HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(
                    symbolInputView,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        update = { scrollView ->
            val symbolInputView = scrollView.getChildAt(0) as SymbolInputView
            symbolInputView.bindEditor(editor)
            symbolInputView.setBackgroundColor(colors.surfaceVariant.toArgb())
            symbolInputView.setTextColor(colors.onSurface.toArgb())
        },
    )
}

private class SoraEditorReference {
    var editor by mutableStateOf<CodeEditor?>(null)
}

private data class ProjectTreeItem(
    val file: File?,
    val relativePath: String,
    val displayName: String,
    val isDirectory: Boolean,
    val isPlaceholder: Boolean = false,
    var childrenLoaded: Boolean = false,
)

private enum class ProjectTreeAction {
    NewFile,
    NewFolder,
    Rename,
    Delete,
}

private data class ProjectTreeActionRequest(
    val item: ProjectTreeItem,
    val action: ProjectTreeAction,
)

private class InvalidTreeNameException : IOException()
private class ExistingTreeItemException : IOException()

private fun performProjectTreeAction(
    projectRoot: File,
    item: ProjectTreeItem,
    action: ProjectTreeAction,
    requestedName: String,
): String? {
    val packages = PackageManagement(projectRoot.path)
    return when (action) {
        ProjectTreeAction.NewFile, ProjectTreeAction.NewFolder -> {
            val name = requestedName.trim()
            if (
                name.isEmpty() ||
                name == "." ||
                name == ".." ||
                '/' in name ||
                '\\' in name
            ) {
                throw InvalidTreeNameException()
            }
            val parentPath = when {
                item.relativePath.isEmpty() -> ""
                item.isDirectory -> item.relativePath
                else -> item.relativePath.substringBeforeLast('/', "")
            }
            val targetPath = listOf(parentPath, name).filter(String::isNotEmpty).joinToString("/")
            try {
                if (action == ProjectTreeAction.NewFile) {
                    packages.createFile(targetPath)
                } else {
                    packages.createDirectory(targetPath)
                }
            } catch (error: IOException) {
                if (File(projectRoot, targetPath).exists()) {
                    throw ExistingTreeItemException()
                }
                throw error
            }
        }
        ProjectTreeAction.Rename -> {
            val name = requestedName.trim()
            if (
                name.isEmpty() ||
                name == "." ||
                name == ".." ||
                '/' in name ||
                '\\' in name
            ) {
                throw InvalidTreeNameException()
            }
            try {
                packages.rename(item.relativePath, name)
            } catch (error: IOException) {
                if (item.relativePath.isEmpty()) throw InvalidTreeNameException()
                val target = File(projectRoot, item.relativePath).parentFile?.let { File(it, name) }
                if (target?.exists() == true) throw ExistingTreeItemException()
                throw error
            }
        }
        ProjectTreeAction.Delete -> {
            try {
                packages.remove(item.relativePath)
            } catch (error: IOException) {
                if (item.relativePath.isEmpty()) throw InvalidTreeNameException()
                throw error
            }
            null
        }
    }
}

private class ProjectTreeNodeViewHolder(
    private val nodeContext: Context,
    private val activeFileName: String,
    private val primaryColor: Int,
    private val textColor: Int,
    private val mutedColor: Int,
    private val onFileClick: (String) -> Unit,
    private val onItemAction: (ProjectTreeItem, ProjectTreeAction) -> Unit,
) : TreeNode.BaseNodeViewHolder<ProjectTreeItem>(nodeContext) {
    private var isDirectory = false
    private var directoryExpanded = mutableStateOf(false)
    private var menuExpanded = mutableStateOf(false)

    override fun createNodeView(node: TreeNode, value: ProjectTreeItem): View {
        isDirectory = value.isDirectory
        directoryExpanded.value = node.isExpanded
        menuExpanded.value = false
        return ComposeView(nodeContext).apply {
            setContent {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!value.isDirectory && !value.isPlaceholder) {
                                    Modifier.clickable {
                                        onFileClick(value.relativePath)
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(
                                start = (8 + (node.level - 1).coerceAtLeast(0) * 16).dp,
                                end = 4.dp,
                                top = 2.dp,
                                bottom = 2.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(width = 24.dp, height = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (value.isDirectory) {
                                IconButton(
                                    onClick = {
                                        val treeView = getTreeView()
                                        if (node.isExpanded) {
                                            treeView.collapseNode(node)
                                        } else {
                                            treeView.expandNode(node)
                                        }
                                    },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Text(
                                        text = "›",
                                        color = Color(mutedColor),
                                        fontSize = 18.sp,
                                        modifier = Modifier
                                            .rotate(
                                                if (directoryExpanded.value) 90f else 0f,
                                            )
                                            .semantics {
                                                contentDescription = nodeContext.getString(
                                                    R.string.editor_tree_toggle_folder,
                                                )
                                            },
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier.size(width = 28.dp, height = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                value.isPlaceholder -> Unit
                                value.isDirectory -> Icon(
                                    imageVector = if (directoryExpanded.value) {
                                        Icons.Filled.FolderOpen
                                    } else {
                                        Icons.Filled.Folder
                                    },
                                    contentDescription = null,
                                    tint = Color(primaryColor),
                                    modifier = Modifier.size(20.dp),
                                )
                                value.file?.extension.equals("py", ignoreCase = true) -> Image(
                                    painter = painterResource(R.drawable.lang_python),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = Color(
                                        if (value.relativePath == activeFileName) {
                                            primaryColor
                                        } else {
                                            mutedColor
                                        },
                                    ),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = value.displayName,
                            color = Color(
                                when {
                                    value.isPlaceholder -> mutedColor
                                    !value.isDirectory && value.relativePath == activeFileName ->
                                        primaryColor
                                    else -> textColor
                                },
                            ),
                            fontSize = if (value.isPlaceholder) 12.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (!value.isPlaceholder) {
                            IconButton(onClick = { menuExpanded.value = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = nodeContext.getString(
                                        R.string.editor_tree_actions,
                                    ),
                                    tint = Color(mutedColor),
                                )
                            }
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded.value,
                        onDismissRequest = { menuExpanded.value = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_tree_new_file)) },
                            onClick = {
                                menuExpanded.value = false
                                onItemAction(value, ProjectTreeAction.NewFile)
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_tree_new_folder)) },
                            onClick = {
                                menuExpanded.value = false
                                onItemAction(value, ProjectTreeAction.NewFolder)
                            },
                        )
                        if (value.relativePath.isNotEmpty()) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_tree_rename)) },
                                onClick = {
                                    menuExpanded.value = false
                                    onItemAction(value, ProjectTreeAction.Rename)
                                },
                            )
                                HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_tree_delete)) },
                                onClick = {
                                    menuExpanded.value = false
                                    onItemAction(value, ProjectTreeAction.Delete)
                                },
                            )
                        }
                    }
                }
                setOnLongClickListener {
                    if (!value.isPlaceholder) {
                        menuExpanded.value = true
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }

    override fun toggle(active: Boolean) {
        if (isDirectory) {
            directoryExpanded.value = active
        }
    }
}

private fun createProjectTreeView(
    context: Context,
    projectRoot: File,
    projectName: String,
    activeFileName: String,
    primaryColor: Int,
    textColor: Int,
    mutedColor: Int,
    noFilesMessage: String,
    filesUnavailableMessage: String,
    onFileClick: (String) -> Unit,
    onItemAction: (ProjectTreeItem, ProjectTreeAction) -> Unit,
    onReadFailure: () -> Unit,
): View {
    fun createNode(item: ProjectTreeItem) = TreeNode(item)
        .setExpanded(item.isDirectory)
        .setViewHolder(
            ProjectTreeNodeViewHolder(
                context,
                activeFileName,
                primaryColor,
                textColor,
                mutedColor,
                onFileClick,
                onItemAction,
            ),
        )

    val root = TreeNode.root()
    val projectItem = ProjectTreeItem(
        file = projectRoot,
        relativePath = "",
        displayName = projectName,
        isDirectory = true,
    )
    val projectNode = createNode(projectItem)
    root.addChild(projectNode)

    addProjectTreeChildren(
        parentNode = projectNode,
        projectRoot = projectRoot,
        noFilesMessage = noFilesMessage,
        filesUnavailableMessage = filesUnavailableMessage,
        onReadFailure = onReadFailure,
        createNode = ::createNode,
    )

    val tree = AndroidTreeView(context, root).apply {
        setUseAutoToggle(false)
    }
    return tree.view
}

private fun addProjectTreeChildren(
    parentNode: TreeNode,
    projectRoot: File,
    noFilesMessage: String,
    filesUnavailableMessage: String,
    onReadFailure: () -> Unit,
    createNode: (ProjectTreeItem) -> TreeNode,
) {
    val parentItem = parentNode.value as? ProjectTreeItem ?: return
    if (!parentItem.isDirectory || parentItem.childrenLoaded) return
    parentItem.childrenLoaded = true

    val children = try {
        parentItem.file?.listFiles()?.sortedWith(
            compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() },
        )
    } catch (_: SecurityException) {
        null
    }
    val childNodes = when {
        children == null -> {
            onReadFailure()
            listOf(
                createNode(
                    ProjectTreeItem(
                        file = null,
                        relativePath = "",
                        displayName = filesUnavailableMessage,
                        isDirectory = false,
                        isPlaceholder = true,
                    ),
                ),
            )
        }
        children.isEmpty() -> listOf(
            createNode(
                ProjectTreeItem(
                    file = null,
                    relativePath = "",
                    displayName = noFilesMessage,
                    isDirectory = false,
                    isPlaceholder = true,
                ),
            ),
        )
        else -> children.map { file ->
            val relativePath = file.relativeTo(projectRoot).path
            createNode(
                ProjectTreeItem(
                    file = file,
                    relativePath = relativePath,
                    displayName = file.name,
                    isDirectory = file.isDirectory,
                ),
            )
        }
    }

    childNodes.forEach { child ->
        parentNode.addChild(child)
        val childItem = child.value as? ProjectTreeItem
        if (
            childItem?.isDirectory == true &&
            childItem.file?.let { !Files.isSymbolicLink(it.toPath()) } == true
        ) {
            addProjectTreeChildren(
                parentNode = child,
                projectRoot = projectRoot,
                noFilesMessage = noFilesMessage,
                filesUnavailableMessage = filesUnavailableMessage,
                onReadFailure = onReadFailure,
                createNode = createNode,
            )
        }
    }
}

private fun defaultFileName(language: String): String = when (language.lowercase()) {
    "python" -> "main.py"
    "kotlin" -> "Main.kt"
    "java" -> "Main.java"
    "javascript" -> "index.js"
    "typescript" -> "index.ts"
    else -> "main.txt"
}

private fun languageForFile(fileName: String, projectLanguage: String): String =
    when (File(fileName).extension.lowercase()) {
        "py" -> "Python"
        "kt", "kts" -> "Kotlin"
        "java" -> "Java"
        "js", "mjs", "cjs" -> "JavaScript"
        "ts", "tsx" -> "TypeScript"
        else -> projectLanguage
    }

