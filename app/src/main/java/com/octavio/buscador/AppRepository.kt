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
 * Source of truth for the list of launchable apps and their icons.
 *
 * Apps come from [LauncherApps], the same API home-screen launchers use, so the list matches
 * exactly what the user sees in their launcher. Thanks to the `<queries>` element in the
 * manifest, no `QUERY_ALL_PACKAGES` permission is needed.
 *
 * The list stays current on its own:
 * - it is reloaded whenever the search screen starts ([refresh]);
 * - a [LauncherApps.Callback] reloads it when an app is installed, updated, removed,
 *   enabled or disabled.
 *
 * ## Threading
 * - Loading runs on a single background thread ([loader]): reading labels is slow-ish
 *   (it goes through the package manager) and must not block the UI.
 * - [infos] is `@Volatile` and is replaced *before* [apps] emits, so when the UI receives a new
 *   list, [icon] already sees the matching activity infos.
 * - [icons] is only touched from the main thread (composition and the callback, which is
 *   registered on [mainHandler]), so it needs no locking.
 *
 * There is one instance per process (see [get]): the list and the icon cache survive between
 * openings of the search screen, which makes it appear instantly after the first time.
 */
class AppRepository private constructor(private val context: Context) {
    companion object {
        @Volatile private var instance: AppRepository? = null

        /** Returns the process-wide repository, creating it on first use. */
        fun get(context: Context): AppRepository =
            instance ?: synchronized(this) {
                instance ?: AppRepository(context.applicationContext).also { instance = it }
            }
    }

    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    /** Only the main user's apps are listed (no work profile, Dual apps or private space). */
    private val user: UserHandle = Process.myUserHandle()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Single thread so that concurrent refreshes are serialized and the newest one wins. */
    private val loader = Executors.newSingleThreadExecutor()

    /** Icons are rendered at 48 dp, a bit larger than the 40 dp they are drawn at. */
    private val iconSize = (48 * context.resources.displayMetrics.density).toInt()

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())

    /** Every launchable app except this one, in the order the system returns them. */
    val apps: StateFlow<List<AppEntry>> = _apps

    /** Activity info per [AppEntry.key], needed to load icons. Replaced atomically on refresh. */
    @Volatile private var infos: Map<String, LauncherActivityInfo> = emptyMap()

    /** Rendered icons per [AppEntry.key]. Main thread only. */
    private val icons = HashMap<String, ImageBitmap>()

    /** Any package change invalidates that package's icons and reloads the list. */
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

    /** Reloads the app list in the background; [apps] emits when it is ready. */
    fun refresh() {
        loader.execute {
            val list = launcherApps.getActivityList(null, user)
                .filter { it.componentName.packageName != context.packageName } // hide ourselves
            infos = list.associateBy { "${it.componentName.packageName}/${it.componentName.className}" }
            _apps.value = list.map {
                AppEntry(it.label.toString(), it.componentName.packageName, it.componentName.className)
            }
        }
    }

    /**
     * Returns the icon of [entry], rendering and caching it on first use.
     * Falls back to the system's default app icon if the app is gone.
     *
     * Must be called from the main thread.
     */
    fun icon(entry: AppEntry): ImageBitmap = icons.getOrPut(entry.key) {
        val drawable = infos[entry.key]?.getIcon(0) ?: context.packageManager.defaultActivityIcon
        val bitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, iconSize, iconSize)
        drawable.draw(Canvas(bitmap))
        bitmap.asImageBitmap()
    }

    /**
     * Starts [entry]'s launcher activity, exactly as tapping its icon in the launcher would.
     *
     * @return `false` if the app could not be opened (for example, it was uninstalled a moment
     * ago); the list is then refreshed so the stale entry disappears.
     */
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
