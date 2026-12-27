package com.takecontrol.applock.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takecontrol.applock.MainViewModel
import com.takecontrol.applock.ThemeMode
import com.takecontrol.applock.UiState
import com.takecontrol.applock.formatMinutesLabel

@Composable
fun CustomDurationDialog(initialMin: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var h by remember { mutableStateOf((initialMin / 60).toString()) }
    var m by remember { mutableStateOf((initialMin % 60).toString()) }
    val total = (h.toIntOrNull() ?: 0) * 60 + (m.toIntOrNull() ?: 0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom duration") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(h, { h = it.filter(Char::isDigit).take(2) }, label = { Text("Hours") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(m, { m = it.filter(Char::isDigit).take(2) }, label = { Text("Minutes") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Text(
                    if (total in 1..1440) "= ${formatMinutesLabel(total)}" else "Choose between 1 minute and 24 hours.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
        confirmButton = { TextButton({ onConfirm(total) }, enabled = total in 1..1440) { Text("Set") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Required, plain-language disclosure BEFORE sending the user to the system accessibility settings. */
@Composable
fun AccessDisclosureDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allow AppLock to lock apps") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("To really block apps, Android requires AppLock to be an Accessibility service. Here is exactly what that means:")
                Text("• It only learns which app just came to the front, and only acts if that app is one you chose to lock.")
                Text("• It does NOT read your screen, messages, passwords or anything you type.")
                Text("• Nothing is collected or sent anywhere. It all stays on your phone.")
                Text("• Phone, dialer and emergency calling are never blocked.")
                Text("In the next screen, open AppLock and switch it on. If the switch is greyed out because you installed AppLock outside the Play Store, open Settings → Apps → AppLock → ⋮ → \"Allow restricted settings\", then try again.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton({
                onDismiss()
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Continue to settings") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Not now") } },
    )
}

/** The user's approval step for an AI-recommended plan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanSheet(ui: UiState, vm: MainViewModel, onApproveAndStart: () -> Unit, onApplyOnly: () -> Unit) {
    val plan = ui.pendingPlan ?: return
    val items = remember(plan, ui.apps) { ui.apps.filter { it.packageName in plan.packages } }
    ModalBottomSheet(
        onDismissRequest = vm::dismissPlan,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("Suggested plan", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("by ${plan.source}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Text(plan.reason)
            plan.note?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(12.dp))
            Text("Lock for ${formatMinutesLabel(plan.minutes)}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            if (items.isEmpty()) {
                Text("No apps matched. Use \"Adjust manually\" to choose your own.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Untick anything you want to keep using:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(items, key = { it.packageName }) { a ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(a.packageName, Modifier.size(36.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(a.label, Modifier.weight(1f))
                            Checkbox(a.packageName in ui.planChecked, { vm.togglePlanApp(a.packageName) })
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onApproveAndStart, enabled = ui.planChecked.isNotEmpty(),
                shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().height(54.dp),
            ) { Text("Approve & start lock", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = onApplyOnly, shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(50.dp),
            ) { Text("Adjust manually") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(ui: UiState, theme: ThemeMode, vm: MainViewModel, onClose: () -> Unit, onEnableAccess: () -> Unit) {
    var key by remember(ui.apiKey) { mutableStateOf(ui.apiKey) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold)

            Text("Appearance", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.values().forEach { m ->
                    FilterChip(selected = theme == m, onClick = { vm.setTheme(m) }, label = { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) })
                }
            }

            Text("Permissions", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Accessibility access")
                    Text(
                        if (ui.accessibilityOn) "On: locks are enforced by Android." else "Off: apps can NOT be locked until this is on.",
                        fontSize = 12.sp,
                        color = if (ui.accessibilityOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedButton(onEnableAccess) { Text(if (ui.accessibilityOn) "Manage" else "Enable") }
            }

            Text("AI planner (optional)", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
            Text(
                "Plans work offline out of the box. To have Claude plan instead, paste your own Anthropic API key. When set, your request and the names of your installed apps are sent to Anthropic's API to make the plan. Leave empty to keep everything on-device.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                key, { key = it }, singleLine = true, label = { Text("Anthropic API key") },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.setApiKey(key); vm.message("Saved") }, shape = RoundedCornerShape(16.dp)) { Text("Save key") }
                if (ui.apiKey.isNotEmpty()) OutlinedButton({ key = ""; vm.setApiKey("") }, shape = RoundedCornerShape(16.dp)) { Text("Remove") }
            }

            Text("Emergency calling", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
            Text(
                "AppLock never blocks the phone, dialer or emergency apps, and these can't even be selected. Locks only ever apply to the apps you chose.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
