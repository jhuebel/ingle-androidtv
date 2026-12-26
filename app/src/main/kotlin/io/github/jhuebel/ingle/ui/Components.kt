package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

/** A focusable, pressable box that turns amber when selected. Optionally reacts to a long press. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Panel, contentColor = Color.White,
            focusedContainerColor = Gold, focusedContentColor = Color.Black,
            pressedContainerColor = Gold, pressedContentColor = Color.Black,
            disabledContainerColor = Panel, disabledContentColor = Muted,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) { Box(Modifier, contentAlignment = Alignment.Center, content = content) }
}

/**
 * A round icon button: dark at rest, white when focused. The tick is drawn green once the book is
 * finished ([done]). [onFocus] lets the screen show the button's name underneath.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoundIconButton(base: Int, accent: Int, onClick: () -> Unit, modifier: Modifier = Modifier, done: Boolean = false, onFocus: () -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = modifier.size(52.dp).onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() },
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Panel, contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Night,
            pressedContainerColor = Color.White, pressedContentColor = Night,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val main = when {
                done -> if (focused) Color(0xFF1E9E55) else Color(0xFF5CD68A)
                focused -> Night
                else -> Color.White
            }
            NavIcon(base, accent, main, if (focused) Night else Gold, 26.dp)
        }
    }
}

@Composable
fun TvButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FocusSurface(onClick, modifier, enabled = enabled) {
        Text(text, Modifier.padding(horizontal = 28.dp, vertical = 14.dp))
    }
}

/**
 * A text field that opens the on-screen keyboard only when selected (OK), not merely when focus
 * lands on it, so moving through a form with the arrows does not keep covering it with the keyboard.
 */
@Composable
fun TvTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    autoFocus: Boolean = false,
) {
    var editing by remember { mutableStateOf(false) }
    val display = remember { FocusRequester() }
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var wasEditing by remember { mutableStateOf(false) }

    Column(modifier) {
        Text(label, color = Muted)
        Spacer(Modifier.height(6.dp))
        if (!editing) {
            FocusSurface(onClick = { editing = true }, Modifier.fillMaxWidth().focusRequester(display)) {
                Text(
                    if (password) "•".repeat(value.length) else value,
                    Modifier.fillMaxWidth().padding(14.dp).heightIn(min = 24.dp),
                )
            }
        } else {
            var focused by remember { mutableStateOf(false) }
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { editing = false }),
                textStyle = TextStyle(color = Color.White),
                cursorBrush = SolidColor(Gold),
                modifier = Modifier.fillMaxWidth()
                    .border(2.dp, Gold, RoundedCornerShape(12.dp))
                    .padding(14.dp)
                    .focusRequester(field)
                    .onFocusChanged { if (focused && !it.isFocused) editing = false; focused = it.isFocused },
            )
            LaunchedEffect(Unit) { field.requestFocus(); keyboard?.show() }
        }
    }
    LaunchedEffect(Unit) { if (autoFocus) display.requestFocus() }
    LaunchedEffect(editing) {
        if (wasEditing && !editing) display.requestFocus()
        wasEditing = editing
    }
}
