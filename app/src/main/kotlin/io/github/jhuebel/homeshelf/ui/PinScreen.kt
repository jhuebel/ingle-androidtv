package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.data.Account
import kotlinx.coroutines.launch

/** Ask for a user's four-digit PIN with an on-screen keypad. Digit keys on the remote work too. */
@Composable
fun PinScreen(user: Account, onSubmit: suspend (String) -> String?, onCancel: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val start = remember { FocusRequester() }

    fun press(digit: Char) {
        if (busy || pin.length >= 4) return
        pin += digit
        if (pin.length == 4) {
            busy = true
            scope.launch {
                val result = onSubmit(pin)
                if (result != null) { message = result; pin = "" }
                busy = false
            }
        }
    }

    Row(
        Modifier.fillMaxSize().padding(48.dp).onPreviewKeyEvent { e ->
            val digit = digitOf(e.key)
            if (digit != null && e.type == KeyEventType.KeyDown) { press(digit); true } else false
        },
        horizontalArrangement = Arrangement.spacedBy(72.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(300.dp)) {
            Image(painterResource(Avatars.of(user.avatarNumber)), null, Modifier.size(112.dp).clip(CircleShape))
            Spacer(Modifier.height(12.dp))
            Text(user.username, style = MaterialTheme.typography.headlineMedium)
            Text("Enter your PIN", color = Muted)
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { i -> Box(Modifier.size(20.dp).clip(CircleShape).background(if (i < pin.length) Amber else Panel)) }
            }
            Spacer(Modifier.height(16.dp))
            Text(message, color = Amber, textAlign = TextAlign.Center, modifier = Modifier.heightIn(min = 52.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("123", "456", "789", "<0x").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { key ->
                        val modifier = Modifier.size(width = 104.dp, height = 64.dp)
                            .let { if (key == '1') it.focusRequester(start) else it }
                        val centered = Modifier.fillMaxSize().wrapContentSize(Alignment.Center)
                        when (key) {
                            '<' -> FocusSurface({ pin = pin.dropLast(1) }, modifier) { Text("⌫", centered) }
                            'x' -> FocusSurface(onCancel, modifier) { Text("Cancel", centered) }
                            else -> FocusSurface({ press(key) }, modifier, enabled = !busy) {
                                Text(key.toString(), centered, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { start.requestFocus() }
}

private fun digitOf(key: Key): Char? = when (key) {
    Key.Zero, Key.NumPad0 -> '0'; Key.One, Key.NumPad1 -> '1'; Key.Two, Key.NumPad2 -> '2'
    Key.Three, Key.NumPad3 -> '3'; Key.Four, Key.NumPad4 -> '4'; Key.Five, Key.NumPad5 -> '5'
    Key.Six, Key.NumPad6 -> '6'; Key.Seven, Key.NumPad7 -> '7'; Key.Eight, Key.NumPad8 -> '8'
    Key.Nine, Key.NumPad9 -> '9'
    else -> null
}
