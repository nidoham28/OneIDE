package com.nidoham.oneide

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import com.nidoham.oneide.ui.theme.OneIDETheme
import com.nidoham.oneide.ui.navigation.AppNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.rgb(245, 247, 249),
                darkScrim = Color.rgb(16, 21, 27),
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.WHITE,
                darkScrim = Color.rgb(21, 28, 36),
            ),
        )
        setContent {
            OneIDETheme(isSystemInDarkTheme()) {
                AppNavHost()
            }
        }
    }
}
