package com.octavio.buscador

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.octavio.buscador.ui.SearchPanel

/**
 * The floating search screen.
 *
 * ## How it is opened
 * - **From the home-screen gesture.** The manifest declares this activity as a handler of
 *   `android.search.action.GLOBAL_SEARCH`. When the secure setting
 *   `search_global_search_activity` points here, Android opens it instead of Google whenever
 *   the launcher asks for "global search". On Xiaomi's launcher that is the native
 *   "swipe up on the home screen → Search" gesture.
 * - **From its own icon** in the launcher, like any other app.
 *
 * ## Lifecycle
 * The window is translucent, so the search panel floats over whatever was on screen. It is
 * one-shot: it finishes after an app is opened, on Back, and whenever it stops being visible
 * (Home, Recents, a notification…). The next opening therefore always starts with an empty
 * query and the keyboard up.
 *
 * ## State
 * Only the query text and the favorite keys live here; the app list and icons come from the
 * process-wide [AppRepository]. Filtering and ordering are delegated to the pure functions in
 * `AppSearch.kt` and `Favorites.kt`.
 */
class SearchActivity : ComponentActivity() {
    private lateinit var repository: AppRepository
    private lateinit var favoritesStore: FavoritesStore

    /** What the user has typed so far. */
    private var query by mutableStateOf("")

    /** Favorite app keys in the user's order (see [AppEntry.key]). */
    private var favoriteKeys by mutableStateOf(emptyList<String>())

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind transparent system bars with light icons: the panel is always dark.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        repository = AppRepository.get(this)
        favoritesStore = FavoritesStore(this)
        favoriteKeys = favoritesStore.load()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val apps by repository.apps.collectAsStateWithLifecycle()
                // Recomputed only when the apps, the query or the favorites change.
                val results = remember(apps, query, favoriteKeys) {
                    favoritesFirst(filterApps(apps, query), favoriteKeys, query)
                }
                val favoriteSet = remember(favoriteKeys) { favoriteKeys.toSet() }
                // Starts hidden and immediately targets "visible", so the panel animates in.
                val shown = remember { MutableTransitionState(false).apply { targetState = true } }

                AnimatedVisibility(
                    visibleState = shown,
                    enter = slideInVertically { it / 3 } + fadeIn(),
                ) {
                    SearchPanel(
                        query = query,
                        onQueryChange = { query = it },
                        results = results,
                        favoriteKeys = favoriteSet,
                        icon = repository::icon,
                        onOpen = ::open,
                        onToggleFavorite = ::toggleFavoriteFor,
                        onClose = ::finish,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Cheap and in the background: catches anything the package callback might have missed.
        repository.refresh()
    }

    /** Leaving the screen (Home, Recents, another app) closes it, so it always starts clean. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    /** Opens [app] and closes the search; if the app is gone, explains it with a toast. */
    private fun open(app: AppEntry) {
        if (repository.launch(app)) {
            finish()
        } else {
            Toast.makeText(this, getString(R.string.could_not_open, app.label), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Adds or removes [app] from favorites (triggered by a long press).
     * Uninstalled favorites are pruned first so they never block the limit (see [editFavorites]).
     */
    private fun toggleFavoriteFor(app: AppEntry) {
        val installedKeys = repository.apps.value.mapTo(HashSet()) { it.key }
        val updated = editFavorites(favoriteKeys, app.key, installedKeys)
        if (app.key !in favoriteKeys && app.key !in updated) {
            // It was an "add" that did not happen: the list is full.
            Toast.makeText(this, getString(R.string.max_favorites, MAX_FAVORITES), Toast.LENGTH_SHORT).show()
            return
        }
        favoriteKeys = updated
        favoritesStore.save(updated)
    }
}
