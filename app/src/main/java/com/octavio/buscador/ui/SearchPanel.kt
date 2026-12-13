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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octavio.buscador.AppEntry
import com.octavio.buscador.R

/**
 * The search UI: a text field on top and the matching apps below.
 *
 * Behavior:
 * - The field takes focus and the keyboard opens as soon as the panel appears.
 * - The keyboard's action key (→ / Go) opens the app when exactly one result is left.
 * - Tapping a row opens the app; long-pressing it adds or removes it from favorites (★).
 * - Back, or pulling the list down while it is already at the top, closes the panel.
 * - With no matches, a "No results" message is shown.
 *
 * The composable is stateless: the caller owns the query, the results and the favorites.
 *
 * @param query current text in the search field.
 * @param onQueryChange called with the new text on every keystroke.
 * @param results apps to show, already filtered and ordered.
 * @param favoriteKeys keys of favorite apps, used to draw the star.
 * @param icon returns the icon of an app (called on the main thread while composing).
 * @param onOpen called when the user chooses an app.
 * @param onToggleFavorite called on long press.
 * @param onClose called when the user dismisses the panel.
 */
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

    // Pull-to-close: when the list is already scrolled to the top, any further downward drag
    // is reported as "available" scroll. Once it adds up to 120 dp, the panel closes.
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
            // Swallow every touch, including on empty areas, so nothing reaches what is underneath.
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
            placeholder = { Text(stringResource(R.string.search_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            // Only an unambiguous query opens an app from the keyboard.
            keyboardActions = KeyboardActions(onGo = { results.singleOrNull()?.let(onOpen) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .focusRequester(focusRequester),
        )

        if (results.isEmpty()) {
            Text(
                stringResource(R.string.no_results),
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(16.dp).align(Alignment.CenterHorizontally),
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).nestedScroll(pullToClose)) {
                items(results, key = { it.key }) { app ->
                    val isFavorite = app.key in favoriteKeys
                    val openLabel = stringResource(R.string.action_open)
                    val favoriteLabel = stringResource(
                        if (isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite,
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                // Announced by TalkBack, so the long press is discoverable.
                                onClickLabel = openLabel,
                                onLongClickLabel = favoriteLabel,
                                onLongClick = { onToggleFavorite(app) },
                                onClick = { onOpen(app) },
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // The label next to it already names the app, so the icon is decorative.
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
