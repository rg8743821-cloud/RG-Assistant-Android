package com.rgassistant.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rgassistant.app.data.model.AssistantUiState
import com.rgassistant.app.data.model.ContactRecord
import com.rgassistant.app.data.model.SpeechLanguage
import com.rgassistant.app.ui.screens.HomeScreen
import com.rgassistant.app.ui.screens.SettingsScreen

private enum class RGScreen { HOME, SETTINGS }

@Composable
fun RGAssistantAppUI(
    state: AssistantUiState,
    onMicClick: () -> Unit,
    onCancelClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onToggleConfirmBeforeCall: (Boolean) -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onSpeechRateChanged: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onRequestPermission: (String) -> Unit,
    onSelectClarification: (ContactRecord) -> Unit,
    onConfirmCall: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    var currentScreen by remember { mutableStateOf(RGScreen.HOME) }

    when (currentScreen) {
        RGScreen.HOME -> HomeScreen(
            state = state,
            onMicClick = onMicClick,
            onCancelClick = onCancelClick,
            onToggleWakeWord = onToggleWakeWord,
            onRequestPermission = onRequestPermission,
            onSelectClarification = onSelectClarification,
            onConfirmCall = onConfirmCall,
            onOpenSettings = { currentScreen = RGScreen.SETTINGS },
            onOpenAppSettings = onOpenAppSettings
        )

        RGScreen.SETTINGS -> SettingsScreen(
            state = state,
            onBack = { currentScreen = RGScreen.HOME },
            onToggleWakeWord = onToggleWakeWord,
            onToggleOfflineOnly = onToggleOfflineOnly,
            onToggleConfirmBeforeCall = onToggleConfirmBeforeCall,
            onSelectLanguage = onSelectLanguage,
            onSpeechRateChanged = onSpeechRateChanged,
            onTestVoice = onTestVoice,
            onOpenTtsSettings = onOpenTtsSettings,
            onOpenBatterySettings = onOpenBatterySettings
        )
    }
}
