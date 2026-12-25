package io.github.jhuebel.homeshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.data.Account

/** Offered once after a user's first sign-in. Back keeps the picture chosen from their name. */
@Composable
fun AvatarScreen(onChoose: (Int?) -> Unit) {
    val first = remember { FocusRequester() }
    BackHandler { onChoose(null) }
    Column(Modifier.fillMaxSize().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Choose your picture", style = MaterialTheme.typography.headlineMedium)
        Text("You can change it later in Settings.", color = Muted)
        Spacer(Modifier.height(20.dp))
        LazyVerticalGrid(
            GridCells.Fixed(10), Modifier.widthIn(max = 1100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items((1..Account.AVATAR_COUNT).toList()) { n ->
                FocusSurface({ onChoose(n) }, if (n == 1) Modifier.focusRequester(first) else Modifier) {
                    Image(painterResource(Avatars.of(n)), null, Modifier.fillMaxWidth().padding(6.dp).clip(CircleShape))
                }
            }
        }
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}
