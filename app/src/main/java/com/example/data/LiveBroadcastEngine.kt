package com.example.data

import java.util.Calendar
import java.util.TimeZone

enum class BroadcastMode {
    AUTO_SYNC,
    ADMIN_OVERRIDE,
}

data class LiveBroadcastState(
    val trackId: String = "",
    val startedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val sequence: Long = 0L,
    val dateKey: String = "",
    val mode: BroadcastMode = BroadcastMode.AUTO_SYNC,
    val updatedBy: String = "",
)

data class ResolvedBroadcast(
    val track: RadioTrack,
    val offsetMs: Int,
    val durationMs: Int,
    val remainingMs: Long,
    val nextTrack: RadioTrack?,
    val isAdminOverride: Boolean,
    val isNewYearSlot: Boolean,
    val newYearSlotIndex: Int, // 1..4 when in New Year slot, else 0
)

/**
 * Deterministische 24/7 Backend-Sendenuhr für synchronisiertes Radio ohne eigenen Icecast-Server.
 * Jeder App-Nutzer berechnet für denselben UTC-Zeitpunkt exakt denselben Song und dieselbe Sekunde.
 * Ein optionaler Admin-Override aus Firestore (/stations/main/broadcast/live) übersteuert alle Clients live.
 */
object LiveBroadcastEngine {
    // 4 feste Silvester-Slots in UTC (10:00, 14:00, 18:00 und 23:40 Uhr MEZ / Schweiz)
    private val NEW_YEAR_SLOT_MINUTES_UTC = listOf(
        9 * 60,       // 09:00 UTC -> 10:00 CH
        13 * 60,      // 13:00 UTC -> 14:00 CH
        17 * 60,      // 17:00 UTC -> 18:00 CH
        22 * 60 + 40, // 22:40 UTC -> 23:40 CH
    )

    private const val FALLBACK_DURATION_MS = 180_000L

    fun resolveNow(
        nowEpochMs: Long,
        tracks: List<RadioTrack>,
        date: RadioCalendarDate,
        adminOverride: LiveBroadcastState?,
        newYearMaxDailyPlays: Int = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
    ): ResolvedBroadcast? {
        val enabledTracks = tracks.filter { it.enabled }.sortedBy { it.id }
        if (enabledTracks.isEmpty()) return null

        // 1. Prüfe aktiven Admin-Live-Override aus Firestore
        if (adminOverride != null &&
            adminOverride.mode == BroadcastMode.ADMIN_OVERRIDE &&
            adminOverride.durationMs > 0L
        ) {
            val overrideTrack = enabledTracks.firstOrNull { it.id == adminOverride.trackId }
            val elapsed = nowEpochMs - adminOverride.startedAtMs
            if (overrideTrack != null && elapsed in 0L until adminOverride.durationMs) {
                val dur = adminOverride.durationMs
                val autoNext = resolveAutoRotation(
                    nowEpochMs = adminOverride.startedAtMs + dur + 1000L,
                    enabledTracks = enabledTracks,
                    date = date,
                )?.track
                return ResolvedBroadcast(
                    track = overrideTrack,
                    offsetMs = elapsed.toInt(),
                    durationMs = dur.toInt(),
                    remainingMs = (dur - elapsed).coerceAtLeast(0L),
                    nextTrack = autoNext,
                    isAdminOverride = true,
                    isNewYearSlot = overrideTrack.category == TrackCategory.NEW_YEAR_EXCLUSIVE,
                    newYearSlotIndex = 0,
                )
            }
        }

        // 2. Prüfe feste Silvester-Broadcast-Slots (nur am 31.12., maximal 4×/Tag)
        val nyTrack = enabledTracks.firstOrNull { it.category == TrackCategory.NEW_YEAR_EXCLUSIVE }
        if (date.isNewYearsEve && nyTrack != null) {
            val maxSlots = newYearMaxDailyPlays.coerceIn(1, NEW_YEAR_SLOT_MINUTES_UTC.size)
            val activeSlots = NEW_YEAR_SLOT_MINUTES_UTC.take(maxSlots)
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = nowEpochMs
            }
            val msOfDay = (
                utcCal.get(Calendar.HOUR_OF_DAY) * 3600L +
                    utcCal.get(Calendar.MINUTE) * 60L +
                    utcCal.get(Calendar.SECOND)
                ) * 1000L + utcCal.get(Calendar.MILLISECOND)

            val nyDur = effectiveDurationMs(nyTrack)
            activeSlots.forEachIndexed { index, startMinute ->
                val slotStartMs = startMinute * 60_000L
                val slotEndMs = slotStartMs + nyDur
                if (msOfDay in slotStartMs until slotEndMs) {
                    val offset = (msOfDay - slotStartMs).toInt()
                    val autoNext = resolveAutoRotation(
                        nowEpochMs = nowEpochMs + (slotEndMs - msOfDay) + 1000L,
                        enabledTracks = enabledTracks,
                        date = date,
                    )?.track
                    return ResolvedBroadcast(
                        track = nyTrack,
                        offsetMs = offset,
                        durationMs = nyDur.toInt(),
                        remainingMs = (slotEndMs - msOfDay).coerceAtLeast(0L),
                        nextTrack = autoNext,
                        isAdminOverride = false,
                        isNewYearSlot = true,
                        newYearSlotIndex = index + 1,
                    )
                }
            }
        }

        // 3. Globale deterministische 24/7 Rotation (Regular + im Dezember zusätzlich Christmas)
        return resolveAutoRotation(
            nowEpochMs = nowEpochMs,
            enabledTracks = enabledTracks,
            date = date,
        )
    }

    private fun resolveAutoRotation(
        nowEpochMs: Long,
        enabledTracks: List<RadioTrack>,
        date: RadioCalendarDate,
    ): ResolvedBroadcast? {
        val rotationPool = enabledTracks.filter { track ->
            when (track.category) {
                TrackCategory.REGULAR -> true
                TrackCategory.CHRISTMAS -> date.isDecember
                TrackCategory.NEW_YEAR_EXCLUSIVE -> false // läuft exklusiv in den 4 festen Slots
            }
        }
        if (rotationPool.isEmpty()) return null

        val durations = rotationPool.map { effectiveDurationMs(it) }
        val cycleMs = durations.sum().coerceAtLeast(1L)
        val posInCycle = ((nowEpochMs % cycleMs) + cycleMs) % cycleMs

        var cursor = 0L
        rotationPool.forEachIndexed { idx, track ->
            val dur = durations[idx]
            if (posInCycle < cursor + dur) {
                val offset = (posInCycle - cursor).toInt()
                val next = rotationPool[(idx + 1) % rotationPool.size]
                return ResolvedBroadcast(
                    track = track,
                    offsetMs = offset,
                    durationMs = dur.toInt(),
                    remainingMs = (dur - offset).coerceAtLeast(0L),
                    nextTrack = next,
                    isAdminOverride = false,
                    isNewYearSlot = false,
                    newYearSlotIndex = 0,
                )
            }
            cursor += dur
        }

        val first = rotationPool.first()
        val firstDur = durations.first()
        return ResolvedBroadcast(
            track = first,
            offsetMs = 0,
            durationMs = firstDur.toInt(),
            remainingMs = firstDur,
            nextTrack = rotationPool.getOrNull(1),
            isAdminOverride = false,
            isNewYearSlot = false,
            newYearSlotIndex = 0,
        )
    }

    fun newYearSlotHoursSwiss(): List<String> = listOf("10:00", "14:00", "18:00", "23:40")

    fun completedNewYearSlotsToday(nowEpochMs: Long, date: RadioCalendarDate, maxDailyPlays: Int): Int {
        if (!date.isNewYearsEve) return 0
        val maxSlots = maxDailyPlays.coerceIn(1, NEW_YEAR_SLOT_MINUTES_UTC.size)
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowEpochMs
        }
        val currentMin = utcCal.get(Calendar.HOUR_OF_DAY) * 60 + utcCal.get(Calendar.MINUTE)
        return NEW_YEAR_SLOT_MINUTES_UTC.take(maxSlots).count { currentMin >= it }
    }

    fun effectiveDurationMs(track: RadioTrack): Long {
        return if (track.durationMs > 1_000L) track.durationMs else FALLBACK_DURATION_MS
    }
}
