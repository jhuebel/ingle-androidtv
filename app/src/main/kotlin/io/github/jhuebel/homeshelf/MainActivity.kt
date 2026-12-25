package io.github.jhuebel.homeshelf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import io.github.jhuebel.homeshelf.ui.HomeshelfApp
import io.github.jhuebel.homeshelf.ui.HomeshelfTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HomeshelfTheme { HomeshelfApp(model) } }
    }
}
