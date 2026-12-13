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
 * Buscador flotante: se abre encima de lo que haya (con el gesto "Buscar" del lanzador,
 * que lanza la búsqueda global, o desde su icono) y se cierra al abrir una app, con Atrás o al salir a otra cosa.
 */
class SearchActivity : ComponentActivity() {
    private lateinit var repository: AppRepository
    private lateinit var favoritesStore: FavoritesStore

    private var query by mutableStateOf("")
    private var favoriteKeys by mutableStateOf(emptyList<String>())

    override fun onCreate(savedInstanceState: Bundle?) {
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
                val results = remember(apps, query, favoriteKeys) {
                    favoritesFirst(filterApps(apps, query), favoriteKeys, query)
                }
                val favoriteSet = remember(favoriteKeys) { favoriteKeys.toSet() }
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
        repository.refresh()
    }

    /** Al salir (Inicio, Recientes, otra app) se cierra: la próxima vez empieza limpio. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    private fun open(app: AppEntry) {
        if (repository.launch(app)) {
            finish()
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
}
