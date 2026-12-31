package com.example.data

import com.example.R

object AdminAccessPolicy {
    const val ADMIN_EMAIL = "KBDJCYBERPANTHER@gmail.com"
    const val NEW_YEAR_DEFAULT_MAX_PLAYS = 4

    fun isAuthorizedAdminEmail(email: String?, isVerified: Boolean): Boolean {
        return isVerified && email != null && email.equals(ADMIN_EMAIL, ignoreCase = true)
    }
}

enum class TrackCategory(
    val displayLabel: String,
    val shortBadge: String,
    val ruleDescription: String,
) {
    REGULAR(
        displayLabel = "Ganzjährig",
        shortBadge = "365 TAGE",
        ruleDescription = "Läuft das ganze Jahr (01.01. – 31.12.)",
    ),
    CHRISTMAS(
        displayLabel = "Weihnachten",
        shortBadge = "01.–31.12.",
        ruleDescription = "Nur vom 1. Dezember bis 31. Dezember",
    ),
    NEW_YEAR_EXCLUSIVE(
        displayLabel = "Silvester-Mix",
        shortBadge = "NUR 31.12.",
        ruleDescription = "Nur am 31. Dezember, maximal 4× pro Tag",
    ),
}

enum class ModeratorStyle(
    val displayLabel: String,
    val description: String,
) {
    ENERGETIC(
        displayLabel = "Club & Bass",
        description = "Energisch, schnell und druckvoll wie im Festival-Zelt",
    ),
    SWISS_VIBE(
        displayLabel = "Schwiiz Vibe",
        description = "Herzlicher Schweizer Radio-Sound mit Alpen-Charme",
    ),
    CHILL_NIGHT(
        displayLabel = "Nightdrive",
        description = "Souverän, entspannt und fokussiert für die Autobahn",
    ),
}

enum class ScheduleDatePreset(
    val label: String,
    val month: Int?,      // 1..12, null = real system date
    val dayOfMonth: Int?, // 1..31, null = real system date
) {
    SYSTEM("Heute (Live)", null, null),
    SUMMER("Juli (Sommer)", 7, 15),
    CHRISTMAS("15. Dez (Weihnacht)", 12, 15),
    NEW_YEAR("31. Dez (Silvester)", 12, 31),
}

data class RadioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val fileName: String,
    val category: TrackCategory,
    val rawResId: Int? = null,
    val localFilePath: String? = null,
    val durationMs: Long = 180_000L,
    val maxDailyPlays: Int = 0, // 0 = unlimited
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false,
)

data class StationConfig(
    val stationName: String = "DJ CYBERPANTHER RADIO",
    val tagline: String = "Deine Musik • 0 % Werbung • Live Schweiz-Verkehr",
    val customLogoPath: String? = null,
    val moderatorStyle: ModeratorStyle = ModeratorStyle.ENERGETIC,
    val autoTrafficEnabled: Boolean = true,
    val trafficIntervalMinutes: Int = 30,
    val autoModerationEnabled: Boolean = true,
    val newYearMaxDailyPlays: Int = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
    val datePreset: ScheduleDatePreset = ScheduleDatePreset.SYSTEM,
    val ttsEnabled: Boolean = true,
)

data class TrafficIncident(
    val id: String,
    val road: String,
    val categoryLabel: String,
    val severityLabel: String,
    val severityLevel: Int, // 1 = info, 2 = minor, 3 = moderate, 4 = major/closed
    val fromLocation: String,
    val toLocation: String,
    val description: String,
    val delayMinutes: Int,
    val lengthKm: Double,
)

data class ModeratorMessage(
    val id: String,
    val roleLabel: String,
    val script: String,
    val timestampLabel: String,
    val isTemplateFallback: Boolean = true,
)

fun defaultBundledTracks(): List<RadioTrack> = listOf(
    RadioTrack(
        id = "track_schwiiz_im_bass",
        title = "SCHWIIZ IM BASS",
        artist = "DJ Cyberpanther",
        fileName = "SCHWIIZ IM BASS.mp3",
        category = TrackCategory.REGULAR,
        rawResId = R.raw.schwiiz_im_bass,
        durationMs = 413_184L,
        maxDailyPlays = 0,
        enabled = true,
        isBuiltIn = true,
    ),
    RadioTrack(
        id = "track_beinhart",
        title = "Beinhart",
        artist = "DJ Cyberpanther",
        fileName = "Beinhart (1).mp3",
        category = TrackCategory.REGULAR,
        rawResId = R.raw.beinhart,
        durationMs = 170_040L,
        maxDailyPlays = 0,
        enabled = true,
        isBuiltIn = true,
    ),
    RadioTrack(
        id = "track_de_waeschactross",
        title = "De Wöschactross",
        artist = "DJ Cyberpanther",
        fileName = "De Wöschactross.mp3",
        category = TrackCategory.REGULAR,
        rawResId = R.raw.de_waeschactross,
        durationMs = 222_048L,
        maxDailyPlays = 0,
        enabled = true,
        isBuiltIn = true,
    ),
    RadioTrack(
        id = "track_reindeer_rave",
        title = "REINDEER RAVE",
        artist = "DJ Cyberpanther",
        fileName = "REINDEER RAVE.mp3",
        category = TrackCategory.CHRISTMAS,
        rawResId = R.raw.reindeer_rave,
        durationMs = 284_134L,
        maxDailyPlays = 0,
        enabled = true,
        isBuiltIn = true,
    ),
    RadioTrack(
        id = "track_new_year_mix",
        title = "New Year mix",
        artist = "DJ Cyberpanther",
        fileName = "New Year mix.mp3",
        category = TrackCategory.NEW_YEAR_EXCLUSIVE,
        rawResId = R.raw.new_year_mix,
        durationMs = 1_187_239L,
        maxDailyPlays = AdminAccessPolicy.NEW_YEAR_DEFAULT_MAX_PLAYS,
        enabled = true,
        isBuiltIn = true,
    ),
)
