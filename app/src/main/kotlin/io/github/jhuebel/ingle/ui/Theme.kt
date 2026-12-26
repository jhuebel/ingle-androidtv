package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme

// The palette comes from the logo: Black Watch navy, antique gold and cream.
val Gold = Color(0xFFD6AE5C)
val Cream = Color(0xFFF4EFE0)
val Night = Color(0xFF0B1321)      // screen background
val Surf = Color(0xFF101B2E)       // dialogs and raised surfaces
val Panel = Color(0xFF17263E)      // buttons, fields and tiles at rest
val SidebarBg = Color(0xFF060B16)
val Muted = Color(0xFFAAB4CC)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun IngleTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Night, surface = Surf)) {
        // text takes its colour from the surface it sits on; without one it is black on black
        Surface(
            Modifier.fillMaxSize(),
            colors = SurfaceDefaults.colors(containerColor = Night, contentColor = Cream),
            content = { content() },
        )
    }
}
