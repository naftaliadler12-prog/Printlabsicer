package com.takecontrol.applock.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takecontrol.applock.AppItem
import com.takecontrol.applock.IconCache

@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(IconCache.peek(pkg), pkg) { value = IconCache.load(ctx, pkg) }
    val b = bmp
    if (b != null) {
        Image(bitmap = b, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** Selectable grid cell: icon + name, with a spring "pop" and a check badge. */
@Composable
fun AppTile(app: AppItem, selected: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 0.92f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "tile-scale"
    )
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tile-border"
    )
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .scale(scale),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, border, RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) { AppIcon(app.packageName, Modifier.fillMaxSize()) }
            val badge by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "badge")
            if (badge > 0.01f) {
                Box(
                    Modifier.size(22.dp).scale(badge).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
            }
        }
        Text(
            app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** Animated countdown ring. [progress] is the fraction of time REMAINING (1 → 0). */
@Composable
fun CountdownRing(
    progress: Float,
    modifier: Modifier = Modifier,
    track: Color = Color.White.copy(alpha = 0.18f),
    arc: Color = Color.White,
    stroke: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700, easing = LinearEasing), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val tl = Offset(w / 2, w / 2)
            val sz = Size(size.width - w, size.height - w)
            rotate(-90f) {
                drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                if (p > 0.001f) drawArc(arc, 0f, 360f * p, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Small pulsing dot for "live" state. */
@Composable
fun PulseDot(color: Color = Color(0xFF6EE7A8), size: Dp = 8.dp) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse-alpha"
    )
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = a)))
}

@Composable
fun Card3(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        content = content,
    )
}

fun heroBrush(dark: Boolean): Brush =
    if (dark) Brush.linearGradient(listOf(Color(0xFF1B3FA8), Color(0xFF0B1330)))
    else Brush.linearGradient(listOf(Blue, BlueDeep))

@Composable
fun isDark(): Boolean = MaterialTheme.colorScheme.background.red < 0.5f
