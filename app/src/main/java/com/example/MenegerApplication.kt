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
        private var instance: MenegerApplication? = null

        fun getAppInstance(): MenegerApplication? = instance

        @Synchronized
        fun initFirebase(context: Context): FirebaseApp? {
            val appContext = context.applicationContext ?: context
            return try {
                val existingDefaultApp = FirebaseApp.getApps(appContext).firstOrNull {
                    it.name == FirebaseApp.DEFAULT_APP_NAME
                }
                if (existingDefaultApp != null) {
                    return existingDefaultApp
                }

                val autoApp = FirebaseApp.initializeApp(appContext)
                if (autoApp != null) {
                    Log.i(TAG, "FirebaseApp initialized via google-services config (project=${autoApp.options.projectId}).")
                    return autoApp
                }

                Log.w(TAG, "FirebaseApp.initializeApp(context) returned null; google-services.json resources may be missing.")
                null
            } catch (e: Throwable) {
                Log.e(TAG, "Exception during FirebaseApp initialization: ${e.message}", e)
                try {
                    FirebaseApp.getInstance()
                } catch (_: Throwable) {
                    null
                }
            }
        }

        fun getFirebaseAppSafe(context: Context? = null): FirebaseApp? {
            val ctx = context?.applicationContext ?: instance
                ?: return try { FirebaseApp.getInstance() } catch (_: Throwable) { null }
            return try {
                val existingApp = FirebaseApp.getApps(ctx).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                existingApp ?: initFirebase(ctx)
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
