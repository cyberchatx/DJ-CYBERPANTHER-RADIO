package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface AiModeratorRepository {
    val isLiveAiConnected: Boolean
    val statusNote: String

    suspend fun generateTrackIntro(
        track: RadioTrack,
        config: StationConfig,
        date: RadioCalendarDate,
        playsToday: Int,
    ): ModeratorMessage

    suspend fun generateTrafficBulletin(
        incidents: List<TrafficIncident>,
        config: StationConfig,
        trafficConfigured: Boolean,
    ): ModeratorMessage

    suspend fun generateSeasonalGreeting(
        config: StationConfig,
        date: RadioCalendarDate,
        newYearRemainingPlays: Int,
    ): ModeratorMessage

    suspend fun answerListenerRequest(
        listenerText: String,
        currentTrack: RadioTrack?,
        incidents: List<TrafficIncident>,
        config: StationConfig,
    ): ModeratorMessage
}

/**
 * Fallback-Repository solange Firebase AI Logic noch nicht mit einem berechtigten Projekt verbunden ist.
 * Kennzeichnet alle Antworten transparent als lokale Studio-Vorlage.
 */
class LocalStudioModeratorRepository : AiModeratorRepository {
    override val isLiveAiConnected: Boolean = false
    override val statusNote: String =
        "Live-KI benötigt Firebase AI Logic – aktuelle Ansagen nutzen dynamische Studio-Vorlagen."

    override suspend fun generateTrackIntro(
        track: RadioTrack,
        config: StationConfig,
        date: RadioCalendarDate,
        playsToday: Int,
    ): ModeratorMessage {
        val vibePrefix = when (config.moderatorStyle) {
            ModeratorStyle.ENERGETIC -> "Bässe auf Anschlag! Hier ist ${config.stationName} – komplett werbefrei!"
            ModeratorStyle.SWISS_VIBE -> "Hoi zäme und willkommen bi ${config.stationName} – dini Musig, ohni Werbig!"
            ModeratorStyle.CHILL_NIGHT -> "Guten Abend auf den Schweizer Strassen. Du hörst ${config.stationName}."
        }
        val specialLine = when (track.category) {
            TrackCategory.NEW_YEAR_EXCLUSIVE ->
                "Achtung Silvester-Special am ${date.toGermanLabel()}! Das ist Durchgang $playsToday von maximal ${config.newYearMaxDailyPlays} heute."
            TrackCategory.CHRISTMAS ->
                "Dezember-Spezial im Dezember-Fenster: festlicher Rave-Sound bis zum 31. Dezember."
            TrackCategory.REGULAR ->
                "Direkt aus deiner persönlichen Playlist – 365 Tage im Jahr am Start."
        }
        return ModeratorMessage(
            id = "mod_${System.currentTimeMillis()}",
            roleLabel = "SONG-ANSAGE (VORLAGE)",
            script = "$vibePrefix Jetzt läuft ${track.title} von ${track.artist}. $specialLine",
            timestampLabel = nowLabel(),
            isTemplateFallback = true,
        )
    }

    override suspend fun generateTrafficBulletin(
        incidents: List<TrafficIncident>,
        config: StationConfig,
        trafficConfigured: Boolean,
    ): ModeratorMessage {
        val script = when {
            !trafficConfigured ->
                "${config.stationName} Verkehrsservice für die ganze Schweiz: Der TomTom API-Key ist noch nicht hinterlegt. Bitte trage TOMTOM_API_KEY in den Secrets ein, damit ich dir Live-Staus auf A1, A2 und am Gotthard vorlesen kann."
            incidents.isEmpty() ->
                "${config.stationName} Schweiz-Verkehr: Aktuell meldet TomTom keine grösseren Störungen auf den Schweizer Hauptachsen. Gute und sichere Fahrt!"
            else -> {
                val top = incidents.take(3).joinToString(" ") { inc ->
                    val delay = if (inc.delayMinutes > 0) " rund ${inc.delayMinutes} Minuten Verzögerung." else "."
                    val toPart = if (inc.toLocation.isNotBlank()) " Richtung ${inc.toLocation}" else ""
                    "Auf der ${inc.road} bei ${inc.fromLocation}$toPart: ${inc.categoryLabel}$delay"
                }
                "${config.stationName} Live-Verkehr Schweiz: $top Alle weiteren Meldungen findest du im Tab Verkehr. Zurück zur Musik ohne Werbung!"
            }
        }
        return ModeratorMessage(
            id = "mod_traffic_${System.currentTimeMillis()}",
            roleLabel = "VERKEHR CH (VORLAGE)",
            script = script,
            timestampLabel = nowLabel(),
            isTemplateFallback = true,
        )
    }

    override suspend fun generateSeasonalGreeting(
        config: StationConfig,
        date: RadioCalendarDate,
        newYearRemainingPlays: Int,
    ): ModeratorMessage {
        val script = when {
            date.isNewYearsEve ->
                "Silvester auf ${config.stationName}! Heute am ${date.toGermanLabel()} ist unser exklusiver New Year Mix freigeschaltet – du hast heute noch $newYearRemainingPlays Abspielungen frei, bevor er bis nächstes Jahr pausiert. Guten Rutsch!"
            date.isDecember ->
                "Schöne Adventszeit mit ${config.stationName}! Vom 1. bis 31. Dezember laufen deine Weihnachtssongs wie Reindeer Rave im regulären Mix. Der New Year Mix wartet exklusiv auf den 31. Dezember!"
            else ->
                "Sommer, Frühling oder Herbst – auf ${config.stationName} läuft deine Ganzjahres-Playlist ohne Werbung! Weihnachtssongs bleiben bis 1. Dezember im Tresor, und der New Year Mix bis am 31. Dezember."
        }
        return ModeratorMessage(
            id = "mod_season_${System.currentTimeMillis()}",
            roleLabel = "SAISON-ANSAGE (VORLAGE)",
            script = script,
            timestampLabel = nowLabel(),
            isTemplateFallback = true,
        )
    }

    override suspend fun answerListenerRequest(
        listenerText: String,
        currentTrack: RadioTrack?,
        incidents: List<TrafficIncident>,
        config: StationConfig,
    ): ModeratorMessage {
        val clean = listenerText.trim()
        val trackNote = currentTrack?.let { "Aktuell läuft ${it.title}." } ?: "Gerade ist die Playlist bereit."
        val trafficNote = if (incidents.isNotEmpty()) {
            " Auf der Schweiz-Karte gibt es aktuell ${incidents.size} aktive Verkehrsmeldungen."
        } else {
            ""
        }
        return ModeratorMessage(
            id = "mod_reply_${System.currentTimeMillis()}",
            roleLabel = "HÖRER-STUDIO (VORLAGE)",
            script = "Danke für deine Nachricht an ${config.stationName}: \"$clean\". $trackNote$trafficNote Für echte KI-Live-Gespräche aktiviere bitte Firebase AI Logic im Projekt.",
            timestampLabel = nowLabel(),
            isTemplateFallback = true,
        )
    }

    private fun nowLabel(): String = SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date())
}
