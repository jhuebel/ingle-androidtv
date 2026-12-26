package io.github.jhuebel.seilf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.seilf.AppViewModel

private val screensaverChoices = listOf(0, 1, 5, 15, 30)
private val columnChoices = listOf(4, 5, 6)

fun screensaverText(minutes: Int) = if (minutes <= 0) "Off" else if (minutes == 1) "1 minute" else "$minutes minutes"

private enum class Pick { None, View, Columns, Saver }

/**
 * Settings. The first section follows the signed-in user (how the library is laid out); the second
 * belongs to this TV and is shared by everyone who uses it. A row opens a short list of choices,
 * and a change is saved straight away.
 */
@Composable
fun SettingsScreen(model: AppViewModel) {
    var pick by remember { mutableStateOf(Pick.None) }
    val first = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 24.dp, top = 20.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(14.dp))
        LazyColumn(Modifier.widthIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("FOR " + (model.client.account?.username ?: "YOU").uppercase(), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            item { Row("Library view", if (model.libraryView == "list") "List" else "Grid", Modifier.focusRequester(first)) { pick = Pick.View } }
            item { Row("Books per row", model.gridColumns.toString()) { pick = Pick.Columns } }
            item { Spacer(Modifier.height(10.dp)); Text("FOR THIS TV", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            item { Row("Screensaver after", screensaverText(model.screensaverMinutes)) { pick = Pick.Saver } }
            item { Text("The screensaver is Mirrie Dancers. While a book is playing, its cover and title drift through it. Playing keeps the TV awake either way.", color = Muted, fontSize = 12.sp) }
        }
    }
    when (pick) {
        Pick.View -> ChoicePanel("Library view", listOf("Grid", "List"), {
            model.setLibraryView(if (it == 1) "list" else "grid", model.gridColumns); pick = Pick.None
        }, { pick = Pick.None }, if (model.libraryView == "list") 1 else 0, "Grid shows covers; List shows a row for each book.")
        Pick.Columns -> ChoicePanel("Books per row", columnChoices.map { it.toString() }, {
            model.setLibraryView(model.libraryView, columnChoices[it]); pick = Pick.None
        }, { pick = Pick.None }, columnChoices.indexOf(model.gridColumns).coerceAtLeast(0), "How many covers fit across in Grid view.")
        Pick.Saver -> ChoicePanel("Screensaver after", screensaverChoices.map { screensaverText(it) }, {
            model.chooseScreensaver(screensaverChoices[it]); pick = Pick.None
        }, { pick = Pick.None }, screensaverChoices.indexOf(model.screensaverMinutes).coerceAtLeast(0), "How long without a button press before it starts.")
        Pick.None -> {}
    }
    LaunchedEffect(pick == Pick.None) { if (pick == Pick.None) runCatching { first.requestFocus() } }
}

@Composable
private fun Row(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(onClick, modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("OK to choose", fontSize = 11.sp)
            }
            Text(value, fontSize = 16.sp)
        }
    }
}
