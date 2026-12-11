package com.nidoham.oneide.ui.navigation

import android.net.Uri

sealed class Routes(val route: String) {
    data object Splash : Routes("splash")
    data object Main : Routes("main")
    data object Editor : Routes("editor/{projectName}/{projectPath}/{language}") {
        fun create(projectName: String, projectPath: String, language: String): String =
            "editor/${Uri.encode(projectName)}/${Uri.encode(projectPath)}/${Uri.encode(language)}"
    }
    data object Console : Routes("console/{projectPath}/{language}/{fileName}") {
        fun create(projectPath: String, language: String, fileName: String): String =
            "console/${Uri.encode(projectPath)}/${Uri.encode(language)}/${Uri.encode(fileName)}"
    }
}
