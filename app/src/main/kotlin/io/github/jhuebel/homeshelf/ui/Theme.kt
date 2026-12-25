package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme

val Amber = Color(0xFFE8A33D)
val Panel = Color(0xFF1E1A14)
val Muted = Color(0xFFB8AFA3)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeshelfTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Amber, background = Color.Black, surface = Color(0xFF14110D))) {
        // text takes its colour from the surface it sits on; without one it is black on black
        Surface(
            Modifier.fillMaxSize(),
            colors = SurfaceDefaults.colors(containerColor = Color.Black, contentColor = Color.White),
            content = { content() },
        )
    }
}
