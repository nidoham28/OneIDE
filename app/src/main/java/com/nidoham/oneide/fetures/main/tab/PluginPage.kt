package com.nidoham.oneide.fetures.main.tab

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nidoham.oneide.R
import com.nidoham.terminal.TerminalService
import kotlinx.coroutines.delay
import androidx.core.content.edit
import kotlin.time.Duration.Companion.milliseconds

internal const val PLUGIN_PREFERENCES = "plugin_preferences"
internal const val PYTHON_INSTALLED_KEY = "plugin_python_installed"
private const val PYTHON_STATUS_KEY = "plugin_python_status"
private const val PYTHON_ERROR_KEY = "plugin_python_error"
private const val STATUS_INSTALLED = "installed"
private const val STATUS_NOT_INSTALLED = "not_installed"
private const val STATUS_INSTALLING = "installing"
private const val STATUS_UNINSTALLING = "uninstalling"
private const val STATUS_FAILED = "failed"
private const val STATUS_CHECKING = "checking"

private data class Plugin(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val logo: Int,
)

private val pluginCatalog = listOf(
    Plugin(
        id = "python",
        name = "Python",
        description = "Python language support, linting, and quick fixes.",
        category = "Languages",
        logo = R.drawable.lang_python,
    ),
)

@Composable
fun PluginPage(title: String, description: String) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val appContext = LocalContext.current.applicationContext
    val pluginPreferences = remember(appContext) {
        appContext.getSharedPreferences(PLUGIN_PREFERENCES, Context.MODE_PRIVATE)
    }
    var isPythonInstalled by remember(pluginPreferences) {
        mutableStateOf(pluginPreferences.getBoolean(PYTHON_INSTALLED_KEY, false))
    }
    var pythonStatus by remember(pluginPreferences) {
        mutableStateOf(
            pluginPreferences.getString(PYTHON_STATUS_KEY, null)
                ?: if (pluginPreferences.getBoolean(PYTHON_INSTALLED_KEY, false)) {
                    STATUS_INSTALLED
                } else {
                    STATUS_NOT_INSTALLED
                },
        )
    }
    var pythonError by remember(pluginPreferences) {
        mutableStateOf(pluginPreferences.getString(PYTHON_ERROR_KEY, null))
    }
    var isCheckingPython by remember { mutableStateOf(true) }
    var terminalBinder by remember { mutableStateOf<TerminalService.TerminalBinder?>(null) }

    fun restoreStablePythonStatus() {
        isPythonInstalled = pluginPreferences.getBoolean(PYTHON_INSTALLED_KEY, false)
        pythonStatus = if (isPythonInstalled) STATUS_INSTALLED else STATUS_NOT_INSTALLED
        pythonError = null
        pluginPreferences.edit {
            putString(PYTHON_STATUS_KEY, pythonStatus)
                .remove(PYTHON_ERROR_KEY)
        }
    }

    fun refreshPythonInstalled(binder: TerminalService.TerminalBinder) {
        isCheckingPython = true
        binder.checkPackageInstalled { installed, error ->
            isCheckingPython = false
            if (installed == null) {
                val message = error ?: "Unable to query the Python package status."
                pythonStatus = STATUS_FAILED
                pythonError = message
                pluginPreferences.edit {
                    putString(PYTHON_STATUS_KEY, STATUS_FAILED)
                        .putString(PYTHON_ERROR_KEY, message)
                }
            } else {
                isPythonInstalled = installed
                pythonStatus = if (installed) STATUS_INSTALLED else STATUS_NOT_INSTALLED
                pythonError = null
                pluginPreferences.edit {
                    putBoolean(PYTHON_INSTALLED_KEY, installed)
                        .putString(PYTHON_STATUS_KEY, pythonStatus)
                        .remove(PYTHON_ERROR_KEY)
                }
            }
        }
    }

    val serviceConnection = remember(appContext) {
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val connectedBinder = binder as? TerminalService.TerminalBinder
                terminalBinder = connectedBinder
                if (connectedBinder == null) {
                    isCheckingPython = false
                } else if (connectedBinder.isPackageCommandInProgress()) {
                    isCheckingPython = false
                } else {
                    if (pythonStatus == STATUS_INSTALLING || pythonStatus == STATUS_UNINSTALLING) {
                        restoreStablePythonStatus()
                    }
                    refreshPythonInstalled(connectedBinder)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                terminalBinder = null
                isCheckingPython = false
                if (pythonStatus == STATUS_INSTALLING || pythonStatus == STATUS_UNINSTALLING) {
                    restoreStablePythonStatus()
                }
            }
        }
    }

    DisposableEffect(appContext, serviceConnection) {
        val bound = appContext.bindService(
            Intent(appContext, TerminalService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE,
        )
        if (!bound) isCheckingPython = false
        onDispose {
            if (bound) appContext.unbindService(serviceConnection)
        }
    }

    LaunchedEffect(pythonStatus, pluginPreferences) {
        val pendingStatus = pythonStatus
        if (pendingStatus == STATUS_INSTALLING || pendingStatus == STATUS_UNINSTALLING) {
            while (true) {
                delay(500.milliseconds)
                val persistedStatus =
                    pluginPreferences.getString(PYTHON_STATUS_KEY, pendingStatus) ?: pendingStatus
                if (persistedStatus != pendingStatus) {
                    isPythonInstalled = pluginPreferences.getBoolean(PYTHON_INSTALLED_KEY, false)
                    pythonStatus = persistedStatus
                    pythonError = pluginPreferences.getString(PYTHON_ERROR_KEY, null)
                }
            }
        }
    }

    val categories = listOf("All") + pluginCatalog.map { it.category }.distinct()
    val filteredPlugins = pluginCatalog.filter { plugin ->
        val matchesQuery = searchQuery.isBlank() ||
            plugin.name.contains(searchQuery, ignoreCase = true) ||
            plugin.description.contains(searchQuery, ignoreCase = true) ||
            plugin.category.contains(searchQuery, ignoreCase = true)
        val matchesCategory = selectedCategory == "All" || plugin.category == selectedCategory
        matchesQuery && matchesCategory
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Spacer(Modifier.height(20.dp))
            Text(
                modifier = Modifier.wrapContentWidth(),
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineSmall,
                fontSize = 26.sp
            )
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 18.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(50.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(percent = 30),
                placeholder = { Text(stringResource(R.string.plugins_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.plugins_clear_search),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )

            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.plugins_filter),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (filteredPlugins.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.plugins_no_results),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                items(filteredPlugins, key = { it.id }) { plugin ->
                    val isInstalled = plugin.id == "python" && isPythonInstalled
                    val isInstalling = pythonStatus == STATUS_INSTALLING
                    val isUninstalling = pythonStatus == STATUS_UNINSTALLING
                    val isBusy = isInstalling || isUninstalling
                    PluginListItem(
                        plugin = plugin,
                        isInstalled = isInstalled,
                        actionEnabled = !isBusy && !isCheckingPython && terminalBinder != null,
                        operationStatus = if (isCheckingPython) STATUS_CHECKING else pythonStatus,
                        onInstallClick = click@{
                            val commandBinder = terminalBinder
                            if (commandBinder == null) {
                                return@click
                            }
                            val install = !isInstalled
                            val pendingStatus =
                                if (install) STATUS_INSTALLING else STATUS_UNINSTALLING
                            pythonStatus = pendingStatus
                            pythonError = null
                            pluginPreferences.edit()
                                .putString(PYTHON_STATUS_KEY, pendingStatus)
                                .remove(PYTHON_ERROR_KEY)
                                .apply()

                            try {
                                appContext.startService(
                                    Intent(appContext, TerminalService::class.java),
                                )
                                commandBinder.runPackageCommand("python", install) { success, message ->
                                    if (success) {
                                        isPythonInstalled = install
                                        pythonStatus =
                                            if (install) STATUS_INSTALLED else STATUS_NOT_INSTALLED
                                        pythonError = null
                                        pluginPreferences.edit {
                                            putBoolean(PYTHON_INSTALLED_KEY, install)
                                                .putString(PYTHON_STATUS_KEY, pythonStatus)
                                                .remove(PYTHON_ERROR_KEY)
                                        }
                                    } else {
                                        pythonStatus = STATUS_FAILED
                                        pythonError = message
                                        pluginPreferences.edit {
                                            putString(PYTHON_STATUS_KEY, STATUS_FAILED)
                                                .putString(PYTHON_ERROR_KEY, message)
                                        }
                                    }
                                }
                            } catch (exception: Exception) {
                                pythonStatus = STATUS_FAILED
                                val message =
                                    exception.message ?: "Unable to start the package command."
                                pythonError = message
                                pluginPreferences.edit {
                                    putString(PYTHON_STATUS_KEY, STATUS_FAILED)
                                        .putString(PYTHON_ERROR_KEY, message)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PluginListItem(
    plugin: Plugin,
    isInstalled: Boolean,
    actionEnabled: Boolean,
    operationStatus: String,
    onInstallClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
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
                Box(
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        modifier = Modifier.size(45.dp),
                        painter = painterResource(plugin.logo),
                        contentDescription = null,
                        contentScale = ContentScale.Fit
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = plugin.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = plugin.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = plugin.category,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            if (isInstalled) {
                OutlinedButton(
                    onClick = onInstallClick,
                    enabled = actionEnabled,
                ) {
                    Text(
                        operationButtonLabel(operationStatus, isInstalled),
                    )
                }
            } else {
                Button(
                    onClick = onInstallClick,
                    enabled = actionEnabled,
                ) {
                    Text(
                        operationButtonLabel(operationStatus, isInstalled),
                    )
                }
            }
        }

    }
}

@Composable
private fun operationButtonLabel(operationStatus: String, isInstalled: Boolean): String =
    when (operationStatus) {
        STATUS_CHECKING -> stringResource(R.string.plugins_checking)
        STATUS_INSTALLING -> stringResource(R.string.plugins_installing)
        STATUS_UNINSTALLING -> stringResource(R.string.plugins_uninstalling)
        STATUS_FAILED -> stringResource(R.string.plugins_retry)
        else -> stringResource(
            if (isInstalled) R.string.plugins_uninstall else R.string.plugins_install,
        )
    }
