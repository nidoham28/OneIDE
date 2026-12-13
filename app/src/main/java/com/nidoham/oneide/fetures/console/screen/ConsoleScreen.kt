package com.nidoham.oneide.fetures.console.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nidoham.terminal.ui.TerminalScreen

@Composable
fun ConsoleScreen(
    projectPath: String,
    language: String,
    fileName: String,
) {
    val command = remember(projectPath, language, fileName) {
        buildProjectCommand(projectPath, language, fileName)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TerminalScreen(
            modifier = Modifier.fillMaxSize()
                .padding(start = 10.dp, end = 10.dp, top = 40.dp, bottom = 10.dp),
            reserveNavigationBarSpace = false,
            reserveStatusBarSpace = false,
            initialCommand = command,
            readOnly = false,
            showExtraKeys = false,
        )
    }
}

internal fun buildProjectCommand(projectPath: String, language: String, fileName: String): String {
    val runCommand = when (language.lowercase()) {
        "python" -> "python ${quoteForShell(fileName)}"
        "java" -> {
            val className = fileName.substringAfterLast('/').substringBeforeLast('.')
            "javac -d . ${quoteForShell(fileName)} && java ${quoteForShell(className)}"
        }
        else -> "printf '%s\\n' ${quoteForShell("No runner configured for $language yet.")}"
    }
    return "cd -- ${quoteForShell(projectPath)} && $runCommand"
}

private fun quoteForShell(value: String): String =
    "'" + value.replace("'", "'\"'\"'") + "'"
