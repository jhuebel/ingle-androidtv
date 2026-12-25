package io.github.jhuebel.seilf

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import io.github.jhuebel.seilf.ui.Idle
import io.github.jhuebel.seilf.ui.SeilfApp
import io.github.jhuebel.seilf.ui.SeilfTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // for testing: --ei saverSeconds 20 brings the screensaver on after 20 seconds
        intent.getIntExtra("saverSeconds", 0).takeIf { it > 0 }?.let { Idle.afterMs = it * 1000L }
        intent.getIntExtra("saverForm", -1).takeIf { it >= 0 }?.let { Idle.firstForm = it }
        setContent { SeilfTheme { SeilfApp(model) } }
    }

    // any button ends the screensaver, and that button does nothing else
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val waking = Idle.touch()
        return if (waking) true else super.dispatchKeyEvent(event)
    }
}
