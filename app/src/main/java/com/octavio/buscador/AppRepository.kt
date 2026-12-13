package com.octavio.buscador

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/**
 * Lista de apps instaladas que se pueden abrir, siempre al día: se recarga al
 * abrir el buscador y cuando se instala, actualiza o desinstala una app.
 */
class AppRepository private constructor(private val context: Context) {
    companion object {
        @Volatile private var instance: AppRepository? = null

        /** Una sola lista para todo el proceso: el buscador abre al instante y los iconos se reutilizan. */
        fun get(context: Context): AppRepository =
            instance ?: synchronized(this) {
                instance ?: AppRepository(context.applicationContext).also { instance = it }
            }
    }

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val user: UserHandle = Process.myUserHandle()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()
    private val iconSize = (48 * context.resources.displayMetrics.density).toInt()

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps

    @Volatile private var infos: Map<String, LauncherActivityInfo> = emptyMap()

    /** Solo se toca desde el hilo principal (composición). */
    private val icons = HashMap<String, ImageBitmap>()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach(::changed)
        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach(::changed)
    }

    init {
        launcherApps.registerCallback(callback, mainHandler)
        refresh()
    }

    fun refresh() {
        loader.execute {
            val list = launcherApps.getActivityList(null, user)
                .filter { it.componentName.packageName != context.packageName }
            infos = list.associateBy { "${it.componentName.packageName}/${it.componentName.className}" }
            _apps.value = list.map {
                AppEntry(it.label.toString(), it.componentName.packageName, it.componentName.className)
            }
        }
    }

    /** Llamar desde el hilo principal. */
    fun icon(entry: AppEntry): ImageBitmap = icons.getOrPut(entry.key) {
        val drawable = infos[entry.key]?.getIcon(0) ?: context.packageManager.defaultActivityIcon
        val bitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, iconSize, iconSize)
        drawable.draw(Canvas(bitmap))
        bitmap.asImageBitmap()
    }

    /** Devuelve false si la app ya no se puede abrir (p. ej. se acaba de desinstalar). */
    fun launch(entry: AppEntry): Boolean = try {
        launcherApps.startMainActivity(ComponentName(entry.packageName, entry.activityName), user, null, null)
        true
    } catch (e: RuntimeException) { // ActivityNotFoundException, SecurityException
        refresh()
        false
    }

    private fun changed(packageName: String) {
        icons.keys.removeAll { it.startsWith("$packageName/") }
        refresh()
    }
}
