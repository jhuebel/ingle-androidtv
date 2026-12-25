package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.data.AbsClient
import io.github.jhuebel.homeshelf.data.ApiError
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SignInScreen(client: AbsClient) {
    var local by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().padding(64.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("Homeshelf", style = MaterialTheme.typography.displaySmall, color = Amber)
        Text("Sign in to your Audiobookshelf server")
        Field("Home-network address", local, { local = it }, KeyboardType.Uri)
        Field("Remote address (optional)", remote, { remote = it }, KeyboardType.Uri)
        Field("User name", user, { user = it })
        Field("Password", password, { password = it }, KeyboardType.Password, PasswordVisualTransformation())
        Button(
            enabled = !busy,
            onClick = {
                busy = true; message = ""
                scope.launch {
                    message = try {
                        client.signIn(local, remote, user.trim(), password)
                        "Signed in as ${client.account?.username}"
                    } catch (e: ApiError) { describe(e) }
                    busy = false
                }
            },
        ) { Text(if (busy) "Signing in…" else "Sign in") }
        if (message.isNotEmpty()) Text(message)
    }
}

private fun describe(e: ApiError) = when (e) {
    ApiError.NoAddress -> "Enter a server address."
    ApiError.Unreachable -> "Could not reach the server."
    ApiError.NotAudiobookshelf -> "That address is not an Audiobookshelf server."
    ApiError.ServerTooOld -> "Audiobookshelf ${AbsClient.MIN_SERVER} or newer is needed."
    ApiError.BadCredentials -> "Wrong user name or password."
    ApiError.RateLimited -> "Too many attempts. Try again later."
    else -> "Something went wrong (${e.message})."
}

@Composable
private fun Field(
    label: String, value: String, onChange: (String) -> Unit,
    type: KeyboardType = KeyboardType.Text, transform: VisualTransformation = VisualTransformation.None,
) {
    Column {
        Text(label)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            visualTransformation = transform,
            keyboardOptions = KeyboardOptions(keyboardType = type),
            textStyle = TextStyle(color = androidx.compose.ui.graphics.Color.White),
            cursorBrush = SolidColor(Amber),
            modifier = Modifier.fillMaxWidth(0.5f).background(androidx.compose.ui.graphics.Color(0xFF1E1A14)).padding(12.dp),
        )
    }
}
