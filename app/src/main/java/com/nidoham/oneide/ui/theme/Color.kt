package com.nidoham.oneide.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val PocketLightColorScheme = lightColorScheme(
    primary = Color(0xFF176B62),
    onPrimary = Color.White,
    secondary = Color(0xFF4F6475),
    background = Color(0xFFF5F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE9EFF2),
    onSurface = Color(0xFF19232C),
    onSurfaceVariant = Color(0xFF53616D),
    outline = Color(0xFFD4DDE2),
)

internal val PocketDarkColorScheme = darkColorScheme(
    primary = Color(0xFF80D4C7),
    onPrimary = Color(0xFF003731),
    secondary = Color(0xFFB5C9D8),
    background = Color(0xFF10151B),
    surface = Color(0xFF151C24),
    surfaceVariant = Color(0xFF202A35),
    onSurface = Color(0xFFE6EDF2),
    onSurfaceVariant = Color(0xFFB4C0CA),
    outline = Color(0xFF3A4652),
)