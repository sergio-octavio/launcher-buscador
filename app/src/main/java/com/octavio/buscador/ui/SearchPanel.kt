package com.octavio.buscador.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octavio.buscador.AppEntry

@Composable
fun SearchPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<AppEntry>,
    favoriteKeys: Set<String>,
    icon: (AppEntry) -> ImageBitmap,
    onOpen: (AppEntry) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    BackHandler(onBack = onClose)

    // Tirar hacia abajo cuando la lista ya está arriba del todo cierra el panel.
    val closeDistance = with(LocalDensity.current) { 120.dp.toPx() }
    val currentOnClose by rememberUpdatedState(onClose)
    val pullToClose = remember(closeDistance) {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > closeDistance) {
                        pulled = 0f
                        currentOnClose()
                    }
                } else {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            // El panel se traga todos los toques: que no lleguen a los favoritos de debajo.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .background(Color(0xF0121212))
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text("Buscar apps") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { results.singleOrNull()?.let(onOpen) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .focusRequester(focusRequester),
        )

        if (results.isEmpty()) {
            Text(
                "Sin resultados",
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(16.dp).align(Alignment.CenterHorizontally),
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).nestedScroll(pullToClose)) {
                items(results, key = { it.key }) { app ->
                    val isFavorite = app.key in favoriteKeys
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClickLabel = "Abrir",
                                onLongClickLabel = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                                onLongClick = { onToggleFavorite(app) },
                                onClick = { onOpen(app) },
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(icon(app), contentDescription = null, Modifier.size(40.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(
                            app.label,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (isFavorite) {
                            Text("★", color = Color(0xFFFFC107), fontSize = 18.sp)
                        }
                    }
                }
            }
        }
    }
}
