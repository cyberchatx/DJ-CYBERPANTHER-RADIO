package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class RadioLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadStationConfig(): StationConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return StationConfig()
        return try {
            val obj = JSONObject(raw)
            val styleName = obj.optString("moderatorStyle", ModeratorStyle.ENERGETIC.name)
            val presetName = obj.optString("datePreset", ScheduleDatePreset.SYSTEM.name)
            val logoPath = obj.optString("customLogoPath", "").ifBlank { null }
                ?.takeIf { File(it).exists() }
            StationConfig(
                stationName = obj.optString("stationName", "DJ CYBERPANTHER RADIO"),
                tagline = obj.optString("tagline", "Deine Musik • 0 % Werbung • Live Schweiz-Verkehr"),
                customLogoPath = logoPath,
                moderatorStyle = ModeratorStyle.entries.firstOrNull { it.name == styleName }
                    ?: ModeratorStyle.ENERGETIC,
                autoTrafficEnabled = obj.optBoolean("autoTrafficEnabled", true),
                trafficIntervalMinutes = obj.optInt("trafficIntervalMinutes", 30).coerceIn(10, 120),
                autoModerationEnabled = obj.optBoolean("autoModerationEnabled", true),
                newYearMaxDailyPlays = obj.optInt("newYearMaxDailyPlays", AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS).coerceIn(1, 10),
                datePreset = ScheduleDatePreset.entries.firstOrNull { it.name == presetName }
                    ?: ScheduleDatePreset.SYSTEM,
                ttsEnabled = obj.optBoolean("ttsEnabled", true),
            )
        } catch (_: Exception) {
            StationConfig()
        }
    }

    fun saveStationConfig(config: StationConfig) {
        val obj = JSONObject().apply {
            put("stationName", config.stationName)
            put("tagline", config.tagline)
            put("customLogoPath", config.customLogoPath.orEmpty())
            put("moderatorStyle", config.moderatorStyle.name)
            put("autoTrafficEnabled", config.autoTrafficEnabled)
            put("trafficIntervalMinutes", config.trafficIntervalMinutes)
            put("autoModerationEnabled", config.autoModerationEnabled)
            put("newYearMaxDailyPlays", config.newYearMaxDailyPlays)
            put("datePreset", config.datePreset.name)
            put("ttsEnabled", config.ttsEnabled)
        }
        prefs.edit().putString(KEY_CONFIG, obj.toString()).apply()
    }

    fun loadTracks(): List<RadioTrack> {
        val builtIns = defaultBundledTracks()
        val rawOverrides = prefs.getString(KEY_TRACK_OVERRIDES, null)
        val rawCustom = prefs.getString(KEY_CUSTOM_TRACKS, null)

        val overridesMap = mutableMapOf<String, JSONObject>()
        if (rawOverrides != null) {
            try {
                val arr = JSONArray(rawOverrides)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    overridesMap[obj.getString("id")] = obj
                }
            } catch (_: Exception) {
            }
        }

        val resolvedBuiltIns = builtIns.map { base ->
            val ov = overridesMap[base.id] ?: return@map base
            val catName = ov.optString("category", base.category.name)
            base.copy(
                title = ov.optString("title", base.title),
                artist = ov.optString("artist", base.artist),
                category = TrackCategory.entries.firstOrNull { it.name == catName } ?: base.category,
                maxDailyPlays = ov.optInt("maxDailyPlays", base.maxDailyPlays),
                enabled = ov.optBoolean("enabled", base.enabled),
            )
        }

        val customTracks = mutableListOf<RadioTrack>()
        if (rawCustom != null) {
            try {
                val arr = JSONArray(rawCustom)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val path = obj.optString("localFilePath", "")
                    if (path.isNotBlank() && File(path).exists()) {
                        val catName = obj.optString("category", TrackCategory.REGULAR.name)
                        customTracks += RadioTrack(
                            id = obj.getString("id"),
                            title = obj.optString("title", "Neuer Track"),
                            artist = obj.optString("artist", "DJ Cyberpanther"),
                            fileName = obj.optString("fileName", "track.mp3"),
                            category = TrackCategory.entries.firstOrNull { it.name == catName }
                                ?: TrackCategory.REGULAR,
                            localFilePath = path,
                            durationMs = obj.optLong("durationMs", 180_000L).coerceAtLeast(1_000L),
                            maxDailyPlays = obj.optInt("maxDailyPlays", 0),
                            enabled = obj.optBoolean("enabled", true),
                            isBuiltIn = false,
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        return resolvedBuiltIns + customTracks
    }

    fun saveTracks(tracks: List<RadioTrack>) {
        val overrides = JSONArray()
        val customs = JSONArray()
        tracks.forEach { track ->
            if (track.isBuiltIn) {
                overrides.put(JSONObject().apply {
                    put("id", track.id)
                    put("title", track.title)
                    put("artist", track.artist)
                    put("category", track.category.name)
                    put("maxDailyPlays", track.maxDailyPlays)
                    put("enabled", track.enabled)
                })
            } else {
                customs.put(JSONObject().apply {
                    put("id", track.id)
                    put("title", track.title)
                    put("artist", track.artist)
                    put("fileName", track.fileName)
                    put("category", track.category.name)
                    put("localFilePath", track.localFilePath.orEmpty())
                    put("durationMs", track.durationMs)
                    put("maxDailyPlays", track.maxDailyPlays)
                    put("enabled", track.enabled)
                })
            }
        }
        prefs.edit()
            .putString(KEY_TRACK_OVERRIDES, overrides.toString())
            .putString(KEY_CUSTOM_TRACKS, customs.toString())
            .apply()
    }

    fun loadDailyPlays(dateKey: String): Map<String, Int> {
        val storedDate = prefs.getString(KEY_PLAYS_DATE, null)
        if (storedDate != dateKey) {
            prefs.edit()
                .putString(KEY_PLAYS_DATE, dateKey)
                .putString(KEY_PLAYS_JSON, "{}")
                .apply()
            return emptyMap()
        }
        val raw = prefs.getString(KEY_PLAYS_JSON, "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                result[k] = obj.optInt(k, 0)
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun incrementPlayCount(dateKey: String, trackId: String): Map<String, Int> {
        val current = loadDailyPlays(dateKey).toMutableMap()
        current[trackId] = (current[trackId] ?: 0) + 1
        saveDailyPlays(dateKey, current)
        return current
    }

    fun resetDailyPlays(dateKey: String) {
        saveDailyPlays(dateKey, emptyMap())
    }

    private fun saveDailyPlays(dateKey: String, counts: Map<String, Int>) {
        val obj = JSONObject()
        counts.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit()
            .putString(KEY_PLAYS_DATE, dateKey)
            .putString(KEY_PLAYS_JSON, obj.toString())
            .apply()
    }

    fun importAudioFile(uri: Uri): Pair<String, String>? {
        return try {
            val displayName = resolveDisplayName(uri) ?: "upload_${System.currentTimeMillis()}.mp3"
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val musicDir = File(appContext.filesDir, "music").apply { mkdirs() }
            val dest = File(musicDir, "${UUID.randomUUID().toString().take(8)}_$safeName")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return null
            dest.absolutePath to displayName
        } catch (_: Exception) {
            null
        }
    }

    fun deleteImportedAudio(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(appContext.filesDir.canonicalPath)) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun importStationLogo(uri: Uri): String? {
        return try {
            val logoDir = File(appContext.filesDir, "logo").apply { mkdirs() }
            val dest = File(logoDir, "station_logo_${System.currentTimeMillis()}.jpg")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return null
            // Clean up older logo files
            logoDir.listFiles()?.filter { it.absolutePath != dest.absolutePath }?.forEach { it.delete() }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun clearCustomLogo() {
        val logoDir = File(appContext.filesDir, "logo")
        logoDir.listFiles()?.forEach { it.delete() }
    }

    fun readAudioDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?.coerceAtLeast(1_000L) ?: 180_000L
        } catch (_: Exception) {
            180_000L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private companion object {
        const val PREFS_NAME = "cyberpanther_radio_store"
        const val KEY_CONFIG = "station_config"
        const val KEY_TRACK_OVERRIDES = "track_overrides"
        const val KEY_CUSTOM_TRACKS = "custom_tracks"
        const val KEY_PLAYS_DATE = "daily_plays_date"
        const val KEY_PLAYS_JSON = "daily_plays_json"
    }
}
