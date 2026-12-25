package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import io.github.jhuebel.homeshelf.data.Books

/** A very blurry, darkened copy of a cover behind a screen. Stretching a 4 px picture makes the blur. */
@Composable
fun Wash(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        if (url != null) AsyncImage(url, null, Modifier.fillMaxSize().alpha(0.55f), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0xF2000000)))))
    }
}

/** A cover at its own shape inside a square, with how far through the book you are along the bottom. */
@Composable
fun Cover(url: String, size: Dp, mark: Books.Mark? = null, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        if (mark != null) ProgressMark(mark, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun ProgressMark(mark: Books.Mark, modifier: Modifier = Modifier) {
    if (mark.finished) {
        Box(modifier.padding(4.dp).size(22.dp).clip(CircleShape).background(Amber), contentAlignment = Alignment.Center) {
            Text("✓", color = Color.Black, fontSize = 14.sp)
        }
    } else {
        Box(modifier.fillMaxWidth().height(4.dp).background(Color(0x99000000))) {
            Box(Modifier.fillMaxWidth(mark.progress.coerceIn(0f, 1f)).fillMaxHeight().background(Amber))
        }
    }
}

/** An author's photo, or their initials when the server has none. */
@Composable
fun AuthorPhoto(url: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Panel), contentAlignment = Alignment.Center) {
        if (url != null) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(Books.initials(name), style = MaterialTheme.typography.headlineMedium, color = Muted, textAlign = TextAlign.Center)
    }
}

/** A tile: a picture with a name under it. */
@Composable
fun Tile(
    title: String, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
    picture: @Composable BoxScope.() -> Unit,
) {
    FocusSurface(onClick, modifier.width(size + 16.dp), onLongClick = onLongClick) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(size), contentAlignment = Alignment.Center, content = picture)
            Spacer(Modifier.height(6.dp))
            Text(title, maxLines = 2, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.height(30.dp))
        }
    }
}
