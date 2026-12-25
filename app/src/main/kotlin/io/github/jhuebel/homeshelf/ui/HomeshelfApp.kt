package io.github.jhuebel.homeshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.AppViewModel
import io.github.jhuebel.homeshelf.Screen

@Composable
fun HomeshelfApp(model: AppViewModel) {
    when (val screen = model.screen) {
        Screen.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Homeshelf", color = Amber, style = MaterialTheme.typography.displaySmall) }
        is Screen.SignIn -> {
            // Back returns to the saved users, when there are any
            if (model.users().isNotEmpty()) BackHandler { model.showUsers() }
            SignInScreen(screen, onSignIn = model::signIn)
        }
        is Screen.Users -> UsersScreen(screen.notice, model.users(), busy = model.busy,
            onChoose = model::choose, onAdd = model::showSignIn, onRemove = model::remove)
        is Screen.Pin -> {
            BackHandler { model.showUsers() }
            PinScreen(screen.user, onSubmit = { model.submitPin(screen.user, it) }, onCancel = model::showUsers)
        }
        Screen.Avatar -> AvatarScreen(onChoose = model::chooseAvatar)
        Screen.Home -> HomePlaceholder(model)
    }
}

/** Stands in until the home shelves are built. */
@Composable
private fun HomePlaceholder(model: AppViewModel) {
    val account = model.client.account
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    Column(Modifier.fillMaxSize().padding(64.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Text("Signed in as ${account?.username}", style = MaterialTheme.typography.displaySmall)
        Text("Your library will be here.", color = Muted)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TvButton("Switch user", model::switchUser, Modifier.focusRequester(first))
            TvButton("Sign out", model::signOut)
        }
    }
}
