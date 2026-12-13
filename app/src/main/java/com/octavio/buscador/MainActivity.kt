package com.octavio.buscador

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.octavio.buscador.ui.HomeScreen
import com.octavio.buscador.ui.SearchPanel

class MainActivity : ComponentActivity() {
    private lateinit var repository: AppRepository
    private lateinit var favoritesStore: FavoritesStore

    private var searchOpen by mutableStateOf(false)
    private var query by mutableStateOf("")
    private var favoriteKeys by mutableStateOf(emptyList<String>())

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        repository = AppRepository(this)
        favoritesStore = FavoritesStore(this)
        favoriteKeys = favoritesStore.load()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val apps by repository.apps.collectAsStateWithLifecycle()
                val favorites = remember(apps, favoriteKeys) { resolveFavorites(favoriteKeys, apps) }
                val results = remember(apps, query) { filterApps(apps, query) }

                // Un lanzador no se cierra con Atrás: solo cierra el panel si está abierto.
                BackHandler { closeSearch() }

                Box {
                    // Con el panel abierto, TalkBack no debe llegar a la pantalla de inicio de debajo.
                    Box(if (searchOpen) Modifier.clearAndSetSemantics {} else Modifier) {
                        HomeScreen(
                            favorites = favorites,
                            icon = repository::icon,
                            onOpen = ::open,
                            onSwipeUp = { searchOpen = true },
                        )
                    }
                    AnimatedVisibility(
                        visible = searchOpen,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                    ) {
                        SearchPanel(
                            query = query,
                            onQueryChange = { query = it },
                            results = results,
                            favoriteKeys = favoriteKeys.toSet(),
                            icon = repository::icon,
                            onOpen = ::open,
                            onToggleFavorite = ::toggleFavoriteFor,
                            onClose = ::closeSearch,
                        )
                    }
                }
            }
        }
    }

    /** Se llama al pulsar Inicio con el lanzador ya delante. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        closeSearch()
    }

    override fun onResume() {
        super.onResume()
        repository.refresh()
    }

    override fun onDestroy() {
        repository.close()
        super.onDestroy()
    }

    private fun open(app: AppEntry) {
        if (repository.launch(app)) {
            closeSearch()
        } else {
            Toast.makeText(this, "No se pudo abrir ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFavoriteFor(app: AppEntry) {
        val installedKeys = repository.apps.value.mapTo(HashSet()) { it.key }
        val updated = editFavorites(favoriteKeys, app.key, installedKeys)
        if (app.key !in favoriteKeys && app.key !in updated) {
            Toast.makeText(this, "Máximo $MAX_FAVORITES favoritos", Toast.LENGTH_SHORT).show()
            return
        }
        favoriteKeys = updated
        favoritesStore.save(updated)
    }

    private fun closeSearch() {
        searchOpen = false
        query = ""
        getSystemService(InputMethodManager::class.java)
            .hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }
}
