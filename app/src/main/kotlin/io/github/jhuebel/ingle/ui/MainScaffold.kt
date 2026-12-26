package io.github.jhuebel.ingle.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.jhuebel.ingle.AppViewModel
import io.github.jhuebel.ingle.R

/**
 * The signed-in app: the screen on top of the back stack, and a sidebar that slides in over it
 * when Left is pressed at the left edge of a screen. Right or Back closes it.
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun MainScaffold(model: AppViewModel) {
    // the player takes the whole screen, with no sidebar
    if (model.route == Route.Player) {
        BackHandler(false) {}
        PlayerScreen(model)
    } else Browsing(model)
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun Browsing(model: AppViewModel) {
    var open by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    BackHandler(open) { open = false }
    BackHandler(!open && model.stack.size > 1) { model.back() }

    // after the sidebar closes, put focus back where it was on the screen
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (!open && wasOpen) { kotlinx.coroutines.delay(60); runCatching { focus.moveFocus(FocusDirection.Enter) } }
        wasOpen = open
    }

    Box(
        Modifier.fillMaxSize().onKeyEvent { event ->
            // a Left the screen could not use (no tile further left) opens the sidebar
            if (!open && event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                if (!focus.moveFocus(FocusDirection.Left)) open = true
                true
            } else false
        },
    ) {
        // the screen sits beside a slim rail of icons, a hint that the sidebar is there
        Column(Modifier.fillMaxSize().padding(start = RailWidth)) {
            Box(Modifier.weight(1f).fillMaxWidth().focusGroup()) { RouteContent(model) }
            if (model.player.active) MiniPlayer(model)
        }
        Box(Modifier.align(Alignment.CenterStart)) { Sidebar(model, rail = true) {} }
        AnimatedVisibility(open, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            Box(Modifier.fillMaxSize().background(Color(0x8C05090F)))
        }
        AnimatedVisibility(
            open,
            enter = slideInHorizontally(tween(180)) { -it },
            exit = slideOutHorizontally(tween(140)) { -it },
        ) { Sidebar(model, rail = false) { open = false } }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Sidebar(model: AppViewModel, rail: Boolean, close: () -> Unit) {
    var pickingLibrary by remember { mutableStateOf(false) }
    val here = remember { FocusRequester() }
    fun go(route: Route) { model.goTo(route); close() }
    val current = model.route
    val grid = current as? Route.Grid
    val isHome = current == Route.Home
    val isAll = grid?.title == "All books"
    val isSeries = grid?.kind == GridKind.Series
    val isAuthors = grid?.kind == GridKind.Authors
    val isCollections = grid?.kind == GridKind.Collections
    val isSearch = current == Route.Search
    val isStats = current == Route.Stats
    val isSettings = current == Route.Settings
    // opening lands on the current page; on a page with no entry (a book's details, say) on Home
    val onEntry = isHome || isAll || isSeries || isAuthors || isCollections || isSearch || isStats || isSettings
    fun Modifier.ifHere(selected: Boolean) = if (selected && !rail) focusRequester(here) else this
    if (!rail) LaunchedEffect(Unit) { runCatching { here.requestFocus() } }

    CompositionLocalProvider(LocalRail provides rail) {
    Column(
        Modifier.width(if (rail) RailWidth else 270.dp).fillMaxHeight().background(SidebarBg)
            .onPreviewKeyEvent { e ->
                // keep focus in the sidebar: Right closes it, Left does nothing
                if (rail) false
                else if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionRight) { close(); true }
                else e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        if (model.libraries.size > 1) {
            Item(R.drawable.nav_library, R.drawable.nav_library_acc, model.libraryName, false, chevron = true) { pickingLibrary = !pickingLibrary }
            if (pickingLibrary) model.libraries.forEach { lib ->
                Item(null, null, lib.name, false, marker = lib.id == model.libraryId, indent = true) {
                    model.selectLibrary(lib.id); pickingLibrary = false; close()
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        if (model.player.active) Item(R.drawable.nav_playing, R.drawable.nav_playing_acc, "Now playing", false) { model.open(Route.Player); close() }
        Item(R.drawable.nav_home, R.drawable.nav_home_acc, "Home", isHome, Modifier.ifHere(isHome || !onEntry)) { go(Route.Home) }
        Item(R.drawable.nav_books, R.drawable.nav_books_acc, "All books", isAll, Modifier.ifHere(isAll)) { go(Route.Grid(GridKind.Books, "All books")) }
        Item(R.drawable.nav_series, R.drawable.nav_series_acc, "Series", isSeries, Modifier.ifHere(isSeries)) { go(Route.Grid(GridKind.Series, "Series")) }
        Item(R.drawable.nav_authors, R.drawable.nav_authors_acc, "Authors", isAuthors, Modifier.ifHere(isAuthors)) { go(Route.Grid(GridKind.Authors, "Authors")) }
        Item(R.drawable.nav_collections, R.drawable.nav_collections_acc, "Collections", isCollections, Modifier.ifHere(isCollections)) { go(Route.Grid(GridKind.Collections, "Collections")) }
        Item(R.drawable.nav_search, R.drawable.nav_search_acc, "Search", isSearch, Modifier.ifHere(isSearch)) { go(Route.Search) }
        Spacer(Modifier.height(10.dp))
        // kept (but invisible) in the rail so the icons line up with the open sidebar
        Text(model.client.account?.username.orEmpty().ifEmpty { " " }, color = if (rail) Color.Transparent else Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 18.dp, bottom = 2.dp))
        Item(R.drawable.nav_stats, R.drawable.nav_stats_acc, "Your stats", isStats, Modifier.ifHere(isStats)) { go(Route.Stats) }
        Item(R.drawable.nav_settings, R.drawable.nav_settings_acc, "Settings", isSettings, Modifier.ifHere(isSettings)) { go(Route.Settings) }
        Item(R.drawable.nav_switch, R.drawable.nav_switch_acc, "Switch user", false) { model.switchUser() }
        Item(R.drawable.nav_signout, R.drawable.nav_signout_acc, "Sign out", false) { model.signOut() }
    }
    }
}

private val RailWidth = 72.dp
/** True while the sidebar is drawn as the slim icon rail: icons only, nothing focusable. */
private val LocalRail = compositionLocalOf { false }

/** A line icon drawn from two tinted layers: the main strokes and the accent strokes. */
@Composable
fun NavIcon(base: Int, accent: Int, main: Color, accentColor: Color, size: Dp = 22.dp) {
    Box(Modifier.size(size)) {
        Image(painterResource(base), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(main))
        Image(painterResource(accent), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(accentColor))
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Item(
    icon: Int?, accent: Int?, label: String, selected: Boolean, modifier: Modifier = Modifier,
    chevron: Boolean = false, marker: Boolean = false, indent: Boolean = false, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    if (LocalRail.current) {
        Box(Modifier.fillMaxWidth().height(40.dp), Alignment.Center) {
            if (icon != null && accent != null) {
                val dim = if (selected) Gold else Cream.copy(alpha = 0.7f)
                NavIcon(icon, accent, dim, Gold.copy(alpha = if (selected) 1f else 0.7f))
            }
        }
        return
    }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(40.dp).onFocusChanged { focused = it.isFocused || it.hasFocus },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(20.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, contentColor = Cream,
            focusedContainerColor = Gold, focusedContentColor = Night,
            pressedContainerColor = Gold, pressedContentColor = Night,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        val main = if (focused) Night else if (selected) Gold else Cream
        val acc = if (focused) Night else Gold
        Row(Modifier.fillMaxSize().padding(start = if (indent) 40.dp else 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null && accent != null) {
                NavIcon(icon, accent, main, acc)
                Spacer(Modifier.width(14.dp))
            } else {
                Box(Modifier.size(8.dp).background(if (marker) (if (focused) Night else Gold) else Color.Transparent, CircleShape))
                Spacer(Modifier.width(12.dp))
            }
            Text(label, color = main, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
            if (chevron) NavIcon(R.drawable.nav_chevron, R.drawable.nav_chevron_acc, main, main, 18.dp)
        }
    }
}

@Composable
fun RouteContent(model: AppViewModel) {
    when (val route = model.route) {
        Route.Home -> HomeScreen(model)
        is Route.Grid -> GridScreen(model, route)
        is Route.Detail -> DetailScreen(model, route.itemId)
        Route.Search -> SearchScreen(model)
        Route.Stats -> StatsScreen(model)
        Route.Settings -> SettingsScreen(model)
        else -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Coming soon: ${route::class.simpleName}", color = Muted) }
    }
}
