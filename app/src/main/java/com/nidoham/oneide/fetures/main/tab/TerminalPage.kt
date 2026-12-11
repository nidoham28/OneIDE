package com.nidoham.oneide.fetures.main.tab

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nidoham.terminal.ui.TerminalScreen


@Composable
fun TerminalPage() {
    TerminalScreen(
        modifier = Modifier.fillMaxSize(),
        reserveNavigationBarSpace = false,
    )
}