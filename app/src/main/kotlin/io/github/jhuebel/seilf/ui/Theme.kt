package io.github.jhuebel.seilf.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme

// The palette comes from the logo: St Patrick's blue, manuscript gold and cream.
val Gold = Color(0xFFE2B246)
val Cream = Color(0xFFF4EFE0)
val Night = Color(0xFF0A1229)      // screen background
val Surf = Color(0xFF101A38)       // dialogs and raised surfaces
val Panel = Color(0xFF172345)      // buttons, fields and tiles at rest
val SidebarBg = Color(0xFF070D20)
val Muted = Color(0xFFAAB4CC)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SeilfTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Night, surface = Surf)) {
        // text takes its colour from the surface it sits on; without one it is black on black
        Surface(
            Modifier.fillMaxSize(),
            colors = SurfaceDefaults.colors(containerColor = Night, contentColor = Cream),
            content = { content() },
        )
    }
}
