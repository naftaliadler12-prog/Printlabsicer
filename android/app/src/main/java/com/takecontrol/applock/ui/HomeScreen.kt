package com.takecontrol.applock.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takecontrol.applock.MainViewModel
import com.takecontrol.applock.UiState
import com.takecontrol.applock.formatClock
import com.takecontrol.applock.formatCountdown
import com.takecontrol.applock.formatDuration

@Composable
fun HomeScreen(
    ui: UiState,
    vm: MainViewModel,
    onStartSession: () -> Unit,
    onSeeHistory: () -> Unit,
    onSettings: () -> Unit,
    onEnableAccess: () -> Unit,
) {
    var confirmStop by remember { mutableStateOf(false) }
    val active = ui.active
    val lockedPkgs = active?.packages ?: emptySet()
    val available = remember(ui.apps, lockedPkgs) { ui.apps.filter { it.packageName !in lockedPkgs } }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Take control", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("AppLock", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
                IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Settings") }
            }
        }

        if (!ui.accessibilityOn) {
            item { PermissionBanner(onEnableAccess) }
        }

        item {
            AnimatedContent(
                targetState = active != null,
                transitionSpec = { (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut() },
                label = "hero",
            ) { isActive ->
                if (isActive && active != null) {
                    ActiveHero(
                        remainingMs = ui.remainingMs,
                        plannedMs = active.plannedMs,
                        lockedCount = active.packages.size,
                        goal = active.goal,
                        onStop = { confirmStop = true },
                    )
                } else {
                    IdleHero(onStartSession)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Total focus", formatDuration(ui.totalFocusMs), Modifier.weight(1f))
                StatTile("Today", formatDuration(ui.todayFocusMs), Modifier.weight(1f))
                StatTile("Sessions", ui.history.size.toString(), Modifier.weight(1f))
            }
        }

        if (active != null) {
            item { SectionTitle("Locked now", "${active.packages.size}") }
            item {
                val lockedApps = ui.apps.filter { it.packageName in lockedPkgs }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(lockedApps, key = { it.packageName }) { a ->
                        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                AppIcon(a.packageName, Modifier.size(52.dp))
                                Box(
                                    Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                            }
                            Text(a.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(
                "Available",
                if (active != null) "${available.size} apps still usable" else "${ui.apps.size} apps",
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(available.take(40), key = { it.packageName }) { a ->
                    AppIcon(a.packageName, Modifier.size(46.dp))
                }
            }
            Text(
                "Phone and emergency calling are never locked.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        item { SectionTitle("Previous sessions", null, "See all", onSeeHistory) }
        if (ui.history.isEmpty()) {
            item {
                Text(
                    "Your finished focus sessions will show up here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(ui.history.take(3), key = { it.id }) { SessionRow(it) }
        }
    }

    if (confirmStop && active != null) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("End this session?") },
            text = { Text("Your apps will unlock right away. You still have ${formatDuration(ui.remainingMs)} left. You've got this.") },
            confirmButton = { TextButton({ confirmStop = false; vm.stopLock() }) { Text("End session") } },
            dismissButton = { TextButton({ confirmStop = false }) { Text("Keep focusing") } },
        )
    }
}

@Composable
private fun ActiveHero(remainingMs: Long, plannedMs: Long, lockedCount: Int, goal: String?, onStop: () -> Unit) {
    val progress = if (plannedMs > 0) remainingMs.toFloat() / plannedMs else 0f
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(heroBrush(isDark())).padding(22.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PulseDot()
                Spacer(Modifier.width(8.dp))
                Text("FOCUS SESSION ACTIVE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(18.dp))
            CountdownRing(progress, Modifier.size(230.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatCountdown(remainingMs), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                    Text("remaining", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (!goal.isNullOrBlank()) {
                Text(goal, color = Color.White, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
            }
            Text(
                "$lockedCount ${if (lockedCount == 1) "app" else "apps"} locked · unlocks at ${formatClock(System.currentTimeMillis() + remainingMs)}",
                color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(18.dp))
            OutlinedButton(
                onClick = onStop,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Rounded.Stop, null)
                Spacer(Modifier.width(8.dp))
                Text("End session", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun IdleHero(onStart: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(heroBrush(isDark())).padding(24.dp),
    ) {
        Column {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Shield, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.height(16.dp))
            Text("Ready to focus?", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(
                "Pick the apps that pull you away and lock them for a while. Everything else, including emergency calls, stays available.",
                color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onStart,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BlueDeep),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) { Text("Start a focus session", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun PermissionBanner(onEnable: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onEnable).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Locking is not enabled yet", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "Android needs your permission before AppLock can block apps. Tap to review and enable.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card3(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionTitle(title: String, trailing: String?, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (trailing != null) {
            Text("  $trailing", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onAction) { Text(action) }
    }
}
