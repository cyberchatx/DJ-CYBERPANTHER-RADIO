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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TrafficIncident
import com.example.ui.RadioUiState
import com.example.ui.TrafficUiState
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberAmberContainer
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanContainer
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberEmeraldContainer
import com.example.ui.theme.CyberOutlineSubtle
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberRedContainer
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.CyberTextSecondary

@Composable
fun TrafficScreen(
    state: RadioUiState,
    onRefresh: () -> Unit,
    onReadTrafficAloud: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf("Alle") }
    val filterOptions = listOf("Alle", "Kritisch", "Stau", "Unfall", "Baustelle")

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Schweiz Verkehr",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "TomTom Traffic API v5 • Gesamte Schweiz (A1–A16)",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberTextSecondary,
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("traffic_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Verkehr aktualisieren",
                            tint = CyberCyan,
                        )
                    }
                }
            }

            // Read Aloud CTA
            item {
                Button(
                    onClick = {
                        if (state.isModeratorSpeaking) onStopSpeaking() else onReadTrafficAloud()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isModeratorSpeaking) CyberRed else CyberCyan,
                        contentColor = CyberBg,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("traffic_read_aloud_button"),
                ) {
                    Icon(
                        imageVector = if (state.isModeratorSpeaking) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isModeratorSpeaking) "Verkehrsansage stoppen" else "Verkehrsnachrichten vorlesen (Audio-Ducking)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            when (val t = state.trafficState) {
                TrafficUiState.Loading -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberSurface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(color = CyberCyan)
                                Text(
                                    text = "Lade Live-Verkehrsdaten für die ganze Schweiz…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberTextSecondary,
                                )
                            }
                        }
                    }
                }

                TrafficUiState.MissingApiKey -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberAmberContainer.copy(alpha = 0.5f)),
                            border = BorderStroke(1.dp, CyberAmber.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("traffic_missing_key_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = CyberAmber,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        text = "TomTom API-Key fehlt",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CyberAmber,
                                    )
                                }
                                Text(
                                    text = "Die App ruft echte Schweizer Verkehrsdaten (Genf, Bern, Basel, Zürich, Gotthard, Graubünden, Tessin) direkt über die TomTom Incident Details API ab. Es werden keine erfundenen Demo-Staus angezeigt.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Surface(
                                    color = CyberSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Secret-Name: TOMTOM_API_KEY\nAbdeckung: bbox 5.95, 45.82, 10.49, 47.81 (CH)\nSprache: de-CH",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CyberCyan,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                                Text(
                                    text = "Öffne das Secrets-Panel in AI Studio, trage deinen kostenlosen TomTom Developer Key unter TOMTOM_API_KEY ein und starte den Build neu.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberTextSecondary,
                                )
                            }
                        }
                    }
                }

                is TrafficUiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberRedContainer.copy(alpha = 0.5f)),
                            border = BorderStroke(1.dp, CyberRed.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = CyberRed,
                                    )
                                    Text(
                                        text = "Fehler beim Laden",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CyberRed,
                                    )
                                }
                                Text(
                                    text = t.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedButton(onClick = onRefresh) {
                                    Text("Erneut versuchen")
                                }
                            }
                        }
                    }
                }

                is TrafficUiState.Success -> {
                    val criticalCount = t.incidents.count { it.severityLevel >= 4 }
                    val filtered = t.incidents.filter { inc ->
                        when (selectedFilter) {
                            "Kritisch" -> inc.severityLevel >= 4
                            "Stau" -> inc.categoryLabel.contains("Stau", ignoreCase = true)
                            "Unfall" -> inc.categoryLabel.contains("Unfall", ignoreCase = true)
                            "Baustelle" -> inc.categoryLabel.contains("Baustelle", ignoreCase = true)
                            else -> true
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TrafficStatCard("AKTIV", "${t.incidents.size}", CyberCyan, Modifier.weight(1f))
                            TrafficStatCard("KRITISCH", "$criticalCount", CyberRed, Modifier.weight(1f))
                            TrafficStatCard("STAND", t.updatedAt, CyberEmerald, Modifier.weight(1f))
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filterOptions) { option ->
                                FilterChip(
                                    selected = selectedFilter == option,
                                    onClick = { selectedFilter = option },
                                    label = { Text(option) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberCyanContainer,
                                        selectedLabelColor = CyberCyan,
                                    ),
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CyberEmeraldContainer.copy(alpha = 0.35f)),
                                border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = CyberEmerald,
                                    )
                                    Text(
                                        text = "Keine passenden Störungen gemeldet. Gute Fahrt durch die Schweiz!",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { incident ->
                            TrafficIncidentCard(incident)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TrafficStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        border = BorderStroke(1.dp, CyberOutlineSubtle),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = CyberTextSecondary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
            )
        }
    }
}

@Composable
private fun TrafficIncidentCard(incident: TrafficIncident) {
    val (accent, badgeBg) = when {
        incident.severityLevel >= 4 -> CyberRed to CyberRedContainer
        incident.severityLevel == 3 -> CyberAmber to CyberAmberContainer
        else -> CyberCyan to CyberCyanContainer
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = incident.road,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = incident.categoryLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (incident.delayMinutes > 0) {
                    Text(
                        text = "+${incident.delayMinutes} Min",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }
            }

            val routeLine = if (incident.toLocation.isNotBlank()) {
                "${incident.fromLocation} → ${incident.toLocation}"
            } else {
                incident.fromLocation
            }
            Text(
                text = routeLine,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = incident.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyberTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (incident.lengthKm > 0.0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = CyberSurfaceElevated,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "${incident.lengthKm} km",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberTextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
