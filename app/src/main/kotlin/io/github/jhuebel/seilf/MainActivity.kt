package io.github.jhuebel.seilf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import io.github.jhuebel.seilf.ui.SeilfApp
import io.github.jhuebel.seilf.ui.SeilfTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SeilfTheme { SeilfApp(model) } }
    }
}
