package com.gesturenav

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Switch
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var btnAccessibility: Button
    private lateinit var btnOverlay: Button
    private lateinit var switchService: Switch

    companion object {
        const val CAMERA_PERMISSION_CODE = 100
        const val OVERLAY_PERMISSION_CODE = 101
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.tvStatus)
        btnAccessibility = findViewById(R.id.btnAccessibility)
        btnOverlay = findViewById(R.id.btnOverlay)
        switchService = findViewById(R.id.switchService)

        btnAccessibility.setOnClickListener {
            openAccessibilitySettings()
        }

        btnOverlay.setOnClickListener {
            requestOverlayPermission()
        }

        switchService.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (allPermissionsGranted()) {
                    startGestureService()
                } else {
                    switchService.isChecked = false
                    statusText.text = "Primero activa todos los permisos"
                }
            } else {
                stopGestureService()
            }
        }

        requestCameraPermission()
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun updateUI() {
        val accessibilityOk = isAccessibilityServiceEnabled()
        val overlayOk = Settings.canDrawOverlays(this)
        val cameraOk = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val sb = StringBuilder()
        sb.append("PERMISOS:\n")
        sb.append("  Cámara: ${if (cameraOk) "✅" else "❌"}\n")
        sb.append("  Accesibilidad: ${if (accessibilityOk) "✅" else "❌"}\n")
        sb.append("  Overlay: ${if (overlayOk) "✅" else "❌"}\n\n")

        if (allPermissionsGranted()) {
            sb.append("Todo listo. Activa el switch para iniciar.")
        } else {
            sb.append("Activa los permisos faltantes.")
        }

        statusText.text = sb.toString()
        btnAccessibility.isEnabled = !accessibilityOk
        btnOverlay.isEnabled = !overlayOk
    }

    private fun allPermissionsGranted(): Boolean {
        val cameraOk = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        return cameraOk && isAccessibilityServiceEnabled() && Settings.canDrawOverlays(this)
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        return enabledServices.any {
            it.resolveInfo.serviceInfo.packageName == packageName &&
            it.resolveInfo.serviceInfo.name == GestureAccessibilityService::class.java.name
        }
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, OVERLAY_PERMISSION_CODE)
        }
    }

    private fun requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_CODE
            )
        }
    }

    private fun startGestureService() {
        val intent = Intent(this, GestureCameraService::class.java)
        ContextCompat.startForegroundService(this, intent)
        statusText.text = "🟢 GestureNav activo\n\nGestos:\n👋 Palma abierta → Recientes\n👈 Mano izquierda → App anterior\n👉 Mano derecha → App siguiente\n✊ Puño → Atrás"
    }

    private fun stopGestureService() {
        val intent = Intent(this, GestureCameraService::class.java)
        stopService(intent)
        statusText.text = "🔴 Servicio detenido"
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateUI()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        updateUI()
    }
}
