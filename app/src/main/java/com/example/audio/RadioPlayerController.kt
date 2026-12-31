package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.RadioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val isDucked: Boolean = false,
    val errorMessage: String? = null,
)

class RadioPlayerController(
    context: Context,
    private val scope: CoroutineScope,
    private val onTrackCompleted: (RadioTrack) -> Unit,
) {
    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var currentTrack: RadioTrack? = null
    private var progressJob: Job? = null
    private var ducked = false

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    fun playTrack(track: RadioTrack, autoPlay: Boolean = true, initialSeekMs: Int = 0) {
        releasePlayer()
        currentTrack = track
        _state.value = PlaybackSnapshot(isDucked = ducked)

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
            }

            when {
                track.rawResId != null -> {
                    val afd = appContext.resources.openRawResourceFd(track.rawResId)
                        ?: throw IllegalStateException("Audiodatei nicht gefunden: ${track.fileName}")
                    afd.use {
                        mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                }
                !track.localFilePath.isNullOrBlank() -> {
                    mp.setDataSource(track.localFilePath)
                }
                else -> throw IllegalStateException("Keine Audioquelle für ${track.title}")
            }

            val volume = if (ducked) DUCKED_VOLUME else FULL_VOLUME
            mp.setVolume(volume, volume)

            mp.setOnPreparedListener { player ->
                val dur = player.duration.coerceAtLeast(0)
                if (initialSeekMs > 0 && dur > 0) {
                    val clamped = initialSeekMs.coerceIn(0, (dur - 500).coerceAtLeast(0))
                    player.seekTo(clamped)
                }
                if (autoPlay) {
                    player.start()
                    startProgressPolling()
                }
                _state.value = PlaybackSnapshot(
                    isPlaying = autoPlay,
                    positionMs = player.currentPosition.coerceAtLeast(0),
                    durationMs = dur,
                    isDucked = ducked,
                    errorMessage = null,
                )
            }

            mp.setOnCompletionListener {
                stopProgressPolling()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    positionMs = _state.value.durationMs,
                )
                currentTrack?.let(onTrackCompleted)
            }

            mp.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "MediaPlayer error what=$what extra=$extra for ${track.fileName}")
                stopProgressPolling()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    errorMessage = "Fehler beim Abspielen von ${track.title}",
                )
                true
            }

            mediaPlayer = mp
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load track ${track.title}", e)
            _state.value = PlaybackSnapshot(
                isPlaying = false,
                isDucked = ducked,
                errorMessage = "Track konnte nicht geladen werden: ${track.fileName}",
            )
        }
    }

    fun togglePlayPause(): Boolean {
        val mp = mediaPlayer ?: return false
        return try {
            if (mp.isPlaying) {
                mp.pause()
                stopProgressPolling()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    positionMs = mp.currentPosition.coerceAtLeast(0),
                )
                false
            } else {
                mp.start()
                startProgressPolling()
                _state.value = _state.value.copy(isPlaying = true, errorMessage = null)
                true
            }
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        try {
            if (mp.isPlaying) {
                mp.pause()
                stopProgressPolling()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    positionMs = mp.currentPosition.coerceAtLeast(0),
                )
            }
        } catch (_: IllegalStateException) {
        }
    }

    fun seekTo(positionMs: Int) {
        val mp = mediaPlayer ?: return
        try {
            val target = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
            mp.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        } catch (_: IllegalStateException) {
        }
    }

    fun setDucking(enabled: Boolean) {
        ducked = enabled
        val vol = if (enabled) DUCKED_VOLUME else FULL_VOLUME
        try {
            mediaPlayer?.setVolume(vol, vol)
        } catch (_: IllegalStateException) {
        }
        _state.value = _state.value.copy(isDucked = enabled)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    try {
                        if (mp.isPlaying) {
                            _state.value = _state.value.copy(
                                isPlaying = true,
                                positionMs = mp.currentPosition.coerceAtLeast(0),
                                durationMs = mp.duration.coerceAtLeast(0),
                            )
                        }
                    } catch (_: IllegalStateException) {
                        break
                    }
                }
                delay(400L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        releasePlayer()
    }

    private fun releasePlayer() {
        stopProgressPolling()
        mediaPlayer?.let { mp ->
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: IllegalStateException) {
            }
            try {
                mp.reset()
                mp.release()
            } catch (_: Exception) {
            }
        }
        mediaPlayer = null
    }

    private companion object {
        const val TAG = "RadioPlayer"
        const val FULL_VOLUME = 1.0f
        const val DUCKED_VOLUME = 0.18f
    }
}
