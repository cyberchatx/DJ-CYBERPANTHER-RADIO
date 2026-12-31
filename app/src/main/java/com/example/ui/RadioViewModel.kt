package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ModeratorSpeechController
import com.example.audio.PlaybackSnapshot
import com.example.audio.RadioPlayerController
import com.example.data.AdminAccessPolicy
import com.example.data.AiModeratorRepository
import com.example.data.FirebaseAiModeratorRepository
import com.example.data.LiveBroadcastEngine
import com.example.data.LiveBroadcastState
import com.example.data.LocalStudioModeratorRepository
import com.example.data.ModeratorMessage
import com.example.data.ModeratorStyle
import com.example.data.RadioCalendarDate
import com.example.data.RadioLocalStore
import com.example.data.RadioScheduler
import com.example.data.RadioTrack
import com.example.data.ResolvedBroadcast
import com.example.data.ScheduleDatePreset
import com.example.data.StationConfig
import com.example.data.TomTomTrafficRepository
import com.example.data.TrackCategory
import com.example.data.TrackEligibility
import com.example.data.TrafficFetchResult
import com.example.data.TrafficIncident
import com.example.firebase.FirebaseRadioRepository
import com.example.firebase.FirebaseRuntime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

enum class RadioTab(val label: String) {
    RADIO("Radio"),
    TRAFFIC("Verkehr"),
    MODERATOR("KI-DJ"),
    ADMIN("Admin"),
}

sealed interface TrafficUiState {
    data object Loading : TrafficUiState
    data object MissingApiKey : TrafficUiState
    data class Success(val incidents: List<TrafficIncident>, val updatedAt: String) : TrafficUiState
    data class Error(val message: String) : TrafficUiState
}

data class RadioUiState(
    val config: StationConfig = StationConfig(),
    val activeDate: RadioCalendarDate = RadioCalendarDate.today(),
    val tracks: List<RadioTrack> = emptyList(),
    val dailyPlays: Map<String, Int> = emptyMap(),
    val currentTrackId: String? = null,
    val shuffleEnabled: Boolean = false,
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val isModeratorSpeaking: Boolean = false,
    val isTtsAvailable: Boolean = false,
    val isAiLiveConnected: Boolean = false,
    val aiStatusNote: String = "",
    val moderatorMessages: List<ModeratorMessage> = emptyList(),
    val trafficState: TrafficUiState = TrafficUiState.MissingApiKey,
    val userNotice: String? = null,
    val isFirebaseConfigured: Boolean = false,
    val isFirestoreReady: Boolean = false,
    val isGoogleSignInReady: Boolean = false,
    val signedInEmail: String? = null,
    val isSignedInAdmin: Boolean = false,
    val isCloudSyncing: Boolean = false,
    val isLiveSyncEnabled: Boolean = true,
    val liveBroadcast: ResolvedBroadcast? = null,
    val adminBroadcastOverride: LiveBroadcastState? = null,
    val firebaseStatusMessage: String =
        "Firebase-SDK (Firestore, Google-Login, App Check & Gemini AI Logic) ist integriert.",
) {
    val currentTrack: RadioTrack?
        get() = tracks.firstOrNull { it.id == currentTrackId }

    val eligibilityByTrackId: Map<String, TrackEligibility>
        get() = tracks.associate { track ->
            track.id to RadioScheduler.evaluate(
                track = track,
                date = activeDate,
                playsToday = dailyPlays[track.id] ?: 0,
                configNewYearMaxPlays = config.newYearMaxDailyPlays,
            )
        }

    val eligibleCount: Int
        get() = eligibilityByTrackId.values.count { it.isPlayableNow }

    val newYearTrack: RadioTrack?
        get() = tracks.firstOrNull { it.category == TrackCategory.NEW_YEAR_EXCLUSIVE }

    val newYearPlaysToday: Int
        get() = newYearTrack?.let { dailyPlays[it.id] ?: 0 } ?: 0

    val newYearRemainingPlays: Int
        get() = (config.newYearMaxDailyPlays - newYearPlaysToday).coerceAtLeast(0)

    val loadedIncidents: List<TrafficIncident>
        get() = (trafficState as? TrafficUiState.Success)?.incidents ?: emptyList()

    val latestModeratorMessage: ModeratorMessage?
        get() = moderatorMessages.firstOrNull()
}

class RadioViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RadioLocalStore(application)
    private val trafficRepository = TomTomTrafficRepository()
    private val firebaseAppReady = FirebaseRuntime.isFirebaseAppReady(application)
    private val firestoreDbId = FirebaseRuntime.resolveDatabaseId(application)
    private val googleSignInReady = FirebaseRuntime.isGoogleSignInReady(application)
    private val firebaseRepo: FirebaseRadioRepository? =
        if (firebaseAppReady && firestoreDbId != null) FirebaseRadioRepository(firestoreDbId) else null
    private val moderatorRepository: AiModeratorRepository =
        if (firebaseAppReady) FirebaseAiModeratorRepository() else LocalStudioModeratorRepository()

    private val speechController = ModeratorSpeechController(application) { speaking ->
        playerController.setDucking(speaking)
        _uiState.update { it.copy(isModeratorSpeaking = speaking) }
    }

    private val playerController = RadioPlayerController(
        context = application,
        scope = viewModelScope,
        onTrackCompleted = { completed ->
            handleTrackCompleted(completed)
        },
    )

    private val _uiState = MutableStateFlow(RadioUiState())
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

    private var autoTrafficJob: Job? = null
    private var liveSyncJob: Job? = null

    init {
        val config = store.loadStationConfig()
        val date = RadioCalendarDate.today(config.datePreset)
        val tracks = store.loadTracks()
        val plays = store.loadDailyPlays(date.toDateKey())
        val initialBroadcast = LiveBroadcastEngine.resolveNow(
            nowEpochMs = System.currentTimeMillis(),
            tracks = tracks,
            date = date,
            adminOverride = null,
            newYearMaxDailyPlays = config.newYearMaxDailyPlays,
        )
        val initialTrack = initialBroadcast?.track
            ?: RadioScheduler.eligibleTracks(tracks, date, plays, config.newYearMaxDailyPlays).firstOrNull()
        val currentUser = FirebaseRuntime.currentUserOrNull(application)

        _uiState.value = RadioUiState(
            config = config,
            activeDate = date,
            tracks = tracks,
            dailyPlays = plays,
            currentTrackId = initialTrack?.id,
            isLiveSyncEnabled = true,
            liveBroadcast = initialBroadcast,
            isAiLiveConnected = moderatorRepository.isLiveAiConnected,
            aiStatusNote = moderatorRepository.statusNote,
            isFirebaseConfigured = firebaseAppReady,
            isFirestoreReady = firebaseRepo != null,
            isGoogleSignInReady = googleSignInReady,
            signedInEmail = currentUser?.email,
            isSignedInAdmin = AdminAccessPolicy.isAuthorizedAdminEmail(
                currentUser?.email,
                currentUser?.isEmailVerified == true,
            ),
            firebaseStatusMessage = if (firebaseAppReady && firebaseRepo != null) {
                "Firebase aktiv (Projekt dj-cyberpanther-radio) • Cloud-Sync, Google-Login & Gemini AI Logic verbunden."
            } else if (firebaseAppReady) {
                "Firebase AI Logic & App Check aktiv • Firestore-Datenbank wird konfiguriert."
            } else {
                "Firebase-Konfiguration fehlt im APK-Build — füge google-services.json (oder Secret GOOGLE_SERVICES_JSON) hinzu."
            },
            trafficState = if (trafficRepository.isApiKeyConfigured()) {
                TrafficUiState.Loading
            } else {
                TrafficUiState.MissingApiKey
            },
        )

        // Live Firebase Auth state listener
        viewModelScope.launch {
            FirebaseRuntime.authStateFlow(application).collect { user ->
                val isAdmin = AdminAccessPolicy.isAuthorizedAdminEmail(
                    user?.email,
                    user?.isEmailVerified == true,
                )
                _uiState.update {
                    it.copy(
                        signedInEmail = user?.email,
                        isSignedInAdmin = isAdmin,
                    )
                }
            }
        }

        // Firestore Live Broadcast Override listener (public get; admin-only write)
        firebaseRepo?.let { repo ->
            viewModelScope.launch {
                try {
                    repo.observeLiveBroadcast().collect { overrideState ->
                        _uiState.update { it.copy(adminBroadcastOverride = overrideState) }
                        if (_uiState.value.isLiveSyncEnabled) {
                            applyLiveBroadcastNow(autoPlay = _uiState.value.playback.isPlaying, forceSeek = true)
                        }
                    }
                } catch (_: Exception) {
                    // Fail-safe: deterministische 24/7 Auto-Rotation läuft weiter
                }
            }
        }

        // Prepare initial synchronized broadcast track & exact global offset (no loud auto-blast)
        if (initialBroadcast != null) {
            playerController.playTrack(
                track = initialBroadcast.track,
                autoPlay = false,
                initialSeekMs = initialBroadcast.offsetMs,
            )
        } else {
            initialTrack?.let { playerController.playTrack(it, autoPlay = false) }
        }

        viewModelScope.launch {
            playerController.state.collect { snapshot ->
                _uiState.update { it.copy(playback = snapshot) }
            }
        }
        viewModelScope.launch {
            speechController.isAvailable.collect { available ->
                _uiState.update { it.copy(isTtsAvailable = available) }
            }
        }

        // Seed opening moderator card (only call live AI when Firebase is connected; otherwise local template)
        if (!moderatorRepository.isLiveAiConnected) {
            viewModelScope.launch {
                val welcome = moderatorRepository.generateSeasonalGreeting(
                    config = config,
                    date = date,
                    newYearRemainingPlays = (config.newYearMaxDailyPlays - (plays[tracks.firstOrNull { it.category == TrackCategory.NEW_YEAR_EXCLUSIVE }?.id] ?: 0)).coerceAtLeast(0),
                )
                _uiState.update { it.copy(moderatorMessages = listOf(welcome)) }
            }
        }

        startLiveSyncClockLoop()
        refreshTraffic()
        restartAutoTrafficTimer()
    }

    fun syncAllToCloud() {
        val repo = firebaseRepo ?: run {
            showNotice("Firestore ist noch nicht konfiguriert (google-services.json fehlt).")
            return
        }
        if (!_uiState.value.isSignedInAdmin) {
            showNotice("Cloud-Sync nur für ${AdminAccessPolicy.ADMIN_EMAIL} erlaubt.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            val state = _uiState.value
            val cfgResult = repo.saveStationConfig(state.config)
            if (cfgResult.isFailure) {
                _uiState.update { it.copy(isCloudSyncing = false) }
                showNotice("Cloud-Sync fehlgeschlagen: ${cfgResult.exceptionOrNull()?.localizedMessage ?: "Berechtigung prüfen"}")
                return@launch
            }
            var failedTracks = 0
            state.tracks.forEach { track ->
                if (repo.syncTrackMetadata(track).isFailure) failedTracks++
            }
            state.newYearTrack?.let { ny ->
                repo.syncDailyPlayCount(ny.id, state.activeDate.toDateKey(), state.newYearPlaysToday)
            }
            _uiState.update { it.copy(isCloudSyncing = false) }
            if (failedTracks == 0) {
                showNotice("Sender & ${state.tracks.size} Songs in Firestore synchronisiert.")
            } else {
                showNotice("Synchronisation teilweise abgeschlossen ($failedTracks Fehler).")
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isLiveSyncEnabled && !state.playback.isPlaying) {
            // Beim Wiedereinstieg in Live-Sync sofort auf die exakte globale Sekunde synchronisieren
            applyLiveBroadcastNow(autoPlay = true, forceSeek = true)
            return
        }
        val current = state.currentTrack
        if (current == null) {
            playNext()
            return
        }
        val eligibility = RadioScheduler.evaluate(
            track = current,
            date = state.activeDate,
            playsToday = state.dailyPlays[current.id] ?: 0,
            configNewYearMaxPlays = state.config.newYearMaxDailyPlays,
        )
        if (!eligibility.isPlayableNow && !state.playback.isPlaying) {
            showNotice("${current.title}: ${eligibility.reason}")
            playNext()
            return
        }
        val nowPlaying = playerController.togglePlayPause()
        if (nowPlaying && state.playback.positionMs < 1500) {
            registerPlayIfCounted(current)
        }
    }

    fun enableLiveSync() {
        _uiState.update { it.copy(isLiveSyncEnabled = true) }
        applyLiveBroadcastNow(autoPlay = true, forceSeek = true)
        showNotice("Live-Sync aktiv: Du hörst jetzt genau denselben Beat wie alle anderen.")
    }

    fun disableLiveSyncForPrivate() {
        _uiState.update { it.copy(isLiveSyncEnabled = false) }
        showNotice("Privat-Modus: Du steuerst deine Wiedergabe individuell.")
    }

    fun broadcastTrackToAllListeners(track: RadioTrack) {
        val repo = firebaseRepo ?: run {
            showNotice("Firestore nicht konfiguriert.")
            return
        }
        if (!_uiState.value.isSignedInAdmin) {
            showNotice("Live-Übernahme nur für ${AdminAccessPolicy.ADMIN_EMAIL} erlaubt.")
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            val nextSeq = (state.adminBroadcastOverride?.sequence ?: 0L) + 1L
            val result = repo.publishLiveBroadcast(
                track = track,
                dateKey = state.activeDate.toDateKey(),
                sequence = nextSeq,
            )
            if (result.isSuccess) {
                showNotice("\"${track.title}\" läuft jetzt live für alle Hörer.")
            } else {
                showNotice("Live-Senden fehlgeschlagen: ${result.exceptionOrNull()?.localizedMessage ?: "Fehler"}")
            }
        }
    }

    fun returnBroadcastToAutoRotation() {
        val repo = firebaseRepo ?: return
        if (!_uiState.value.isSignedInAdmin) return
        viewModelScope.launch {
            val result = repo.clearBroadcastOverride()
            if (result.isSuccess) {
                _uiState.update { it.copy(adminBroadcastOverride = null, isLiveSyncEnabled = true) }
                applyLiveBroadcastNow(autoPlay = _uiState.value.playback.isPlaying, forceSeek = true)
                showNotice("Automatische 24/7-Rotation für alle aktiv.")
            }
        }
    }

    private fun startLiveSyncClockLoop() {
        liveSyncJob?.cancel()
        liveSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val state = _uiState.value
                val resolved = LiveBroadcastEngine.resolveNow(
                    nowEpochMs = System.currentTimeMillis(),
                    tracks = state.tracks,
                    date = state.activeDate,
                    adminOverride = state.adminBroadcastOverride,
                    newYearMaxDailyPlays = state.config.newYearMaxDailyPlays,
                )
                _uiState.update { it.copy(liveBroadcast = resolved) }

                if (state.isLiveSyncEnabled && resolved != null && state.playback.isPlaying) {
                    val trackChanged = state.currentTrackId != resolved.track.id
                    val driftMs = kotlin.math.abs(state.playback.positionMs - resolved.offsetMs)
                    if (trackChanged) {
                        _uiState.update { it.copy(currentTrackId = resolved.track.id) }
                        playerController.playTrack(
                            track = resolved.track,
                            autoPlay = true,
                            initialSeekMs = resolved.offsetMs,
                        )
                    } else if (driftMs > 4_000) {
                        playerController.seekTo(resolved.offsetMs)
                    }
                }
            }
        }
    }

    private fun applyLiveBroadcastNow(autoPlay: Boolean, forceSeek: Boolean) {
        val state = _uiState.value
        val resolved = LiveBroadcastEngine.resolveNow(
            nowEpochMs = System.currentTimeMillis(),
            tracks = state.tracks,
            date = state.activeDate,
            adminOverride = state.adminBroadcastOverride,
            newYearMaxDailyPlays = state.config.newYearMaxDailyPlays,
        ) ?: return

        val trackChanged = state.currentTrackId != resolved.track.id
        _uiState.update { it.copy(currentTrackId = resolved.track.id, liveBroadcast = resolved) }
        if (trackChanged || forceSeek) {
            playerController.playTrack(
                track = resolved.track,
                autoPlay = autoPlay,
                initialSeekMs = resolved.offsetMs,
            )
        }
    }

    fun playTrack(track: RadioTrack, countPlay: Boolean = true) {
        val state = _uiState.value
        val eligibility = RadioScheduler.evaluate(
            track = track,
            date = state.activeDate,
            playsToday = state.dailyPlays[track.id] ?: 0,
            configNewYearMaxPlays = state.config.newYearMaxDailyPlays,
        )
        if (!eligibility.isPlayableNow) {
            showNotice("${track.title} gesperrt: ${eligibility.reason}")
            return
        }
        _uiState.update { it.copy(currentTrackId = track.id, isLiveSyncEnabled = false) }
        playerController.playTrack(track, autoPlay = true)
        if (countPlay) {
            registerPlayIfCounted(track)
        }
        if (state.config.autoModerationEnabled) {
            viewModelScope.launch {
                val plays = _uiState.value.dailyPlays[track.id] ?: 0
                val msg = moderatorRepository.generateTrackIntro(track, state.config, state.activeDate, plays)
                prependModeratorMessage(msg, autoSpeak = false)
            }
        }
    }

    private fun registerPlayIfCounted(track: RadioTrack) {
        if (track.category == TrackCategory.NEW_YEAR_EXCLUSIVE || track.maxDailyPlays > 0) {
            val updated = store.incrementPlayCount(_uiState.value.activeDate.toDateKey(), track.id)
            _uiState.update { it.copy(dailyPlays = updated) }
        }
    }

    private fun handleTrackCompleted(completed: RadioTrack) {
        val state = _uiState.value
        if (state.isLiveSyncEnabled) {
            applyLiveBroadcastNow(autoPlay = true, forceSeek = true)
            return
        }
        val next = RadioScheduler.pickNextTrack(
            tracks = state.tracks,
            currentTrackId = completed.id,
            date = state.activeDate,
            dailyPlays = state.dailyPlays,
            shuffle = state.shuffleEnabled,
            configNewYearMaxPlays = state.config.newYearMaxDailyPlays,
            randomSeed = Random.nextInt(),
        )
        if (next != null) {
            playTrack(next, countPlay = true)
        } else {
            showNotice("Heute sind keine weiteren Songs im Sendeplan aktiv.")
        }
    }

    fun playNext() {
        val state = _uiState.value
        val next = RadioScheduler.pickNextTrack(
            tracks = state.tracks,
            currentTrackId = state.currentTrackId,
            date = state.activeDate,
            dailyPlays = state.dailyPlays,
            shuffle = state.shuffleEnabled,
            configNewYearMaxPlays = state.config.newYearMaxDailyPlays,
            randomSeed = Random.nextInt(),
        )
        if (next != null) {
            playTrack(next, countPlay = true)
        } else {
            showNotice("Keine aktiven Songs für das aktuelle Datum verfügbar.")
        }
    }

    fun playPrevious() {
        val state = _uiState.value
        val prev = RadioScheduler.pickPreviousTrack(
            tracks = state.tracks,
            currentTrackId = state.currentTrackId,
            date = state.activeDate,
            dailyPlays = state.dailyPlays,
            configNewYearMaxPlays = state.config.newYearMaxDailyPlays,
        )
        if (prev != null) {
            playTrack(prev, countPlay = true)
        }
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun seekTo(positionMs: Int) {
        playerController.seekTo(positionMs)
    }

    fun refreshTraffic() {
        viewModelScope.launch {
            if (!trafficRepository.isApiKeyConfigured()) {
                _uiState.update { it.copy(trafficState = TrafficUiState.MissingApiKey) }
                return@launch
            }
            _uiState.update { it.copy(trafficState = TrafficUiState.Loading) }
            val result = trafficRepository.fetchSwitzerlandTraffic()
            _uiState.update { current ->
                when (result) {
                    is TrafficFetchResult.MissingApiKey -> current.copy(trafficState = TrafficUiState.MissingApiKey)
                    is TrafficFetchResult.Success -> current.copy(
                        trafficState = TrafficUiState.Success(result.incidents, result.updatedAtLabel),
                    )
                    is TrafficFetchResult.Error -> current.copy(trafficState = TrafficUiState.Error(result.message))
                }
            }
        }
    }

    fun announceCurrentTrack(speak: Boolean = true) {
        val state = _uiState.value
        val track = state.currentTrack ?: return
        viewModelScope.launch {
            val plays = state.dailyPlays[track.id] ?: 0
            val msg = moderatorRepository.generateTrackIntro(track, state.config, state.activeDate, plays)
            prependModeratorMessage(msg, autoSpeak = speak)
        }
    }

    fun announceTrafficBulletin(speak: Boolean = true) {
        val state = _uiState.value
        viewModelScope.launch {
            val msg = moderatorRepository.generateTrafficBulletin(
                incidents = state.loadedIncidents,
                config = state.config,
                trafficConfigured = trafficRepository.isApiKeyConfigured(),
            )
            prependModeratorMessage(msg, autoSpeak = speak)
        }
    }

    fun announceSeasonalGreeting(speak: Boolean = true) {
        val state = _uiState.value
        viewModelScope.launch {
            val msg = moderatorRepository.generateSeasonalGreeting(
                config = state.config,
                date = state.activeDate,
                newYearRemainingPlays = state.newYearRemainingPlays,
            )
            prependModeratorMessage(msg, autoSpeak = speak)
        }
    }

    fun submitListenerMessage(text: String, speak: Boolean = true) {
        if (text.isBlank()) return
        val state = _uiState.value
        viewModelScope.launch {
            val msg = moderatorRepository.answerListenerRequest(
                listenerText = text,
                currentTrack = state.currentTrack,
                incidents = state.loadedIncidents,
                config = state.config,
            )
            prependModeratorMessage(msg, autoSpeak = speak)
        }
    }

    fun speakMessage(text: String) {
        if (speechController.isSpeaking.value) {
            speechController.stop()
        } else {
            speechController.speak(text)
        }
    }

    fun stopSpeaking() {
        speechController.stop()
    }

    private fun prependModeratorMessage(msg: ModeratorMessage, autoSpeak: Boolean) {
        _uiState.update { state ->
            state.copy(moderatorMessages = (listOf(msg) + state.moderatorMessages).take(12))
        }
        if (autoSpeak && _uiState.value.config.ttsEnabled) {
            speechController.speak(msg.script)
        }
    }

    // --- Admin / Studio Controls ---

    fun updateStationNameAndTagline(name: String, tagline: String) {
        val cleanName = name.trim().take(60).ifBlank { "DJ CYBERPANTHER RADIO" }
        val cleanTagline = tagline.trim().take(120)
        updateConfig { it.copy(stationName = cleanName, tagline = cleanTagline) }
        showNotice("Senderprofil gespeichert.")
    }

    fun updateModeratorStyle(style: ModeratorStyle) {
        updateConfig { it.copy(moderatorStyle = style) }
    }

    fun updateTrafficSettings(enabled: Boolean, intervalMinutes: Int) {
        updateConfig {
            it.copy(
                autoTrafficEnabled = enabled,
                trafficIntervalMinutes = intervalMinutes.coerceIn(10, 120),
            )
        }
        restartAutoTrafficTimer()
    }

    fun updateAutoModeration(enabled: Boolean) {
        updateConfig { it.copy(autoModerationEnabled = enabled) }
    }

    fun updateTtsEnabled(enabled: Boolean) {
        updateConfig { it.copy(ttsEnabled = enabled) }
        if (!enabled) speechController.stop()
    }

    fun updateNewYearMaxPlays(maxPlays: Int) {
        val clamped = maxPlays.coerceIn(1, 10)
        val updatedTracks = _uiState.value.tracks.map { track ->
            if (track.category == TrackCategory.NEW_YEAR_EXCLUSIVE) {
                track.copy(maxDailyPlays = clamped)
            } else {
                track
            }
        }
        store.saveTracks(updatedTracks)
        updateConfig { it.copy(newYearMaxDailyPlays = clamped) }
        _uiState.update { it.copy(tracks = updatedTracks) }
    }

    fun updateDatePreset(preset: ScheduleDatePreset) {
        val newDate = RadioCalendarDate.today(preset)
        val plays = store.loadDailyPlays(newDate.toDateKey())
        updateConfig { it.copy(datePreset = preset) }
        _uiState.update { it.copy(activeDate = newDate, dailyPlays = plays) }
        showNotice("Sendeplan-Datum: ${preset.label} (${newDate.toGermanLabel()})")
    }

    fun resetTodayPlayCounters() {
        val dateKey = _uiState.value.activeDate.toDateKey()
        store.resetDailyPlays(dateKey)
        _uiState.update { it.copy(dailyPlays = emptyMap()) }
        showNotice("Tageszähler für $dateKey zurückgesetzt.")
    }

    fun importStationLogo(uri: Uri) {
        viewModelScope.launch {
            val savedPath = store.importStationLogo(uri)
            if (savedPath != null) {
                updateConfig { it.copy(customLogoPath = savedPath) }
                showNotice("Neues Radio-Logo übernommen.")
            } else {
                showNotice("Logo konnte nicht geladen werden.")
            }
        }
    }

    fun resetStationLogo() {
        store.clearCustomLogo()
        updateConfig { it.copy(customLogoPath = null) }
        showNotice("Standard-Cyberpanther-Logo wiederhergestellt.")
    }

    fun importTrackFromUri(
        uri: Uri,
        title: String,
        artist: String,
        category: TrackCategory,
        maxDailyPlays: Int,
    ) {
        viewModelScope.launch {
            val imported = store.importAudioFile(uri)
            if (imported == null) {
                showNotice("MP3-Datei konnte nicht importiert werden.")
                return@launch
            }
            val (localPath, originalName) = imported
            val realDurationMs = store.readAudioDurationMs(localPath)
            val cleanTitle = title.trim().ifBlank { originalName.substringBeforeLast('.') }
            val cleanArtist = artist.trim().ifBlank { "DJ Cyberpanther" }
            val effectiveLimit = when {
                category == TrackCategory.NEW_YEAR_EXCLUSIVE && maxDailyPlays <= 0 ->
                    _uiState.value.config.newYearMaxDailyPlays
                else -> maxDailyPlays.coerceIn(0, 20)
            }
            val newTrack = RadioTrack(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                title = cleanTitle.take(100),
                artist = cleanArtist.take(80),
                fileName = originalName.take(140),
                category = category,
                localFilePath = localPath,
                durationMs = realDurationMs,
                maxDailyPlays = effectiveLimit,
                enabled = true,
                isBuiltIn = false,
            )
            val updated = _uiState.value.tracks + newTrack
            store.saveTracks(updated)
            _uiState.update { it.copy(tracks = updated) }
            showNotice("\"${newTrack.title}\" zum Programm hinzugefügt.")
        }
    }

    fun updateTrackCategory(trackId: String, category: TrackCategory) {
        val updated = _uiState.value.tracks.map { track ->
            if (track.id == trackId) {
                val limit = when {
                    category == TrackCategory.NEW_YEAR_EXCLUSIVE -> _uiState.value.config.newYearMaxDailyPlays
                    track.category == TrackCategory.NEW_YEAR_EXCLUSIVE -> 0
                    else -> track.maxDailyPlays
                }
                track.copy(category = category, maxDailyPlays = limit)
            } else {
                track
            }
        }
        store.saveTracks(updated)
        _uiState.update { it.copy(tracks = updated) }
    }

    fun toggleTrackEnabled(trackId: String) {
        val updated = _uiState.value.tracks.map { track ->
            if (track.id == trackId) track.copy(enabled = !track.enabled) else track
        }
        store.saveTracks(updated)
        _uiState.update { it.copy(tracks = updated) }
    }

    fun deleteCustomTrack(trackId: String) {
        val target = _uiState.value.tracks.firstOrNull { it.id == trackId } ?: return
        if (target.isBuiltIn) return
        store.deleteImportedAudio(target.localFilePath)
        val updated = _uiState.value.tracks.filterNot { it.id == trackId }
        store.saveTracks(updated)
        val nextCurrent = if (_uiState.value.currentTrackId == trackId) {
            playerController.pause()
            updated.firstOrNull()?.id
        } else {
            _uiState.value.currentTrackId
        }
        _uiState.update { it.copy(tracks = updated, currentTrackId = nextCurrent) }
        showNotice("\"${target.title}\" entfernt.")
    }

    fun consumeNotice() {
        _uiState.update { it.copy(userNotice = null) }
    }

    private fun showNotice(message: String) {
        _uiState.update { it.copy(userNotice = message) }
    }

    private fun updateConfig(transform: (StationConfig) -> StationConfig) {
        val next = transform(_uiState.value.config)
        store.saveStationConfig(next)
        _uiState.update { it.copy(config = next) }
    }

    private fun restartAutoTrafficTimer() {
        autoTrafficJob?.cancel()
        val cfg = _uiState.value.config
        if (!cfg.autoTrafficEnabled || !trafficRepository.isApiKeyConfigured()) return
        autoTrafficJob = viewModelScope.launch {
            while (isActive) {
                delay(cfg.trafficIntervalMinutes * 60_000L)
                refreshTraffic()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoTrafficJob?.cancel()
        liveSyncJob?.cancel()
        speechController.release()
        playerController.release()
    }
}
