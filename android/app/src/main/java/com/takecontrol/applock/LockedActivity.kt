package com.takecontrol.applock

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.takecontrol.applock.ui.AppIcon
import com.takecontrol.applock.ui.AppTheme
import kotlinx.coroutines.delay

/** Shown instead of a locked app. Always offers a one-tap route to the emergency dialer. */
class LockedActivity : ComponentActivity() {
    private var pkg by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pkg = intent.getStringExtra(EXTRA_PKG)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        setContent { AppTheme(darkTheme = true) { LockedScreen(pkg, { goHome() }, { openEmergencyDialer() }, { p -> reopen(p) }, { openAppLock() }) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pkg = intent.getStringExtra(EXTRA_PKG)
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    /** ACTION_DIAL never places a call by itself and the dialer is on the SafeList, so this always works. */
    private fun openEmergencyDialer() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + localEmergencyNumber())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun reopen(p: String) {
        packageManager.getLaunchIntentForPackage(p)?.let { startActivity(it) }
        finish()
    }

    private fun openAppLock() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object { const val EXTRA_PKG = "pkg" }
}

@Composable
private fun LockedScreen(pkg: String?, onHome: () -> Unit, onEmergency: () -> Unit, onReopen: (String) -> Unit, onOpenAppLock: () -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { LockRepository.get(ctx) }
    val active by repo.active.collectAsStateWithLifecycle()
    var remaining by remember { mutableLongStateOf(0L) }
    LaunchedEffect(active) {
        while (true) {
            val s = active
            remaining = if (s == null) 0L else repo.remainingMs(s)
            if (s != null && remaining <= 0) repo.finalizeIfExpired()?.let { Notifier.completed(ctx, it) }
            delay(250)
        }
    }
    val locked = active != null && remaining > 0
    val label = remember(pkg) {
        pkg?.let {
            try { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(it, 0)).toString() } catch (_: Exception) { it }
        } ?: "This app"
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1330), Color(0xFF05070D)))).safeDrawingPadding(),
    ) {
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                if (pkg != null) AppIcon(pkg, Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF2F6BFF)),
                    contentAlignment = Alignment.Center,
                ) { Icon(if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                if (locked) "$label is locked" else "$label is unlocked",
                color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            Text(
                if (locked) "You're in a focus session. It unlocks automatically when the timer ends."
                else "Your focus session has ended. Nice work.",
                color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
            if (locked) {
                Spacer(Modifier.height(28.dp))
                Text(formatCountdown(remaining), color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                Text("remaining · back at ${formatClock(System.currentTimeMillis() + remaining)}", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            Spacer(Modifier.height(36.dp))
            if (locked) {
                Button(
                    onClick = onHome, shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F6BFF), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) { Text("Back to home", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onOpenAppLock, shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(50.dp),
                ) { Text("Open AppLock") }
            } else if (pkg != null) {
                Button(
                    onClick = { onReopen(pkg) }, shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F6BFF), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) { Text("Open $label", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(22.dp))
            OutlinedButton(
                onClick = onEmergency, shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A8A)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF8A8A).copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Rounded.Phone, null)
                Spacer(Modifier.width(8.dp))
                Text("Emergency call", fontWeight = FontWeight.SemiBold)
            }
            Text("Emergency calling is never blocked.", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
