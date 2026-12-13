package com.octavio.buscador

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

private const val STRIP_HEIGHT_DP = 16
private const val SWIPE_UP_DP = 40

/**
 * Franja invisible en el borde inferior, encima de la barra de botones. Deslizar hacia
 * arriba desde ella abre el buscador; un toque normal se reenvía a lo que hay debajo.
 * Se oculta con el teclado visible y con la pantalla bloqueada.
 */
class EdgeSwipeService : AccessibilityService() {
    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private var strip: View? = null
    private val handler = Handler(Looper.getMainLooper())

    private var keyboardVisible = false
    private var screenLocked = false

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var opened = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            screenLocked = intent.action == Intent.ACTION_SCREEN_OFF
            updateVisibility()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onServiceConnected() {
        AppRepository.get(this) // la lista de apps ya está cargada antes del primer gesto
        windowManager = getSystemService(WindowManager::class.java)
        val density = resources.displayMetrics.density
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (STRIP_HEIGHT_DP * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            y = navigationBarHeight()
        }

        val swipePx = SWIPE_UP_DP * density
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        strip = View(this).apply {
            setOnTouchListener { _, e -> onStripTouch(e, swipePx, slop); true }
        }
        windowManager.addView(strip, params)
        screenLocked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        updateVisibility()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return
        keyboardVisible = windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        updateVisibility()
        // Por si cambia la barra (giro de pantalla, cambio de modo de navegación).
        val navHeight = navigationBarHeight()
        if (strip != null && params.y != navHeight) {
            params.y = navHeight
            windowManager.updateViewLayout(strip, params)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(screenReceiver) }
        strip?.let { windowManager.removeView(it) }
        strip = null
        super.onDestroy()
    }

    private fun onStripTouch(e: MotionEvent, swipePx: Float, slop: Int) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY; downTime = e.eventTime; opened = false
            }
            MotionEvent.ACTION_MOVE -> if (!opened && downY - e.rawY > swipePx) {
                opened = true
                openSearch()
            }
            MotionEvent.ACTION_UP -> {
                val still = Math.abs(e.rawX - downX) < slop && Math.abs(e.rawY - downY) < slop
                if (!opened && still) passTapThrough(downX, downY, e.eventTime - downTime)
            }
        }
    }

    private fun openSearch() {
        startActivity(
            Intent(this, SearchActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
    }

    /** Deja de recibir toques un instante y repite el toque para la app de debajo. */
    private fun passTapThrough(x: Float, y: Float, pressedMs: Long) {
        setTouchable(false)
        handler.postDelayed({
            val stroke = GestureDescription.StrokeDescription(
                Path().apply { moveTo(x, y) }, 0, pressedMs.coerceIn(1L, 1000L),
            )
            val sent = dispatchGesture(
                GestureDescription.Builder().addStroke(stroke).build(),
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription) = setTouchable(true)
                    override fun onCancelled(gestureDescription: GestureDescription) = setTouchable(true)
                },
                handler,
            )
            if (!sent) setTouchable(true)
        }, 40)
    }

    private fun setTouchable(touchable: Boolean) {
        val view = strip ?: return
        params.flags = if (touchable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        windowManager.updateViewLayout(view, params)
    }

    /** Justo encima de la barra de botones, sin tapar Atrás/Inicio/Recientes. */
    private fun navigationBarHeight(): Int =
        windowManager.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom

    private fun updateVisibility() {
        strip?.visibility = if (keyboardVisible || screenLocked) View.GONE else View.VISIBLE
    }
}
