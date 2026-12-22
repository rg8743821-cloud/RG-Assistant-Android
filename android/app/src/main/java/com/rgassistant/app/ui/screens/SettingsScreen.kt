package com.rgassistant.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rgassistant.app.data.model.AssistantUiState
import com.rgassistant.app.data.model.SpeechLanguage
import com.rgassistant.app.ui.theme.RGColors

@Composable
fun SettingsScreen(
    state: AssistantUiState,
    onBack: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onToggleConfirmBeforeCall: (Boolean) -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onSpeechRateChanged: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RGColors.Background)
            .systemBarsPadding()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = RGColors.TextPrimary
                )
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Wake Word & Recognition
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Voice Activation", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))

                ToggleRow(
                    title = "Enable \"Hey RG\" wake word",
                    subtitle = "Runs a local microphone foreground service",
                    checked = state.settings.wakeWordEnabled,
                    onCheckedChange = onToggleWakeWord
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = RGColors.Border)

                ToggleRow(
                    title = "Prefer offline speech recognition",
                    subtitle = if (state.offlineRecognitionAvailable) {
                        "On-device recognition supported on this phone"
                    } else {
                        "Download Hindi / English offline packs in Android Settings"
                    },
                    checked = state.settings.preferOfflineRecognition,
                    onCheckedChange = onToggleOfflineOnly
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = RGColors.Border)

                ToggleRow(
                    title = "Confirm before dialing",
                    subtitle = "Ask once before placing the SIM call after matching",
                    checked = state.settings.confirmBeforeDialing,
                    onCheckedChange = onToggleConfirmBeforeCall
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Language Selection
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Speech Language", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SpeechLanguage.entries.forEach { lang ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.settings.language == lang,
                            onClick = { onSelectLanguage(lang) },
                            colors = RadioButtonDefaults.colors(selectedColor = RGColors.AccentBlue)
                        )
                        Text(
                            text = lang.displayLabel,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Voice Output (mature male voice tuning)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Male Voice Output (TTS)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.offlineTtsVoiceName ?: "Using device default male-tuned TTS voice",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Speaking speed: ${String.format(java.util.Locale.US, "%.2f", state.settings.voiceSpeechRate)}x",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = state.settings.voiceSpeechRate,
                    onValueChange = onSpeechRateChanged,
                    valueRange = 0.80f..1.15f,
                    colors = SliderDefaults.colors(
                        thumbColor = RGColors.AccentBlue,
                        activeTrackColor = RGColors.AccentBlue
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RGColors.Border)
                    ) {
                        Text("Test Voice", color = RGColors.TextPrimary)
                    }
                    OutlinedButton(
                        onClick = onOpenTtsSettings,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RGColors.Border)
                    ) {
                        Text("Voice Packs", color = RGColors.TextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Battery optimization & Privacy
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Background Reliability & Privacy", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.permissions.ignoringBatteryOptimizations) {
                        "Battery optimization is set to Unrestricted."
                    } else {
                        "Some phones pause background voice listening to save battery."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RGColors.Border)
                ) {
                    Text("Open Battery Optimization Settings", color = RGColors.TextPrimary)
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = RGColors.Border)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "All contacts and voice commands stay strictly on your phone. RG Assistant never records, uploads, or stores audio files, and never sends contacts to any server.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = RGColors.AccentBlue
            )
        )
    }
}
