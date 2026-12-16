package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.MenegerApplication
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class OperationType { CREATE, READ, UPDATE, DELETE, LIST }

fun handleFirestoreError(error: Throwable, operation: OperationType, path: String) {
    try {
        val causes = generateSequence(error) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: error

        val currentUser = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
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
            put("providerInfo", JSONArray(providerInfoList))
        }

        val json = JSONObject().apply {
            put("timestamp", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date()))
            put("operation", operation.name)
            put("path", path)
            put("errorType", rootError.javaClass.simpleName)
            put("message", rootError.message ?: "Unknown error")
            put("authInfo", authInfoJson)
        }
        Log.e("FirestoreError", json.toString())
    } catch (_: Exception) {
        Log.e("FirestoreError", "Error during $operation on $path: ${error.message}")
    }
}

class FirestoreSyncRepository private constructor(
    private val firestoreProvider: () -> FirebaseFirestore?,
    private val authProvider: () -> FirebaseAuth?
) {
    constructor(
        firestore: FirebaseFirestore?,
        auth: FirebaseAuth? = null
    ) : this(
        firestoreProvider = { firestore },
        authProvider = { auth }
    )

    constructor(context: Context) : this(
        firestoreProvider = lazyProvider { resolveFirestore(context.applicationContext) },
        authProvider = lazyProvider { resolveAuth(context.applicationContext) }
    )

    private val firestore: FirebaseFirestore?
        get() = firestoreProvider()

    private val auth: FirebaseAuth?
        get() = authProvider()

    companion object {
        private const val MAX_JSON_BYTES = 1_048_576

        private fun <T> lazyProvider(initializer: () -> T): () -> T {
            val lazyValue = lazy(LazyThreadSafetyMode.SYNCHRONIZED, initializer)
            return { lazyValue.value }
        }

        private fun resolveFirestore(context: Context): FirebaseFirestore? {
            return MenegerApplication.getFirebaseFirestoreSafe(context)
        }

        private fun resolveAuth(context: Context): FirebaseAuth? {
            return MenegerApplication.getFirebaseAuthSafe(context)
        }
    }

    @Volatile
    private var knownDocExistsUid: String? = null

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    suspend fun pushUserData(dataJson: String): Result<Unit> {
        val fs = firestore ?: return Result.failure(IllegalStateException("Firestore is not initialized."))
        if (dataJson.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
            return Result.failure(IllegalArgumentException("Backup size exceeds 1MB Firestore document limit."))
        }
        return try {
            val uid = requireUserId()
            val docRef = fs.collection("users").document(uid).collection("userData").document("sync")

            val updateData = mapOf(
                "dataJson" to dataJson,
                "version" to 1L,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (knownDocExistsUid == uid) {
                try {
                    docRef.update(updateData).await()
                    return Result.success(Unit)
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                        throw e
                    }
                    knownDocExistsUid = null
                }
            }

            val snapshot = try {
                docRef.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                docRef.get().await()
            }

            if (!snapshot.exists()) {
                val data = mapOf(
                    "userId" to uid,
                    "dataJson" to dataJson,
                    "version" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(data).await()
            } else {
                docRef.update(updateData).await()
            }
            knownDocExistsUid = uid
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val path = try { "users/${requireUserId()}/userData/sync" } catch (_: Exception) { "users/unknown/userData/sync" }
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchUserData(): Result<String?> {
        val fs = firestore ?: return Result.failure(IllegalStateException("Firestore is not initialized."))
        return try {
            val uid = requireUserId()
            val docRef = fs.collection("users").document(uid).collection("userData").document("sync")
            val snapshot = docRef.get(Source.SERVER).await()
            if (snapshot.exists()) {
                knownDocExistsUid = uid
                val dataJson = snapshot.getString("dataJson")
                Result.success(dataJson)
            } else {
                knownDocExistsUid = null
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val path = try { "users/${requireUserId()}/userData/sync" } catch (_: Exception) { "users/unknown/userData/sync" }
            handleFirestoreError(e, OperationType.READ, path)
            Result.failure(e)
        }
    }

    fun observeUserData(): Flow<String?> = flow {
        val fs = firestore ?: return@flow
        val uid = requireUserId()
        val docRef = fs.collection("users").document(uid).collection("userData").document("sync")
        docRef.snapshots()
            .map { it.getString("dataJson") }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.READ, docRef.path)
                throw error
            }
            .collect { emit(it) }
    }
}
