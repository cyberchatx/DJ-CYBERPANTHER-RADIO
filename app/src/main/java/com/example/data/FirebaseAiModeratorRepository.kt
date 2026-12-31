package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "FirebaseAiModerator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Echter KI-Moderator über Firebase AI Logic (ohne API-Key, abgesichert via App Check).
 * Primärmodell: gemini-4-hydrogen (LOW) mit automatischem Failover auf gemini-3.5-flash-lite (MINIMAL).
 */
class FirebaseAiModeratorRepository : AiModeratorRepository {
    override val isLiveAiConnected: Boolean = true
    override val statusNote: String = "Live-KI verbunden über Firebase AI Logic (Gemini)."

    private val sharedSystemInstruction = content {
        text(
            """
            Du bist der offizielle Radio-Moderator von DJ CYBERPANTHER RADIO – einem werbefreien Schweizer Musiksender.
            Antworte immer auf natürlichem, lebendigem Deutsch (gerne mit dezentem Schweizer Charme).
            Halte Ansagen kurz, radiotauglich und gut vorlesbar (2 bis 4 prägnante Sätze, keine Emojis, kein Markdown).
            Betone gelegentlich, dass der Sender 100 % werbefrei ist.
            """.trimIndent(),
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen lehnt MINIMAL mit HTTP 400 ab; LOW ist sicher und schnell.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun generateStreamedText(prompt: String): String {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { collectStream(primaryModel, prompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallbackModel, prompt) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallbackModel, prompt) }
        }
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString().trim()
    }

    override suspend fun generateTrackIntro(
        track: RadioTrack,
        config: StationConfig,
        date: RadioCalendarDate,
        playsToday: Int,
    ): ModeratorMessage {
        val prompt = buildString {
            appendLine("Sendername: ${config.stationName}")
            appendLine("Moderationsstil: ${config.moderatorStyle.displayLabel} (${config.moderatorStyle.description})")
            appendLine("Datum: ${date.toGermanLabel()}")
            appendLine("Nächster Song: \"${track.title}\" von ${track.artist} (Kategorie: ${track.category.displayLabel})")
            if (track.category == TrackCategory.NEW_YEAR_EXCLUSIVE) {
                appendLine("Besonderheit: Silvester-Special – Durchgang $playsToday von maximal ${config.newYearMaxDailyPlays} heute.")
            } else if (track.category == TrackCategory.CHRISTMAS) {
                appendLine("Besonderheit: Läuft nur vom 1. bis 31. Dezember.")
            }
            appendLine("Schreibe eine packende kurze Song-Ansage auf Deutsch zum Vorlesen.")
        }
        return runSafe("KI SONG-ANSAGE", prompt)
    }

    override suspend fun generateTrafficBulletin(
        incidents: List<TrafficIncident>,
        config: StationConfig,
        trafficConfigured: Boolean,
    ): ModeratorMessage {
        val prompt = if (!trafficConfigured) {
            "Erstelle eine kurze freundliche Ansage für ${config.stationName}, dass der Live-Verkehrsservice für die Schweiz bereitsteht, sobald der TomTom API-Key in den App-Einstellungen hinterlegt wurde."
        } else if (incidents.isEmpty()) {
            "Erstelle eine kurze Radio-Verkehrsmeldung für ${config.stationName}: Auf den Schweizer Autobahnen und Hauptachsen sind aktuell keine grösseren Störungen gemeldet. Wünsche gute Fahrt."
        } else {
            val topList = incidents.take(5).joinToString("\n") { inc ->
                "- ${inc.road}: ${inc.fromLocation}${if (inc.toLocation.isNotBlank()) " -> ${inc.toLocation}" else ""} (${inc.categoryLabel}, +${inc.delayMinutes} Min, ${inc.lengthKm} km)"
            }
            "Lies folgende echte Schweizer Verkehrsmeldungen (TomTom) kompakt im Stil einer professionellen Schweizer Radio-Verkehrsdurchsage vor:\n$topList"
        }
        return runSafe("KI VERKEHR CH", prompt)
    }

    override suspend fun generateSeasonalGreeting(
        config: StationConfig,
        date: RadioCalendarDate,
        newYearRemainingPlays: Int,
    ): ModeratorMessage {
        val seasonContext = when {
            date.isNewYearsEve -> "Es ist Silvester (31.12.). Der exklusive New Year Mix darf heute noch $newYearRemainingPlays Mal laufen."
            date.isDecember -> "Es ist Dezember (${date.toGermanLabel()}). Weihnachtssongs wie Reindeer Rave sind freigeschaltet, der New Year Mix erst am 31.12."
            else -> "Es ist ${date.toGermanLabel()} – Ganzjahres-Programm aktiv. Weihnachtssongs starten am 1. Dezember."
        }
        val prompt = "Begrüsse die Hörer von ${config.stationName} (${config.moderatorStyle.displayLabel}). Kontext: $seasonContext"
        return runSafe("KI SAISON-ANSAGE", prompt)
    }

    override suspend fun answerListenerRequest(
        listenerText: String,
        currentTrack: RadioTrack?,
        incidents: List<TrafficIncident>,
        config: StationConfig,
    ): ModeratorMessage {
        val prompt = buildString {
            appendLine("Ein Hörer schreibt an ${config.stationName}: \"$listenerText\"")
            currentTrack?.let { appendLine("Aktuell läuft: ${it.title} von ${it.artist}") }
            if (incidents.isNotEmpty()) {
                appendLine("Aktive Schweiz-Verkehrsmeldungen: ${incidents.size}")
            }
            appendLine("Antworte live on air als cooler, sympathischer Radio-Moderator in 2 bis 3 Sätzen.")
        }
        return runSafe("KI HÖRER-STUDIO", prompt)
    }

    private suspend fun runSafe(roleLabel: String, prompt: String): ModeratorMessage {
        return try {
            val text = generateStreamedText(prompt)
            if (text.isBlank()) {
                errorMessage(roleLabel, "Firebase AI hat eine leere Antwort zurückgegeben.")
            } else {
                ModeratorMessage(
                    id = "ai_${System.currentTimeMillis()}",
                    roleLabel = roleLabel,
                    script = text,
                    timestampLabel = nowLabel(),
                    isTemplateFallback = false,
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out", e)
            errorMessage(roleLabel, "Zeitüberschreitung bei Firebase AI. Bitte erneut versuchen.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            errorMessage(roleLabel, "Firebase AI Fehler: ${e.localizedMessage ?: "Anfrage fehlgeschlagen."}")
        }
    }

    private fun errorMessage(roleLabel: String, text: String) = ModeratorMessage(
        id = "ai_err_${System.currentTimeMillis()}",
        roleLabel = "$roleLabel • FEHLER",
        script = text,
        timestampLabel = nowLabel(),
        isTemplateFallback = false,
    )

    private fun nowLabel(): String = SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date())
}
