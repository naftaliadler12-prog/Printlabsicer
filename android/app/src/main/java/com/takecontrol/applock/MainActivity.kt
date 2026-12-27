package com.takecontrol.applock

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.takecontrol.applock.ui.AccessDisclosureDialog
import com.takecontrol.applock.ui.AppTheme
import com.takecontrol.applock.ui.FocusScreen
import com.takecontrol.applock.ui.HistoryScreen
import com.takecontrol.applock.ui.HomeScreen
import com.takecontrol.applock.ui.PlanSheet
import com.takecontrol.applock.ui.SettingsSheet

enum class Tab(val label: String) { HOME("Home"), FOCUS("Focus"), INSIGHTS("Insights") }

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val theme by vm.themeMode.collectAsStateWithLifecycle()
            val dark = when (theme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            AppTheme(dark) { AppRoot(vm, theme) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}

@Composable
private fun AppRoot(vm: MainViewModel, theme: ThemeMode) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showDisclosure by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onResume() }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val requestStart: () -> Unit = {
        if (!ui.accessibilityOn) showDisclosure = true
        else if (vm.startLock()) tab = Tab.HOME
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.values().forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = {
                            Icon(
                                when (t) { Tab.HOME -> Icons.Rounded.Home; Tab.FOCUS -> Icons.Rounded.Lock; Tab.INSIGHTS -> Icons.Rounded.Insights },
                                t.label,
                            )
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.padding(pad),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
            label = "tabs",
        ) { t ->
            when (t) {
                Tab.HOME -> HomeScreen(
                    ui, vm,
                    onStartSession = { tab = Tab.FOCUS },
                    onSeeHistory = { tab = Tab.INSIGHTS },
                    onSettings = { showSettings = true },
                    onEnableAccess = { showDisclosure = true },
                )
                Tab.FOCUS -> FocusScreen(ui, vm, onStart = requestStart, onGoHome = { tab = Tab.HOME })
                Tab.INSIGHTS -> HistoryScreen(ui)
            }
        }
    }

    if (ui.pendingPlan != null) {
        PlanSheet(
            ui, vm,
            onApproveAndStart = {
                if (!ui.accessibilityOn) { vm.approvePlan(false); showDisclosure = true; tab = Tab.FOCUS }
                else if (vm.approvePlan(true)) tab = Tab.HOME
            },
            onApplyOnly = { vm.approvePlan(false); tab = Tab.FOCUS },
        )
    }
    if (showSettings) {
        SettingsSheet(ui, theme, vm, onClose = { showSettings = false }, onEnableAccess = { showDisclosure = true })
    }
    if (showDisclosure) AccessDisclosureDialog { showDisclosure = false }
}
