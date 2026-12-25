package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.AppViewModel
import io.github.jhuebel.homeshelf.Screen
import kotlinx.coroutines.launch

/** Add a user. An expired user comes back here with their addresses and name filled in. */
@Composable
fun SignInScreen(
    screen: Screen.SignIn,
    onSignIn: suspend (local: String, remote: String, user: String, password: String) -> String?,
) {
    val prefill = screen.prefill
    var local by remember { mutableStateOf(prefill?.localUrl.orEmpty()) }
    var remote by remember { mutableStateOf(prefill?.remoteUrl.orEmpty()) }
    var user by remember { mutableStateOf(prefill?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf(screen.notice) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Row(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
    BrandPanel(Modifier.weight(0.8f).fillMaxHeight())
    Column(
        Modifier.weight(1.5f).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text("Sign in to your Audiobookshelf server", style = MaterialTheme.typography.titleLarge)
        val cell = Modifier.weight(1f)
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            TvTextField("Home-network address", local, { local = it }, cell, KeyboardType.Uri, autoFocus = true)
            TvTextField("Remote address (optional)", remote, { remote = it }, cell, KeyboardType.Uri)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            TvTextField("User name", user, { user = it }, cell)
            TvTextField("Password", password, { password = it }, cell, KeyboardType.Password, password = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            TvButton(if (busy) "Signing in…" else "Sign in", enabled = !busy, onClick = {
                busy = true; message = ""
                scope.launch {
                    message = onSignIn(local, remote, user.trim(), password).orEmpty()
                    busy = false
                }
            })
            if (message.isNotEmpty()) Text(message, color = Amber)
        }
    }
    }
}
