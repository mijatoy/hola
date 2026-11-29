# GestureNav

Control tu Android con gestos de mano sin tocar la pantalla.

---

## Requisitos

- Android 8.0+ (API 26)
- Cámara frontal
- Android Studio Hedgehog o superior

---

## Setup antes de compilar

### 1. Descargar el modelo MediaPipe

El modelo de detección de manos NO está incluido en el repo (es ~25MB).

**Descarga aquí:**
https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/latest/hand_landmarker.task

**Ubicación en el proyecto:**
```
app/src/main/assets/hand_landmarker.task
```

Crea la carpeta `assets` si no existe.

### 2. Compilar

```bash
./gradlew assembleDebug
```

O simplemente abre en Android Studio y presiona Run.

---

## Permisos necesarios (en este orden)

1. **Cámara** — se pide automático al abrir la app
2. **Accesibilidad** → Ajustes → Accesibilidad → GestureNav → Activar
3. **Overlay** → Permite mostrar sobre otras apps

---

## Gestos

| Gesto | Acción |
|-------|--------|
| 👋 Palma abierta (estática) | Pantalla de apps recientes |
| ✊ Puño cerrado | Botón Atrás |
| 👈 Mover mano hacia la izquierda | App siguiente (en recientes) |
| 👉 Mover mano hacia la derecha | App anterior (en recientes) |

---

## Arquitectura

```
MainActivity
    └── Verifica permisos
    └── Inicia GestureCameraService

GestureCameraService (Foreground Service, tipo: camera)
    └── CameraX (cámara frontal, 320x240)
    └── GestureDetector
            └── MediaPipe HandLandmarker
            └── Analiza landmarks → clasifica gesto
            └── Llama GestureAccessibilityService.handleGesture()

GestureAccessibilityService
    └── Recibe gesto
    └── Ejecuta acción del sistema:
            GLOBAL_ACTION_RECENTS / BACK / dispatchGesture()
```

---

## Consumo de batería

La cámara en background consume aprox. 8–15% por hora dependiendo del dispositivo.
Se puede optimizar bajando el framerate de análisis (el analyzer ya usa STRATEGY_KEEP_ONLY_LATEST).

---

## Limitaciones conocidas

- **Android 12+**: Algunas ROMs bloquean cámara en background aunque el foreground service esté activo. Si no funciona, revisar ajustes de batería y permisos de la app.
- **Swipe entre apps**: La pantalla de recientes varía por fabricante (Samsung One UI, MIUI, etc.). El swipe puede necesitar ajuste en coordenadas.
- El modelo detecta 1 mano. Con 2 manos en frame toma la primera detectada.

---

## Personalizar gestos

Edita `GestureAccessibilityService.kt`, función `handleGesture()`.
Puedes mapear cualquier gesto a cualquier acción del sistema usando:
- `performGlobalAction(GLOBAL_ACTION_HOME)` → Home
- `performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)` → Panel de notificaciones
- `performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)` → Ajustes rápidos
- `dispatchGesture()` → Cualquier toque o swipe en coordenadas
