package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.ingle.AppViewModel

private val screensaverChoices = listOf(0, 1, 5, 15, 30)
private val columnChoices = listOf(4, 5, 6)

fun styleText(style: Int) = if (style == 0) "Afterglow" else "Mirrie Dancers"

fun screensaverText(minutes: Int) = if (minutes <= 0) "Off" else if (minutes == 1) "1 minute" else "$minutes minutes"

private enum class Pick { None, View, Columns, Picture, Pin, PinNew, PinChoice, Saver, Style }

/**
 * Settings. The first section follows the signed-in user (how the library is laid out); the second
 * belongs to this TV and is shared by everyone who uses it. A row opens a short list of choices,
 * and a change is saved straight away.
 */
@Composable
fun SettingsScreen(model: AppViewModel) {
    var pick by remember { mutableStateOf(Pick.None) }
    // closing a panel returns to the row that opened it
    val rows = remember { List(6) { FocusRequester() } }
    var last by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 24.dp, top = 20.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(14.dp))
        LazyColumn(Modifier.widthIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("FOR " + (model.client.account?.username ?: "YOU").uppercase(), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            item { SettingRow("Library view", if (model.libraryView == "list") "List" else "Grid", Modifier.focusRequester(rows[0])) { last = 0; pick = Pick.View } }
            item { SettingRow("Books per row", model.gridColumns.toString(), Modifier.focusRequester(rows[1])) { last = 1; pick = Pick.Columns } }
            item { SettingRow("Picture", "", Modifier.focusRequester(rows[2]), picture = model.avatar) { last = 2; pick = Pick.Picture } }
            item { SettingRow("PIN", if (model.pinSet) "On" else "Off", Modifier.focusRequester(rows[3])) { last = 3; pick = if (model.pinSet) Pick.PinChoice else Pick.PinNew } }
            item { Spacer(Modifier.height(10.dp)); Text("FOR THIS TV", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            item { SettingRow("Screensaver after", screensaverText(model.screensaverMinutes), Modifier.focusRequester(rows[4])) { last = 4; pick = Pick.Saver } }
            item { SettingRow("Screensaver style", styleText(model.screensaverStyle), Modifier.focusRequester(rows[5])) { last = 5; pick = Pick.Style } }
            item { Text("Mirrie Dancers is a drifting aurora; Afterglow is a slow glow in the colours of the book's cover. While a book is playing, its cover and title drift through either. Playing keeps the TV awake either way.", color = Muted, fontSize = 12.sp) }
        }
    }
    when (pick) {
        Pick.View -> ChoicePanel("Library view", listOf("Grid", "List"), {
            model.setLibraryView(if (it == 1) "list" else "grid", model.gridColumns); pick = Pick.None
        }, { pick = Pick.None }, if (model.libraryView == "list") 1 else 0, "Grid shows covers; List shows a row for each book.")
        Pick.Columns -> ChoicePanel("Books per row", columnChoices.map { it.toString() }, {
            model.setLibraryView(model.libraryView, columnChoices[it]); pick = Pick.None
        }, { pick = Pick.None }, columnChoices.indexOf(model.gridColumns).coerceAtLeast(0), "How many covers fit across in Grid view.")
        Pick.Picture -> PicturePanel(model.avatar, { model.changeAvatar(it); pick = Pick.None }, { pick = Pick.None })
        Pick.PinChoice -> ChoicePanel("PIN", listOf("Change PIN", "Remove PIN"), {
            if (it == 0) pick = Pick.PinNew else { model.changePin(null); pick = Pick.None }
        }, { pick = Pick.None }, 0, "A PIN keeps other people in the house out of your books.")
        Pick.PinNew -> NewPinPanel({ model.changePin(it); pick = Pick.None }, { pick = Pick.None })
        Pick.Pin -> {}
        Pick.Saver -> ChoicePanel("Screensaver after", screensaverChoices.map { screensaverText(it) }, {
            model.chooseScreensaver(screensaverChoices[it]); pick = Pick.None
        }, { pick = Pick.None }, screensaverChoices.indexOf(model.screensaverMinutes).coerceAtLeast(0), "How long without a button press before it starts.")
        Pick.Style -> ChoicePanel("Screensaver style", listOf(styleText(0), styleText(1)), {
            model.chooseScreensaverStyle(it); pick = Pick.None
        }, { pick = Pick.None }, model.screensaverStyle, "What the screen shows while it is idle.")
        Pick.None -> {}
    }
    LaunchedEffect(pick == Pick.None) { if (pick == Pick.None) runCatching { rows[last].requestFocus() } }
}

@Composable
private fun SettingRow(label: String, value: String, modifier: Modifier = Modifier, picture: Int = 0, onClick: () -> Unit) {
    FocusSurface(onClick, modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("OK to choose", fontSize = 11.sp)
            }
            if (picture > 0) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(Avatars.of(picture)), null, Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape))
            else Text(value, fontSize = 16.sp)
        }
    }
}

/** Every picture to choose from; the current one is selected to start. */
@Composable
private fun PicturePanel(current: Int, onChoose: (Int) -> Unit, onClose: () -> Unit) {
    val start = remember { FocusRequester() }
    Panel("Your picture", onClose) {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            androidx.compose.foundation.lazy.grid.GridCells.Fixed(6), Modifier.heightIn(max = 340.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            gridItems((1..io.github.jhuebel.ingle.data.Account.AVATAR_COUNT).toList()) { n ->
                FocusSurface({ onChoose(n) }, if (n == current) Modifier.focusRequester(start) else Modifier) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(Avatars.of(n)), null, Modifier.fillMaxWidth().padding(4.dp).clip(androidx.compose.foundation.shape.CircleShape))
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { start.requestFocus() } }
}

/** Asks for four digits twice, so a slip of the finger does not lock anyone out. */
@Composable
private fun NewPinPanel(onSave: (String) -> Unit, onClose: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val problem = when {
        pin.isNotEmpty() && !io.github.jhuebel.ingle.data.Pins.isValid(pin) -> "A PIN is exactly four digits."
        again.isNotEmpty() && again != pin -> "The two PINs are not the same."
        else -> ""
    }
    Panel("Choose a PIN", onClose) {
        TvTextField("PIN (four digits)", pin, { pin = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), androidx.compose.ui.text.input.KeyboardType.NumberPassword, password = true, autoFocus = true)
        TvTextField("Type it again", again, { again = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), androidx.compose.ui.text.input.KeyboardType.NumberPassword, password = true)
        if (problem.isNotEmpty()) Text(problem, color = Gold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvButton("Save", { onSave(pin) }, enabled = io.github.jhuebel.ingle.data.Pins.isValid(pin) && pin == again)
            TvButton("Cancel", onClose)
        }
    }
}
