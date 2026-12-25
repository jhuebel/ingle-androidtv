package io.github.jhuebel.homeshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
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
        Screen.Main -> MainScaffold(model)
    }
}
