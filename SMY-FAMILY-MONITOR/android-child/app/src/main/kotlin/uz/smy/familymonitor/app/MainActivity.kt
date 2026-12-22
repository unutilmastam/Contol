package uz.smy.familymonitor.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.smy.familymonitor.domain.Module

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private var requested: String? = null

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Android dialogni ko'rsatmay rad etsa (avval ikki marta rad etilgan), faqat sozlamalar orqali yoqish mumkin
        val permission = requested
        if (!granted && permission != null && !shouldShowRequestPermissionRationale(permission)) openAppSettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) {
                darkColorScheme(primary = Color(0xFF84B9F3), onPrimary = Color(0xFF0B2F5C))
            } else {
                lightColorScheme(primary = Color(0xFF1B64BE))
            }
            MaterialTheme(colorScheme = colors) {
                val state by model.state.collectAsStateWithLifecycle()
                AppScreen(
                    state = state,
                    onPair = model::pair,
                    onRepair = model::startRepairing,
                    onSync = model::sync,
                    onGrant = ::grant,
                    onAppSettings = ::openAppSettings,
                    onBattery = { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.onResume()
    }

    private fun grant(module: Module) = when (module) {
        Module.USAGE -> open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        Module.CALLS -> request(Manifest.permission.READ_CALL_LOG)
        Module.MESSAGES -> request(Manifest.permission.READ_SMS)
        Module.NOTIFICATIONS ->
            if (Build.VERSION.SDK_INT >= 33) request(Manifest.permission.POST_NOTIFICATIONS)
            else open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private fun request(permission: String) {
        requested = permission
        permissionRequest.launch(permission)
    }

    private fun openAppSettings() = open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
