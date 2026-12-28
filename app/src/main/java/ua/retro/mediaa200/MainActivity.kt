package ua.retro.mediaa200

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import ua.retro.mediaa200.data.AppSettings
import ua.retro.mediaa200.data.Library
import ua.retro.mediaa200.data.MediaRepository
import ua.retro.mediaa200.playback.PlayerConnection
import ua.retro.mediaa200.ui.MediaA200App

class MainActivity : ComponentActivity() {

    private lateinit var player: PlayerConnection
    private lateinit var settings: AppSettings
    private var library by mutableStateOf<Library?>(null)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            reloadLibrary()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        player = PlayerConnection(applicationContext)
        settings = AppSettings(applicationContext)

        setContent {
            MediaA200App(
                player = player,
                settings = settings,
                library = library,
                onRequestPermission = ::askPermissions,
                onOpenAppSettings = ::openAppSettings,
                onReload = ::reloadLibrary,
                onExit = { finish() },
                onMinimize = { moveTaskToBack(true) },
                onToggleOrientation = ::toggleOrientation,
            )
        }

        if (missingPermissions().isEmpty()) reloadLibrary() else askPermissions()
    }

    override fun onStart() {
        super.onStart()
        player.connect()
    }

    override fun onRestart() {
        super.onRestart()
        // Користувач міг змінити дозволи або додати файли, поки нас не було.
        reloadLibrary()
    }

    override fun onStop() {
        player.disconnect()
        super.onStop()
    }

    private fun requiredPermissions(): List<String> =
        if (Build.VERSION.SDK_INT >= 33) {
            listOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    private fun missingPermissions(): List<String> =
        requiredPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

    private fun askPermissions() {
        val missing = missingPermissions()
        if (missing.isEmpty()) reloadLibrary() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        )
    }

    /** Пункт «Портрет / Альбомна», як у меню «Опції» плеєра A200. */
    private fun toggleOrientation() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun reloadLibrary() {
        lifecycleScope.launch {
            library = MediaRepository.load(applicationContext)
        }
    }
}
