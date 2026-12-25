package io.github.jhuebel.homeshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import io.github.jhuebel.homeshelf.AppViewModel

/** The signed-in app: a sidebar that opens with Left, and the screen on top of the back stack. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MainScaffold(model: AppViewModel) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    var pickingLibrary by remember { mutableStateOf(false) }
    val open = drawer.currentValue == DrawerValue.Open
    BackHandler(open) { drawer.setValue(DrawerValue.Closed) }
    BackHandler(!open && model.stack.size > 1) { model.back() }

    ModalNavigationDrawer(
        drawerState = drawer,
        scrimBrush = Brush.horizontalGradient(listOf(Color(0xE6000000), Color(0x00000000))),
        drawerContent = { value ->
            val expanded = value == DrawerValue.Open
            Column(
                Modifier.fillMaxHeight().background(Color(0xFF0D0B08)).padding(horizontal = 10.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                fun go(route: Route) { model.goTo(route); drawer.setValue(DrawerValue.Closed) }
                // opening the sidebar lands on the current page, not on whatever is level with the tile you left
                val here = remember { FocusRequester() }
                LaunchedEffect(expanded) { if (expanded) runCatching { here.requestFocus() } }
                fun Modifier.ifHere(selected: Boolean) = if (selected) focusRequester(here) else this
                val current = model.route
                if (model.libraries.size > 1) {
                    Item("▾", model.libraryName, expanded, false) { pickingLibrary = !pickingLibrary }
                    if (pickingLibrary && expanded) model.libraries.forEach { lib ->
                        Item("", "   " + lib.name, true, lib.id == model.libraryId) { model.selectLibrary(lib.id); pickingLibrary = false; drawer.setValue(DrawerValue.Closed) }
                    }
                }
                Item("⌂", "Home", expanded, current == Route.Home, Modifier.ifHere(current == Route.Home)) { go(Route.Home) }
                Item("▤", "All books", expanded, (current as? Route.Grid)?.title == "All books", Modifier.ifHere((current as? Route.Grid)?.title == "All books")) { go(Route.Grid(GridKind.Books, "All books")) }
                Item("≡", "Series", expanded, (current as? Route.Grid)?.kind == GridKind.Series, Modifier.ifHere((current as? Route.Grid)?.kind == GridKind.Series)) { go(Route.Grid(GridKind.Series, "Series")) }
                Item("☻", "Authors", expanded, (current as? Route.Grid)?.kind == GridKind.Authors, Modifier.ifHere((current as? Route.Grid)?.kind == GridKind.Authors)) { go(Route.Grid(GridKind.Authors, "Authors")) }
                Item("▣", "Collections", expanded, (current as? Route.Grid)?.kind == GridKind.Collections, Modifier.ifHere((current as? Route.Grid)?.kind == GridKind.Collections)) { go(Route.Grid(GridKind.Collections, "Collections")) }
                Item("⌕", "Search", expanded, current == Route.Search, Modifier.ifHere(current == Route.Search)) { go(Route.Search) }
                Spacer(Modifier.height(8.dp))
                if (expanded) Text(model.client.account?.username.orEmpty(), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp))
                Item("♪", "Your stats", expanded, current == Route.Stats, Modifier.ifHere(current == Route.Stats)) { go(Route.Stats) }
                Item("⚙", "Settings", expanded, current == Route.Settings, Modifier.ifHere(current == Route.Settings)) { go(Route.Settings) }
                Item("⇄", "Switch user", expanded, false) { model.switchUser() }
                Item("✕", "Sign out", expanded, false) { model.signOut() }
            }
        },
    ) {
        Box(Modifier.fillMaxSize().padding(start = 80.dp)) { RouteContent(model) }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NavigationDrawerScope.Item(
    glyph: String, label: String, expanded: Boolean, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    NavigationDrawerItem(
        selected = selected, onClick = onClick,
        modifier = modifier.height(40.dp),
        leadingContent = { Text(glyph, fontSize = 16.sp) },
    ) { Text(label, fontSize = 15.sp, maxLines = 1) }
}

@Composable
fun RouteContent(model: AppViewModel) {
    when (val route = model.route) {
        Route.Home -> HomeScreen(model)
        is Route.Grid -> GridScreen(model, route)
        is Route.Detail -> DetailScreen(model, route.itemId)
        Route.Search -> SearchScreen(model)
        else -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Coming soon: ${route::class.simpleName}", color = Muted) }
    }
}
