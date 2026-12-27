package com.takecontrol.applock.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takecontrol.applock.DURATION_PRESETS
import com.takecontrol.applock.MainViewModel
import com.takecontrol.applock.UiState
import com.takecontrol.applock.formatMinutesLabel

private val AI_SUGGESTIONS = listOf(
    "I want to study for 45 minutes.",
    "I want to sleep for 2 hours.",
    "I want to stop using social media until 5 PM.",
    "I want to focus on homework for 1 hour.",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun FocusScreen(ui: UiState, vm: MainViewModel, onStart: () -> Unit, onGoHome: () -> Unit) {
    val ctx = LocalContext.current
    var showCustom by remember { mutableStateOf(false) }

    if (ui.active != null) {
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("A focus session is running", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Check the countdown on Home. You can start a new session when this one ends.", modifier = Modifier.padding(top = 8.dp, bottom = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onGoHome) { Text("Go to Home") }
        }
        return
    }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode == Activity.RESULT_OK && text != null) {
            vm.setAiText(text)
            vm.askAi(text)
        }
    }
    val filtered = remember(ui.apps, ui.search) { ui.apps.filter { it.label.contains(ui.search, ignoreCase = true) } }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("Focus", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                    Spacer(Modifier.height(14.dp))
                    // ---- AI assistant ----
                    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Spacer(Modifier.width(8.dp))
                                Text("Tell AppLock what you want to do", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = ui.aiText, onValueChange = vm::setAiText,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("e.g. I want to study for 45 minutes") },
                                shape = RoundedCornerShape(20.dp), maxLines = 3,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { vm.askAi() }),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "What do you want to do?")
                                        try { speech.launch(i) } catch (_: ActivityNotFoundException) {
                                            Toast.makeText(ctx, "Speech input isn't available on this device.", Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Icon(Icons.Rounded.Mic, "Speak") }
                                },
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                AI_SUGGESTIONS.forEach { s ->
                                    AssistChip(onClick = { vm.setAiText(s) }, label = { Text(s.removePrefix("I want to ").removeSuffix("."), fontSize = 12.sp) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { vm.askAi() },
                                enabled = ui.aiText.isNotBlank() && !ui.aiLoading,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                if (ui.aiLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                else Text("Suggest a plan", fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "You'll review and approve every suggestion before anything is locked.",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    // ---- Duration ----
                    Text("How long?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        DURATION_PRESETS.forEach { m ->
                            FilterChip(
                                selected = !ui.customDuration && ui.durationMin == m,
                                onClick = { vm.setPreset(m) },
                                label = { Text(formatMinutesLabel(m)) },
                                shape = RoundedCornerShape(16.dp),
                            )
                        }
                        FilterChip(
                            selected = ui.customDuration,
                            onClick = { showCustom = true },
                            label = { Text(if (ui.customDuration) "Custom · ${formatMinutesLabel(ui.durationMin)}" else "Custom") },
                            shape = RoundedCornerShape(16.dp),
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    // ---- Apps header ----
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text("Choose apps", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text("  ${ui.selected.size} selected", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = vm::selectVisible) { Text("Select all") }
                        TextButton(onClick = vm::clearSelection, enabled = ui.selected.isNotEmpty()) { Text("Clear") }
                    }
                    OutlinedTextField(
                        value = ui.search, onValueChange = vm::setSearch, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        placeholder = { Text("Search apps") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = { if (ui.search.isNotEmpty()) IconButton({ vm.setSearch("") }) { Icon(Icons.Rounded.Close, "Clear") } },
                        shape = RoundedCornerShape(20.dp),
                    )
                    Text(
                        "Phone, emergency, keyboard and home-screen apps can't be locked.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
            if (ui.loadingApps) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            }
            items(filtered, key = { it.packageName }) { app ->
                AppTile(app, app.packageName in ui.selected) { vm.toggle(app.packageName) }
            }
        }

        // ---- Sticky START bar ----
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp, shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(
                    if (ui.selected.isEmpty()) "No apps selected"
                    else "${ui.selected.size} ${if (ui.selected.size == 1) "app" else "apps"} · ${formatMinutesLabel(ui.durationMin)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                val ready = ui.selected.isNotEmpty()
                val bg by animateColorAsState(if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, label = "start-bg")
                Button(
                    onClick = onStart, enabled = ready,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = bg, disabledContainerColor = bg),
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                ) {
                    Text(
                        when {
                            !ready -> "SELECT APPS TO LOCK"
                            !ui.accessibilityOn -> "ENABLE ACCESS, THEN START"
                            else -> "START LOCK"
                        },
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, fontSize = 16.sp,
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(0.dp))
            }
        }
    }

    if (showCustom) CustomDurationDialog(
        initialMin = ui.durationMin,
        onDismiss = { showCustom = false },
        onConfirm = { vm.setCustom(it); showCustom = false },
    )
}
