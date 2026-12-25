package io.github.jhuebel.homeshelf.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val Amber = Color(0xFFE8A33D)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeshelfTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Amber, background = Color.Black, surface = Color(0xFF14110D)),
        content = content,
    )
}
