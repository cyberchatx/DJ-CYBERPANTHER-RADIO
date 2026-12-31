package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Traffic
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.RadioTab
import com.example.ui.RadioViewModel
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.IntroSplashScreen
import com.example.ui.screens.ModeratorScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.TrafficScreen
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanContainer
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberpantherRadioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check muss vor setContent, ViewModels und jedem Firebase-Aufruf laufen.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            CyberpantherRadioTheme {
                var showIntro by rememberSaveable { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!showIntro) {
                        CyberpantherRadioApp()
                    }
                    AnimatedVisibility(
                        visible = showIntro,
                        enter = fadeIn(),
                        exit = fadeOut(animationSpec = tween(durationMillis = 450)),
                    ) {
                        IntroSplashScreen(onFinished = { showIntro = false })
                    }
                }
            }
        }
    }
}

@Composable
fun CyberpantherRadioApp(
    viewModel: RadioViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(RadioTab.RADIO) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.userNotice) {
        state.userNotice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            viewModel.consumeNotice()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CyberBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = CyberSurface,
                tonalElevation = 0.dp,
            ) {
                RadioTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val icon = when (tab) {
                        RadioTab.RADIO -> if (selected) Icons.Rounded.Radio else Icons.Outlined.Radio
                        RadioTab.TRAFFIC -> if (selected) Icons.Rounded.Traffic else Icons.Outlined.Traffic
                        RadioTab.MODERATOR -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                        RadioTab.ADMIN -> if (selected) Icons.Rounded.AdminPanelSettings else Icons.Outlined.AdminPanelSettings
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CyberCyan,
                            selectedTextColor = CyberCyan,
                            indicatorColor = CyberCyanContainer,
                            unselectedIconColor = CyberTextMuted,
                            unselectedTextColor = CyberTextMuted,
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                when (tab) {
                    RadioTab.RADIO -> RadioScreen(
                        state = state,
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::playNext,
                        onPrevious = viewModel::playPrevious,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onSeek = viewModel::seekTo,
                        onSelectTrack = { viewModel.playTrack(it) },
                        onAnnounceTrack = { viewModel.announceCurrentTrack(speak = true) },
                        onStopSpeaking = viewModel::stopSpeaking,
                        onOpenTrafficTab = { currentTab = RadioTab.TRAFFIC },
                        onOpenModeratorTab = { currentTab = RadioTab.MODERATOR },
                        onEnableLiveSync = viewModel::enableLiveSync,
                        onDisableLiveSync = viewModel::disableLiveSyncForPrivate,
                    )

                    RadioTab.TRAFFIC -> TrafficScreen(
                        state = state,
                        onRefresh = viewModel::refreshTraffic,
                        onReadTrafficAloud = { viewModel.announceTrafficBulletin(speak = true) },
                        onStopSpeaking = viewModel::stopSpeaking,
                    )

                    RadioTab.MODERATOR -> ModeratorScreen(
                        state = state,
                        onAnnounceTrack = { viewModel.announceCurrentTrack(speak = true) },
                        onAnnounceTraffic = { viewModel.announceTrafficBulletin(speak = true) },
                        onAnnounceSeason = { viewModel.announceSeasonalGreeting(speak = true) },
                        onSendListenerMessage = { viewModel.submitListenerMessage(it, speak = true) },
                        onSpeakText = viewModel::speakMessage,
                        onStopSpeaking = viewModel::stopSpeaking,
                    )

                    RadioTab.ADMIN -> AdminScreen(
                        state = state,
                        onSaveStationProfile = viewModel::updateStationNameAndTagline,
                        onPickLogo = viewModel::importStationLogo,
                        onResetLogo = viewModel::resetStationLogo,
                        onImportTrack = viewModel::importTrackFromUri,
                        onUpdateTrackCategory = viewModel::updateTrackCategory,
                        onToggleTrackEnabled = viewModel::toggleTrackEnabled,
                        onDeleteCustomTrack = viewModel::deleteCustomTrack,
                        onPlayTrack = { track ->
                            viewModel.playTrack(track)
                            currentTab = RadioTab.RADIO
                        },
                        onUpdateModeratorStyle = viewModel::updateModeratorStyle,
                        onUpdateAutoModeration = viewModel::updateAutoModeration,
                        onUpdateTtsEnabled = viewModel::updateTtsEnabled,
                        onUpdateTrafficSettings = viewModel::updateTrafficSettings,
                        onUpdateNewYearMaxPlays = viewModel::updateNewYearMaxPlays,
                        onUpdateDatePreset = viewModel::updateDatePreset,
                        onResetTodayCounters = viewModel::resetTodayPlayCounters,
                        onSyncToCloud = viewModel::syncAllToCloud,
                        onBroadcastTrackLive = viewModel::broadcastTrackToAllListeners,
                        onReturnToAutoRotation = viewModel::returnBroadcastToAutoRotation,
                    )
                }
            }
        }
    }
}
