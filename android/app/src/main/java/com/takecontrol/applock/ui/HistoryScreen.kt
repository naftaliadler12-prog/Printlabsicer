package com.takecontrol.applock.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takecontrol.applock.HistoryEntry
import com.takecontrol.applock.UiState
import com.takecontrol.applock.formatClock
import com.takecontrol.applock.formatDay
import com.takecontrol.applock.formatDuration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun HistoryScreen(ui: UiState) {
    val week = remember(ui.history) { weekBars(ui.history) }
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Insights", fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Total focus time", formatDuration(ui.totalFocusMs), Modifier.weight(1f))
                StatTile("Sessions", ui.history.size.toString(), Modifier.weight(1f))
                StatTile("Finished", ui.history.count { it.completed }.toString(), Modifier.weight(1f))
            }
        }
        item {
            Card3(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Last 7 days", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    val max = (week.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(60_000L)
                    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        week.forEach { (day, ms) ->
                            val frac by animateFloatAsState(ms.toFloat() / max, tween(600), label = "bar")
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(36.dp).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                                Box(
                                    Modifier.width(22.dp).height((84 * frac).coerceAtLeast(4f).dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (ms > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Text(day, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
        item { SectionTitle("All sessions", null) }
        if (ui.history.isEmpty()) {
            item { Text("No sessions yet. Your first one will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(ui.history, key = { it.id }) { SessionRow(it) }
        }
    }
}

@Composable
fun SessionRow(e: HistoryEntry) {
    Card3(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    e.goal?.takeIf { it.isNotBlank() } ?: e.labels.take(3).joinToString(", ").ifBlank { "Focus session" },
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${formatDay(e.startAt)} · ${formatClock(e.startAt)} · ${e.labels.size} ${if (e.labels.size == 1) "app" else "apps"}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatDuration(e.focusedMs), fontWeight = FontWeight.Bold)
                Text(
                    if (e.completed) "Completed" else "Ended early",
                    fontSize = 12.sp,
                    color = if (e.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun weekBars(history: List<HistoryEntry>): List<Pair<String, Long>> {
    val fmt = SimpleDateFormat("EEE", Locale.getDefault())
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    return (6 downTo 0).map { back ->
        val start = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -back) }
        val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val total = history.filter { it.startAt >= start.timeInMillis && it.startAt < end.timeInMillis }.sumOf { it.focusedMs }
        fmt.format(start.time).take(3) to total
    }
}
