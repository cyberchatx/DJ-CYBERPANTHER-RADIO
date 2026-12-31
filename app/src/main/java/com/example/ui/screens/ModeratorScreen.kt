package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ModeratorMessage
import com.example.ui.RadioUiState
import com.example.ui.components.LiveEqualizerBars
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberAmberContainer
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberMagentaContainer
import com.example.ui.theme.CyberOutline
import com.example.ui.theme.CyberOutlineSubtle
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.CyberTextSecondary

@Composable
fun ModeratorScreen(
    state: RadioUiState,
    onAnnounceTrack: () -> Unit,
    onAnnounceTraffic: () -> Unit,
    onAnnounceSeason: () -> Unit,
    onSendListenerMessage: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CyberBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "KI-Moderator",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Stil: ${state.config.moderatorStyle.displayLabel} • Sprachausgabe ${if (state.config.ttsEnabled) "aktiv" else "aus"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberTextSecondary,
                    )
                }
            }

            // Firebase AI Logic Notice Banner
            if (!state.isAiLiveConnected) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberAmberContainer.copy(alpha = 0.4f)),
                        border = BorderStroke(1.dp, CyberAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = CyberAmber,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = state.aiStatusNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Voice Studio Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    border = BorderStroke(1.dp, CyberMagenta.copy(alpha = 0.4f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = CyberMagenta,
                                )
                                Text(
                                    text = if (state.isModeratorSpeaking) "DJ spricht live…" else "Studio bereit",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (state.isModeratorSpeaking) {
                                TextButton(onClick = onStopSpeaking) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = CyberMagenta)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Stopp", color = CyberMagenta)
                                }
                            }
                        }

                        LiveEqualizerBars(
                            isActive = state.isModeratorSpeaking,
                            barColor = CyberMagenta,
                            secondaryColor = CyberCyan,
                            barCount = 24,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp),
                        )

                        // Quick Action Chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AssistChip(
                                onClick = onAnnounceTrack,
                                label = { Text("Song ansagen") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = CyberSurfaceVariant,
                                    labelColor = CyberCyan,
                                    leadingIconContentColor = CyberCyan,
                                ),
                                modifier = Modifier.testTag("mod_chip_song"),
                            )
                            AssistChip(
                                onClick = onAnnounceTraffic,
                                label = { Text("Verkehr CH") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Traffic, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = CyberSurfaceVariant,
                                    labelColor = CyberAmber,
                                    leadingIconContentColor = CyberAmber,
                                ),
                                modifier = Modifier.testTag("mod_chip_traffic"),
                            )
                        }
                        AssistChip(
                            onClick = onAnnounceSeason,
                            label = { Text("Saison- / Silvester-Ansage") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Celebration, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = CyberMagentaContainer,
                                labelColor = CyberMagenta,
                                leadingIconContentColor = CyberMagenta,
                            ),
                            modifier = Modifier.testTag("mod_chip_season"),
                        )
                    }
                }
            }

            // Custom Listener Prompt
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Gruss oder Wunsch an den Moderator…") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberOutline,
                            focusedContainerColor = CyberSurface,
                            unfocusedContainerColor = CyberSurface,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mod_input"),
                    )
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendListenerMessage(inputText)
                                inputText = ""
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = CyberCyan,
                            contentColor = CyberBg,
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("mod_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "An Moderator senden",
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Letzte Ansagen",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            items(state.moderatorMessages, key = { it.id }) { msg ->
                ModeratorMessageCard(
                    message = msg,
                    isSpeaking = state.isModeratorSpeaking,
                    onSpeak = { onSpeakText(msg.script) },
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ModeratorMessageCard(
    message: ModeratorMessage,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        border = BorderStroke(1.dp, CyberOutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = CyberMagentaContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "${message.roleLabel} • ${message.timestampLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyberMagenta,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                IconButton(
                    onClick = onSpeak,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = "Ansage vorlesen",
                        tint = CyberCyan,
                    )
                }
            }
            Text(
                text = message.script,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
