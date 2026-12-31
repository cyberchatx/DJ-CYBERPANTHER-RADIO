package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RadioTrack
import com.example.data.TrackCategory
import com.example.data.TrackEligibility
import com.example.ui.RadioUiState
import com.example.ui.TrafficUiState
import com.example.ui.components.AdFreeBadge
import com.example.ui.components.CategoryPill
import com.example.ui.components.LiveEqualizerBars
import com.example.ui.components.OnAirBadge
import com.example.ui.components.StationLogoEmblem
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberAmberContainer
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanContainer
import com.example.ui.theme.CyberIce
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberOutlineSubtle
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextSecondary

@Composable
fun RadioScreen(
    state: RadioUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSeek: (Int) -> Unit,
    onSelectTrack: (RadioTrack) -> Unit,
    onAnnounceTrack: () -> Unit,
    onStopSpeaking: () -> Unit,
    onOpenTrafficTab: () -> Unit,
    onOpenModeratorTab: () -> Unit,
    onEnableLiveSync: () -> Unit,
    onDisableLiveSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentTrack = state.currentTrack
    val currentEligibility = currentTrack?.let { state.eligibilityByTrackId[it.id] }
    val durationMs = state.playback.durationMs.coerceAtLeast(1)
    val sliderPos = (state.playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E142D), CyberBg, CyberBg),
                ),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Status Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.config.stationName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${state.activeDate.toGermanLabel()} • ${state.eligibleCount}/${state.tracks.size} aktiv",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberTextSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OnAirBadge(isPlaying = state.playback.isPlaying)
                        AdFreeBadge()
                    }
                }
            }

            // Hero Deck Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    border = BorderStroke(1.dp, CyberOutlineSubtle),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Live-Sync Broadcast Bar
                        Surface(
                            color = if (state.isLiveSyncEnabled) CyberCyanContainer.copy(alpha = 0.7f) else CyberSurfaceVariant,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (state.isLiveSyncEnabled) CyberCyan.copy(alpha = 0.6f) else CyberOutlineSubtle,
                            ),
                            onClick = {
                                if (state.isLiveSyncEnabled) onDisableLiveSync() else onEnableLiveSync()
                            },
                            modifier = Modifier.testTag("live_sync_toggle_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (state.isLiveSyncEnabled) CyberCyan else CyberTextMuted),
                                )
                                val syncLabel = when {
                                    state.isLiveSyncEnabled && state.liveBroadcast?.isAdminOverride == true ->
                                        "LIVE-SYNC • ADMIN LIVE"
                                    state.isLiveSyncEnabled && state.liveBroadcast?.isNewYearSlot == true ->
                                        "LIVE-SYNC • SILVESTER ${state.liveBroadcast.newYearSlotIndex}/4"
                                    state.isLiveSyncEnabled ->
                                        "LIVE-SYNC • ALLE GLEICH"
                                    else ->
                                        "PRIVAT • ZU LIVE-SYNC"
                                }
                                Text(
                                    text = syncLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (state.isLiveSyncEnabled) CyberCyan else CyberTextSecondary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        StationLogoEmblem(
                            customLogoPath = state.config.customLogoPath,
                            isPlaying = state.playback.isPlaying,
                            isSpeaking = state.isModeratorSpeaking,
                            size = 204.dp,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        LiveEqualizerBars(
                            isActive = state.playback.isPlaying || state.isModeratorSpeaking,
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(28.dp),
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (currentTrack != null) {
                            CategoryPill(
                                category = currentTrack.category,
                                customLabel = currentEligibility?.statusBadge ?: currentTrack.category.shortBadge,
                                isActive = currentEligibility?.isPlayableNow ?: true,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = currentTrack.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${currentTrack.artist} • ${currentTrack.fileName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyberTextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(
                                text = "Kein Song für heute aktiv",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        }

                        if (state.playback.isDucked) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "KI-Moderator spricht – Musik geduckt",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyberMagenta,
                            )
                        }

                        state.playback.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Progress Bar
                        Slider(
                            value = sliderPos,
                            onValueChange = { fraction ->
                                onSeek((fraction * state.playback.durationMs).toInt())
                            },
                            enabled = state.playback.durationMs > 0 && !state.isLiveSyncEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = CyberCyan,
                                activeTrackColor = CyberCyan,
                                inactiveTrackColor = CyberSurfaceElevated,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("radio_seek_slider"),
                        )
                        if (state.isLiveSyncEnabled) {
                            state.liveBroadcast?.nextTrack?.let { next ->
                                Text(
                                    text = "Nächster Live-Track: ${next.title} (in ${formatDurationMs(state.liveBroadcast.remainingMs.toInt())})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatDurationMs(state.playback.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = CyberTextSecondary,
                            )
                            Text(
                                text = formatDurationMs(state.playback.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = CyberTextSecondary,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Main Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onToggleShuffle,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("shuffle_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Zufallswiedergabe",
                                    tint = if (state.shuffleEnabled) CyberCyan else CyberTextMuted,
                                )
                            }

                            FilledTonalIconButton(
                                onClick = onPrevious,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = CyberSurfaceElevated,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("prev_track_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Vorheriger Song",
                                    modifier = Modifier.size(30.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(CyberCyan, CyberMagenta),
                                        ),
                                    )
                                    .clickable(onClick = onTogglePlay)
                                    .testTag("play_pause_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (state.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.playback.isPlaying) "Pause" else "Abspielen",
                                    tint = CyberBg,
                                    modifier = Modifier.size(38.dp),
                                )
                            }

                            FilledTonalIconButton(
                                onClick = onNext,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = CyberSurfaceElevated,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("next_track_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Nächster Song",
                                    modifier = Modifier.size(30.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (state.isModeratorSpeaking) onStopSpeaking() else onAnnounceTrack()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("quick_announce_button"),
                            ) {
                                Icon(
                                    imageVector = if (state.isModeratorSpeaking) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                                    contentDescription = if (state.isModeratorSpeaking) "Ansage stoppen" else "Song ansagen",
                                    tint = if (state.isModeratorSpeaking) CyberMagenta else CyberCyan,
                                )
                            }
                        }
                    }
                }
            }

            // Quick Info Row: Traffic + Silvester Limit
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Traffic CH Chip Card
                    Card(
                        onClick = onOpenTrafficTab,
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        border = BorderStroke(1.dp, CyberOutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_traffic_card"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Traffic,
                                    contentDescription = null,
                                    tint = CyberAmber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "VERKEHR CH",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyberAmber,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val trafficSummary = when (val t = state.trafficState) {
                                is TrafficUiState.Success -> "${t.incidents.size} Meldungen"
                                TrafficUiState.Loading -> "Lade TomTom…"
                                TrafficUiState.MissingApiKey -> "Key fehlt"
                                is TrafficUiState.Error -> "Offline"
                            }
                            val trafficSub = when (val t = state.trafficState) {
                                is TrafficUiState.Success -> "Stand ${t.updatedAt} Uhr"
                                TrafficUiState.MissingApiKey -> "TOMTOM_API_KEY"
                                else -> "Tippen für Details"
                            }
                            Text(
                                text = trafficSummary,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = trafficSub,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyberTextSecondary,
                                maxLines = 1,
                            )
                        }
                    }

                    // New Year Mix Daily Quota Card
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (state.activeDate.isNewYearsEve) CyberAmberContainer else CyberSurface,
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (state.activeDate.isNewYearsEve) CyberAmber.copy(alpha = 0.6f) else CyberOutlineSubtle,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Celebration,
                                    contentDescription = null,
                                    tint = CyberAmber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "SILVESTER-MIX",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyberAmber,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${state.newYearPlaysToday} / ${state.config.newYearMaxDailyPlays} heute",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = {
                                    (state.newYearPlaysToday.toFloat() / state.config.newYearMaxDailyPlays.coerceAtLeast(1)).coerceIn(0f, 1f)
                                },
                                color = CyberAmber,
                                trackColor = CyberSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }
            }

            // Live Moderator Card
            state.latestModeratorMessage?.let { latest ->
                item {
                    Card(
                        onClick = onOpenModeratorTab,
                        colors = CardDefaults.cardColors(containerColor = CyberSurfaceVariant),
                        border = BorderStroke(1.dp, CyberMagenta.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_moderator_card"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = CyberMagenta,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "KI-MODERATOR • ${latest.timestampLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CyberMagenta,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (state.isModeratorSpeaking) onStopSpeaking() else onAnnounceTrack()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        text = if (state.isModeratorSpeaking) "Stopp" else "Ansagen",
                                        color = CyberCyan,
                                    )
                                }
                            }
                            Text(
                                text = latest.script,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Playlist / Schedule Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Sendeplan & Musikbibliothek",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${state.tracks.size} Titel",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberTextSecondary,
                    )
                }
            }

            items(state.tracks, key = { it.id }) { track ->
                val eligibility = state.eligibilityByTrackId[track.id]
                TrackScheduleRow(
                    track = track,
                    isCurrent = track.id == state.currentTrackId,
                    isPlaying = track.id == state.currentTrackId && state.playback.isPlaying,
                    eligibility = eligibility,
                    onClick = { onSelectTrack(track) },
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TrackScheduleRow(
    track: RadioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    eligibility: TrackEligibility?,
    onClick: () -> Unit,
) {
    val playable = eligibility?.isPlayableNow ?: false
    val borderColor = when {
        isCurrent -> CyberCyan
        !playable -> CyberOutlineSubtle.copy(alpha = 0.6f)
        else -> CyberOutlineSubtle
    }
    val containerColor = when {
        isCurrent -> CyberCyanContainer.copy(alpha = 0.45f)
        playable -> CyberSurface
        else -> CyberSurface.copy(alpha = 0.55f)
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("track_row_${track.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            !playable -> CyberSurfaceVariant
                            track.category == TrackCategory.NEW_YEAR_EXCLUSIVE -> CyberAmberContainer
                            track.category == TrackCategory.CHRISTMAS -> Color(0xFF10334A)
                            else -> CyberSurfaceElevated
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        !playable -> Icons.Rounded.Lock
                        isPlaying -> Icons.Rounded.GraphicEq
                        track.category == TrackCategory.NEW_YEAR_EXCLUSIVE -> Icons.Rounded.Celebration
                        track.category == TrackCategory.CHRISTMAS -> Icons.Rounded.AcUnit
                        else -> Icons.Rounded.MusicNote
                    },
                    contentDescription = null,
                    tint = when {
                        !playable -> CyberTextMuted
                        track.category == TrackCategory.NEW_YEAR_EXCLUSIVE -> CyberAmber
                        track.category == TrackCategory.CHRISTMAS -> CyberIce
                        else -> CyberCyan
                    },
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (playable) MaterialTheme.colorScheme.onSurface else CyberTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = eligibility?.reason ?: track.category.ruleDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyberTextSecondary.copy(alpha = if (playable) 1f else 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            CategoryPill(
                category = track.category,
                customLabel = eligibility?.statusBadge ?: track.category.shortBadge,
                isActive = playable,
            )
        }
    }
}
