package com.rgassistant.app

import android.Manifest
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rgassistant.app.permissions.PermissionManager
import com.rgassistant.app.service.WakeWordService
import com.rgassistant.app.ui.RGAssistantAppUI
import com.rgassistant.app.ui.theme.RGAssistantTheme

class MainActivity : ComponentActivity() {

    private val app by lazy { application as RGAssistantApp }

    private var pendingMicActionAfterPermission = false

    private val singlePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        app.assistantController.refreshPermissionsAndContactsCount()
        if (pendingMicActionAfterPermission && granted) {
            pendingMicActionAfterPermission = false
            if (app.settingsRepository.settings.value.wakeWordEnabled) {
                WakeWordService.start(this)
            }
            app.assistantController.startManualCommandListening()
        } else {
            pendingMicActionAfterPermission = false
        }
    }

    private val multiPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        app.assistantController.refreshPermissionsAndContactsCount()
        val perms = PermissionManager.snapshot(this)
        if (perms.recordAudioGranted && app.settingsRepository.settings.value.wakeWordEnabled) {
            WakeWordService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0A0E14")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0A0E14"))
        )
        super.onCreate(savedInstanceState)

        // Ask only missing permissions from the 3 strictly required ones; never re-prompt granted ones
        val missing = PermissionManager.missingPermissions(this)
        if (missing.isNotEmpty()) {
            multiPermissionLauncher.launch(missing)
        } else if (app.settingsRepository.settings.value.wakeWordEnabled) {
            WakeWordService.start(this)
        }

        setContent {
            RGAssistantTheme {
                val state by app.assistantController.uiState.collectAsStateWithLifecycle()

                RGAssistantAppUI(
                    state = state,
                    onMicClick = {
                        if (PermissionManager.isGranted(this, Manifest.permission.RECORD_AUDIO)) {
                            app.assistantController.startManualCommandListening()
                        } else {
                            pendingMicActionAfterPermission = true
                            singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onCancelClick = { app.assistantController.cancelActiveSession() },
                    onToggleWakeWord = { enabled ->
                        if (enabled && !PermissionManager.isGranted(this, Manifest.permission.RECORD_AUDIO)) {
                            app.settingsRepository.updateWakeWordEnabled(true)
                            singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            app.assistantController.setWakeWordEnabled(enabled)
                        }
                    },
                    onToggleOfflineOnly = { app.settingsRepository.updatePreferOffline(it) },
                    onToggleConfirmBeforeCall = { app.settingsRepository.updateConfirmBeforeDialing(it) },
                    onSelectLanguage = { app.settingsRepository.updateLanguage(it) },
                    onSpeechRateChanged = { app.settingsRepository.updateVoiceSpeechRate(it) },
                    onTestVoice = { app.assistantController.testMaleVoice() },
                    onRequestPermission = { permission ->
                        if (!PermissionManager.isGranted(this, permission)) {
                            singlePermissionLauncher.launch(permission)
                        }
                    },
                    onSelectClarification = { app.assistantController.selectClarificationOption(it) },
                    onConfirmCall = { app.assistantController.confirmPendingCall() },
                    onOpenTtsSettings = { PermissionManager.openTtsSettings(this) },
                    onOpenAppSettings = { PermissionManager.openAppSettings(this) },
                    onOpenBatterySettings = { PermissionManager.openBatteryOptimizationSettings(this) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        app.assistantController.refreshPermissionsAndContactsCount()
    }
}
