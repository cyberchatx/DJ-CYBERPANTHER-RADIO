package com.example.firebase

import android.util.Log
import androidx.annotation.Keep
import com.example.data.AdminAccessPolicy
import com.example.data.BroadcastMode
import com.example.data.LiveBroadcastState
import com.example.data.ModeratorStyle
import com.example.data.RadioTrack
import com.example.data.StationConfig
import com.example.data.TrackCategory
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class FirestoreStationConfig(
    @DocumentId val id: String = "",
    val stationName: String = "DJ CYBERPANTHER RADIO",
    val tagline: String = "",
    val logoUrl: String? = null,
    val moderatorStyle: String = ModeratorStyle.ENERGETIC.name,
    val autoTrafficEnabled: Boolean = true,
    val trafficIntervalMinutes: Long = 30L,
    val autoModerationEnabled: Boolean = true,
    val newYearMaxDailyPlays: Long = 4L,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreRadioTrack(
    @DocumentId val id: String = "",
    val title: String = "",
    val artist: String = "DJ Cyberpanther",
    val fileName: String = "",
    val audioUrl: String? = null,
    val category: String = TrackCategory.REGULAR.name,
    val maxDailyPlays: Long = 0L,
    val enabled: Boolean = true,
    val uploadedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreLiveBroadcast(
    @DocumentId val id: String = "",
    val trackId: String = "",
    val startedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val sequence: Long = 0L,
    val dateKey: String = "",
    val mode: String = BroadcastMode.AUTO_SYNC.name,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

class FirebaseRadioRepository(
    databaseId: String,
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private fun requireAdminUid(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Bitte zuerst mit Google anmelden.")
        if (!AdminAccessPolicy.isAuthorizedAdminEmail(user.email, user.isEmailVerified)) {
            throw SecurityException("Nur ${AdminAccessPolicy.ADMIN_EMAIL} darf den Sender in der Cloud bearbeiten.")
        }
        return user.uid
    }

    fun observeStationConfig(): Flow<FirestoreStationConfig?> {
        val path = "stations/$STATION_ID"
        return db.collection("stations").document(STATION_ID)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        FirestoreStationConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                throw error
            }
    }

    fun observeTracks(isAdmin: Boolean): Flow<List<FirestoreRadioTrack>> {
        val path = "stations/$STATION_ID/tracks"
        val query = if (isAdmin) {
            db.collection("stations").document(STATION_ID).collection("tracks")
        } else {
            // Matches firestore.rules allow list: resource.data.enabled == true
            db.collection("stations").document(STATION_ID).collection("tracks")
                .whereEqualTo("enabled", true)
        }
        return query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    FirestoreRadioTrack::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun saveStationConfig(config: StationConfig): Result<Unit> {
        val path = "stations/$STATION_ID"
        return try {
            val uid = requireAdminUid()
            val payload = mapOf(
                "stationName" to config.stationName.trim().take(60).ifBlank { "DJ CYBERPANTHER RADIO" },
                "tagline" to config.tagline.trim().take(120),
                "moderatorStyle" to config.moderatorStyle.name,
                "autoTrafficEnabled" to config.autoTrafficEnabled,
                "trafficIntervalMinutes" to config.trafficIntervalMinutes.coerceIn(10, 120).toLong(),
                "autoModerationEnabled" to config.autoModerationEnabled,
                "newYearMaxDailyPlays" to config.newYearMaxDailyPlays.coerceIn(1, 10).toLong(),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("stations").document(STATION_ID).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncTrackMetadata(track: RadioTrack): Result<Unit> {
        val safeId = sanitizeId(track.id)
        val path = "stations/$STATION_ID/tracks/$safeId"
        return try {
            val uid = requireAdminUid()
            val docRef = db.collection("stations").document(STATION_ID)
                .collection("tracks").document(safeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                // Partial update preserving createdAt & uploadedBy
                val updates = mapOf(
                    "title" to track.title.trim().take(100),
                    "artist" to track.artist.trim().take(80),
                    "fileName" to track.fileName.trim().take(140),
                    "category" to track.category.name,
                    "maxDailyPlays" to track.maxDailyPlays.coerceIn(0, 20).toLong(),
                    "enabled" to track.enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "title" to track.title.trim().take(100),
                    "artist" to track.artist.trim().take(80),
                    "fileName" to track.fileName.trim().take(140),
                    "category" to track.category.name,
                    "maxDailyPlays" to track.maxDailyPlays.coerceIn(0, 20).toLong(),
                    "enabled" to track.enabled,
                    "uploadedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncDailyPlayCount(trackId: String, dateKey: String, playCount: Int): Result<Unit> {
        val safeTrackId = sanitizeId(trackId)
        val docId = "${safeTrackId}_${dateKey.replace("-", "_")}"
        val path = "stations/$STATION_ID/daily_plays/$docId"
        return try {
            requireAdminUid()
            val docRef = db.collection("stations").document(STATION_ID)
                .collection("daily_plays").document(docId)
            val existing = docRef.get().await()
            val clampedCount = playCount.coerceIn(0, 20).toLong()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "playCount" to clampedCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "trackId" to safeTrackId,
                        "dateKey" to dateKey,
                        "playCount" to clampedCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrack(trackId: String): Result<Unit> {
        val safeId = sanitizeId(trackId)
        val path = "stations/$STATION_ID/tracks/$safeId"
        return try {
            requireAdminUid()
            db.collection("stations").document(STATION_ID)
                .collection("tracks").document(safeId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeLiveBroadcast(): Flow<LiveBroadcastState?> {
        val path = "stations/$STATION_ID/broadcast/$BROADCAST_DOC_ID"
        return db.collection("stations").document(STATION_ID)
            .collection("broadcast").document(BROADCAST_DOC_ID)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) return@map null
                val dto = snapshot.toObject(
                    FirestoreLiveBroadcast::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: return@map null
                val mode = BroadcastMode.entries.firstOrNull { it.name == dto.mode }
                    ?: BroadcastMode.AUTO_SYNC
                LiveBroadcastState(
                    trackId = dto.trackId,
                    startedAtMs = dto.startedAtMs,
                    durationMs = dto.durationMs,
                    sequence = dto.sequence,
                    dateKey = dto.dateKey,
                    mode = mode,
                    updatedBy = dto.updatedBy,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                throw error
            }
    }

    suspend fun publishLiveBroadcast(
        track: RadioTrack,
        dateKey: String,
        sequence: Long,
        startedAtMs: Long = System.currentTimeMillis(),
    ): Result<Unit> {
        val path = "stations/$STATION_ID/broadcast/$BROADCAST_DOC_ID"
        return try {
            val uid = requireAdminUid()
            val payload = mapOf(
                "trackId" to sanitizeId(track.id),
                "startedAtMs" to startedAtMs,
                "durationMs" to track.durationMs.coerceIn(1_000L, 14_400_000L),
                "sequence" to sequence.coerceAtLeast(0L),
                "dateKey" to dateKey,
                "mode" to BroadcastMode.ADMIN_OVERRIDE.name,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("stations").document(STATION_ID)
                .collection("broadcast").document(BROADCAST_DOC_ID)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearBroadcastOverride(): Result<Unit> {
        val path = "stations/$STATION_ID/broadcast/$BROADCAST_DOC_ID"
        return try {
            requireAdminUid()
            db.collection("stations").document(STATION_ID)
                .collection("broadcast").document(BROADCAST_DOC_ID)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item" }
    }

    companion object {
        const val STATION_ID = "main"
        const val BROADCAST_DOC_ID = "live"
    }
}
