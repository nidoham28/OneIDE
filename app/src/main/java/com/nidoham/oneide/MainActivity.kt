package com.nidoham.oneide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import com.nidoham.oneide.ui.theme.OneIDETheme
import com.nidoham.terminal.ui.TerminalScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OneIDETheme(isSystemInDarkTheme()) {
                TerminalScreen()
            }
        }
    }
}
