package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.ingle.AppViewModel
import io.github.jhuebel.ingle.data.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Listening stats kept by Audiobookshelf for the signed-in user, whatever app the listening was
 * done in: a streak and totals on the left; the last seven days, the week's figures and the
 * recent sessions on the right.
 */
@Composable
fun StatsScreen(model: AppViewModel) {
    var stats by remember { mutableStateOf<ListeningStats?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try { stats = model.api.listeningStats() } catch (e: ApiError) { error = describe(e) }
    }
    val s = stats
    if (s == null) {
        Box(Modifier.fillMaxSize().padding(32.dp)) { Text(error.ifEmpty { "Loading..." }, color = if (error.isEmpty()) Muted else Gold) }
        return
    }
    val today = LocalDate.now()
    val week = remember(s) { StatsMath.week(s.days, today) }
    val streak = StatsMath.streak(s.days, today)
    val best = week.maxOf { it.minutes }
    val first = remember { FocusRequester() }

    Row(Modifier.fillMaxSize().padding(start = 32.dp, end = 24.dp, top = 20.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.width(230.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(30.dp))
            Text("YOUR STATS", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(streak.toString(), color = Gold, fontSize = 96.sp, fontWeight = FontWeight.Bold)
            Text(if (streak == 1) "day in a row" else "days in a row", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(28.dp))
            Total("days listened", StatsMath.daysListened(s.days).toString())
            Total("total time", StatsMath.hoursAndMinutes(((s.totalTime + 30) / 60).toInt()))
            Total("books", s.items.size.toString())
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Column {
                Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    week.forEach { day ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            if (day.minutes > 0) Text(day.minutes.toString(), fontSize = 11.sp, color = Muted)
                            val frac = if (best > 0) day.minutes / best.toFloat() else 0f
                            Box(
                                Modifier.fillMaxWidth(0.7f).height((84 * frac).coerceAtLeast(if (day.minutes > 0) 8f else 3f).dp)
                                    .clip(RoundedCornerShape(4.dp)).background(if (day.today) Gold else if (day.minutes > 0) Cream.copy(alpha = 0.85f) else Panel),
                            )
                            Text(day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), fontSize = 11.sp, color = if (day.today) Gold else Muted)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("This week", StatsMath.hoursAndMinutes(week.sumOf { it.minutes }), Modifier.weight(1f))
                    Tile("Daily average", StatsMath.hoursAndMinutes(StatsMath.average(week)), Modifier.weight(1f))
                    Tile("Best day", StatsMath.hoursAndMinutes(best), Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Text("Recent sessions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (s.recentSessions.isEmpty()) item { Text("Nothing listened to yet.", color = Muted) }
            items(s.recentSessions.take(8).size) { i ->
                val session = s.recentSessions[i]
                FocusSurface({ if (session.libraryItemId.isNotEmpty()) model.open(Route.Detail(session.libraryItemId)) },
                    Modifier.fillMaxWidth().let { if (i == 0) it.focusRequester(first) else it }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(session.displayTitle, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(session.displayAuthor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(StatsMath.hoursAndMinutes(((session.timeListening + 30) / 60).toInt()), fontSize = 13.sp)
                            Text(whenText(session.updatedAt, today), fontSize = 12.sp)
                        }
                    }
                }
            }
            }
        }
    }
    LaunchedEffect(s.recentSessions.isNotEmpty()) { if (s.recentSessions.isNotEmpty()) runCatching { first.requestFocus() } }
}

private fun whenText(updatedAt: Long, today: LocalDate): String {
    if (updatedAt <= 0) return ""
    val d = Instant.ofEpochMilli(updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (d) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth
    }
}

@Composable
private fun Total(label: String, value: String) {
    Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun Tile(caption: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Panel).padding(12.dp)) {
        Text(caption, color = Muted, fontSize = 12.sp)
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
