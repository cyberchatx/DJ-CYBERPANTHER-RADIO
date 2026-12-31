package com.example.data

import java.util.Calendar
import java.util.Locale

data class RadioCalendarDate(
    val year: Int,
    val month: Int,      // 1..12
    val dayOfMonth: Int, // 1..31
) {
    fun toDateKey(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, dayOfMonth)

    fun toGermanLabel(): String = String.format(Locale.GERMAN, "%02d.%02d.%04d", dayOfMonth, month, year)

    val isDecember: Boolean get() = month == 12
    val isNewYearsEve: Boolean get() = month == 12 && dayOfMonth == 31

    companion object {
        fun today(preset: ScheduleDatePreset = ScheduleDatePreset.SYSTEM): RadioCalendarDate {
            val cal = Calendar.getInstance()
            val y = cal.get(Calendar.YEAR)
            val m = preset.month ?: (cal.get(Calendar.MONTH) + 1)
            val d = preset.dayOfMonth ?: cal.get(Calendar.DAY_OF_MONTH)
            return RadioCalendarDate(year = y, month = m, dayOfMonth = d)
        }
    }
}

data class TrackEligibility(
    val isPlayableNow: Boolean,
    val statusBadge: String,
    val reason: String,
    val playsToday: Int,
    val maxDailyPlays: Int,
)

object RadioScheduler {

    fun evaluate(
        track: RadioTrack,
        date: RadioCalendarDate,
        playsToday: Int,
        configNewYearMaxPlays: Int = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
    ): TrackEligibility {
        val effectiveLimit = when {
            track.category == TrackCategory.NEW_YEAR_EXCLUSIVE ->
                if (track.maxDailyPlays > 0) track.maxDailyPlays else configNewYearMaxPlays
            else -> track.maxDailyPlays
        }

        if (!track.enabled) {
            return TrackEligibility(
                isPlayableNow = false,
                statusBadge = "PAUSIERT",
                reason = "Im Admin-Bereich deaktiviert",
                playsToday = playsToday,
                maxDailyPlays = effectiveLimit,
            )
        }

        return when (track.category) {
            TrackCategory.REGULAR -> {
                if (effectiveLimit > 0 && playsToday >= effectiveLimit) {
                    TrackEligibility(
                        isPlayableNow = false,
                        statusBadge = "LIMIT $playsToday/$effectiveLimit",
                        reason = "Tageslimit ($effectiveLimit×) erreicht",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                } else {
                    TrackEligibility(
                        isPlayableNow = true,
                        statusBadge = "AKTIV HEUTE",
                        reason = "Ganzjährig im Programm",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                }
            }

            TrackCategory.CHRISTMAS -> {
                if (!date.isDecember) {
                    TrackEligibility(
                        isPlayableNow = false,
                        statusBadge = "01.–31.12.",
                        reason = "Weihnachtssong – erst ab 1. Dezember aktiv",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                } else {
                    TrackEligibility(
                        isPlayableNow = true,
                        statusBadge = "WEIHNACHTEN",
                        reason = "Aktiv bis 31. Dezember",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                }
            }

            TrackCategory.NEW_YEAR_EXCLUSIVE -> {
                when {
                    !date.isNewYearsEve -> TrackEligibility(
                        isPlayableNow = false,
                        statusBadge = "NUR 31.12.",
                        reason = "Läuft exklusiv am 31. Dezember (max. $effectiveLimit×/Tag)",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                    playsToday >= effectiveLimit -> TrackEligibility(
                        isPlayableNow = false,
                        statusBadge = "LIMIT $playsToday/$effectiveLimit",
                        reason = "Heutiges Silvester-Limit ($effectiveLimit×) erreicht",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                    else -> TrackEligibility(
                        isPlayableNow = true,
                        statusBadge = "SILVESTER $playsToday/$effectiveLimit",
                        reason = "Noch ${effectiveLimit - playsToday}× heute spielbar",
                        playsToday = playsToday,
                        maxDailyPlays = effectiveLimit,
                    )
                }
            }
        }
    }

    fun eligibleTracks(
        tracks: List<RadioTrack>,
        date: RadioCalendarDate,
        dailyPlays: Map<String, Int>,
        configNewYearMaxPlays: Int = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
    ): List<RadioTrack> = tracks.filter { track ->
        evaluate(
            track = track,
            date = date,
            playsToday = dailyPlays[track.id] ?: 0,
            configNewYearMaxPlays = configNewYearMaxPlays,
        ).isPlayableNow
    }

    fun pickNextTrack(
        tracks: List<RadioTrack>,
        currentTrackId: String?,
        date: RadioCalendarDate,
        dailyPlays: Map<String, Int>,
        shuffle: Boolean,
        configNewYearMaxPlays: Int = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
        randomSeed: Int = 0,
    ): RadioTrack? {
        val eligible = eligibleTracks(tracks, date, dailyPlays, configNewYearMaxPlays)
        if (eligible.isEmpty()) return null
        if (eligible.size == 1) return eligible.first()

        val candidates = eligible.filterNot { it.id == currentTrackId }
        val pool = candidates.ifEmpty { eligible }

        return if (shuffle) {
            val idx = ((randomSeed % pool.size) + pool.size) % pool.size
            pool[idx]
        } else {
            val currentIdx = eligible.indexOfFirst { it.id == currentTrackId }
            if (currentIdx == -1) eligible.first()
            else eligible[(currentIdx + 1) % eligible.size]
        }
    }

    fun pickPreviousTrack(
        tracks: List<RadioTrack>,
        currentTrackId: String?,
        date: RadioCalendarDate,
        dailyPlays: Map<String, Int>,
        configNewYearMaxPlays: Int = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
    ): RadioTrack? {
        val eligible = eligibleTracks(tracks, date, dailyPlays, configNewYearMaxPlays)
        if (eligible.isEmpty()) return null
        val currentIdx = eligible.indexOfFirst { it.id == currentTrackId }
        if (currentIdx == -1) return eligible.first()
        return eligible[(currentIdx - 1 + eligible.size) % eligible.size]
    }
}
