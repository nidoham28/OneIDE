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
internal const val JAVA_INSTALLED_KEY = "plugin_java_installed"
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
    Plugin(
        id = "java",
        name = "Java",
        description = "Java language support with the OpenJDK compiler and runtime.",
        category = "Languages",
        logo = R.drawable.lang_java,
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
    var installedPlugins by remember(pluginPreferences) {
        mutableStateOf(
            pluginCatalog.associate { plugin ->
                plugin.id to pluginPreferences.getBoolean(installedPreferenceKey(plugin.id), false)
            },
        )
    }
    var pluginStatuses by remember(pluginPreferences) {
        mutableStateOf(
            pluginCatalog.associate { plugin ->
                val installed = pluginPreferences.getBoolean(installedPreferenceKey(plugin.id), false)
                plugin.id to (
                    pluginPreferences.getString(statusPreferenceKey(plugin.id), null)
                        ?: if (installed) STATUS_INSTALLED else STATUS_NOT_INSTALLED
                    )
            },
        )
    }
    var isCheckingPlugins by remember { mutableStateOf(true) }
    var pendingStatusChecks by remember { mutableStateOf(0) }
    var terminalBinder by remember { mutableStateOf<TerminalService.TerminalBinder?>(null) }

    fun storePluginStatus(
        pluginId: String,
        status: String,
        installed: Boolean? = null,
        error: String? = null,
    ) {
        pluginStatuses = pluginStatuses + (pluginId to status)
        if (installed != null) {
            installedPlugins = installedPlugins + (pluginId to installed)
        }
        pluginPreferences.edit {
            putString(statusPreferenceKey(pluginId), status)
            if (installed != null) {
                putBoolean(installedPreferenceKey(pluginId), installed)
            }
            if (error == null) {
                remove(errorPreferenceKey(pluginId))
            } else {
                putString(errorPreferenceKey(pluginId), error)
            }
        }
    }

    fun restoreStablePluginStatuses() {
        pluginCatalog.forEach { plugin ->
            val installed = pluginPreferences.getBoolean(installedPreferenceKey(plugin.id), false)
            storePluginStatus(
                pluginId = plugin.id,
                status = if (installed) STATUS_INSTALLED else STATUS_NOT_INSTALLED,
                installed = installed,
            )
        }
    }

    fun refreshPluginStatuses(binder: TerminalService.TerminalBinder) {
        pendingStatusChecks = pluginCatalog.size
        isCheckingPlugins = pendingStatusChecks > 0
        pluginCatalog.forEach { plugin ->
            binder.checkPackageInstalled(plugin.id) { installed, error ->
                if (installed == null) {
                    storePluginStatus(
                        pluginId = plugin.id,
                        status = STATUS_FAILED,
                        error = error ?: "Unable to query the ${plugin.name} package status.",
                    )
                } else {
                    storePluginStatus(
                        pluginId = plugin.id,
                        status = if (installed) STATUS_INSTALLED else STATUS_NOT_INSTALLED,
                        installed = installed,
                    )
                }
                pendingStatusChecks--
                isCheckingPlugins = pendingStatusChecks > 0
            }
        }
    }

    val serviceConnection = remember(appContext) {
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val connectedBinder = binder as? TerminalService.TerminalBinder
                terminalBinder = connectedBinder
                if (connectedBinder == null) {
                    isCheckingPlugins = false
                } else if (connectedBinder.isPackageCommandInProgress()) {
                    isCheckingPlugins = false
                } else {
                    if (pluginStatuses.values.any {
                            it == STATUS_INSTALLING || it == STATUS_UNINSTALLING
                        }
                    ) {
                        restoreStablePluginStatuses()
                    }
                    refreshPluginStatuses(connectedBinder)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                terminalBinder = null
                isCheckingPlugins = false
                if (pluginStatuses.values.any {
                        it == STATUS_INSTALLING || it == STATUS_UNINSTALLING
                    }
                ) {
                    restoreStablePluginStatuses()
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
        if (!bound) isCheckingPlugins = false
        onDispose {
            if (bound) appContext.unbindService(serviceConnection)
        }
    }

    LaunchedEffect(pluginStatuses, pluginPreferences) {
        if (pluginStatuses.values.any {
                it == STATUS_INSTALLING || it == STATUS_UNINSTALLING
            }
        ) {
            while (true) {
                delay(500.milliseconds)
                pluginCatalog.forEach { plugin ->
                    val persistedStatus = pluginPreferences.getString(
                        statusPreferenceKey(plugin.id),
                        pluginStatuses.getValue(plugin.id),
                    ) ?: pluginStatuses.getValue(plugin.id)
                    if (persistedStatus != pluginStatuses.getValue(plugin.id)) {
                        storePluginStatus(
                            pluginId = plugin.id,
                            status = persistedStatus,
                            installed = pluginPreferences.getBoolean(
                                installedPreferenceKey(plugin.id),
                                false,
                            ),
                            error = pluginPreferences.getString(errorPreferenceKey(plugin.id), null),
                        )
                    }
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
                    val isInstalled = installedPlugins[plugin.id] == true
                    val status = pluginStatuses[plugin.id] ?: STATUS_NOT_INSTALLED
                    val isInstalling = status == STATUS_INSTALLING
                    val isUninstalling = status == STATUS_UNINSTALLING
                    val isBusy = isInstalling || isUninstalling
                    PluginListItem(
                        plugin = plugin,
                        isInstalled = isInstalled,
                        actionEnabled = !isBusy && !isCheckingPlugins && terminalBinder != null,
                        operationStatus = if (isCheckingPlugins) STATUS_CHECKING else status,
                        onInstallClick = click@{
                            val commandBinder = terminalBinder
                            if (commandBinder == null) {
                                return@click
                            }
                            val install = !isInstalled
                            val pendingStatus =
                                if (install) STATUS_INSTALLING else STATUS_UNINSTALLING
                            storePluginStatus(plugin.id, pendingStatus)

                            try {
                                appContext.startService(
                                    Intent(appContext, TerminalService::class.java),
                                )
                                commandBinder.runPackageCommand(plugin.id, install) { success, message ->
                                    if (success) {
                                        storePluginStatus(
                                            pluginId = plugin.id,
                                            status = if (install) STATUS_INSTALLED else STATUS_NOT_INSTALLED,
                                            installed = install,
                                        )
                                    } else {
                                        storePluginStatus(
                                            pluginId = plugin.id,
                                            status = STATUS_FAILED,
                                            error = message,
                                        )
                                    }
                                }
                            } catch (exception: Exception) {
                                val message =
                                    exception.message ?: "Unable to start the package command."
                                storePluginStatus(
                                    pluginId = plugin.id,
                                    status = STATUS_FAILED,
                                    error = message,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun installedPreferenceKey(pluginId: String): String = when (pluginId) {
    "python" -> PYTHON_INSTALLED_KEY
    "java" -> JAVA_INSTALLED_KEY
    else -> "plugin_${pluginId}_installed"
}

private fun statusPreferenceKey(pluginId: String): String = "plugin_${pluginId}_status"

private fun errorPreferenceKey(pluginId: String): String = "plugin_${pluginId}_error"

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
