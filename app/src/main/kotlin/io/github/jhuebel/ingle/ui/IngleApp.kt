package io.github.jhuebel.ingle.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.ingle.AppViewModel
import io.github.jhuebel.ingle.Screen

@Composable
fun IngleApp(model: AppViewModel) {
    IdleWatch()
    // the screen stays on while a book plays
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect { view.keepScreenOn = model.player.state == io.github.jhuebel.ingle.player.PlayState.Playing }
    Box(Modifier.fillMaxSize()) {
        Screens(model)
        // messages from anywhere in the app (errors, "not built yet") rise from the bottom for a few seconds
        if (model.toast.isNotEmpty() && !Idle.saving) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp)
                .background(Color(0xF0162338), RoundedCornerShape(14.dp)).border(2.dp, Gold, RoundedCornerShape(14.dp))
                .padding(horizontal = 32.dp, vertical = 16.dp)) {
                Text(model.toast, color = Cream, style = MaterialTheme.typography.titleLarge)
            }
        }
        model.confirmFinish?.let { yes ->
            ChoicePanel("Mark as finished?", listOf("Cancel", "Mark as finished"), { i -> model.confirmFinish = null; if (i == 1) yes() },
                { model.confirmFinish = null }, note = "Your place in the book will not be kept.")
        }
        model.confirmStartOver?.let { yes ->
            ChoicePanel("Start from the beginning?", listOf("Cancel", "Start from the beginning"), { i -> model.confirmStartOver = null; if (i == 1) yes() },
                { model.confirmStartOver = null }, note = "Your place in the book will not be kept.")
        }
        if (Idle.saving) { if (model.screensaverStyle == 0) Afterglow(model.nowPlaying) else MirrieDancers(model.nowPlaying) }
    }
}

@Composable
private fun Screens(model: AppViewModel) {
    when (val screen = model.screen) {
        Screen.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Ingle", color = Gold, style = MaterialTheme.typography.displaySmall) }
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
