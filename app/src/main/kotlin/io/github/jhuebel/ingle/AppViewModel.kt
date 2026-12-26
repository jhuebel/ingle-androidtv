package io.github.jhuebel.ingle

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.jhuebel.ingle.data.*
import io.github.jhuebel.ingle.ui.GridKind
import io.github.jhuebel.ingle.ui.Route
import io.github.jhuebel.ingle.ui.describe
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.launch

/** Where the app is. Each screen holds only what it needs to show. */
sealed interface Screen {
    object Loading : Screen
    /** [prefill] is set when an expired user signs in again. */
    class SignIn(val prefill: Account? = null, val notice: String = "") : Screen
    class Users(val notice: String = "") : Screen
    class Pin(val user: Account) : Screen
    object Avatar : Screen
    /** Signed in: the sidebar and whichever [Route] is on top of the back stack. */
    object Main : Screen
}

/** The book that is loaded, for the screensaver to show. */
class NowPlaying(val title: String, val coverUrl: String, val chapter: String, val left: String)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val nowPlaying: NowPlaying?
        get() = player.book?.takeIf { player.active }?.let {
            NowPlaying(it.title, it.coverUrl, player.chapterTitle, Books.durationText((player.duration - player.time).coerceAtLeast(0.0)) + " left")
        }

    val client = AbsClient(PrefsAccountStore(app))
    var screen: Screen by mutableStateOf(Screen.Loading)
        private set
    var busy by mutableStateOf(false)
        private set

    /** Settings that belong to this TV and are shared by everyone who uses it. */
    private val devicePrefs = app.getSharedPreferences("device", android.content.Context.MODE_PRIVATE)
    var screensaverMinutes by androidx.compose.runtime.mutableIntStateOf(devicePrefs.getInt("screensaverMinutes", 5))
        private set

    /** 0 is Afterglow, 1 is Mirrie Dancers. */
    var screensaverStyle by androidx.compose.runtime.mutableIntStateOf(devicePrefs.getInt("screensaverStyle", 1))
        private set

    fun chooseScreensaverStyle(style: Int) {
        screensaverStyle = style
        devicePrefs.edit().putInt("screensaverStyle", style).apply()
    }

    fun chooseScreensaver(minutes: Int) {
        screensaverMinutes = minutes
        devicePrefs.edit().putInt("screensaverMinutes", minutes).apply()
        applyScreensaver()
    }

    private fun applyScreensaver() {
        // a delay given for testing (an intent extra) wins over the saved one
        if (!io.github.jhuebel.ingle.ui.Idle.delayFixed) io.github.jhuebel.ingle.ui.Idle.afterMs = if (screensaverMinutes <= 0) Long.MAX_VALUE else screensaverMinutes * 60_000L
    }

    init { applyScreensaver(); viewModelScope.launch { launch() } }

    private suspend fun launch() {
        screen = try {
            when (val r = client.restore()) {
                Restore.NoAccount -> Screen.SignIn()
                Restore.ChooseUser -> Screen.Users()
                is Restore.Locked -> Screen.Pin(r.account)
                is Restore.Opened -> { enterMain(); Screen.Main }
            }
        } catch (e: ApiError) {
            Screen.Users(describe(e))
        }
    }

    // ---- signed in

    val api = LibraryApi(client)
    val player = io.github.jhuebel.ingle.player.PlayerController(app, client, api, viewModelScope)
    val stack = mutableStateListOf<Route>()
    var libraries by mutableStateOf<List<Library>>(emptyList())
        private set
    var libraryId by mutableStateOf("")
        private set
    var marks by mutableStateOf<Map<String, Books.Mark>>(emptyMap())
        private set
    var loadError by mutableStateOf("")
        private set

    val route: Route get() = stack.lastOrNull() ?: Route.Home
    val libraryName get() = libraries.firstOrNull { it.id == libraryId }?.name.orEmpty()

    private fun enterMain() {
        player.discard()
        stack.clear(); stack.add(Route.Home)
        libraries = emptyList(); libraryId = ""; marks = emptyMap(); loadError = ""
        client.account?.let { libraryView = it.libraryView; gridColumns = it.gridColumns; avatar = it.avatarNumber; pinSet = Pins.hasPin(it) }
        screen = Screen.Main
        viewModelScope.launch { loadLibraries() }
    }

    private suspend fun loadLibraries() {
        try {
            libraries = api.libraries()
            val saved = client.account?.libraryId.orEmpty()
            libraryId = (libraries.firstOrNull { it.id == saved } ?: libraries.firstOrNull())?.id.orEmpty()
            loadError = if (libraries.isEmpty()) "No book library is available to this user." else ""
            refreshMarks()
        } catch (e: ApiError) { loadError = describe(e) }
    }

    fun selectLibrary(id: String) {
        if (id == libraryId) return
        libraryId = id
        viewModelScope.launch { runCatching { client.updateAccount { it.copy(libraryId = id) } } }
        stack.clear(); stack.add(Route.Home)
    }

    /** How far through each book the user is, for the marks on covers. Failing quietly is fine: covers just show no mark. */
    fun refreshMarks() { viewModelScope.launch { runCatching { api.marks() }.onSuccess { marks = it } } }

    /** How the library is laid out for the current user; changed in Settings. */
    var libraryView by mutableStateOf("grid")
        private set
    var gridColumns by mutableStateOf(6)
        private set

    fun setLibraryView(view: String, columns: Int) {
        libraryView = view; gridColumns = columns
        viewModelScope.launch { runCatching { client.updateAccount { it.copy(libraryView = view, gridColumns = columns) } } }
    }

    /** The signed-in user's picture and whether they have a PIN; changed in Settings. */
    var avatar by androidx.compose.runtime.mutableIntStateOf(1)
        private set
    var pinSet by mutableStateOf(false)
        private set

    fun changeAvatar(number: Int) {
        avatar = number
        viewModelScope.launch { runCatching { client.setAvatar(number) } }
    }

    /** [pin] null removes the PIN. */
    fun changePin(pin: String?) {
        pinSet = pin != null
        viewModelScope.launch { runCatching { client.updateAccount { if (pin == null) Pins.withoutPin(it) else Pins.withPin(it, pin) } } }
        showToast(if (pin == null) "PIN removed" else "PIN saved")
    }

    /** A short message shown over the current screen, such as a failed request. */
    var toast by mutableStateOf("")
        private set
    fun showToast(text: String) { toast = text; viewModelScope.launch { kotlinx.coroutines.delay(4000); if (toast == text) toast = "" } }

    /** Set while the "Mark as finished?" question is up: what to do if the answer is yes. */
    var confirmFinish by mutableStateOf<(() -> Unit)?>(null)

    /** Set while the "Start from the beginning?" question is up: what to do if the answer is yes. */
    var confirmStartOver by mutableStateOf<(() -> Unit)?>(null)

    /** Run a server request, telling the user in plain words if it fails. */
    fun <T> attempt(block: suspend () -> T, then: (T) -> Unit = {}) {
        viewModelScope.launch { try { then(block()) } catch (e: ApiError) { showToast(describe(e)) } }
    }

    /** Do what a book option says. Playing is handled by [play]. */
    fun perform(bookId: String, action: Books.Action, refresh: () -> Unit = {}) {
        when (action) {
            // starting over replaces the place you had in the book, so it asks first
            is Books.Action.Play -> if (action.icon == Books.Icon.RESTART) confirmStartOver = { play(bookId, 0.0) } else play(bookId, action.from)
            is Books.Action.GoSeries -> open(Route.Grid(GridKind.Books, action.name, "sequence", Books.filterValue("series", action.id), seriesName = action.name))
            is Books.Action.GoAuthor -> open(Route.Grid(GridKind.Books, action.name, filter = Books.filterValue("authors", action.id)))
            // finishing drops your place in the book, so it asks first
            is Books.Action.MarkFinished -> confirmFinish = { markProgress(bookId, "Marked as finished", refresh) { api.markFinished(bookId) } }
            is Books.Action.MarkNotStarted -> markProgress(bookId, "Marked as not started", refresh) { api.markNotStarted(bookId) }
            is Books.Action.AddToContinue -> markProgress(bookId, "Added to Continue Listening", refresh) { api.addToContinue(bookId) }
        }
    }

    /**
     * Change a book's saved progress. A book that is playing would save its position again straight
     * after and undo the change, so it is stopped first.
     */
    private fun markProgress(bookId: String, done: String, refresh: () -> Unit, change: suspend () -> Unit) {
        val stopped = if (player.book?.itemId == bookId && player.active) player.stop() else null
        attempt({ stopped?.join(); change() }) { showToast(done); refreshMarks(); refresh() }
    }

    /** Start (or resume) a book. [from] is null to continue where the server left off. */
    fun play(bookId: String, from: Double?) {
        // the book that is already playing just comes back on screen
        if (from == null && player.book?.itemId == bookId && player.active) { if (route != Route.Player) open(Route.Player); return }
        player.start(bookId, from)
        if (route != Route.Player) open(Route.Player)
    }

    /** Stop the book and leave the player screen. */
    fun stopPlaying() { player.stop(); back(); viewModelScope.launch { refreshMarks() } }

    fun open(route: Route) { stack.add(route) }
    fun back(): Boolean {
        if (stack.size <= 1) return false
        val leaving = stack.removeAt(stack.lastIndex)
        if (leaving == Route.Player) {
            // a book that has ended or failed is done with; one still playing carries on
            if (!player.active) player.stop()
            viewModelScope.launch { refreshMarks() }
        }
        return true
    }
    /** Go to a top-level place from the sidebar, replacing what was open. */
    fun goTo(route: Route) { stack.clear(); stack.add(Route.Home); if (route != Route.Home) stack.add(route) }

    fun users() = client.listUsers()

    fun showUsers(notice: String = "") { screen = if (client.listUsers().isEmpty()) Screen.SignIn() else Screen.Users(notice) }
    fun showSignIn() { screen = Screen.SignIn() }

    /** Choose a saved user: a PIN-protected one is asked for the PIN first. */
    fun choose(user: SavedUser) {
        if (user.hasPin) { screen = Screen.Pin(user.account); return }
        viewModelScope.launch {
            busy = true
            try { client.activate(user.account.id, ""); enterMain() }
            catch (e: ApiError) { fail(user.account, e) }
            busy = false
        }
    }

    /** Returns null when the PIN was right, otherwise what to tell the user. */
    suspend fun submitPin(user: Account, pin: String): String? = try {
        client.activate(user.id, pin); enterMain(); null
    } catch (e: ApiError.Expired) { fail(user, e); null }
    catch (e: ApiError) { describe(e) }

    private fun fail(user: Account, e: ApiError) {
        screen = if (e is ApiError.Expired) Screen.SignIn(user, describe(e)) else Screen.Users(describe(e))
    }

    /** Returns null on success, otherwise what to tell the user. */
    suspend fun signIn(local: String, remote: String, user: String, password: String): String? = try {
        val known = client.listUsers().map { it.account.id }.toSet()
        val account = client.signIn(local, remote, user, password)
        if (account.id in known) enterMain() else screen = Screen.Avatar
        null
    } catch (e: ApiError) { describe(e) }

    fun chooseAvatar(number: Int?) {
        viewModelScope.launch {
            if (number != null) runCatching { client.setAvatar(number) }
            enterMain()
        }
    }

    fun remove(user: SavedUser) {
        viewModelScope.launch {
            player.stop().join()
            client.removeUser(user.account.id)
            showUsers()
        }
    }

    fun switchUser() { player.stop(); showUsers() }

    fun signOut() {
        val current = client.account ?: return showUsers()
        remove(SavedUser(current, false, true))
    }
}
