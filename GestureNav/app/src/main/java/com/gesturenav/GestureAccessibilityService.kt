package com.gesturenav

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.DisplayMetrics
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * AccessibilityService — el cerebro que ejecuta las acciones del sistema.
 *
 * Mapa de gestos:
 *   OPEN_PALM  → Abrir pantalla de apps recientes
 *   FIST       → Botón Atrás
 *   SWIPE_LEFT → Swipe horizontal (cambiar app en recientes)
 *   SWIPE_RIGHT→ Swipe horizontal opuesto
 */
class GestureAccessibilityService : AccessibilityService() {

    companion object {
        // Instancia estática para que GestureCameraService pueda llamar directamente
        var instance: GestureAccessibilityService? = null
        const val TAG = "GestureNavService"
    }

    private var screenWidth = 0f
    private var screenHeight = 0f

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as android.view.WindowManager)
            .defaultDisplay.getMetrics(metrics)
        screenWidth = metrics.widthPixels.toFloat()
        screenHeight = metrics.heightPixels.toFloat()

        Log.d(TAG, "GestureNav AccessibilityService conectado")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    /**
     * Punto de entrada principal — llamado desde GestureDetector via GestureCameraService
     */
    fun handleGesture(gesture: Gesture) {
        Log.d(TAG, "Gesto recibido: $gesture")

        when (gesture) {
            Gesture.OPEN_PALM -> showRecentApps()
            Gesture.FIST      -> goBack()
            Gesture.SWIPE_LEFT  -> swipeToNextApp()
            Gesture.SWIPE_RIGHT -> swipeToPreviousApp()
            Gesture.NONE -> { /* nada */ }
        }
    }

    // ─── Acciones del sistema ─────────────────────────────────────────────────

    /**
     * Muestra la pantalla de apps recientes (equivalente al botón cuadrado)
     */
    private fun showRecentApps() {
        performGlobalAction(GLOBAL_ACTION_RECENTS)
    }

    /**
     * Botón atrás del sistema
     */
    private fun goBack() {
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    /**
     * Swipe hacia la izquierda en la pantalla de recientes
     * (selecciona la siguiente app en la lista)
     */
    private fun swipeToNextApp() {
        val path = Path().apply {
            moveTo(screenWidth * 0.8f, screenHeight * 0.5f)
            lineTo(screenWidth * 0.2f, screenHeight * 0.5f)
        }
        executeSwipe(path)
    }

    /**
     * Swipe hacia la derecha en la pantalla de recientes
     */
    private fun swipeToPreviousApp() {
        val path = Path().apply {
            moveTo(screenWidth * 0.2f, screenHeight * 0.5f)
            lineTo(screenWidth * 0.8f, screenHeight * 0.5f)
        }
        executeSwipe(path)
    }

    private fun executeSwipe(path: Path) {
        val gesture = GestureDescription.Builder()
            .addStroke(
                GestureDescription.StrokeDescription(path, 0, 300)  // 300ms de duración
            )
            .build()

        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Log.d(TAG, "Gesto de swipe completado")
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                Log.w(TAG, "Gesto de swipe cancelado")
            }
        }, null)
    }

    // ─── Requerido por AccessibilityService ───────────────────────────────────

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No necesitamos procesar eventos, solo ejecutar acciones
    }

    override fun onInterrupt() {
        Log.w(TAG, "AccessibilityService interrumpido")
    }
}
