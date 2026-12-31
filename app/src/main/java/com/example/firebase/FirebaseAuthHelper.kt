package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.AdminAccessPolicy
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val AUTH_TAG = "FirebaseAuthHelper"

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Liest den tatsächlichen SHA-1-Fingerabdruck der aktuell installierten APK aus,
 * damit er bei OAuth/Credential-Manager-Fehlern exakt in der Firebase Console eingetragen werden kann.
 */
@Suppress("DEPRECATION")
fun currentAppSha1Fingerprint(context: Context): String? {
    return try {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            val sigs = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            sigs.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return null

        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    } catch (_: Exception) {
        null
    }
}

fun attemptSilentGoogleSignIn(
    context: Context,
    scope: CoroutineScope,
    onSignedIn: () -> Unit,
    onUnauthenticated: () -> Unit,
) {
    if (!FirebaseRuntime.isGoogleSignInReady(context)) {
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onSignedIn()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = FirebaseRuntime.resolveWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }

    val credentialManager = CredentialManager.create(context)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onSignedIn()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun launchInteractiveGoogleSignIn(
    context: Context,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: (String) -> Unit,
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Google-Login benötigt einen aktiven Activity-Kontext.")
        return
    }
    if (!FirebaseRuntime.isFirebaseAppReady(context)) {
        onAuthError("Firebase ist in dieser APK nicht initialisiert (app/google-services.json fehlt im Build).")
        return
    }
    val clientId = FirebaseRuntime.resolveWebClientId(context) ?: run {
        onAuthError("Google-Login-Konfiguration fehlt (default_web_client_id nicht in google-services.json vorhanden).")
        return
    }

    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unerwarteter Credential-Typ beim Google-Login.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            val sha1 = currentAppSha1Fingerprint(context)
            val shaHint = if (sha1 != null) " (SHA-1: $sha1)" else ""
            onAuthCancelled(
                "Anmeldung abgebrochen oder abgelehnt. Falls kein Konto-Dialog erschien, hinterlege in der Firebase Console bei deiner Android-App den SHA-1-Fingerabdruck$shaHint.",
            )
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credential available: ${e.message}", e)
            onAuthError(
                "Auf diesem Gerät wurde kein passendes Google-Konto gefunden. Bitte melde dich in den Android-Einstellungen mit ${AdminAccessPolicy.ADMIN_EMAIL} an.",
            )
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(AUTH_TAG, "Credential Manager unsupported", e)
            onAuthError("Google Play-Dienste / Credential Manager werden auf diesem Gerät nicht unterstützt.")
        } catch (e: FirebaseAuthException) {
            Log.e(AUTH_TAG, "FirebaseAuth error code=${e.errorCode}", e)
            val readable = when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Google-Anmeldung ist in der Firebase Console unter Authentication → Sign-in method noch nicht aktiviert."
                "ERROR_USER_DISABLED" ->
                    "Dieses Google-Konto ist in Firebase Authentication deaktiviert."
                "ERROR_INVALID_CREDENTIAL" ->
                    "Das Google-Token konnte nicht bestätigt werden. Prüfe OAuth Web-Client-ID & SHA-1 in Firebase."
                else -> e.localizedMessage ?: "Firebase-Anmeldung fehlgeschlagen (${e.errorCode})."
            }
            onAuthError(readable)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            val sha1 = currentAppSha1Fingerprint(context)
            val baseMsg = e.localizedMessage ?: "Google-Anmeldung fehlgeschlagen."
            val suffix = if (sha1 != null && (baseMsg.contains("10") || baseMsg.contains("DEVELOPER", ignoreCase = true))) {
                "\nPrüfe SHA-1 in Firebase: $sha1"
            } else {
                ""
            }
            onAuthError(baseMsg + suffix)
        }
    }
}

fun signOutFromGoogle(
    context: Context,
    scope: CoroutineScope,
    onComplete: () -> Unit = {},
) {
    val credentialManager = CredentialManager.create(context)
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                if (FirebaseRuntime.isFirebaseAppReady(context)) {
                    Firebase.auth.signOut()
                }
                onComplete()
            }
        }
    }
}
