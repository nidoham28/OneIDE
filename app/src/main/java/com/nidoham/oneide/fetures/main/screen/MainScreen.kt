package com.nidoham.oneide.fetures.main.screen

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import com.nidoham.oneide.R
import com.nidoham.oneide.fetures.main.tab.LearnPage
import com.nidoham.oneide.fetures.main.tab.PluginPage
import com.nidoham.oneide.fetures.main.tab.ProjectPage
import com.nidoham.oneide.fetures.main.tab.TerminalPage
import com.nidoham.terminal.ui.TerminalScreen

@Composable
fun MainScreen(onOpenEditor: (String, String, String) -> Unit) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = {},
    )
    LaunchedEffect(Unit) {
        val storagePermissions = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
        val permissionsToRequest = storagePermissions.filter { permission ->
            context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        }
        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Project) }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (selectedTab) {
                MainTab.Project -> ProjectPage(onOpenEditor = onOpenEditor)

                MainTab.Plugins -> PluginPage(
                    title = stringResource(selectedTab.title),
                    description = stringResource(R.string.main_plugins_empty),
                )

                MainTab.Terminal -> TerminalPage(
                    /**
                     *  Empty constructions needs
                     */
                )

                MainTab.Learn -> LearnPage(
                    title = stringResource(selectedTab.title),
                    description = stringResource(R.string.main_learn_empty),
                )
            }
        }

        if (!keyboardVisible) {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(tab.title)) },
                    )
                }
            }
        }
    }
}

private enum class MainTab(val title: Int, val icon: ImageVector) {
    Project(R.string.main_tab_projects, Icons.Filled.Folder),
    Plugins(R.string.main_tab_plugins, Icons.Filled.Extension),
    Terminal(R.string.main_tab_terminal, Icons.Filled.Code),
    Learn(R.string.main_tab_learn, Icons.Filled.School),
}
