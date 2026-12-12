package com.nidoham.oneide.fetures.editor.screen

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nidoham.oneide.R
import com.unnamed.b.atv.model.TreeNode
import com.unnamed.b.atv.view.AndroidTreeView
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.SymbolInputView
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import java.io.File
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        mutableStateOf(mapOf(initialFileName to ""))
    }
    var treeRefresh by remember(projectPath) { mutableStateOf(0) }
    var building by remember { mutableStateOf(false) }

    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun openProjectFile(relativePath: String) {
        try {
            val root = File(projectPath).canonicalFile
            val file = File(root, relativePath).canonicalFile
            if (!file.toPath().startsWith(root.toPath()) || !file.isFile) {
                showMessage(context.getString(R.string.editor_file_open_error, relativePath))
                return
            }
            sourceBuffers = sourceBuffers + (relativePath to file.readText())
            if (relativePath !in openFiles) openFiles = openFiles + relativePath
            activeFileName = relativePath
            coroutineScope.launch { drawerState.close() }
        } catch (_: IOException) {
            showMessage(context.getString(R.string.editor_file_open_error, relativePath))
        } catch (_: SecurityException) {
            showMessage(context.getString(R.string.editor_file_open_error, relativePath))
        }
    }

    fun saveActiveFile() {
        try {
            val root = File(projectPath).canonicalFile
            val file = File(root, activeFileName).canonicalFile
            if (!file.toPath().startsWith(root.toPath()) || file == root) {
                showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
                return
            }
            file.writeText(sourceBuffers[activeFileName].orEmpty())
            treeRefresh += 1
            showMessage(context.getString(R.string.editor_file_save_success, activeFileName))
        } catch (_: IOException) {
            showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
        } catch (_: SecurityException) {
            showMessage(context.getString(R.string.editor_file_save_error, activeFileName))
        }
    }

    fun runActiveFile() {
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
                        IconButton(onClick = ::runActiveFile) {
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
                        IconButton(onClick = ::saveActiveFile) {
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
                PrimaryScrollableTabRow(
                    selectedTabIndex = openFiles.indexOf(activeFileName).coerceAtLeast(0),
                    containerColor = MaterialTheme.colorScheme.background,
                    edgePadding = 8.dp,
                ) {
                    openFiles.forEachIndexed { index, fileName ->
                        Tab(
                            selected = index == openFiles.indexOf(activeFileName),
                            onClick = { activeFileName = fileName },
                            text = { Text(fileName) },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    val source = sourceBuffers[activeFileName].orEmpty()
                    SoraEditor(
                        value = source,
                        onValueChange = { sourceBuffers = sourceBuffers + (activeFileName to it) },
                        editorReference = soraEditorReference,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (imeVisible) {
                    activeEditor?.let { editor -> SoraSymbolInputBar(editor) }
                }
            }

        }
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
    onValueChange: (String) -> Unit,
    editorReference: SoraEditorReference,
    modifier: Modifier = Modifier,
) {
    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val applyingValue = remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val editorColorScheme = remember(
        colors.background,
        colors.onSurface,
        colors.onSurfaceVariant,
        colors.primary,
        colors.surfaceVariant,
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

private class ProjectTreeNodeViewHolder(
    private val nodeContext: Context,
    private val activeFileName: String,
    private val primaryColor: Int,
    private val textColor: Int,
    private val mutedColor: Int,
) : TreeNode.BaseNodeViewHolder<ProjectTreeItem>(nodeContext) {
    private var isDirectory = false
    private var directoryExpanded = mutableStateOf(false)

    override fun createNodeView(node: TreeNode, value: ProjectTreeItem): View {
        isDirectory = value.isDirectory

        directoryExpanded.value = node.isExpanded
        return ComposeView(nodeContext).apply {
            setContent {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = (8 + (node.level - 1).coerceAtLeast(0) * 16).dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(width = 24.dp, height = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (value.isDirectory) {
                            Text(
                                text = "›",
                                color = Color(mutedColor),
                                fontSize = 18.sp,
                                modifier = Modifier.rotate(
                                    if (directoryExpanded.value) 90f else 0f,
                                ),
                            )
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
    onReadFailure: () -> Unit,
): View {
    fun createNode(item: ProjectTreeItem) = TreeNode(item).setViewHolder(
        ProjectTreeNodeViewHolder(
            context,
            activeFileName,
            primaryColor,
            textColor,
            mutedColor,
        ),
    )

    val root = TreeNode.root()
    val projectItem = ProjectTreeItem(
        file = projectRoot,
        relativePath = "",
        displayName = projectName,
        isDirectory = true,
    )
    val projectNode = createNode(projectItem).setExpanded(true)
    root.addChild(projectNode)

    val tree = AndroidTreeView(context, root).apply {
        setUseAutoToggle(false)
        setDefaultNodeClickListener { node, value ->
            val item = value as? ProjectTreeItem
            if (item != null && !item.isPlaceholder) {
                if (item.isDirectory) {
                    if (node.isExpanded) {
                        collapseNode(node)
                    } else {
                        addProjectTreeChildren(
                            parentNode = node,
                            projectRoot = projectRoot,
                            tree = this,
                            noFilesMessage = noFilesMessage,
                            filesUnavailableMessage = filesUnavailableMessage,
                            onReadFailure = onReadFailure,
                            createNode = ::createNode,
                        )
                        expandNode(node)
                    }
                } else {
                    onFileClick(item.relativePath)
                }
            }
        }
    }
    addProjectTreeChildren(
        parentNode = projectNode,
        projectRoot = projectRoot,
        tree = null,
        noFilesMessage = noFilesMessage,
        filesUnavailableMessage = filesUnavailableMessage,
        onReadFailure = onReadFailure,
        createNode = ::createNode,
    )
    return tree.view
}

private fun addProjectTreeChildren(
    parentNode: TreeNode,
    projectRoot: File,
    tree: AndroidTreeView?,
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
        if (tree == null) {
            parentNode.addChild(child)
        } else {
            tree.addNode(parentNode, child)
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

