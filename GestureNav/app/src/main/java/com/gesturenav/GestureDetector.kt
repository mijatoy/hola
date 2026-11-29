package com.gesturenav

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.google.mediapipe.framework.image.BitmapImageBuilder

/**
 * Gestos reconocidos por GestureNav
 */
enum class Gesture {
    SWIPE_LEFT,     // Mano moviéndose hacia la izquierda → app siguiente
    SWIPE_RIGHT,    // Mano moviéndose hacia la derecha → app anterior
    OPEN_PALM,      // Palma abierta estática → pantalla de recientes
    FIST,           // Puño cerrado → atrás
    NONE            // Ningún gesto detectado
}

class GestureDetector(
    private val context: Context,
    private val onGestureDetected: (Gesture) -> Unit
) {

    private var handLandmarker: HandLandmarker? = null

    // Historial de posiciones X de la muñeca para calcular movimiento
    private val positionHistory = ArrayDeque<Float>(maxHistorySize)
    private var lastGestureTime = 0L

    companion object {
        const val maxHistorySize = 8
        const val GESTURE_COOLDOWN_MS = 800L  // Evita disparar gestos repetidos
        const val SWIPE_THRESHOLD = 0.15f     // 15% del ancho de pantalla
        const val MODEL_FILE = "hand_landmarker.task"
    }

    /**
     * Inicializa MediaPipe HandLandmarker
     * El modelo debe estar en assets/hand_landmarker.task
     */
    fun initialize() {
        try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_FILE)
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.5f)
                .setMinHandPresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .build()

            handLandmarker = HandLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Procesa un frame de la cámara y detecta gestos
     * Llamar desde el hilo de análisis de CameraX
     */
    fun processFrame(bitmap: Bitmap) {
        val landmarker = handLandmarker ?: return

        try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val result = landmarker.detect(mpImage)
            analyzeResult(result)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun analyzeResult(result: HandLandmarkerResult) {
        if (result.landmarks().isEmpty()) {
            // No hay mano visible, limpiar historial
            positionHistory.clear()
            return
        }

        val landmarks = result.landmarks()[0]

        // Landmark 0 = muñeca, landmark 9 = base del dedo medio
        val wrist = landmarks[0]
        val middleBase = landmarks[9]

        val wristX = wrist.x()  // Valor entre 0.0 y 1.0 (normalizado)

        // Detectar gesto estático primero (palma o puño)
        val staticGesture = detectStaticGesture(landmarks)
        if (staticGesture != Gesture.NONE) {
            fireGestureIfCooldownPassed(staticGesture)
            positionHistory.clear()
            return
        }

        // Acumular posición para detectar swipe
        if (positionHistory.size >= maxHistorySize) {
            positionHistory.removeFirst()
        }
        positionHistory.addLast(wristX)

        // Necesitamos al menos 5 frames para calcular dirección
        if (positionHistory.size >= 5) {
            val deltaX = positionHistory.last() - positionHistory.first()

            when {
                deltaX > SWIPE_THRESHOLD -> {
                    // Mano movida hacia la derecha (en coordenadas de imagen espejada = izquierda)
                    fireGestureIfCooldownPassed(Gesture.SWIPE_LEFT)
                    positionHistory.clear()
                }
                deltaX < -SWIPE_THRESHOLD -> {
                    // Mano movida hacia la izquierda
                    fireGestureIfCooldownPassed(Gesture.SWIPE_RIGHT)
                    positionHistory.clear()
                }
            }
        }
    }

    /**
     * Detecta gestos estáticos:
     * - Palma abierta: dedos extendidos
     * - Puño: dedos cerrados
     */
    private fun detectStaticGesture(
        landmarks: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>
    ): Gesture {
        // Landmarks de punta de cada dedo: índice=8, medio=12, anular=16, meñique=20
        // Landmarks de nudillo: índice=6, medio=10, anular=14, meñique=18
        val fingerTips = listOf(8, 12, 16, 20)
        val fingerMids = listOf(6, 10, 14, 18)

        var extendedCount = 0
        for (i in fingerTips.indices) {
            val tip = landmarks[fingerTips[i]]
            val mid = landmarks[fingerMids[i]]
            // Si la punta del dedo está más arriba que el nudillo = dedo extendido
            // En coordenadas normalizadas Y aumenta hacia abajo, entonces tip.y < mid.y = extendido
            if (tip.y() < mid.y()) {
                extendedCount++
            }
        }

        // Pulgar separado (landmark 4 vs 3)
        val thumbTip = landmarks[4]
        val thumbMid = landmarks[3]
        val thumbExtended = Math.abs(thumbTip.x() - thumbMid.x()) > 0.05f

        return when {
            extendedCount >= 4 && thumbExtended -> Gesture.OPEN_PALM  // Palma abierta
            extendedCount == 0 -> Gesture.FIST                        // Puño
            else -> Gesture.NONE
        }
    }

    private fun fireGestureIfCooldownPassed(gesture: Gesture) {
        val now = System.currentTimeMillis()
        if (now - lastGestureTime > GESTURE_COOLDOWN_MS) {
            lastGestureTime = now
            onGestureDetected(gesture)
        }
    }

    fun release() {
        handLandmarker?.close()
        handLandmarker = null
    }
}
