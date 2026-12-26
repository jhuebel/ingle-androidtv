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
        intent.getIntExtra("saverSeconds", 0).takeIf { it > 0 }?.let { Idle.afterMs = it * 1000L; Idle.delayFixed = true }
        intent.getIntExtra("saverForm", -1).takeIf { it >= 0 }?.let { Idle.firstForm = it }
        setContent { SeilfTheme { SeilfApp(model) } }
    }

    override fun onStop() { super.onStop(); model.player.syncNow() }

    // any button ends the screensaver, and that button does nothing else
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val waking = Idle.touch()
        if (waking) return true
        if (event.action == KeyEvent.ACTION_DOWN && model.player.book != null && model.player.active) {
            val p = model.player
            when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { p.toggle(); return true }
                KeyEvent.KEYCODE_MEDIA_PLAY -> { if (p.state == io.github.jhuebel.seilf.player.PlayState.Paused) p.toggle(); return true }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> { p.pause(); return true }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { p.skip(30.0); return true }
                KeyEvent.KEYCODE_MEDIA_REWIND -> { p.skip(-10.0); return true }
                KeyEvent.KEYCODE_MEDIA_NEXT -> { p.nextChapter(); return true }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { p.previousChapter(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
