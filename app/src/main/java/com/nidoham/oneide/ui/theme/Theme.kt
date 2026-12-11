package com.nidoham.oneide.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun OneIDETheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) PocketDarkColorScheme else PocketLightColorScheme,
        typography = PocketTypography,
        shapes = PocketShapes,
        content = content,
    )
}