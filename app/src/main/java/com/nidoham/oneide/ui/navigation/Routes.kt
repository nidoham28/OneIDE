package com.nidoham.oneide.ui.navigation

sealed class Routes(val route: String) {
    data object Splash : Routes("splash")
    data object Main : Routes("main")
}
