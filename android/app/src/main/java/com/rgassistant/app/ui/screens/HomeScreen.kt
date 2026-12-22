package com.rgassistant.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rgassistant.app.R
import com.rgassistant.app.data.model.AssistantMode
import com.rgassistant.app.data.model.AssistantUiState
import com.rgassistant.app.data.model.ContactRecord
import com.rgassistant.app.ui.theme.RGColors

@Composable
fun HomeScreen(
    state: AssistantUiState,
    onMicClick: () -> Unit,
    onCancelClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onRequestPermission: (String) -> Unit,
    onSelectClarification: (ContactRecord) -> Unit,
    onConfirmCall: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val isListening = state.mode == AssistantMode.COMMAND_LISTENING
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RGColors.Background)
            .systemBarsPadding()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        // Header: RG Assistant logo, name, and Settings action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_rg_logo),
                    contentDescription = "RG Assistant logo",
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "RG Assistant",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Voice Calling · Local & Private",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = RGColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Primary voice & command status panel
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                val statusColor = when (state.mode) {
                    AssistantMode.COMMAND_LISTENING -> RGColors.AccentBlue
                    AssistantMode.WAKE_LISTENING, AssistantMode.CALL_DISPATCHED -> RGColors.StatusGreen
                    AssistantMode.CLARIFYING, AssistantMode.CONFIRMING_CALL -> RGColors.StatusAmber
                    AssistantMode.ERROR -> RGColors.StatusRed
                    else -> RGColors.TextSecondary
                }

                Text(
                    text = state.statusTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = statusColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.statusDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RGColors.TextPrimary
                )

                if (state.lastHeardText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = RGColors.Border)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Heard command",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "\"${state.lastHeardText}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (state.spokenResponse.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Voice reply",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = state.spokenResponse,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RGColors.TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onMicClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RGColors.AccentBlue,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isListening) "Listening..." else "Speak Command",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (state.mode == AssistantMode.COMMAND_LISTENING ||
                        state.mode == AssistantMode.CLARIFYING ||
                        state.mode == AssistantMode.CONFIRMING_CALL
                    ) {
                        OutlinedButton(
                            onClick = onCancelClick,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RGColors.Border)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel",
                                tint = RGColors.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Clarification picker when multiple contacts or phone numbers match
        if (state.clarificationOptions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = RGColors.Surface,
                border = BorderStroke(1.dp, RGColors.StatusAmber.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = state.clarificationHeading ?: "Select the exact number",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    state.clarificationOptions.forEachIndexed { index, record ->
                        OutlinedButton(
                            onClick = { onSelectClarification(record) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RGColors.Border)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${index + 1}. ${record.displayName}",
                                        color = RGColors.TextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${record.numberTypeLabel} · ${record.phoneNumber}",
                                        color = RGColors.TextSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = "Call ${record.displayName}",
                                    tint = RGColors.StatusGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Explicit confirmation step when user enables Confirm Before Dialing
        if (state.mode == AssistantMode.CONFIRMING_CALL && state.activeContact != null) {
            val contact = state.activeContact
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = RGColors.Surface,
                border = BorderStroke(1.dp, RGColors.AccentBlue.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${contact.numberTypeLabel} · ${contact.phoneNumber}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = RGColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onConfirmCall,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RGColors.StatusGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Call Now")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Wake word quick toggle row
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hey RG wake listening",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (state.wakeServiceRunning) {
                            "Active locally in background"
                        } else {
                            "Disabled — tap Speak Command to call"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = state.settings.wakeWordEnabled,
                    onCheckedChange = onToggleWakeWord,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RGColors.AccentBlue
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Permission status (strictly the 3 calling assistant permissions only)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RGColors.Surface,
            border = BorderStroke(1.dp, RGColors.Border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Permissions",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))

                PermissionRow(
                    title = "Contacts (READ_CONTACTS)",
                    detail = if (state.permissions.readContactsGranted) {
                        val loaded = state.contactsCountLoaded
                        if (loaded != null) "Granted · $loaded saved numbers" else "Granted"
                    } else {
                        "Needed to match real saved contacts"
                    },
                    granted = state.permissions.readContactsGranted,
                    onGrantClick = { onRequestPermission(android.Manifest.permission.READ_CONTACTS) }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = RGColors.Border)

                PermissionRow(
                    title = "Phone Calls (CALL_PHONE)",
                    detail = if (state.permissions.callPhoneGranted) {
                        "Granted · Direct ACTION_CALL enabled"
                    } else {
                        "Optional — falls back to dialer if denied"
                    },
                    granted = state.permissions.callPhoneGranted,
                    onGrantClick = { onRequestPermission(android.Manifest.permission.CALL_PHONE) }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = RGColors.Border)

                PermissionRow(
                    title = "Microphone (RECORD_AUDIO)",
                    detail = if (state.permissions.recordAudioGranted) {
                        "Granted · On-device voice only"
                    } else {
                        "Needed for Hey RG and calling commands"
                    },
                    granted = state.permissions.recordAudioGranted,
                    onGrantClick = { onRequestPermission(android.Manifest.permission.RECORD_AUDIO) }
                )

                if (!state.permissions.readContactsGranted ||
                    !state.permissions.callPhoneGranted ||
                    !state.permissions.recordAudioGranted
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RGColors.Border)
                    ) {
                        Text(
                            text = "Open App Permission Settings",
                            color = RGColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    detail: String,
    granted: Boolean,
    onGrantClick: () -> Unit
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
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) RGColors.StatusGreen else RGColors.TextSecondary
            )
        }
        if (!granted) {
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onGrantClick,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, RGColors.AccentBlue)
            ) {
                Text(
                    text = "Allow",
                    color = RGColors.AccentBlue,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
