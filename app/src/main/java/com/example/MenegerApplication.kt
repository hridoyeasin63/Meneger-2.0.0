package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.security.MessageDigest

class MenegerApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            val app = initFirebase(this)
            if (app != null) {
                Log.i(TAG, "Meneger 2.0 Firebase initialized successfully: ${app.name} (project=${app.options.projectId})")
            } else {
                Log.w(TAG, "Meneger 2.0 Firebase could not be initialized in Application onCreate.")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error in MenegerApplication.onCreate", t)
        }
    }

    companion object {
        private const val TAG = "MenegerApp"
        private const val SESSION_PREFS = "meneger_account_session"
        private const val KEY_ACTIVE_APP_NAME = "active_firebase_app_name"
        private const val KEY_SAVED_APP_NAMES = "saved_firebase_app_names"
        private var instance: MenegerApplication? = null

        @Volatile
        private var cachedActiveAppName: String? = null

        fun getAppInstance(): MenegerApplication? = instance

        fun accountAppNameForEmail(email: String?): String? {
            val normalized = email?.trim()?.lowercase().orEmpty()
            if (normalized.isEmpty()) return null
            val digest = try {
                MessageDigest.getInstance("SHA-256")
                    .digest(normalized.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                    .take(24)
            } catch (_: Throwable) {
                normalized.hashCode().toUInt().toString(16)
            }
            return "acct_$digest"
        }

        @Synchronized
        fun getSavedAccountAppNames(context: Context? = null): Set<String> {
            val ctx = context?.applicationContext ?: instance ?: return emptySet()
            return try {
                ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    .getStringSet(KEY_SAVED_APP_NAMES, emptySet())
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() && it != FirebaseApp.DEFAULT_APP_NAME }
                    ?.toSet()
                    ?: emptySet()
            } catch (_: Throwable) {
                emptySet()
            }
        }

        @Synchronized
        fun registerSavedAccountAppName(context: Context? = null, appName: String?) {
            val normalized = appName?.trim().orEmpty()
            if (normalized.isEmpty() || normalized == FirebaseApp.DEFAULT_APP_NAME) return
            val ctx = context?.applicationContext ?: instance ?: return
            try {
                val prefs = ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                val next = (prefs.getStringSet(KEY_SAVED_APP_NAMES, emptySet()) ?: emptySet())
                    .toMutableSet()
                if (next.add(normalized)) {
                    prefs.edit().putStringSet(KEY_SAVED_APP_NAMES, next).commit()
                }
            } catch (_: Throwable) {
            }
        }

        @Synchronized
        fun unregisterSavedAccountAppName(context: Context? = null, appName: String?) {
            val normalized = appName?.trim().orEmpty()
            if (normalized.isEmpty() || normalized == FirebaseApp.DEFAULT_APP_NAME) return
            val ctx = context?.applicationContext ?: instance ?: return
            try {
                val prefs = ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                val next = (prefs.getStringSet(KEY_SAVED_APP_NAMES, emptySet()) ?: emptySet())
                    .toMutableSet()
                if (next.remove(normalized)) {
                    prefs.edit().putStringSet(KEY_SAVED_APP_NAMES, next).commit()
                }
            } catch (_: Throwable) {
            }
        }

        @Synchronized
        fun getActiveAccountAppName(context: Context? = null): String {
            cachedActiveAppName?.let { return it }
            val ctx = context?.applicationContext ?: instance ?: return FirebaseApp.DEFAULT_APP_NAME
            val stored = try {
                ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_ACTIVE_APP_NAME, FirebaseApp.DEFAULT_APP_NAME)
                    ?.takeIf { it.isNotBlank() }
                    ?: FirebaseApp.DEFAULT_APP_NAME
            } catch (_: Throwable) {
                FirebaseApp.DEFAULT_APP_NAME
            }
            cachedActiveAppName = stored
            return stored
        }

        @Synchronized
        fun setActiveAccountAppName(context: Context? = null, appName: String) {
            val targetName = appName.ifBlank { FirebaseApp.DEFAULT_APP_NAME }
            cachedActiveAppName = targetName
            val ctx = context?.applicationContext ?: instance ?: return
            try {
                ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ACTIVE_APP_NAME, targetName)
                    .commit()
                if (targetName != FirebaseApp.DEFAULT_APP_NAME) {
                    registerSavedAccountAppName(ctx, targetName)
                }
            } catch (_: Throwable) {
            }
        }

        @Synchronized
        fun initFirebase(context: Context): FirebaseApp? {
            val appContext = context.applicationContext ?: context
            return try {
                val existingDefaultApp = FirebaseApp.getApps(appContext).firstOrNull {
                    it.name == FirebaseApp.DEFAULT_APP_NAME
                }
                val defaultApp = existingDefaultApp ?: FirebaseApp.initializeApp(appContext)
                if (defaultApp != null) {
                    if (existingDefaultApp == null) {
                        Log.i(TAG, "FirebaseApp initialized via google-services config (project=${defaultApp.options.projectId}).")
                    }
                    val activeName = getActiveAccountAppName(appContext)
                    val appsToRestore = (getSavedAccountAppNames(appContext) + activeName)
                        .filter { it.isNotBlank() && it != FirebaseApp.DEFAULT_APP_NAME }
                        .distinct()
                    val loadedNames = FirebaseApp.getApps(appContext).map { it.name }.toSet()
                    appsToRestore.forEach { appName ->
                        if (appName !in loadedNames) {
                            try {
                                FirebaseApp.initializeApp(appContext, defaultApp.options, appName)
                            } catch (e: Throwable) {
                                Log.w(TAG, "Unable to restore named FirebaseApp $appName: ${e.message}")
                            }
                        }
                    }
                    defaultApp
                } else {
                    Log.w(TAG, "FirebaseApp.initializeApp(context) returned null; google-services.json resources may be missing.")
                    null
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Exception during FirebaseApp initialization: ${e.message}", e)
                try {
                    FirebaseApp.getInstance()
                } catch (_: Throwable) {
                    null
                }
            }
        }

        @Synchronized
        fun getOrCreateNamedFirebaseApp(context: Context? = null, appName: String): FirebaseApp? {
            val ctx = context?.applicationContext ?: instance ?: return null
            val defaultApp = initFirebase(ctx) ?: return null
            if (appName.isBlank() || appName == FirebaseApp.DEFAULT_APP_NAME) {
                return defaultApp
            }
            registerSavedAccountAppName(ctx, appName)
            return try {
                FirebaseApp.getApps(ctx).firstOrNull { it.name == appName }
                    ?: FirebaseApp.initializeApp(ctx, defaultApp.options, appName)
            } catch (e: Throwable) {
                Log.w(TAG, "Failed creating named FirebaseApp $appName: ${e.message}")
                defaultApp
            }
        }

        @Synchronized
        fun getOrCreateAccountFirebaseApp(context: Context? = null, email: String?): FirebaseApp? {
            val appName = accountAppNameForEmail(email)
            return if (appName != null) {
                getOrCreateNamedFirebaseApp(context, appName)
            } else {
                initFirebase(context?.applicationContext ?: instance ?: return null)
            }
        }

        @Synchronized
        fun findFirebaseAppForAccount(context: Context? = null, uid: String, email: String?): FirebaseApp? {
            val ctx = context?.applicationContext ?: instance ?: return null
            initFirebase(ctx) ?: return null

            val candidateNames = buildList {
                accountAppNameForEmail(email)?.let { add(it) }
                add(FirebaseApp.DEFAULT_APP_NAME)
            }.distinct()

            for (name in candidateNames) {
                val app = getOrCreateNamedFirebaseApp(ctx, name) ?: continue
                val user = try { FirebaseAuth.getInstance(app).currentUser } catch (_: Throwable) { null }
                if (user?.uid == uid) {
                    return app
                }
            }

            // Also scan any already-initialized FirebaseApps in memory
            for (app in FirebaseApp.getApps(ctx)) {
                val user = try { FirebaseAuth.getInstance(app).currentUser } catch (_: Throwable) { null }
                if (user?.uid == uid) {
                    return app
                }
            }
            return null
        }

        @Synchronized
        fun signOutAccountApp(context: Context? = null, uid: String, email: String?) {
            val ctx = context?.applicationContext ?: instance ?: return
            val namedApp = accountAppNameForEmail(email)
            val candidateNames = buildList {
                namedApp?.let { add(it) }
                add(FirebaseApp.DEFAULT_APP_NAME)
            }.distinct()
            for (name in candidateNames) {
                val app = FirebaseApp.getApps(ctx).firstOrNull { it.name == name }
                    ?: if (name.startsWith("acct_")) getOrCreateNamedFirebaseApp(ctx, name) else null
                if (app != null) {
                    try {
                        val auth = FirebaseAuth.getInstance(app)
                        if (auth.currentUser?.uid == uid) {
                            auth.signOut()
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
            unregisterSavedAccountAppName(ctx, namedApp)
        }

        fun getFirebaseAppSafe(context: Context? = null): FirebaseApp? {
            val ctx = context?.applicationContext ?: instance
                ?: return try { FirebaseApp.getInstance() } catch (_: Throwable) { null }
            return try {
                val defaultApp = initFirebase(ctx)
                val activeName = getActiveAccountAppName(ctx)
                if (activeName == FirebaseApp.DEFAULT_APP_NAME) {
                    defaultApp
                } else {
                    FirebaseApp.getApps(ctx).firstOrNull { it.name == activeName }
                        ?: getOrCreateNamedFirebaseApp(ctx, activeName)
                        ?: defaultApp
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Unable to get FirebaseApp: ${e.message}")
                initFirebase(ctx)
            }
        }

        fun getFirebaseAuthSafe(context: Context? = null): FirebaseAuth? {
            return try {
                val ctx = context?.applicationContext ?: instance
                val app = if (ctx != null) getFirebaseAppSafe(ctx) else try { FirebaseApp.getInstance() } catch (_: Throwable) { null }
                if (app != null) {
                    FirebaseAuth.getInstance(app)
                } else {
                    FirebaseAuth.getInstance()
                }
            } catch (e: Throwable) {
                Log.w(TAG, "FirebaseAuth unavailable: ${e.message}")
                try { FirebaseAuth.getInstance() } catch (_: Throwable) { null }
            }
        }

        fun getFirebaseFirestoreSafe(context: Context? = null): FirebaseFirestore? {
            return try {
                val ctx = context?.applicationContext ?: instance
                val app = if (ctx != null) getFirebaseAppSafe(ctx) else try { FirebaseApp.getInstance() } catch (_: Throwable) { null }
                val dbId = if (ctx != null) {
                    try {
                        ctx.getString(R.string.firestore_database_id)
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }

                if (app != null) {
                    if (app.options.projectId == "gen-lang-client-0127832249") {
                        if (!dbId.isNullOrBlank() && dbId != "(default)") {
                            FirebaseFirestore.getInstance(app, dbId)
                        } else {
                            Log.w(TAG, "firestore_database_id resource missing; cannot connect to named database.")
                            null
                        }
                    } else {
                        FirebaseFirestore.getInstance(app)
                    }
                } else {
                    null
                }
            } catch (e: Throwable) {
                Log.e(TAG, "FirebaseFirestore unavailable: ${e.message}", e)
                null
            }
        }

        fun getGoogleWebClientId(context: Context? = null): String {
            val ctx = context?.applicationContext ?: instance ?: return ""
            return try {
                ctx.getString(R.string.default_web_client_id)
            } catch (e: Exception) {
                Log.e(TAG, "default_web_client_id missing from google-services.json: ${e.message}")
                ""
            }
        }
    }
}
