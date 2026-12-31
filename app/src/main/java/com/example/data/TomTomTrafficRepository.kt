package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

sealed interface TrafficFetchResult {
    data object MissingApiKey : TrafficFetchResult
    data class Success(
        val incidents: List<TrafficIncident>,
        val updatedAtLabel: String,
    ) : TrafficFetchResult
    data class Error(val message: String) : TrafficFetchResult
}

class TomTomTrafficRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
) {
    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.TOMTOM_API_KEY.trim()
        return key.isNotEmpty() &&
            !key.equals(PLACEHOLDER_KEY, ignoreCase = true) &&
            !key.contains("YOUR_", ignoreCase = true) &&
            !key.contains("MY_TOMTOM", ignoreCase = true)
    }

    suspend fun fetchSwitzerlandTraffic(): TrafficFetchResult = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext TrafficFetchResult.MissingApiKey
        }

        val url = "https://api.tomtom.com/traffic/services/5/incidentDetails".toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", BuildConfig.TOMTOM_API_KEY.trim())
            .addQueryParameter("bbox", SWITZERLAND_BBOX)
            .addQueryParameter("language", "de-CH")
            .addQueryParameter("timeValidityFilter", "present")
            .addQueryParameter(
                "fields",
                "{incidents{type,properties{id,iconCategory,magnitudeOfDelay,from,to,length,delay,roadNumbers,events{description,code}}}}",
            )
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    401, 403 -> return@withContext TrafficFetchResult.Error(
                        "TomTom API-Key ungültig oder ohne Berechtigung für Traffic Incident Details.",
                    )
                    429 -> return@withContext TrafficFetchResult.Error(
                        "TomTom Tageslimit erreicht. Bitte später erneut aktualisieren.",
                    )
                    !in 200..299 -> return@withContext TrafficFetchResult.Error(
                        "TomTom Traffic API nicht erreichbar (HTTP ${response.code}).",
                    )
                }

                val body = response.body?.string().orEmpty()
                val incidents = parseTomTomIncidents(body)
                val timeLabel = SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date())
                TrafficFetchResult.Success(
                    incidents = incidents,
                    updatedAtLabel = timeLabel,
                )
            }
        } catch (e: Exception) {
            TrafficFetchResult.Error(
                "Keine Verbindung zu TomTom Traffic (${e.localizedMessage ?: "Netzwerkfehler"}).",
            )
        }
    }

    private fun parseTomTomIncidents(rawJson: String): List<TrafficIncident> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("incidents") ?: return emptyList()
        val parsed = mutableListOf<TrafficIncident>()

        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val props = item.optJSONObject("properties") ?: continue
            val id = props.optString("id", "inc_$i")
            val iconCategory = props.optInt("iconCategory", 0)
            val magnitude = props.optInt("magnitudeOfDelay", 0)
            val from = props.optString("from", "Schweiz").ifBlank { "Schweiz" }
            val to = props.optString("to", "").trim()
            val delaySec = props.optInt("delay", 0)
            val lengthMeters = props.optDouble("length", 0.0)

            val roadArr = props.optJSONArray("roadNumbers")
            val road = if (roadArr != null && roadArr.length() > 0) {
                roadArr.optString(0, "CH").ifBlank { "CH" }
            } else {
                "CH"
            }

            val events = props.optJSONArray("events")
            val description = buildString {
                if (events != null && events.length() > 0) {
                    val desc = events.optJSONObject(0)?.optString("description", "").orEmpty()
                    if (desc.isNotBlank()) append(desc)
                }
                if (isEmpty()) append(mapIconCategory(iconCategory))
            }

            val delayMin = (delaySec / 60.0).roundToInt().coerceAtLeast(0)
            val lengthKm = (lengthMeters / 100.0).roundToInt() / 10.0

            val severityLevel = when {
                iconCategory == 8 -> 4 // Sperrung
                magnitude >= 3 || delayMin >= 20 -> 4
                magnitude == 2 || delayMin >= 10 -> 3
                magnitude == 1 || delayMin >= 3 -> 2
                else -> 1
            }

            parsed += TrafficIncident(
                id = id,
                road = road,
                categoryLabel = mapIconCategory(iconCategory),
                severityLabel = mapSeverityLabel(severityLevel),
                severityLevel = severityLevel,
                fromLocation = from,
                toLocation = to,
                description = description,
                delayMinutes = delayMin,
                lengthKm = lengthKm,
            )
        }

        return parsed
            .sortedWith(compareByDescending<TrafficIncident> { it.severityLevel }.thenByDescending { it.delayMinutes })
            .take(40)
    }

    private fun mapIconCategory(code: Int): String = when (code) {
        1 -> "Unfall"
        2 -> "Nebel"
        3 -> "Gefahr"
        4 -> "Regen"
        5 -> "Glätte"
        6 -> "Stau"
        7 -> "Spur gesperrt"
        8 -> "Strasse gesperrt"
        9 -> "Baustelle"
        10 -> "Wind"
        11 -> "Überflutung"
        14 -> "Pannenfahrzeug"
        else -> "Verkehrshinweis"
    }

    private fun mapSeverityLabel(level: Int): String = when (level) {
        4 -> "KRITISCH"
        3 -> "GROSS"
        2 -> "MITTEL"
        else -> "INFO"
    }

    companion object {
        // Bounding Box für die gesamte Schweiz (Genf bis Graubünden, Tessin bis Schaffhausen)
        const val SWITZERLAND_BBOX = "5.95,45.82,10.49,47.81"
        private const val PLACEHOLDER_KEY = "MY_TOMTOM_API_KEY_DEFAULT_VALUE"
    }
}
