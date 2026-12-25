package io.github.jhuebel.homeshelf

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.jhuebel.homeshelf.data.*
import io.github.jhuebel.homeshelf.ui.describe
import kotlinx.coroutines.launch

/** Where the app is. Each screen holds only what it needs to show. */
sealed interface Screen {
    object Loading : Screen
    /** [prefill] is set when an expired user signs in again. */
    class SignIn(val prefill: Account? = null, val notice: String = "") : Screen
    class Users(val notice: String = "") : Screen
    class Pin(val user: Account) : Screen
    object Avatar : Screen
    object Home : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val client = AbsClient(PrefsAccountStore(app))
    var screen: Screen by mutableStateOf(Screen.Loading)
        private set
    var busy by mutableStateOf(false)
        private set

    init { viewModelScope.launch { launch() } }

    private suspend fun launch() {
        screen = try {
            when (val r = client.restore()) {
                Restore.NoAccount -> Screen.SignIn()
                Restore.ChooseUser -> Screen.Users()
                is Restore.Locked -> Screen.Pin(r.account)
                is Restore.Opened -> Screen.Home
            }
        } catch (e: ApiError) {
            Screen.Users(describe(e))
        }
    }

    fun users() = client.listUsers()

    fun showUsers(notice: String = "") { screen = if (client.listUsers().isEmpty()) Screen.SignIn() else Screen.Users(notice) }
    fun showSignIn() { screen = Screen.SignIn() }

    /** Choose a saved user: a PIN-protected one is asked for the PIN first. */
    fun choose(user: SavedUser) {
        if (user.hasPin) { screen = Screen.Pin(user.account); return }
        viewModelScope.launch {
            busy = true
            try { client.activate(user.account.id, ""); screen = Screen.Home }
            catch (e: ApiError) { fail(user.account, e) }
            busy = false
        }
    }

    /** Returns null when the PIN was right, otherwise what to tell the user. */
    suspend fun submitPin(user: Account, pin: String): String? = try {
        client.activate(user.id, pin); screen = Screen.Home; null
    } catch (e: ApiError.Expired) { fail(user, e); null }
    catch (e: ApiError) { describe(e) }

    private fun fail(user: Account, e: ApiError) {
        screen = if (e is ApiError.Expired) Screen.SignIn(user, describe(e)) else Screen.Users(describe(e))
    }

    /** Returns null on success, otherwise what to tell the user. */
    suspend fun signIn(local: String, remote: String, user: String, password: String): String? = try {
        val known = client.listUsers().map { it.account.id }.toSet()
        val account = client.signIn(local, remote, user, password)
        screen = if (account.id in known) Screen.Home else Screen.Avatar
        null
    } catch (e: ApiError) { describe(e) }

    fun chooseAvatar(number: Int?) {
        viewModelScope.launch {
            if (number != null) runCatching { client.setAvatar(number) }
            screen = Screen.Home
        }
    }

    fun remove(user: SavedUser) {
        viewModelScope.launch {
            client.removeUser(user.account.id)
            showUsers()
        }
    }

    fun switchUser() = showUsers()

    fun signOut() {
        val current = client.account ?: return showUsers()
        remove(SavedUser(current, false, true))
    }
}
