package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminAccessPolicy
import com.example.data.ModeratorStyle
import com.example.data.RadioTrack
import com.example.data.ScheduleDatePreset
import com.example.data.TrackCategory
import com.example.firebase.currentAppSha1Fingerprint
import com.example.firebase.launchInteractiveGoogleSignIn
import com.example.firebase.signOutFromGoogle
import com.example.ui.RadioUiState
import com.example.ui.components.CategoryPill
import com.example.ui.components.StationLogoEmblem
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberAmberContainer
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanContainer
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberEmeraldContainer
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberOutlineSubtle
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberRedContainer
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.CyberTextSecondary

@Composable
fun AdminScreen(
    state: RadioUiState,
    onSaveStationProfile: (String, String) -> Unit,
    onPickLogo: (Uri) -> Unit,
    onResetLogo: () -> Unit,
    onImportTrack: (Uri, String, String, TrackCategory, Int) -> Unit,
    onUpdateTrackCategory: (String, TrackCategory) -> Unit,
    onToggleTrackEnabled: (String) -> Unit,
    onDeleteCustomTrack: (String) -> Unit,
    onPlayTrack: (RadioTrack) -> Unit,
    onUpdateModeratorStyle: (ModeratorStyle) -> Unit,
    onUpdateAutoModeration: (Boolean) -> Unit,
    onUpdateTtsEnabled: (Boolean) -> Unit,
    onUpdateTrafficSettings: (Boolean, Int) -> Unit,
    onUpdateNewYearMaxPlays: (Int) -> Unit,
    onUpdateDatePreset: (ScheduleDatePreset) -> Unit,
    onResetTodayCounters: () -> Unit,
    onSyncToCloud: () -> Unit,
    onBroadcastTrackLive: (RadioTrack) -> Unit,
    onReturnToAutoRotation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var stationNameInput by remember(state.config.stationName) { mutableStateOf(state.config.stationName) }
    var taglineInput by remember(state.config.tagline) { mutableStateOf(state.config.tagline) }

    var pendingAudioUri by remember { mutableStateOf<Uri?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPickLogo(uri)
    }

    val mp3PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingAudioUri = uri
            showImportDialog = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CyberBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "Admin & Sender-Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Exklusiver Cloud-Admin: ${AdminAccessPolicy.ADMIN_EMAIL}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan,
                    )
                }
            }

            // Firebase Auth & Cloud Card
            item {
                when {
                    state.isFirebaseConfigured && state.isSignedInAdmin -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberEmeraldContainer.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_firebase_status_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = CyberEmerald)
                                    Text(
                                        text = "Cloud-Admin angemeldet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CyberEmerald,
                                    )
                                }
                                Text(
                                    text = state.signedInEmail ?: AdminAccessPolicy.ADMIN_EMAIL,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onSyncToCloud,
                                        enabled = !state.isCloudSyncing && state.isFirestoreReady,
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberBg),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_cloud_sync_button"),
                                    ) {
                                        if (state.isCloudSyncing) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberBg)
                                        } else {
                                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Firestore Sync")
                                    }
                                    OutlinedButton(
                                        onClick = { signOutFromGoogle(context, scope) },
                                        modifier = Modifier.testTag("admin_sign_out_button"),
                                    ) {
                                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Abmelden")
                                    }
                                }
                                if (state.liveBroadcast?.isAdminOverride == true) {
                                    OutlinedButton(
                                        onClick = onReturnToAutoRotation,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_return_auto_broadcast_button"),
                                    ) {
                                        Text("Live-Override beenden → 24/7 Auto-Rotation")
                                    }
                                }
                            }
                        }
                    }

                    state.isFirebaseConfigured && state.signedInEmail != null -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberRedContainer.copy(alpha = 0.5f)),
                            border = BorderStroke(1.dp, CyberRed.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_firebase_status_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Zugriff verweigert",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyberRed,
                                )
                                Text(
                                    text = "Angemeldet als ${state.signedInEmail}. Nur ${AdminAccessPolicy.ADMIN_EMAIL} darf den Sender verwalten.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedButton(
                                    onClick = { signOutFromGoogle(context, scope) },
                                    modifier = Modifier.testTag("admin_sign_out_button"),
                                ) {
                                    Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mit anderem Konto anmelden")
                                }
                            }
                        }
                    }

                    state.isFirebaseConfigured -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberSurface),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_firebase_status_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Admin-Login (Google)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyberCyan,
                                )
                                Text(
                                    text = "Melde dich mit ${AdminAccessPolicy.ADMIN_EMAIL} an, um Songs und Senderprofil in Firestore zu synchronisieren.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberTextSecondary,
                                )
                                authError?.let { err ->
                                    Surface(
                                        color = CyberRedContainer.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }
                                if (!state.isGoogleSignInReady) {
                                    Text(
                                        text = "Hinweis: default_web_client_id fehlt in google-services.json. Bitte Google-Provider in Firebase aktivieren.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberAmber,
                                    )
                                }
                                val appSha1 = remember(context) { currentAppSha1Fingerprint(context) }
                                if (appSha1 != null) {
                                    Text(
                                        text = "App SHA-1: $appSha1",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberTextSecondary,
                                    )
                                }
                                Button(
                                    onClick = {
                                        isSigningIn = true
                                        authError = null
                                        launchInteractiveGoogleSignIn(
                                            context = context,
                                            scope = scope,
                                            onAuthSuccess = { isSigningIn = false },
                                            onAuthError = { msg -> isSigningIn = false; authError = msg },
                                            onAuthCancelled = { msg -> isSigningIn = false; authError = msg },
                                        )
                                    },
                                    enabled = !isSigningIn && state.isGoogleSignInReady,
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberBg),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_google_signin_button"),
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberBg)
                                    } else {
                                        Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mit Google anmelden")
                                }
                            }
                        }
                    }

                    else -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CyberAmberContainer.copy(alpha = 0.42f)),
                            border = BorderStroke(1.dp, CyberAmber.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_firebase_status_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = CyberAmber,
                                    )
                                    Text(
                                        text = "Firebase bereit – google-services.json fehlt",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CyberAmber,
                                    )
                                }
                                Text(
                                    text = state.firebaseStatusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Surface(
                                    color = CyberSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Integriert: Firestore • Google Sign-In • App Check • Firebase AI Logic (gemini-4-hydrogen / gemini-3.5-flash-lite)\nAdmin-Regel: ${AdminAccessPolicy.ADMIN_EMAIL}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberTextSecondary,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                                Text(
                                    text = "Lösung für GitHub-APKs: Trage den Inhalt von app/google-services.json auf GitHub unter Settings → Secrets and variables → Actions als Secret GOOGLE_SERVICES_JSON (oder GOOGLE_SERVICES_JSON_BASE64) ein und starte den Build neu.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyberCyan,
                                )
                            }
                        }
                    }
                }
            }

            // Station Profile & Logo Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    border = BorderStroke(1.dp, CyberOutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = CyberCyan)
                            Text("Senderprofil & Logo", style = MaterialTheme.typography.titleLarge)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            StationLogoEmblem(
                                customLogoPath = state.config.customLogoPath,
                                isPlaying = false,
                                isSpeaking = false,
                                size = 86.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Button(
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberBg),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_pick_logo_button"),
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Logo wählen")
                                }
                                if (state.config.customLogoPath != null) {
                                    OutlinedButton(
                                        onClick = onResetLogo,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Standard-Logo")
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = stationNameInput,
                            onValueChange = { stationNameInput = it },
                            label = { Text("Sendername") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_station_name_input"),
                        )
                        OutlinedTextField(
                            value = taglineInput,
                            onValueChange = { taglineInput = it },
                            label = { Text("Slogan / Beschreibung") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { onSaveStationProfile(stationNameInput, taglineInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_save_profile_button"),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Senderprofil speichern")
                        }
                    }
                }
            }

            // Seasonal Schedule Tester & New Year Mix Counter
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    border = BorderStroke(1.dp, CyberOutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Sendeplan-Regeln & Datum-Test", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Prüfe live, wie Weihnachten (01.–31.12.) und New Year Mix (nur 31.12., max. ${state.config.newYearMaxDailyPlays}×/Tag) geschaltet werden:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyberTextSecondary,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ScheduleDatePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.config.datePreset == preset,
                                    onClick = { onUpdateDatePreset(preset) },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberCyanContainer,
                                        selectedLabelColor = CyberCyan,
                                    ),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Max. New Year Mix / Tag", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Heute gespielt: ${state.newYearPlaysToday}×",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberAmber,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateNewYearMaxPlays(state.config.newYearMaxDailyPlays - 1) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Weniger")
                                }
                                Text(
                                    text = "${state.config.newYearMaxDailyPlays}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CyberCyan,
                                )
                                IconButton(
                                    onClick = { onUpdateNewYearMaxPlays(state.config.newYearMaxDailyPlays + 1) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Mehr")
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onResetTodayCounters,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Heutigen Abspielzähler zurücksetzen")
                        }
                    }
                }
            }

            // Moderator & Traffic Settings
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    border = BorderStroke(1.dp, CyberOutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("KI-Moderator & Verkehr", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModeratorStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = state.config.moderatorStyle == style,
                                    onClick = { onUpdateModeratorStyle(style) },
                                    label = { Text(style.displayLabel) },
                                )
                            }
                        }
                        SettingSwitchRow(
                            title = "Automatische Song-Ansagen",
                            checked = state.config.autoModerationEnabled,
                            onCheckedChange = onUpdateAutoModeration,
                        )
                        SettingSwitchRow(
                            title = "Sprachausgabe (Audio-Ducking)",
                            checked = state.config.ttsEnabled,
                            onCheckedChange = onUpdateTtsEnabled,
                        )
                        SettingSwitchRow(
                            title = "Automatischer Schweiz-Verkehr",
                            checked = state.config.autoTrafficEnabled,
                            onCheckedChange = { onUpdateTrafficSettings(it, state.config.trafficIntervalMinutes) },
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Intervall:", style = MaterialTheme.typography.bodyMedium, color = CyberTextSecondary)
                            listOf(15, 30, 60).forEach { minutes ->
                                FilterChip(
                                    selected = state.config.trafficIntervalMinutes == minutes,
                                    onClick = { onUpdateTrafficSettings(state.config.autoTrafficEnabled, minutes) },
                                    label = { Text("$minutes Min") },
                                )
                            }
                        }
                    }
                }
            }

            // Music Upload & Management
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Song-Verwaltung", style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = { mp3PickerLauncher.launch(arrayOf("audio/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberMagenta, contentColor = CyberBg),
                        modifier = Modifier.testTag("admin_upload_mp3_button"),
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("MP3 laden")
                    }
                }
            }

            items(state.tracks, key = { "admin_${it.id}" }) { track ->
                AdminTrackCard(
                    track = track,
                    isAdminOnline = state.isSignedInAdmin && state.isFirestoreReady,
                    onUpdateCategory = { onUpdateTrackCategory(track.id, it) },
                    onToggleEnabled = { onToggleTrackEnabled(track.id) },
                    onPlayNow = { onPlayTrack(track) },
                    onBroadcastLive = { onBroadcastTrackLive(track) },
                    onDelete = if (!track.isBuiltIn) ({ onDeleteCustomTrack(track.id) }) else null,
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showImportDialog && pendingAudioUri != null) {
        ImportTrackDialog(
            defaultLimit = state.config.newYearMaxDailyPlays,
            onDismiss = {
                showImportDialog = false
                pendingAudioUri = null
            },
            onConfirm = { title, artist, category, maxDailyPlays ->
                pendingAudioUri?.let { uri ->
                    onImportTrack(uri, title, artist, category, maxDailyPlays)
                }
                showImportDialog = false
                pendingAudioUri = null
            },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdminTrackCard(
    track: RadioTrack,
    isAdminOnline: Boolean,
    onUpdateCategory: (TrackCategory) -> Unit,
    onToggleEnabled: () -> Unit,
    onPlayNow: () -> Unit,
    onBroadcastLive: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        border = BorderStroke(1.dp, CyberOutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.fileName}${if (track.isBuiltIn) " • Integriert" else " • Upload"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlayNow, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Jetzt spielen", tint = CyberCyan)
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Entfernen", tint = CyberRed)
                        }
                    }
                    Switch(checked = track.enabled, onCheckedChange = { onToggleEnabled() })
                }
            }

            if (isAdminOnline) {
                OutlinedButton(
                    onClick = onBroadcastLive,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Für alle Hörer live senden")
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryPill(category = track.category, isActive = track.enabled)
                TrackCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = track.category == cat,
                        onClick = { onUpdateCategory(cat) },
                        label = { Text(cat.displayLabel) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportTrackDialog(
    defaultLimit: Int,
    onDismiss: () -> Unit,
    onConfirm: (String, String, TrackCategory, Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("DJ Cyberpanther") }
    var category by remember { mutableStateOf(TrackCategory.REGULAR) }
    var maxPlays by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CyberSurfaceVariant,
        title = { Text("Neuen Track hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titel (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Künstler") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Abspielregel", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TrackCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                maxPlays = if (cat == TrackCategory.NEW_YEAR_EXCLUSIVE) defaultLimit else 0
                            },
                            label = { Text(cat.displayLabel) },
                        )
                    }
                }
                Text(
                    text = category.ruleDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyberTextSecondary,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, artist, category, maxPlays) }) {
                Text("Hinzufügen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}
