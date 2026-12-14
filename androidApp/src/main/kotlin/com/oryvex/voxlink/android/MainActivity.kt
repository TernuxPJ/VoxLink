package com.oryvex.voxlink.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.oryvex.voxlink.android.service.VoxMicForegroundService
import com.oryvex.voxlink.android.ui.AndroidAppScreen
import com.oryvex.voxlink.shared.ui.theme.VoxLinkTheme

class MainActivity : ComponentActivity() {

    private var hasMicPermission by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasMicPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            checkMicPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hasMicPermission = checkMicPermission()
        requestNeededPermissionsIfMissing()

        setContent {
            VoxLinkTheme {
                AndroidAppScreen(
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = { requestNeededPermissionsIfMissing() },
                    onStartStreaming = { mode, host, port ->
                        VoxMicForegroundService.start(this, mode, host, port)
                    },
                    onStopStreaming = {
                        VoxMicForegroundService.stop(this)
                    },
                    onToggleMute = {
                        VoxMicForegroundService.toggleMute(this)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasMicPermission = checkMicPermission()
    }

    private fun checkMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNeededPermissionsIfMissing() {
        val toRequest = mutableListOf<String>()
        if (!checkMicPermission()) {
            toRequest += Manifest.permission.RECORD_AUDIO
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                toRequest += Manifest.permission.POST_NOTIFICATIONS
            }
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        }
    }
}
