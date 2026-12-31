package com.example.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

object FirebaseRuntime {
    private const val FIRESTORE_DB_RES = "firestore_database_id"
    private const val WEB_CLIENT_ID_RES = "default_web_client_id"

    fun isFirebaseAppReady(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    fun resolveDatabaseId(context: Context): String? {
        val appContext = context.applicationContext
        val resId = appContext.resources.getIdentifier(FIRESTORE_DB_RES, "string", appContext.packageName)
        if (resId == 0) return null
        return appContext.getString(resId).trim().ifBlank { null }
    }

    fun resolveWebClientId(context: Context): String? {
        val appContext = context.applicationContext
        val resId = appContext.resources.getIdentifier(WEB_CLIENT_ID_RES, "string", appContext.packageName)
        if (resId == 0) return null
        return appContext.getString(resId).trim().ifBlank { null }
    }

    fun isFirestoreReady(context: Context): Boolean {
        return isFirebaseAppReady(context) && resolveDatabaseId(context) != null
    }

    fun isGoogleSignInReady(context: Context): Boolean {
        return isFirebaseAppReady(context) && resolveWebClientId(context) != null
    }

    fun currentUserOrNull(context: Context): FirebaseUser? {
        if (!isFirebaseAppReady(context)) return null
        return try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
    }

    fun authStateFlow(context: Context): Flow<FirebaseUser?> {
        if (!isFirebaseAppReady(context)) return flowOf(null)
        return callbackFlow {
            val auth = FirebaseAuth.getInstance()
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser)
            }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }
}
