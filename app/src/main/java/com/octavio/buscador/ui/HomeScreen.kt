package com.octavio.buscador.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octavio.buscador.AppEntry
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val onWallpaper = TextStyle(
    color = Color.White,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.6f), blurRadius = 8f),
)

@Composable
fun HomeScreen(
    favorites: List<AppEntry>,
    icon: (AppEntry) -> ImageBitmap,
    onOpen: (AppEntry) -> Unit,
    onSwipeUp: () -> Unit,
) {
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(threshold) {
                var dragged = 0f
                var fired = false
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f; fired = false },
                ) { _, dy ->
                    dragged += dy
                    if (!fired && -dragged > threshold) {
                        fired = true
                        currentOnSwipeUp()
                    }
                }
            }
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
    ) {
        Clock(Modifier.align(Alignment.TopStart).padding(top = 32.dp))

        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            favorites.forEach { app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = "Abrir ${app.label}") { onOpen(app) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(icon(app), contentDescription = null, Modifier.size(40.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(app.label, style = onWallpaper.copy(fontSize = 20.sp))
                }
            }
            if (favorites.isEmpty()) {
                Text(
                    "Desliza hacia arriba para buscar",
                    style = onWallpaper.copy(fontSize = 14.sp, color = Color.White.copy(alpha = 0.75f)),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun Clock(modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // delay() se detiene con el móvil dormido: al despertar, la hora estaría atrasada.
    // El sistema avisa cada minuto y al cambiar hora o zona; además se repasa al volver.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { now = LocalDateTime.now() }
    val context = LocalContext.current
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = LocalDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose { context.unregisterReceiver(receiver) }
    }
    Column(modifier) {
        Text(
            now.format(DateTimeFormatter.ofPattern("HH:mm")),
            style = onWallpaper.copy(fontSize = 64.sp, fontWeight = FontWeight.Light),
        )
        Text(
            now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
            style = onWallpaper.merge(MaterialTheme.typography.titleMedium).copy(color = Color.White),
        )
    }
}
