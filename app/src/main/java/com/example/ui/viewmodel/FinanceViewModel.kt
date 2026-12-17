package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.MarketItem
import com.example.data.MarketItemDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FirestoreSyncRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SavedAccountInfo(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val lastUsedAt: Long = 0L
)

private data class LocalSyncSnapshot(
    val loaded: Boolean,
    val profile: ProfileEntity?,
    val persons: List<PersonEntity>,
    val transactions: List<TransactionEntity>,
    val notices: List<NoticeEntity>,
    val marketItems: List<MarketItem>,
    val categories: List<CategoryEntity>,
    val expenses: List<ExpenseEntity>,
    val prefs: UserPreferences
)

@OptIn(FlowPreview::class)
class FinanceViewModel(
    val dao: FinanceDao,
    val marketItemDao: MarketItemDao,
    val categoryDao: CategoryDao? = null,
    val expenseDao: ExpenseDao? = null,
    val userPreferencesRepository: UserPreferencesRepository? = null,
    val firestoreSyncRepository: FirestoreSyncRepository? = null,
    private val appContext: Context? = null
) : ViewModel() {
    val profile = dao.getProfileFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val transactions = dao.getAllTransactionsFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val notices = dao.getAllNoticesFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val persons = dao.getAllPersonsFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val marketItems = marketItemDao.getAllItems()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val categories = categoryDao?.getAllCategories()
        ?.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
        ?: MutableStateFlow(emptyList())

    val expenses = expenseDao?.getAllExpenses()
        ?.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
        ?: MutableStateFlow(emptyList())

    val userPreferences = userPreferencesRepository?.userPreferencesFlow
        ?.stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())
        ?: MutableStateFlow(UserPreferences())

    val trashItems = dao.getAllTrashFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun deleteMarketItemToTrash(item: MarketItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("id", item.id)
                put("description", item.description)
                put("quantity", item.quantity)
                put("targetPrice", item.targetPrice)
                put("actualPrice", item.actualPrice)
                put("isActive", item.isActive)
                put("timestamp", item.timestamp)
            }.toString()

            val priceVal = if (item.actualPrice > 0.0) item.actualPrice else item.targetPrice
            val subtitleText = "পরিমাণ: ${if (item.quantity.isNotEmpty()) item.quantity else "১"} | মূল্য: ৳$priceVal"

            dao.insertTrash(
                TrashEntity(
                    itemType = "MARKET_ITEM",
                    title = item.description,
                    subtitle = subtitleText,
                    itemJson = json,
                    deletedAt = System.currentTimeMillis()
                )
            )
            marketItemDao.deleteItem(item)
            val cutoff = System.currentTimeMillis() - (48 * 60 * 60 * 1000L)
            dao.autoPurgeOldTrash(cutoff)
            pushDataToCloud()
        }
    }

    fun deleteTransactionToTrash(tx: TransactionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("id", tx.id)
                put("amount", tx.amount)
                put("type", tx.type)
                put("category", tx.category)
                put("dateTime", tx.dateTime)
                put("note", tx.note)
                put("personName", tx.personName)
                put("paidAmount", tx.paidAmount)
                put("repaymentsCsv", tx.repaymentsCsv)
                put("isPersonal", tx.isPersonal)
            }.toString()

            val typeText = if (tx.type == "EXPENSE") "খরচ" else "আয়"
            val subtitleText = "ক্যাটাগরি: ${tx.category} | ব্যক্তি: ${tx.personName}"

            dao.insertTrash(
                TrashEntity(
                    itemType = "TRANSACTION",
                    title = "$typeText: ৳${tx.amount}",
                    subtitle = subtitleText,
                    itemJson = json,
                    deletedAt = System.currentTimeMillis()
                )
            )
            dao.deleteTransaction(tx)
            val cutoff = System.currentTimeMillis() - (48 * 60 * 60 * 1000L)
            dao.autoPurgeOldTrash(cutoff)
            pushDataToCloud()
        }
    }

    fun deleteNoticeToTrash(notice: NoticeEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("id", notice.id)
                put("content", notice.content)
                put("timestamp", notice.timestamp)
                put("colorHex", notice.colorHex)
            }.toString()

            dao.insertTrash(
                TrashEntity(
                    itemType = "NOTICE",
                    title = if (notice.content.length > 30) notice.content.take(30) + "..." else notice.content,
                    subtitle = "নোট মেমো",
                    itemJson = json,
                    deletedAt = System.currentTimeMillis()
                )
            )
            dao.deleteNotice(notice)
            val cutoff = System.currentTimeMillis() - (48 * 60 * 60 * 1000L)
            dao.autoPurgeOldTrash(cutoff)
            pushDataToCloud()
        }
    }

    fun deletePersonToTrash(person: PersonEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val allTxs = dao.getAllTransactionsFlow().first()
            val personTxs = allTxs.filter { it.personName.trim().equals(person.name.trim(), ignoreCase = true) }

            val txsArray = JSONArray()
            personTxs.forEach { tx ->
                txsArray.put(JSONObject().apply {
                    put("id", tx.id)
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("category", tx.category)
                    put("dateTime", tx.dateTime)
                    put("note", tx.note)
                    put("personName", tx.personName)
                    put("paidAmount", tx.paidAmount)
                    put("repaymentsCsv", tx.repaymentsCsv)
                    put("isPersonal", tx.isPersonal)
                })
            }

            val json = JSONObject().apply {
                put("person", JSONObject().apply {
                    put("id", person.id)
                    put("name", person.name)
                })
                put("transactions", txsArray)
            }.toString()

            dao.insertTrash(
                TrashEntity(
                    itemType = "PERSON",
                    title = "ব্যক্তি: ${person.name}",
                    subtitle = "সহ ${personTxs.size} টি লেনদেন",
                    itemJson = json,
                    deletedAt = System.currentTimeMillis()
                )
            )
            dao.deletePerson(person)
            personTxs.forEach { dao.deleteTransaction(it) }

            val cutoff = System.currentTimeMillis() - (48 * 60 * 60 * 1000L)
            dao.autoPurgeOldTrash(cutoff)
            pushDataToCloud()
        }
    }

    fun restoreTrashItem(trash: TrashEntity, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                when (trash.itemType) {
                    "MARKET_ITEM" -> {
                        val obj = JSONObject(trash.itemJson)
                        val item = MarketItem(
                            id = obj.optInt("id", 0),
                            description = obj.optString("description", ""),
                            quantity = obj.optString("quantity", ""),
                            targetPrice = obj.optDouble("targetPrice", 0.0),
                            actualPrice = obj.optDouble("actualPrice", 0.0),
                            isActive = obj.optBoolean("isActive", true),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                        marketItemDao.insertItem(item)
                    }
                    "TRANSACTION" -> {
                        val obj = JSONObject(trash.itemJson)
                        val tx = TransactionEntity(
                            id = obj.optInt("id", 0),
                            amount = obj.optDouble("amount", 0.0),
                            type = obj.optString("type", "EXPENSE"),
                            category = obj.optString("category", "General"),
                            dateTime = obj.optLong("dateTime", System.currentTimeMillis()),
                            note = obj.optString("note", ""),
                            personName = obj.optString("personName", "General"),
                            paidAmount = obj.optDouble("paidAmount", 0.0),
                            repaymentsCsv = obj.optString("repaymentsCsv", ""),
                            isPersonal = obj.optBoolean("isPersonal", false)
                        )
                        dao.insertTransaction(tx)
                    }
                    "NOTICE" -> {
                        val obj = JSONObject(trash.itemJson)
                        val notice = NoticeEntity(
                            id = obj.optInt("id", 0),
                            content = obj.optString("content", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            colorHex = obj.optString("colorHex", "#FFF9C4")
                        )
                        dao.insertNotice(notice)
                    }
                    "PERSON" -> {
                        val root = JSONObject(trash.itemJson)
                        val pObj = root.getJSONObject("person")
                        val person = PersonEntity(
                            id = pObj.optInt("id", 0),
                            name = pObj.optString("name", "")
                        )
                        if (person.name.isNotEmpty()) {
                            dao.insertPerson(person)
                        }
                        if (root.has("transactions")) {
                            val tArray = root.getJSONArray("transactions")
                            for (i in 0 until tArray.length()) {
                                val obj = tArray.getJSONObject(i)
                                val tx = TransactionEntity(
                                    id = obj.optInt("id", 0),
                                    amount = obj.optDouble("amount", 0.0),
                                    type = obj.optString("type", "EXPENSE"),
                                    category = obj.optString("category", "General"),
                                    dateTime = obj.optLong("dateTime", System.currentTimeMillis()),
                                    note = obj.optString("note", ""),
                                    personName = obj.optString("personName", "General"),
                                    paidAmount = obj.optDouble("paidAmount", 0.0),
                                    repaymentsCsv = obj.optString("repaymentsCsv", ""),
                                    isPersonal = obj.optBoolean("isPersonal", false)
                                )
                                dao.insertTransaction(tx)
                            }
                        }
                    }
                }
                dao.deleteTrash(trash)
                pushDataToCloud()
                withContext(Dispatchers.Main) {
                    onComplete(true, "সফলভাবে রিস্টোর করা হয়েছে!")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    onComplete(false, "রিস্টোর করতে ব্যর্থ হয়েছে: ${e.localizedMessage}")
                }
            }
        }
    }

    fun deleteTrashPermanently(trash: TrashEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteTrash(trash)
            pushDataToCloud()
        }
    }

    fun emptyTrashBin() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearAllTrash()
            pushDataToCloud()
        }
    }

    // Firebase and Google Sign-In state
    var currentUserState by mutableStateOf<FirebaseUser?>(
        try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
    )
    var savedAccounts by mutableStateOf<List<SavedAccountInfo>>(emptyList())
    var isSyncingFromCloud by mutableStateOf(false)
    var isConnectingToCloud by mutableStateOf(false)
    var isPushingToCloud by mutableStateOf(false)
    var cloudSyncStatusMessage by mutableStateOf<String?>(null)
    var isCloudSyncError by mutableStateOf(false)
    var lastCloudSyncTimeMs by mutableStateOf<Long?>(null)
    var cloudToastEvent by mutableStateOf<Pair<Long, String>?>(null)

    val isLocalDataLoadedState = MutableStateFlow(false)

    // Active Navigation Tab: "ACCOUNT", "TRACKER", "NOTICE", "BAZAR", "BUDGET"
    var currentTab by mutableStateOf("TRACKER")
    var selectedAccountPersonId by mutableStateOf<Int?>(null)

    var openingBalanceInput by mutableStateOf("")
    var monthlySalaryInput by mutableStateOf("")

    // Person inputs
    var selectedPersonName by mutableStateOf("")
    var newPersonNameInput by mutableStateOf("")
    var filterPersonName by mutableStateOf("ALL")

    // Tracker inputs
    var activeFormType by mutableStateOf("EXPENSE")
    var amountInput by mutableStateOf("")
    var categoryInput by mutableStateOf("")
    var dateTimeInput by mutableStateOf("")
    var noteInput by mutableStateOf("")

    // Edit Transaction mode
    var editingTransactionId by mutableStateOf<Int?>(null)

    // Filter values
    var filterType by mutableStateOf("ALL")
    var filterMonth by mutableStateOf(Calendar.getInstance().get(Calendar.MONTH).toString())
    var filterYear by mutableStateOf(Calendar.getInstance().get(Calendar.YEAR).toString())
    var filterDay by mutableStateOf("ALL")
    var filterStartDate by mutableStateOf<Long?>(null)
    var filterEndDate by mutableStateOf<Long?>(null)
    var filterCategoryQuery by mutableStateOf("")
    var showAllTransactions by mutableStateOf(false)

    // Notice Inputs
    var noticeTitleInput by mutableStateOf("")
    var noticeContentInput by mutableStateOf("")
    var selectedNoticeColorHex by mutableStateOf("#FFF9C4")
    var showAddNoticeDialog by mutableStateOf(false)
    var showAddPersonDialog by mutableStateOf(false)
    var showAddTransactionDialog by mutableStateOf(false)
    var editingNotice by mutableStateOf<NoticeEntity?>(null)

    // Dialog state for Double Tap note review
    var selectedTransactionForDetails by mutableStateOf<TransactionEntity?>(null)

    // Local Backup JSON state
    var backupJsonText by mutableStateOf("")

    // Dialog confirmation states
    var showDeleteConfirmDialog by mutableStateOf(false)
    var pendingDeleteAction by mutableStateOf<(() -> Unit)?>(null)
    var deleteConfirmTitle by mutableStateOf("")
    var deleteConfirmMessage by mutableStateOf("")

    // Undo states
    var lastDeletedPerson by mutableStateOf<PersonEntity?>(null)
    var lastDeletedPersonTransactions by mutableStateOf<List<TransactionEntity>>(emptyList())
    var lastDeletedTransaction by mutableStateOf<TransactionEntity?>(null)
    var lastDeletedNotice by mutableStateOf<NoticeEntity?>(null)

    private val syncMutex = Mutex()
    @Volatile private var isRestoringOrSyncing = false
    @Volatile var isAccountSwitchInProgress = false
    @Volatile private var syncedCloudUid: String? = null
    @Volatile private var syncInProgressUid: String? = null
    @Volatile private var lastObservedAuthUid: String? = null
    private var debouncedPushJob: Job? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val syncPrefs by lazy {
        appContext?.getSharedPreferences("cloud_sync_state", Context.MODE_PRIVATE)
    }

    private val savedAccountsLock = Any()

    private val savedAccountsPrefs by lazy {
        appContext?.getSharedPreferences("saved_accounts_prefs", Context.MODE_PRIVATE)
    }

    private fun savedAccountsMirrorFile(): File? {
        val dir = appContext?.filesDir ?: return null
        return File(dir, "saved_accounts_store.json")
    }

    private fun parseSavedAccountsJson(raw: String?): List<SavedAccountInfo>? {
        if (raw.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val uid = obj.optString("uid", "").trim()
                    if (uid.isNotEmpty()) {
                        add(
                            SavedAccountInfo(
                                uid = uid,
                                email = obj.optString("email", ""),
                                displayName = obj.optString("displayName", ""),
                                photoUrl = obj.optString("photoUrl", "").takeIf { it.isNotBlank() },
                                lastUsedAt = obj.optLong("lastUsedAt", 0L)
                            )
                        )
                    }
                }
            }.sortedByDescending { it.lastUsedAt }
        } catch (_: Throwable) {
            null
        }
    }

    private fun updateSavedAccountsState(nextList: List<SavedAccountInfo>) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            savedAccounts = nextList
        } else {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                savedAccounts = nextList
            }
        }
    }

    private fun loadSavedAccounts(): List<SavedAccountInfo> {
        return synchronized(savedAccountsLock) {
            val prefsRaw = savedAccountsPrefs?.getString("accounts_json", null)
            val parsedPrefs = parseSavedAccountsJson(prefsRaw)
            if (parsedPrefs != null) {
                return@synchronized parsedPrefs
            }

            val mirrorRaw = try {
                savedAccountsMirrorFile()?.takeIf { it.exists() }?.readText(Charsets.UTF_8)
            } catch (_: Throwable) {
                null
            }
            val parsedMirror = parseSavedAccountsJson(mirrorRaw)
            if (parsedMirror != null) {
                try {
                    if (mirrorRaw != null) {
                        savedAccountsPrefs?.edit()?.putString("accounts_json", mirrorRaw)?.commit()
                    }
                } catch (_: Throwable) {
                }
                return@synchronized parsedMirror
            }

            emptyList()
        }
    }

    private fun persistSavedAccounts(list: List<SavedAccountInfo>) {
        val arr = JSONArray()
        list.forEach { acc ->
            arr.put(
                JSONObject().apply {
                    put("uid", acc.uid)
                    put("email", acc.email)
                    put("displayName", acc.displayName)
                    put("photoUrl", acc.photoUrl ?: "")
                    put("lastUsedAt", acc.lastUsedAt)
                }
            )
        }
        val jsonStr = arr.toString()
        synchronized(savedAccountsLock) {
            try {
                savedAccountsPrefs?.edit()?.putString("accounts_json", jsonStr)?.commit()
            } catch (_: Throwable) {
            }
            try {
                val mirror = savedAccountsMirrorFile()
                if (mirror != null) {
                    val tmp = File(mirror.parentFile, "${mirror.name}.tmp")
                    tmp.writeText(jsonStr, Charsets.UTF_8)
                    if (!tmp.renameTo(mirror)) {
                        mirror.writeText(jsonStr, Charsets.UTF_8)
                        tmp.delete()
                    }
                }
            } catch (_: Throwable) {
            }
            list.forEach { acc ->
                val appName = MenegerApplication.accountAppNameForEmail(acc.email)
                if (appName != null) {
                    MenegerApplication.registerSavedAccountAppName(appContext, appName)
                }
            }
        }
    }

    private fun mergeSavedAccountLists(
        primary: List<SavedAccountInfo>,
        secondary: List<SavedAccountInfo>
    ): List<SavedAccountInfo> {
        val mergedByUid = LinkedHashMap<String, SavedAccountInfo>()
        (secondary + primary).forEach { candidate ->
            val existing = mergedByUid[candidate.uid]
            if (existing == null) {
                mergedByUid[candidate.uid] = candidate
            } else {
                val newer = if (candidate.lastUsedAt >= existing.lastUsedAt) candidate else existing
                val older = if (newer === candidate) existing else candidate
                mergedByUid[candidate.uid] = newer.copy(
                    email = newer.email.ifBlank { older.email },
                    displayName = newer.displayName.ifBlank { older.displayName },
                    photoUrl = newer.photoUrl ?: older.photoUrl
                )
            }
        }
        return mergedByUid.values.sortedByDescending { it.lastUsedAt }
    }

    fun upsertSavedAccount(
        user: FirebaseUser,
        fallbackEmail: String? = null,
        preserveExistingTimestampIfPresent: Boolean = false
    ) {
        val resolvedEmail = user.email?.takeIf { it.isNotBlank() }
            ?: user.providerData.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }
            ?: fallbackEmail?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.providerData.firstNotNullOfOrNull { it.displayName?.takeIf { n -> n.isNotBlank() } }
            ?: resolvedEmail.ifBlank { "Google User" }
        val resolvedPhoto = user.photoUrl?.toString()?.takeIf { it.isNotBlank() }
            ?: user.providerData.firstNotNullOfOrNull { it.photoUrl?.toString()?.takeIf { p -> p.isNotBlank() } }

        val nextList = synchronized(savedAccountsLock) {
            val currentMerged = mergeSavedAccountLists(savedAccounts, loadSavedAccounts())
            val existing = currentMerged.firstOrNull { it.uid == user.uid }
            val timestamp = if (preserveExistingTimestampIfPresent && existing != null && existing.lastUsedAt > 0L) {
                existing.lastUsedAt
            } else {
                System.currentTimeMillis()
            }
            val updated = SavedAccountInfo(
                uid = user.uid,
                email = resolvedEmail.ifBlank { existing?.email.orEmpty() },
                displayName = resolvedName.ifBlank { existing?.displayName.orEmpty().ifBlank { "Google User" } },
                photoUrl = resolvedPhoto ?: existing?.photoUrl,
                lastUsedAt = timestamp
            )
            val result = (currentMerged.filterNot { it.uid == user.uid } + updated)
                .sortedByDescending { it.lastUsedAt }
            persistSavedAccounts(result)
            result
        }
        updateSavedAccountsState(nextList)
    }

    private fun reconcileSignedInFirebaseApps(activeUid: String?) {
        val ctx = appContext ?: return
        try {
            MenegerApplication.initFirebase(ctx)
            val apps = FirebaseApp.getApps(ctx)
            apps.forEach { app ->
                val user = try {
                    FirebaseAuth.getInstance(app).currentUser
                } catch (_: Throwable) {
                    null
                }
                if (user != null && user.uid != activeUid) {
                    upsertSavedAccount(user, preserveExistingTimestampIfPresent = true)
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun removeSavedAccount(uid: String) {
        if (currentUserState?.uid == uid) return
        val (removed, nextList) = synchronized(savedAccountsLock) {
            val currentMerged = mergeSavedAccountLists(savedAccounts, loadSavedAccounts())
            val target = currentMerged.firstOrNull { it.uid == uid }
            val remaining = currentMerged.filterNot { it.uid == uid }
            persistSavedAccounts(remaining)
            target to remaining
        }
        updateSavedAccountsState(nextList)
        deleteOfflineSnapshot(uid)
        setPendingPush(uid, false)
        setLastSyncedHash(uid, "")
        setPendingSignInRestore(uid, false)
        try {
            MenegerApplication.signOutAccountApp(appContext, uid, removed?.email)
        } catch (_: Throwable) {
        }
    }

    private fun offlineSnapshotFile(uid: String): File? {
        val dir = appContext?.filesDir ?: return null
        return File(dir, "offline_snapshot_${uid.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json")
    }

    private fun saveOfflineSnapshot(uid: String, json: String) {
        try {
            if (json.isNotEmpty()) {
                offlineSnapshotFile(uid)?.writeText(json, Charsets.UTF_8)
            }
        } catch (_: Throwable) {
        }
    }

    private fun readOfflineSnapshot(uid: String): String? {
        return try {
            val f = offlineSnapshotFile(uid)
            if (f != null && f.exists()) f.readText(Charsets.UTF_8) else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun deleteOfflineSnapshot(uid: String) {
        try {
            offlineSnapshotFile(uid)?.delete()
        } catch (_: Throwable) {
        }
    }

    private fun sha256Hex(input: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            input.hashCode().toString()
        }
    }

    private fun isPendingPush(uid: String): Boolean =
        syncPrefs?.getBoolean("pending_push_$uid", false) == true

    private fun setPendingPush(uid: String, pending: Boolean) {
        syncPrefs?.edit()?.putBoolean("pending_push_$uid", pending)?.apply()
    }

    private fun getLastSyncedHash(uid: String): String =
        syncPrefs?.getString("last_synced_hash_$uid", "") ?: ""

    private fun setLastSyncedHash(uid: String, hash: String) {
        syncPrefs?.edit()?.putString("last_synced_hash_$uid", hash)?.apply()
    }

    private fun isPendingSignInRestore(uid: String): Boolean =
        syncPrefs?.getBoolean("pending_sign_in_restore_$uid", false) == true

    private fun setPendingSignInRestore(uid: String, pending: Boolean) {
        syncPrefs?.edit()?.putBoolean("pending_sign_in_restore_$uid", pending)?.apply()
    }

    private fun syncScope(): CoroutineScope {
        return MenegerApplication.getAppInstance()?.applicationScope ?: viewModelScope
    }

    private fun emitCloudToast(message: String) {
        cloudToastEvent = System.currentTimeMillis() to message
    }

    private suspend fun hasMeaningfulLocalDataFromDb(): Boolean {
        if (dao.getAllTransactionsFlow().first().isNotEmpty()) return true
        if (dao.getAllPersonsFlow().first().isNotEmpty()) return true
        if (dao.getAllNoticesFlow().first().isNotEmpty()) return true
        if (marketItemDao.getAllItems().first().isNotEmpty()) return true
        if ((categoryDao?.getAllCategories()?.first() ?: emptyList()).isNotEmpty()) return true
        if ((expenseDao?.getAllExpenses()?.first() ?: emptyList()).isNotEmpty()) return true
        val prof = dao.getProfile()
        return prof != null && (prof.openingBalance != 0.0 || prof.monthlySalary != 0.0 || prof.isSalaryIncluded)
    }

    init {
        resetTrackerFormDateTime()
        savedAccounts = loadSavedAccounts()
        val startupUser = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
        lastObservedAuthUid = startupUser?.uid

        viewModelScope.launch(Dispatchers.IO) {
            try {
                reconcileSignedInFirebaseApps(startupUser?.uid)
                if (startupUser != null) {
                    upsertSavedAccount(startupUser)
                }

                // Purge old trash first
                val cutoff = System.currentTimeMillis() - (48 * 60 * 60 * 1000L)
                dao.autoPurgeOldTrash(cutoff)

                // Ensure default profile row exists and populate input fields
                val existingProfile = dao.getProfile()
                if (existingProfile == null) {
                    dao.insertProfile(ProfileEntity(1, 0.0, 0.0, false))
                } else {
                    withContext(Dispatchers.Main) {
                        openingBalanceInput = if (existingProfile.openingBalance == 0.0) "" else existingProfile.openingBalance.toString()
                        monthlySalaryInput = if (existingProfile.monthlySalary == 0.0) "" else existingProfile.monthlySalary.toString()
                    }
                }

                if (startupUser != null) {
                    performSyncFromCloud(
                        uid = startupUser.uid,
                        isManualRestore = false,
                        fromSignIn = false,
                        onComplete = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLocalDataLoadedState.value = true
            }
        }

        // Observe serialized local database & preferences changes directly from memory (debounced)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                combine(
                    isLocalDataLoadedState,
                    profile,
                    persons,
                    transactions,
                    notices,
                    marketItems,
                    categories,
                    expenses,
                    userPreferences
                ) { values ->
                    @Suppress("UNCHECKED_CAST")
                    LocalSyncSnapshot(
                        loaded = values[0] as Boolean,
                        profile = values[1] as ProfileEntity?,
                        persons = values[2] as List<PersonEntity>,
                        transactions = values[3] as List<TransactionEntity>,
                        notices = values[4] as List<NoticeEntity>,
                        marketItems = values[5] as List<MarketItem>,
                        categories = values[6] as List<CategoryEntity>,
                        expenses = values[7] as List<ExpenseEntity>,
                        prefs = values[8] as UserPreferences
                    )
                }.debounce(200L).collect { snap ->
                    val user = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
                    if (snap.loaded && user != null && !isRestoringOrSyncing && !isPendingSignInRestore(user.uid)) {
                        val localJson = serializeBackupJson(
                            p = snap.profile,
                            prs = snap.persons,
                            txs = snap.transactions,
                            nts = snap.notices,
                            mkts = snap.marketItems,
                            cats = snap.categories,
                            exps = snap.expenses,
                            prefs = snap.prefs,
                            pretty = false
                        )
                        if (localJson.isNotEmpty()) {
                            val localHash = sha256Hex(localJson)
                            val lastHash = getLastSyncedHash(user.uid)
                            if (localHash != lastHash || isPendingPush(user.uid)) {
                                setPendingPush(user.uid, true)
                                scheduleCloudPush()
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }

        // Listen for Firebase Auth transitions
        try {
            MenegerApplication.getFirebaseAuthSafe()?.addAuthStateListener { auth ->
                try {
                    val user = auth.currentUser
                    if (isAccountSwitchInProgress) {
                        return@addAuthStateListener
                    }
                    currentUserState = user
                    if (user != null) {
                        upsertSavedAccount(user)
                        if (user.uid != lastObservedAuthUid) {
                            lastObservedAuthUid = user.uid
                            onUserAuthenticated(user.uid)
                        }
                    } else {
                        lastObservedAuthUid = null
                        syncedCloudUid = null
                        cloudSyncStatusMessage = null
                        isCloudSyncError = false
                    }
                } catch (e: Throwable) {
                    e.printStackTrace()
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        // Register ConnectivityManager callback so offline edits push automatically when internet returns
        try {
            val cm = appContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        flushPendingCloudSync(fromBackground = false)
                    }
                }
                cm.registerDefaultNetworkCallback(callback)
                connectivityManager = cm
                networkCallback = callback
            }
        } catch (_: Throwable) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            val cm = connectivityManager
            val cb = networkCallback
            if (cm != null && cb != null) {
                cm.unregisterNetworkCallback(cb)
            }
        } catch (_: Throwable) {
        }
    }

    fun flushPendingCloudSync(fromBackground: Boolean = false) {
        val user = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null } ?: return
        if (isRestoringOrSyncing) return
        if (isPendingSignInRestore(user.uid)) {
            if (!fromBackground && syncInProgressUid != user.uid) {
                syncInProgressUid = user.uid
                syncFromCloud(user.uid, isManualRestore = false, fromSignIn = false)
            }
            return
        }
        val hasScheduled = debouncedPushJob?.isActive == true
        if ((fromBackground && (hasScheduled || isPendingPush(user.uid))) ||
            (!fromBackground && isPendingPush(user.uid))
        ) {
            debouncedPushJob?.cancel()
            syncScope().launch {
                pushDataToCloudInternal(isAutoPush = true, forcePush = false, onComplete = null)
            }
        }
    }

    private fun scheduleCloudPush() {
        debouncedPushJob?.cancel()
        debouncedPushJob = syncScope().launch {
            delay(350L)
            pushDataToCloudInternal(isAutoPush = true, forcePush = false, onComplete = null)
        }
    }

    @Synchronized
    fun onUserAuthenticated(uid: String) {
        lastObservedAuthUid = uid
        if (syncInProgressUid == uid) return
        syncInProgressUid = uid
        setPendingSignInRestore(uid, true)
        syncFromCloud(uid, isManualRestore = false, fromSignIn = true)
    }

    fun pushDataToCloud(showToast: Boolean = false, onComplete: ((Boolean, String?) -> Unit)? = null) {
        val user = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
        if (showToast || onComplete != null) {
            debouncedPushJob?.cancel()
            syncScope().launch {
                pushDataToCloudInternal(isAutoPush = false, forcePush = true, onComplete = onComplete)
            }
        } else if (user != null && isLocalDataLoadedState.value && !isRestoringOrSyncing && !isPendingSignInRestore(user.uid)) {
            setPendingPush(user.uid, true)
            scheduleCloudPush()
        }
    }

    private suspend fun pushDataToCloudInternal(
        isAutoPush: Boolean,
        forcePush: Boolean,
        onComplete: ((Boolean, String?) -> Unit)?
    ) {
        syncMutex.withLock {
            try {
                val user = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
                if (user == null) {
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(false, "Google অ্যাকাউন্ট লগইন করা নেই")
                    }
                    return
                }
                if (isRestoringOrSyncing) return
                if (isAutoPush && isPendingSignInRestore(user.uid)) return

                val json = generateBackupJsonFromDb(pretty = false)
                if (json.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(false, "সেভ করার মতো ডাটা নেই")
                    }
                    return
                }

                val jsonHash = sha256Hex(json)
                if (!forcePush && isAutoPush && jsonHash == getLastSyncedHash(user.uid) && !isPendingPush(user.uid)) {
                    syncedCloudUid = user.uid
                    return
                }

                setPendingPush(user.uid, true)

                withContext(Dispatchers.Main) {
                    isPushingToCloud = true
                    isCloudSyncError = false
                    cloudSyncStatusMessage = "ক্লাউডে ব্যাকআপ হচ্ছে..."
                }

                val repo = firestoreSyncRepository
                if (repo != null) {
                    val result = withContext(NonCancellable) {
                        repo.pushUserData(json)
                    }
                    if (result.isSuccess) {
                        val latestJsonAfterPush = generateBackupJsonFromDb(pretty = false)
                        val latestHashAfterPush = if (latestJsonAfterPush.isNotEmpty()) sha256Hex(latestJsonAfterPush) else jsonHash
                        setLastSyncedHash(user.uid, jsonHash)
                        val changedDuringPush = latestHashAfterPush != jsonHash
                        setPendingPush(user.uid, changedDuringPush)
                        syncedCloudUid = user.uid
                        withContext(Dispatchers.Main) {
                            isPushingToCloud = false
                            lastCloudSyncTimeMs = System.currentTimeMillis()
                            isCloudSyncError = false
                            cloudSyncStatusMessage = "ক্লাউড ব্যাকআপ আপডেটেড"
                            onComplete?.invoke(true, null)
                        }
                        if (changedDuringPush) {
                            scheduleCloudPush()
                        }
                    } else {
                        val err = result.exceptionOrNull()?.localizedMessage ?: "অজানা ত্রুটি"
                        setPendingPush(user.uid, true)
                        withContext(Dispatchers.Main) {
                            isPushingToCloud = false
                            isCloudSyncError = true
                            cloudSyncStatusMessage = "ব্যাকআপ অপেক্ষমাণ (অফলাইন/ত্রুটি)"
                            onComplete?.invoke(false, err)
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        isPushingToCloud = false
                        isCloudSyncError = true
                        cloudSyncStatusMessage = "Firestore কনফিগার করা নেই"
                        onComplete?.invoke(false, "Firestore sync repository not initialized")
                    }
                }
            } catch (e: CancellationException) {
                withContext(Dispatchers.Main) { isPushingToCloud = false }
                throw e
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) {
                    isPushingToCloud = false
                    isCloudSyncError = true
                    cloudSyncStatusMessage = "ব্যাকআপ ব্যর্থ: ${e.message}"
                    onComplete?.invoke(false, e.message)
                }
            }
        }
    }

    fun syncFromCloud(
        uid: String,
        isManualRestore: Boolean = true,
        fromSignIn: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        syncScope().launch {
            performSyncFromCloud(
                uid = uid,
                isManualRestore = isManualRestore,
                fromSignIn = fromSignIn,
                onComplete = onComplete
            )
        }
    }

    private suspend fun performSyncFromCloud(
        uid: String,
        isManualRestore: Boolean,
        fromSignIn: Boolean,
        onComplete: ((Boolean, String) -> Unit)?
    ) {
        syncMutex.withLock {
            syncInProgressUid = uid
            try {
                withContext(Dispatchers.Main) {
                    isConnectingToCloud = true
                    isCloudSyncError = false
                    cloudSyncStatusMessage = if (isManualRestore || fromSignIn) "ক্লাউড ব্যাকআপ খোঁজা হচ্ছে..." else "ক্লাউড সিঙ্ক হচ্ছে..."
                }

                val repo = firestoreSyncRepository
                if (repo == null) {
                    val msg = "Firebase Firestore সংযোগ পাওয়া যায়নি"
                    withContext(Dispatchers.Main) {
                        isConnectingToCloud = false
                        isCloudSyncError = true
                        cloudSyncStatusMessage = msg
                        if (isManualRestore) emitCloudToast(msg)
                        onComplete?.invoke(false, msg)
                    }
                    return
                }

                val hasLocal = hasMeaningfulLocalDataFromDb()
                val localJson = generateBackupJsonFromDb(pretty = false)
                val localHash = if (localJson.isNotEmpty()) sha256Hex(localJson) else ""
                val lastSyncedHash = getLastSyncedHash(uid)
                val pendingPush = isPendingPush(uid)
                val pendingSignInRestore = fromSignIn || isPendingSignInRestore(uid)

                if (!isManualRestore && !pendingSignInRestore && hasLocal && (pendingPush || (lastSyncedHash.isNotEmpty() && localHash != lastSyncedHash))) {
                    val pushRes = withContext(NonCancellable) {
                        repo.pushUserData(localJson)
                    }
                    syncedCloudUid = uid
                    withContext(Dispatchers.Main) {
                        isConnectingToCloud = false
                        if (pushRes.isSuccess) {
                            setLastSyncedHash(uid, localHash)
                            setPendingPush(uid, false)
                            lastCloudSyncTimeMs = System.currentTimeMillis()
                            isCloudSyncError = false
                            cloudSyncStatusMessage = "ক্লাউড ব্যাকআপ আপডেটেড"
                            onComplete?.invoke(true, "লোকাল ডাটা ক্লাউডে ব্যাকআপ হয়েছে")
                        } else {
                            setPendingPush(uid, true)
                            isCloudSyncError = true
                            cloudSyncStatusMessage = "ব্যাকআপ অপেক্ষমাণ (অফলাইন)"
                            onComplete?.invoke(false, pushRes.exceptionOrNull()?.localizedMessage ?: "অফলাইন")
                        }
                    }
                    return
                }

                val result = repo.fetchUserData()
                if (result.isFailure) {
                    val errMsg = result.exceptionOrNull()?.localizedMessage ?: "ইন্টারনেট বা Firebase সংযোগ ব্যর্থ"
                    if (!isManualRestore && !pendingSignInRestore) {
                        syncedCloudUid = uid
                    }
                    withContext(Dispatchers.Main) {
                        isConnectingToCloud = false
                        isCloudSyncError = true
                        cloudSyncStatusMessage = if (isManualRestore) "ক্লাউড রিস্টোর ব্যর্থ: $errMsg" else "অফলাইন মোড (কানেক্ট হলে সিঙ্ক হবে)"
                        if (isManualRestore || fromSignIn) {
                            emitCloudToast("ক্লাউড রিস্টোর করা যায়নি: $errMsg")
                        }
                        onComplete?.invoke(false, errMsg)
                    }
                    return
                }

                val jsonText = result.getOrNull()

                if (!jsonText.isNullOrBlank()) {
                    val cloudHash = sha256Hex(jsonText)
                    val shouldAutoRestore = when {
                        isManualRestore -> true
                        pendingSignInRestore -> true
                        !hasLocal -> true
                        cloudHash == localHash -> false
                        lastSyncedHash.isNotEmpty() && localHash == lastSyncedHash -> true
                        else -> false
                    }

                    if (shouldAutoRestore) {
                        isRestoringOrSyncing = true
                        withContext(Dispatchers.Main) {
                            isSyncingFromCloud = true
                        }
                        var restored = false
                        try {
                            restored = withContext(NonCancellable) {
                                restoreFromJsonString(jsonText)
                            }
                            delay(400L)
                        } finally {
                            isRestoringOrSyncing = false
                            withContext(Dispatchers.Main) {
                                isSyncingFromCloud = false
                                isConnectingToCloud = false
                            }
                        }

                        if (restored) {
                            val postRestoreJson = generateBackupJsonFromDb(pretty = false)
                            val postRestoreHash = if (postRestoreJson.isNotEmpty()) sha256Hex(postRestoreJson) else cloudHash
                            setLastSyncedHash(uid, postRestoreHash)
                            setPendingPush(uid, false)
                            setPendingSignInRestore(uid, false)
                            syncedCloudUid = uid
                            val msg = "ক্লাউড থেকে আপনার সব ডাটা রিস্টোর হয়েছে! 🎉"
                            withContext(Dispatchers.Main) {
                                lastCloudSyncTimeMs = System.currentTimeMillis()
                                isCloudSyncError = false
                                cloudSyncStatusMessage = "ক্লাউড সিঙ্ক সক্রিয়"
                                if (isManualRestore || fromSignIn) {
                                    emitCloudToast(msg)
                                }
                                onComplete?.invoke(true, msg)
                            }
                        } else {
                            val msg = "ক্লাউড ব্যাকআপ ডাটা পড়া যায়নি"
                            withContext(Dispatchers.Main) {
                                isCloudSyncError = true
                                cloudSyncStatusMessage = msg
                                if (isManualRestore || fromSignIn) emitCloudToast(msg)
                                onComplete?.invoke(false, msg)
                            }
                        }
                    } else if (cloudHash == localHash) {
                        setLastSyncedHash(uid, localHash)
                        setPendingPush(uid, false)
                        setPendingSignInRestore(uid, false)
                        syncedCloudUid = uid
                        withContext(Dispatchers.Main) {
                            isConnectingToCloud = false
                            lastCloudSyncTimeMs = System.currentTimeMillis()
                            isCloudSyncError = false
                            cloudSyncStatusMessage = "ক্লাউড সিঙ্ক সক্রিয়"
                            if (isManualRestore) emitCloudToast("আপনার সব ডাটা ইতোমধ্যে ক্লাউডের সাথে সিঙ্ক আছে!")
                            onComplete?.invoke(true, "ক্লাউড সিঙ্ক সক্রিয়")
                        }
                    } else {
                        setPendingSignInRestore(uid, false)
                        syncedCloudUid = uid
                        val pushRes = if (localJson.isNotEmpty()) {
                            withContext(NonCancellable) { repo.pushUserData(localJson) }
                        } else {
                            Result.success(Unit)
                        }
                        withContext(Dispatchers.Main) {
                            isConnectingToCloud = false
                            if (pushRes.isSuccess) {
                                setLastSyncedHash(uid, localHash)
                                setPendingPush(uid, false)
                                lastCloudSyncTimeMs = System.currentTimeMillis()
                                isCloudSyncError = false
                                cloudSyncStatusMessage = "ক্লাউড সিঙ্ক সক্রিয়"
                                onComplete?.invoke(true, "ক্লাউড সিঙ্ক সক্রিয়")
                            } else {
                                setPendingPush(uid, true)
                                isCloudSyncError = true
                                cloudSyncStatusMessage = "ব্যাকআপ অপেক্ষমাণ"
                                onComplete?.invoke(false, pushRes.exceptionOrNull()?.localizedMessage ?: "ব্যর্থ")
                            }
                        }
                    }
                } else {
                    setPendingSignInRestore(uid, false)
                    syncedCloudUid = uid
                    if (!isManualRestore && hasLocal && localJson.isNotEmpty()) {
                        val pushRes = withContext(NonCancellable) {
                            repo.pushUserData(localJson)
                        }
                        withContext(Dispatchers.Main) {
                            isConnectingToCloud = false
                            if (pushRes.isSuccess) {
                                setLastSyncedHash(uid, localHash)
                                setPendingPush(uid, false)
                                lastCloudSyncTimeMs = System.currentTimeMillis()
                                isCloudSyncError = false
                                cloudSyncStatusMessage = "লোকাল ডাটা ক্লাউডে ব্যাকআপ হয়েছে"
                                if (fromSignIn) emitCloudToast("লোকাল ডাটা ক্লাউডে ব্যাকআপ করা হয়েছে! ☁️")
                                onComplete?.invoke(true, "লোকাল ডাটা ক্লাউডে ব্যাকআপ হয়েছে")
                            } else {
                                val err = pushRes.exceptionOrNull()?.localizedMessage ?: "ব্যাকআপ ব্যর্থ"
                                setPendingPush(uid, true)
                                isCloudSyncError = true
                                cloudSyncStatusMessage = "ব্যাকআপ ব্যর্থ: $err"
                                onComplete?.invoke(false, err)
                            }
                        }
                    } else {
                        val msg = if (isManualRestore) {
                            "এই জিমেইল অ্যাকাউন্টে কোনো ক্লাউড ব্যাকআপ পাওয়া যায়নি!"
                        } else {
                            "ক্লাউড সিঙ্ক সক্রিয়"
                        }
                        if (!isManualRestore) {
                            setLastSyncedHash(uid, localHash)
                            setPendingPush(uid, false)
                        }
                        withContext(Dispatchers.Main) {
                            isConnectingToCloud = false
                            isCloudSyncError = false
                            cloudSyncStatusMessage = msg
                            if (isManualRestore) emitCloudToast(msg)
                            onComplete?.invoke(false, msg)
                        }
                    }
                }
            } catch (e: CancellationException) {
                isRestoringOrSyncing = false
                withContext(Dispatchers.Main) {
                    isSyncingFromCloud = false
                    isConnectingToCloud = false
                }
                throw e
            } catch (e: Throwable) {
                e.printStackTrace()
                isRestoringOrSyncing = false
                val msg = e.localizedMessage ?: "ক্লাউড সিঙ্ক ব্যর্থ হয়েছে"
                withContext(Dispatchers.Main) {
                    isSyncingFromCloud = false
                    isConnectingToCloud = false
                    isCloudSyncError = true
                    cloudSyncStatusMessage = "ত্রুটি: $msg"
                    if (isManualRestore || fromSignIn) emitCloudToast("ক্লাউড রিস্টোর ব্যর্থ: $msg")
                    onComplete?.invoke(false, msg)
                }
            } finally {
                syncInProgressUid = null
            }
        }
    }

    private suspend fun clearLocalDatabaseAndPrefs() {
        dao.clearTransactions()
        dao.clearPersons()
        dao.clearNotices()
        dao.clearProfile()
        dao.clearAllTrash()
        marketItemDao.clearAllItems()
        categoryDao?.deleteAllCategories()
        expenseDao?.deleteAllExpenses()
        userPreferencesRepository?.clearAllPreferences()
        dao.insertProfile(ProfileEntity(1, 0.0, 0.0, false))
        withContext(Dispatchers.Main) {
            openingBalanceInput = ""
            monthlySalaryInput = ""
            selectedAccountPersonId = null
        }
    }

    suspend fun prepareForAccountSwitch(prevUser: FirebaseUser): Pair<String, String> {
        debouncedPushJob?.cancel()
        return withContext(Dispatchers.IO) {
            withContext(NonCancellable) {
                syncMutex.withLock {
                    isRestoringOrSyncing = true
                    withContext(Dispatchers.Main) {
                        isConnectingToCloud = true
                        cloudSyncStatusMessage = "অ্যাকাউন্ট পরিবর্তন হচ্ছে..."
                    }
                    val prevUid = prevUser.uid
                    val prevJson = generateBackupJsonFromDb(pretty = false)
                    if (prevJson.isNotEmpty()) {
                        saveOfflineSnapshot(prevUid, prevJson)
                        val prevHash = sha256Hex(prevJson)
                        val needsPush = isPendingPush(prevUid) || prevHash != getLastSyncedHash(prevUid)
                        if (needsPush) {
                            val pushRes = withTimeoutOrNull(4500L) {
                                firestoreSyncRepository?.pushUserData(prevJson)
                            }
                            if (pushRes?.isSuccess == true) {
                                setLastSyncedHash(prevUid, prevHash)
                                setPendingPush(prevUid, false)
                            } else {
                                setPendingPush(prevUid, true)
                            }
                        }
                    }
                    clearLocalDatabaseAndPrefs()
                    lastObservedAuthUid = null
                    syncedCloudUid = null
                    syncInProgressUid = null
                    prevUid to prevJson
                }
            }
        }
    }

    suspend fun rollbackAccountSwitch(prevUid: String, prevJson: String) {
        withContext(Dispatchers.IO) {
            withContext(NonCancellable) {
                syncMutex.withLock {
                    try {
                        if (prevJson.isNotEmpty()) {
                            restoreFromJsonString(prevJson)
                        }
                    } catch (_: Throwable) {
                    } finally {
                        lastObservedAuthUid = prevUid
                        syncedCloudUid = prevUid
                        isRestoringOrSyncing = false
                        isAccountSwitchInProgress = false
                        withContext(Dispatchers.Main) {
                            isConnectingToCloud = false
                            isSyncingFromCloud = false
                            currentUserState = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser } catch (_: Throwable) { null }
                        }
                    }
                }
            }
        }
    }

    suspend fun completeAccountSwitch(newUser: FirebaseUser, switchBackup: Pair<String, String>?) {
        withContext(Dispatchers.IO) {
            withContext(NonCancellable) {
                syncMutex.withLock {
                    upsertSavedAccount(newUser)
                    if (switchBackup != null && switchBackup.first == newUser.uid) {
                        if (switchBackup.second.isNotEmpty()) {
                            restoreFromJsonString(switchBackup.second)
                        }
                        lastObservedAuthUid = newUser.uid
                        syncedCloudUid = newUser.uid
                        isRestoringOrSyncing = false
                        isAccountSwitchInProgress = false
                        withContext(Dispatchers.Main) {
                            currentUserState = newUser
                            isConnectingToCloud = false
                            isSyncingFromCloud = false
                        }
                        syncFromCloud(newUser.uid, isManualRestore = false, fromSignIn = false)
                        return@withContext
                    }

                    val offlineSnap = readOfflineSnapshot(newUser.uid)
                    if (!offlineSnap.isNullOrBlank()) {
                        restoreFromJsonString(offlineSnap)
                        val pendingPushForNewUser = isPendingPush(newUser.uid)
                        lastObservedAuthUid = newUser.uid
                        syncedCloudUid = newUser.uid
                        isRestoringOrSyncing = false
                        isAccountSwitchInProgress = false
                        withContext(Dispatchers.Main) {
                            currentUserState = newUser
                            isConnectingToCloud = false
                            isSyncingFromCloud = false
                            isCloudSyncError = false
                            cloudSyncStatusMessage = if (pendingPushForNewUser) {
                                "অফলাইন ব্যাকআপ রিস্টোর হয়েছে"
                            } else {
                                "ক্লাউড সিঙ্ক সক্রিয়"
                            }
                        }
                        if (pendingPushForNewUser) {
                            pushDataToCloud()
                        } else {
                            syncFromCloud(newUser.uid, isManualRestore = false, fromSignIn = false)
                        }
                        return@withContext
                    }

                    isRestoringOrSyncing = false
                    isAccountSwitchInProgress = false
                    withContext(Dispatchers.Main) {
                        currentUserState = newUser
                    }
                    onUserAuthenticated(newUser.uid)
                }
            }
        }
    }

    suspend fun switchToSavedAccountDirect(
        context: Context,
        targetAccount: SavedAccountInfo
    ): Result<FirebaseUser> {
        val currentActive = try {
            MenegerApplication.getFirebaseAuthSafe(context)?.currentUser
        } catch (_: Throwable) {
            null
        }
        if (currentActive?.uid == targetAccount.uid) {
            upsertSavedAccount(currentActive)
            return Result.success(currentActive)
        }

        val targetApp = MenegerApplication.findFirebaseAppForAccount(
            context = context,
            uid = targetAccount.uid,
            email = targetAccount.email
        ) ?: return Result.failure(IllegalStateException("SESSION_NOT_STORED"))

        val targetUser = try {
            FirebaseAuth.getInstance(targetApp).currentUser
        } catch (_: Throwable) {
            null
        } ?: return Result.failure(IllegalStateException("SESSION_NOT_STORED"))

        val prevAppName = MenegerApplication.getActiveAccountAppName(context)
        var switchBackup: Pair<String, String>? = null
        return try {
            isAccountSwitchInProgress = true
            if (currentActive != null) {
                switchBackup = prepareForAccountSwitch(currentActive)
            }
            MenegerApplication.setActiveAccountAppName(context, targetApp.name)
            completeAccountSwitch(targetUser, switchBackup)
            switchBackup = null
            Result.success(targetUser)
        } catch (e: CancellationException) {
            MenegerApplication.setActiveAccountAppName(context, prevAppName)
            if (switchBackup != null) {
                rollbackAccountSwitch(switchBackup.first, switchBackup.second)
            }
            throw e
        } catch (t: Throwable) {
            MenegerApplication.setActiveAccountAppName(context, prevAppName)
            if (switchBackup != null) {
                rollbackAccountSwitch(switchBackup.first, switchBackup.second)
            }
            Result.failure(t)
        } finally {
            isAccountSwitchInProgress = false
        }
    }

    fun logoutAndClearLocal(onComplete: () -> Unit = {}) {
        debouncedPushJob?.cancel()
        val prevUid = try { MenegerApplication.getFirebaseAuthSafe()?.currentUser?.uid } catch (_: Throwable) { null }
        viewModelScope.launch(Dispatchers.IO) {
            withContext(NonCancellable) {
                isRestoringOrSyncing = true
                withContext(Dispatchers.Main) {
                    isSyncingFromCloud = true
                }
                try {
                    if (prevUid != null) {
                        val localJson = generateBackupJsonFromDb(pretty = false)
                        if (localJson.isNotEmpty()) {
                            saveOfflineSnapshot(prevUid, localJson)
                            val localHash = sha256Hex(localJson)
                            val needsPush = isPendingPush(prevUid) || localHash != getLastSyncedHash(prevUid)
                            if (needsPush) {
                                val pushRes = withTimeoutOrNull(3500L) {
                                    firestoreSyncRepository?.pushUserData(localJson)
                                }
                                if (pushRes?.isSuccess == true) {
                                    setLastSyncedHash(prevUid, localHash)
                                    setPendingPush(prevUid, false)
                                } else {
                                    setPendingPush(prevUid, true)
                                }
                            }
                        }
                        setPendingSignInRestore(prevUid, false)
                    }
                    clearLocalDatabaseAndPrefs()
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    lastObservedAuthUid = null
                    syncedCloudUid = null
                    isRestoringOrSyncing = false
                    try {
                        MenegerApplication.getFirebaseAuthSafe()?.signOut()
                        MenegerApplication.setActiveAccountAppName(
                            appContext,
                            FirebaseApp.DEFAULT_APP_NAME
                        )
                    } catch (e: Throwable) {
                        e.printStackTrace()
                    }
                    withContext(Dispatchers.Main) {
                        isSyncingFromCloud = false
                        cloudSyncStatusMessage = null
                        lastCloudSyncTimeMs = null
                        isCloudSyncError = false
                        openingBalanceInput = ""
                        monthlySalaryInput = ""
                        selectedAccountPersonId = null
                        currentUserState = null
                        onComplete()
                    }
                }
            }
        }
    }

    fun clearDateRange() {
        filterStartDate = null
        filterEndDate = null
    }

    suspend fun generateBackupJsonFromDb(pretty: Boolean = false): String {
        return try {
            val p = dao.getProfile()
            val prs = dao.getAllPersonsFlow().first()
            val txs = dao.getAllTransactionsFlow().first()
            val nts = dao.getAllNoticesFlow().first()
            val mkts = marketItemDao.getAllItems().first()
            val cats = categoryDao?.getAllCategories()?.first() ?: emptyList()
            val exps = expenseDao?.getAllExpenses()?.first() ?: emptyList()
            val prefs = userPreferencesRepository?.userPreferencesFlow?.first() ?: UserPreferences()
            serializeBackupJson(p, prs, txs, nts, mkts, cats, exps, prefs, pretty)
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    fun generateBackupJsonString(): String {
        return serializeBackupJson(
            p = profile.value,
            prs = persons.value,
            txs = transactions.value,
            nts = notices.value,
            mkts = marketItems.value,
            cats = categories.value,
            exps = expenses.value,
            prefs = userPreferences.value,
            pretty = true
        )
    }

    private fun serializeBackupJson(
        p: ProfileEntity?,
        prs: List<PersonEntity>,
        txs: List<TransactionEntity>,
        nts: List<NoticeEntity>,
        mkts: List<MarketItem>,
        cats: List<CategoryEntity>,
        exps: List<ExpenseEntity>,
        prefs: UserPreferences,
        pretty: Boolean
    ): String {
        return try {
            val rootObj = JSONObject()
            rootObj.put("version", 1)

            if (p != null) {
                rootObj.put(
                    "profile",
                    JSONObject().apply {
                        put("id", p.id)
                        put("openingBalance", p.openingBalance)
                        put("monthlySalary", p.monthlySalary)
                        put("isSalaryIncluded", p.isSalaryIncluded)
                    }
                )
            }

            val personsArray = JSONArray()
            prs.forEach { person ->
                personsArray.put(JSONObject().apply {
                    put("id", person.id)
                    put("name", person.name)
                })
            }
            rootObj.put("persons", personsArray)

            val txArray = JSONArray()
            txs.forEach { tx ->
                txArray.put(JSONObject().apply {
                    put("id", tx.id)
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("category", tx.category)
                    put("dateTime", tx.dateTime)
                    put("note", tx.note)
                    put("personName", tx.personName)
                    put("paidAmount", tx.paidAmount)
                    put("repaymentsCsv", tx.repaymentsCsv)
                    put("isPersonal", tx.isPersonal)
                })
            }
            rootObj.put("transactions", txArray)

            val noticesArray = JSONArray()
            nts.forEach { notice ->
                noticesArray.put(JSONObject().apply {
                    put("id", notice.id)
                    put("content", notice.content)
                    put("timestamp", notice.timestamp)
                    put("colorHex", notice.colorHex)
                })
            }
            rootObj.put("notices", noticesArray)

            val marketItemsArray = JSONArray()
            mkts.forEach { item ->
                marketItemsArray.put(JSONObject().apply {
                    put("id", item.id)
                    put("description", item.description)
                    put("quantity", item.quantity)
                    put("targetPrice", item.targetPrice)
                    put("actualPrice", item.actualPrice)
                    put("isActive", item.isActive)
                    put("timestamp", item.timestamp)
                })
            }
            rootObj.put("market_items", marketItemsArray)

            val categoriesArray = JSONArray()
            cats.forEach { cat ->
                categoriesArray.put(JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("budget", cat.budget)
                })
            }
            rootObj.put("categories", categoriesArray)

            val expensesArray = JSONArray()
            exps.forEach { exp ->
                expensesArray.put(JSONObject().apply {
                    put("id", exp.id)
                    put("description", exp.description)
                    put("amount", exp.amount)
                    put("date", exp.date)
                    put("categoryId", exp.categoryId)
                })
            }
            rootObj.put("expenses", expensesArray)

            rootObj.put(
                "user_preferences",
                JSONObject().apply {
                    put("isDarkMode", prefs.isDarkMode)
                    put("currencySymbol", prefs.currencySymbol)
                    put("isDailyReminderEnabled", prefs.isDailyReminderEnabled)
                    put("selectedCategoryFilter", prefs.selectedCategoryFilter)
                }
            )

            if (pretty) rootObj.toString(2) else rootObj.toString()
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun restoreFromJsonString(jsonString: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val rootObj = JSONObject(jsonString)
                val hasValidData = rootObj.has("transactions") ||
                    rootObj.has("persons") ||
                    rootObj.has("notices") ||
                    rootObj.has("profile") ||
                    rootObj.has("market_items") ||
                    rootObj.has("categories") ||
                    rootObj.has("expenses") ||
                    rootObj.has("user_preferences") ||
                    rootObj.has("currencySymbol")
                if (!hasValidData) return@withContext false

                dao.clearTransactions()
                dao.clearPersons()
                dao.clearNotices()
                dao.clearProfile()
                marketItemDao.clearAllItems()
                categoryDao?.deleteAllCategories()
                expenseDao?.deleteAllExpenses()

                val restoredProfile = if (rootObj.has("profile")) {
                    val pObj = rootObj.getJSONObject("profile")
                    ProfileEntity(
                        id = pObj.optInt("id", 1),
                        openingBalance = pObj.optDouble("openingBalance", 0.0),
                        monthlySalary = pObj.optDouble("monthlySalary", 0.0),
                        isSalaryIncluded = pObj.optBoolean("isSalaryIncluded", false)
                    )
                } else {
                    ProfileEntity(1, 0.0, 0.0, false)
                }
                dao.insertProfile(restoredProfile)
                withContext(Dispatchers.Main) {
                    openingBalanceInput = if (restoredProfile.openingBalance == 0.0) "" else restoredProfile.openingBalance.toString()
                    monthlySalaryInput = if (restoredProfile.monthlySalary == 0.0) "" else restoredProfile.monthlySalary.toString()
                }

                if (rootObj.has("persons")) {
                    val pArray = rootObj.getJSONArray("persons")
                    for (i in 0 until pArray.length()) {
                        val pObj = pArray.getJSONObject(i)
                        val person = PersonEntity(
                            id = pObj.optInt("id", 0),
                            name = pObj.optString("name", "")
                        )
                        if (person.name.isNotEmpty()) {
                            dao.insertPerson(person)
                        }
                    }
                }

                if (rootObj.has("transactions")) {
                    val tArray = rootObj.getJSONArray("transactions")
                    for (i in 0 until tArray.length()) {
                        val tObj = tArray.getJSONObject(i)
                        dao.insertTransaction(
                            TransactionEntity(
                                id = tObj.optInt("id", 0),
                                amount = tObj.optDouble("amount", 0.0),
                                type = tObj.optString("type", "INCOME"),
                                category = tObj.optString("category", "General"),
                                dateTime = tObj.optLong("dateTime", System.currentTimeMillis()),
                                note = tObj.optString("note", ""),
                                personName = tObj.optString("personName", "General"),
                                paidAmount = tObj.optDouble("paidAmount", 0.0),
                                repaymentsCsv = tObj.optString("repaymentsCsv", ""),
                                isPersonal = tObj.optBoolean("isPersonal", false)
                            )
                        )
                    }
                }

                if (rootObj.has("notices")) {
                    val nArray = rootObj.getJSONArray("notices")
                    for (i in 0 until nArray.length()) {
                        val nObj = nArray.getJSONObject(i)
                        dao.insertNotice(
                            NoticeEntity(
                                id = nObj.optInt("id", 0),
                                content = nObj.optString("content", ""),
                                timestamp = nObj.optLong("timestamp", System.currentTimeMillis()),
                                colorHex = nObj.optString("colorHex", "#FFF9C4")
                            )
                        )
                    }
                }

                if (rootObj.has("market_items")) {
                    val mArray = rootObj.getJSONArray("market_items")
                    for (i in 0 until mArray.length()) {
                        val mObj = mArray.getJSONObject(i)
                        marketItemDao.insertItem(
                            MarketItem(
                                id = mObj.optInt("id", 0),
                                description = mObj.optString("description", ""),
                                quantity = mObj.optString("quantity", ""),
                                targetPrice = mObj.optDouble("targetPrice", 0.0),
                                actualPrice = mObj.optDouble("actualPrice", 0.0),
                                isActive = mObj.optBoolean("isActive", true),
                                timestamp = mObj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val restoredCategoryIds = mutableSetOf<Long>()
                if (rootObj.has("categories") && categoryDao != null) {
                    val catArray = rootObj.getJSONArray("categories")
                    val catList = mutableListOf<CategoryEntity>()
                    val seenNames = mutableSetOf<String>()
                    for (i in 0 until catArray.length()) {
                        val cObj = catArray.getJSONObject(i)
                        val name = cObj.optString("name", "General").trim().ifEmpty { "General" }
                        if (seenNames.add(name.lowercase())) {
                            val id = cObj.optLong("id", 0L)
                            catList.add(CategoryEntity(id = id, name = name, budget = cObj.optDouble("budget", 0.0)))
                            if (id > 0L) restoredCategoryIds.add(id)
                        }
                    }
                    if (catList.isNotEmpty()) {
                        categoryDao.insertCategories(catList)
                        categoryDao.getAllCategories().first().forEach { restoredCategoryIds.add(it.id) }
                    }
                }

                if (rootObj.has("expenses") && expenseDao != null && categoryDao != null) {
                    val expArray = rootObj.getJSONArray("expenses")
                    val expList = mutableListOf<ExpenseEntity>()
                    var fallbackCatId: Long? = restoredCategoryIds.firstOrNull()
                    for (i in 0 until expArray.length()) {
                        val eObj = expArray.getJSONObject(i)
                        var catId = eObj.optLong("categoryId", 0L)
                        if (catId !in restoredCategoryIds) {
                            if (fallbackCatId == null) {
                                fallbackCatId = categoryDao.insertCategory(CategoryEntity(name = "General", budget = 0.0))
                                restoredCategoryIds.add(fallbackCatId)
                            }
                            catId = fallbackCatId
                        }
                        expList.add(
                            ExpenseEntity(
                                id = eObj.optLong("id", 0L),
                                description = eObj.optString("description", ""),
                                amount = eObj.optDouble("amount", 0.0),
                                date = eObj.optLong("date", System.currentTimeMillis()),
                                categoryId = catId
                            )
                        )
                    }
                    if (expList.isNotEmpty()) {
                        expenseDao.insertExpenses(expList)
                    }
                }

                if (userPreferencesRepository != null) {
                    if (rootObj.has("user_preferences")) {
                        val prefObj = rootObj.getJSONObject("user_preferences")
                        userPreferencesRepository.updateDarkMode(prefObj.optBoolean("isDarkMode", false))
                        userPreferencesRepository.updateCurrencySymbol(prefObj.optString("currencySymbol", "৳"))
                        userPreferencesRepository.updateDailyReminder(prefObj.optBoolean("isDailyReminderEnabled", false))
                        userPreferencesRepository.updateSelectedCategoryFilter(prefObj.optLong("selectedCategoryFilter", -1L))
                    } else if (rootObj.has("currencySymbol") || rootObj.has("isDarkMode")) {
                        userPreferencesRepository.updateDarkMode(rootObj.optBoolean("isDarkMode", false))
                        userPreferencesRepository.updateCurrencySymbol(rootObj.optString("currencySymbol", "৳"))
                    }
                }

                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    fun confirmDelete(title: String, message: String, action: () -> Unit) {
        deleteConfirmTitle = title
        deleteConfirmMessage = message
        pendingDeleteAction = action
        showDeleteConfirmDialog = true
    }

    fun deletePersonWithUndo(person: PersonEntity, onShowSnackbar: (String, () -> Unit) -> Unit) {
        viewModelScope.launch {
            lastDeletedPerson = person
            val allTxs = dao.getAllTransactionsFlow().first()
            lastDeletedPersonTransactions = allTxs.filter { it.personName.trim().equals(person.name.trim(), ignoreCase = true) }

            deletePersonToTrash(person)
            if (selectedAccountPersonId == person.id) {
                selectedAccountPersonId = null
            }

            onShowSnackbar("${person.name} ট্র্যাশ বিনে সরানো হয়েছে!") {
                viewModelScope.launch {
                    val p = lastDeletedPerson
                    if (p != null) {
                        dao.insertPerson(p)
                        lastDeletedPersonTransactions.forEach { dao.insertTransaction(it) }
                        lastDeletedPerson = null
                        lastDeletedPersonTransactions = emptyList()
                    }
                }
            }
        }
    }

    fun deleteTransactionWithUndo(tx: TransactionEntity, onShowSnackbar: (String, () -> Unit) -> Unit) {
        viewModelScope.launch {
            lastDeletedTransaction = tx
            deleteTransactionToTrash(tx)

            onShowSnackbar("লেনদেন ট্র্যাশ বিনে সরানো হয়েছে!") {
                viewModelScope.launch {
                    val t = lastDeletedTransaction
                    if (t != null) {
                        dao.insertTransaction(t)
                        lastDeletedTransaction = null
                    }
                }
            }
        }
    }

    fun deleteNoticeWithUndo(notice: NoticeEntity, onShowSnackbar: (String, () -> Unit) -> Unit) {
        viewModelScope.launch {
            lastDeletedNotice = notice
            deleteNoticeToTrash(notice)

            onShowSnackbar("নোট ট্র্যাশ বিনে সরানো হয়েছে!") {
                viewModelScope.launch {
                    val n = lastDeletedNotice
                    if (n != null) {
                        dao.insertNotice(n)
                        lastDeletedNotice = null
                    }
                }
            }
        }
    }

    fun updatePersonName(person: PersonEntity, newName: String) {
        val trimmedNewName = newName.trim()
        if (trimmedNewName.isEmpty()) return
        viewModelScope.launch {
            dao.insertPerson(person.copy(name = trimmedNewName))

            val txs = dao.getAllTransactionsFlow().first()
            txs.forEach { tx ->
                if (tx.personName.trim().equals(person.name.trim(), ignoreCase = true)) {
                    dao.updateTransaction(tx.copy(personName = trimmedNewName))
                }
            }
            pushDataToCloud()
        }
    }

    fun resetTrackerFormDateTime() {
        dateTimeInput = formatDateTime(System.currentTimeMillis())
    }

    fun addPerson() {
        val name = newPersonNameInput.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            dao.insertPerson(PersonEntity(name = name))
            newPersonNameInput = ""
            pushDataToCloud()
        }
    }

    fun savePersonalTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            dao.insertTransaction(tx)
            pushDataToCloud()
        }
    }

    fun updatePersonalTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            dao.updateTransaction(tx)
            pushDataToCloud()
        }
    }

    fun updateProfileSettings() {
        val op = openingBalanceInput.toDoubleOrNull() ?: 0.0
        val sal = monthlySalaryInput.toDoubleOrNull() ?: 0.0
        viewModelScope.launch {
            val updated = dao.updateProfileAmounts(op, sal)
            if (updated == 0) {
                val current = dao.getProfile() ?: ProfileEntity()
                dao.insertProfile(current.copy(openingBalance = op, monthlySalary = sal))
            }
            pushDataToCloud()
        }
    }

    fun toggleSalaryInclusion(included: Boolean) {
        viewModelScope.launch {
            val updated = dao.updateProfileSalaryInclusion(included)
            if (updated == 0) {
                val current = dao.getProfile() ?: ProfileEntity()
                dao.insertProfile(current.copy(isSalaryIncluded = included))
            }
            pushDataToCloud()
        }
    }

    fun saveTransaction() {
        val amount = amountInput.toDoubleOrNull() ?: 0.0
        if (amount <= 0.0) return

        val category = categoryInput.trim().ifEmpty { "Others 🪙" }
        val parsedTime = parseDateTime(dateTimeInput)
        val person = selectedPersonName.trim().ifEmpty { "General" }

        viewModelScope.launch {
            if (editingTransactionId != null) {
                dao.updateTransaction(
                    TransactionEntity(
                        id = editingTransactionId!!,
                        amount = amount,
                        type = activeFormType,
                        category = category,
                        dateTime = parsedTime,
                        note = noteInput.trim(),
                        personName = person,
                        isPersonal = false
                    )
                )
                editingTransactionId = null
            } else {
                dao.insertTransaction(
                    TransactionEntity(
                        amount = amount,
                        type = activeFormType,
                        category = category,
                        dateTime = parsedTime,
                        note = noteInput.trim(),
                        personName = person,
                        isPersonal = false
                    )
                )
            }
            amountInput = ""
            categoryInput = ""
            noteInput = ""
            selectedPersonName = ""
            resetTrackerFormDateTime()
            pushDataToCloud()
        }
    }

    fun startEditingTransaction(tx: TransactionEntity) {
        editingTransactionId = tx.id
        activeFormType = tx.type
        amountInput = tx.amount.toString()
        categoryInput = tx.category
        dateTimeInput = formatDateTime(tx.dateTime)
        noteInput = tx.note
        selectedPersonName = tx.personName
        currentTab = "TRACKER"
    }

    fun cancelEditing() {
        editingTransactionId = null
        amountInput = ""
        categoryInput = ""
        noteInput = ""
        selectedPersonName = ""
        resetTrackerFormDateTime()
    }

    fun saveNotice() {
        val titleInput = noticeTitleInput.trim()
        val contentInput = noticeContentInput.trim()
        if (titleInput.isEmpty() && contentInput.isEmpty()) return

        val finalTitle: String
        val finalContent: String
        if (titleInput.isNotEmpty()) {
            finalTitle = titleInput
            finalContent = contentInput
        } else {
            val lines = contentInput.lines()
            if (lines.isNotEmpty()) {
                finalTitle = lines.first().trim()
                finalContent = lines.drop(1).joinToString("\n").trim()
            } else {
                finalTitle = ""
                finalContent = ""
            }
        }

        viewModelScope.launch {
            val combinedContent = "$finalTitle===NOTE_TITLE===$finalContent"
            val currentEditing = editingNotice
            if (currentEditing != null) {
                dao.insertNotice(
                    currentEditing.copy(
                        content = combinedContent,
                        timestamp = System.currentTimeMillis()
                    )
                )
                editingNotice = null
            } else {
                dao.insertNotice(
                    NoticeEntity(
                        content = combinedContent,
                        timestamp = System.currentTimeMillis(),
                        colorHex = selectedNoticeColorHex
                    )
                )
            }
            noticeContentInput = ""
            noticeTitleInput = ""
            pushDataToCloud()
        }
    }

    fun updateNotice(notice: NoticeEntity) {
        viewModelScope.launch {
            dao.insertNotice(notice)
            pushDataToCloud()
        }
    }

    fun moveNoticeUp(notice: NoticeEntity, currentList: List<NoticeEntity>) {
        val index = currentList.indexOfFirst { it.id == notice.id }
        if (index > 0) {
            val prevNotice = currentList[index - 1]
            val higherTimestamp = maxOf(notice.timestamp, prevNotice.timestamp) + 1000L
            val lowerTimestamp = minOf(notice.timestamp, prevNotice.timestamp) - 1000L
            viewModelScope.launch {
                dao.insertNotice(notice.copy(timestamp = higherTimestamp))
                dao.insertNotice(prevNotice.copy(timestamp = lowerTimestamp))
                pushDataToCloud()
            }
        }
    }

    fun moveNoticeDown(notice: NoticeEntity, currentList: List<NoticeEntity>) {
        val index = currentList.indexOfFirst { it.id == notice.id }
        if (index >= 0 && index < currentList.size - 1) {
            val nextNotice = currentList[index + 1]
            val higherTimestamp = maxOf(notice.timestamp, nextNotice.timestamp) + 1000L
            val lowerTimestamp = minOf(notice.timestamp, nextNotice.timestamp) - 1000L
            viewModelScope.launch {
                dao.insertNotice(nextNotice.copy(timestamp = higherTimestamp))
                dao.insertNotice(notice.copy(timestamp = lowerTimestamp))
                pushDataToCloud()
            }
        }
    }

    fun parseDateTime(str: String): Long {
        if (str.isBlank()) return System.currentTimeMillis()
        for (pattern in DATE_PARSE_PATTERNS) {
            try {
                val parsed = SimpleDateFormat(pattern, Locale.getDefault()).parse(str)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }

    fun formatDateTime(timestamp: Long): String {
        return SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault()).format(Date(timestamp))
    }

    private companion object {
        val DATE_PARSE_PATTERNS = arrayOf(
            "yyyy-MM-dd hh:mm a",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd h:mm a"
        )
    }
}

class FinanceViewModelFactory(
    private val dao: FinanceDao,
    private val marketItemDao: MarketItemDao,
    private val categoryDao: CategoryDao,
    private val expenseDao: ExpenseDao,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val firestoreSyncRepository: FirestoreSyncRepository,
    private val appContext: Context? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FinanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FinanceViewModel(dao, marketItemDao, categoryDao, expenseDao, userPreferencesRepository, firestoreSyncRepository, appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
