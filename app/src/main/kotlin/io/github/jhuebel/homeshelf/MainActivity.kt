package io.github.jhuebel.homeshelf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.jhuebel.homeshelf.data.AbsClient
import io.github.jhuebel.homeshelf.data.PrefsAccountStore
import io.github.jhuebel.homeshelf.ui.HomeshelfTheme
import io.github.jhuebel.homeshelf.ui.SignInScreen

class MainActivity : ComponentActivity() {
    private val client by lazy { AbsClient(PrefsAccountStore(applicationContext)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HomeshelfTheme { SignInScreen(client) } }
    }
}
