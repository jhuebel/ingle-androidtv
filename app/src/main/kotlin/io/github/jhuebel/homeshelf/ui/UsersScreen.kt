package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.data.SavedUser

/**
 * Saved users beside the brand panel, with Add user at the bottom. Hold OK (or press Menu) on a
 * user to remove them from this device; that only forgets their sign-in here.
 */
@Composable
fun UsersScreen(
    notice: String,
    users: List<SavedUser>,
    busy: Boolean,
    onChoose: (SavedUser) -> Unit,
    onAdd: () -> Unit,
    onRemove: (SavedUser) -> Unit,
) {
    var removing by remember { mutableStateOf<SavedUser?>(null) }
    val first = remember { FocusRequester() }

    Row(Modifier.fillMaxSize().padding(64.dp), horizontalArrangement = Arrangement.spacedBy(64.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Text("Homeshelf", style = MaterialTheme.typography.displayMedium, color = Amber)
            Text("Audiobookshelf on your TV", color = Muted)
        }
        if (removing != null) {
            ConfirmRemove(removing!!, Modifier.weight(1f).fillMaxHeight(),
                onConfirm = { onRemove(removing!!); removing = null }, onCancel = { removing = null })
        } else {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Text("Who is listening?", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(20.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(12.dp), modifier = Modifier.weight(1f, fill = false)) {
                    items(users, key = { it.account.id }) { user ->
                        UserRow(
                            painter = Avatars.of(user.account.avatarNumber), title = user.account.username,
                            subtitle = describe(user), enabled = !busy,
                            onClick = { onChoose(user) }, onLongClick = { removing = user },
                            modifier = (if (user == users.first()) Modifier.focusRequester(first) else Modifier)
                                .onKeyEvent { e ->
                                    if (e.key == Key.Menu && e.type == KeyEventType.KeyUp) { removing = user; true } else false
                                },
                        )
                    }
                    item {
                        UserRow(Avatars.addUser, "Add user", "", enabled = !busy, onClick = onAdd, onLongClick = null,
                            modifier = if (users.isEmpty()) Modifier.focusRequester(first) else Modifier)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(notice.ifEmpty { if (users.isEmpty()) "" else "Hold OK, or press Menu, on a user to remove them" },
                    color = if (notice.isEmpty()) Muted else Amber)
            }
        }
    }
    LaunchedEffect(removing == null) { if (removing == null) runCatching { first.requestFocus() } }
}

private fun describe(user: SavedUser): String {
    val server = user.account.remoteUrl.ifEmpty { user.account.localUrl }.removePrefix("https://").removePrefix("http://")
    val parts = listOfNotNull(if (user.current) "Signed in" else null, if (user.hasPin) "PIN" else null, server)
    return parts.joinToString("  -  ")
}

@Composable
private fun UserRow(
    painter: Int, title: String, subtitle: String, enabled: Boolean,
    onClick: () -> Unit, onLongClick: (() -> Unit)?, modifier: Modifier = Modifier,
) {
    FocusSurface(onClick, modifier.fillMaxWidth(), onLongClick = onLongClick, enabled = enabled) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Image(painterResource(painter), null, Modifier.size(64.dp).clip(CircleShape))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ConfirmRemove(user: SavedUser, modifier: Modifier, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val cancel = remember { FocusRequester() }
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text("Remove ${user.account.username}?", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text("This only forgets their sign-in on this device. Nothing is deleted on the server and their progress is kept.", color = Muted)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TvButton("Cancel", onCancel, Modifier.focusRequester(cancel))
            TvButton("Remove", onConfirm)
        }
    }
    androidx.activity.compose.BackHandler(onBack = onCancel)
    LaunchedEffect(Unit) { cancel.requestFocus() }
}
