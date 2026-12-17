package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase as MarketDb
import com.example.data.MarketItem
import com.example.data.local.AppDatabase as BudgetDb
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.notification.ReminderNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppComprehensiveTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `google sign-in and firebase configuration are valid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = MenegerApplication.initFirebase(context)
        assertNotNull("FirebaseApp should initialize", app)
        assertEquals("master-63", app?.options?.projectId)
        assertEquals("com.aistudio.meneger2.hridoy", context.packageName)

        val webClientId = MenegerApplication.getGoogleWebClientId(context)
        assertTrue("default_web_client_id must be present", webClientId.isNotBlank())
        assertTrue(
            "Web client id must be an OAuth client",
            webClientId.endsWith(".apps.googleusercontent.com")
        )
        assertNotNull("FirebaseAuth must initialize", MenegerApplication.getFirebaseAuthSafe(context))
        assertNotNull("FirebaseFirestore must initialize", MenegerApplication.getFirebaseFirestoreSafe(context))
    }

    @Test
    fun `all room databases initialize and support CRUD without migration crashes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val financeDb = FinanceDatabase.getDatabase(context)
        val marketDb = MarketDb.getDatabase(context)
        val budgetDb = BudgetDb.getDatabase(context)

        val dao = financeDb.financeDao()
        dao.insertPerson(PersonEntity(name = "Rahim"))
        dao.insertTransaction(
            TransactionEntity(
                amount = 500.0,
                type = "EXPENSE",
                category = "Account",
                dateTime = 1700000000000L,
                note = "Give",
                personName = "Rahim",
                isPersonal = true
            )
        )
        dao.insertNotice(NoticeEntity(content = "Test Note", timestamp = 1700000000000L, colorHex = "#FFF9C4"))
        marketDb.marketItemDao().insertItem(
            MarketItem(description = "Rice", quantity = "5kg", targetPrice = 350.0, actualPrice = 340.0)
        )
        val catId = budgetDb.categoryDao().insertCategory(CategoryEntity(name = "Groceries", budget = 5000.0))
        budgetDb.expenseDao().insertExpense(
            ExpenseEntity(description = "Vegetables", amount = 250.0, date = 1700000000000L, categoryId = catId)
        )

        assertTrue(dao.getAllPersonsFlow().first().any { it.name == "Rahim" })
        assertTrue(dao.getAllTransactionsFlow().first().any { it.personName == "Rahim" && it.amount == 500.0 })
        assertTrue(dao.getAllNoticesFlow().first().any { it.content == "Test Note" })
        assertTrue(marketDb.marketItemDao().getAllItems().first().any { it.description == "Rice" })
        assertTrue(budgetDb.categoryDao().getAllCategories().first().any { it.name == "Groceries" })
        assertTrue(budgetDb.expenseDao().getAllExpenses().first().any { it.description == "Vegetables" })
    }

    @Test
    fun `json backup and restore round-trip preserves all entities cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val financeDb = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val marketDb = Room.inMemoryDatabaseBuilder(context, MarketDb::class.java)
            .allowMainThreadQueries()
            .build()
        val budgetDb = Room.inMemoryDatabaseBuilder(context, BudgetDb::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val vm = FinanceViewModel(
                dao = financeDb.financeDao(),
                marketItemDao = marketDb.marketItemDao(),
                categoryDao = budgetDb.categoryDao(),
                expenseDao = budgetDb.expenseDao(),
                userPreferencesRepository = null,
                firestoreSyncRepository = null,
                appContext = context
            )

            financeDb.financeDao().insertProfile(ProfileEntity(1, 1500.0, 20000.0, true))
            financeDb.financeDao().insertPerson(PersonEntity(name = "Karim"))
            financeDb.financeDao().insertTransaction(
                TransactionEntity(
                    amount = 600.0,
                    type = "INCOME",
                    category = "Account",
                    dateTime = 1700000000000L,
                    note = "Receive",
                    personName = "Karim",
                    isPersonal = true
                )
            )
            marketDb.marketItemDao().insertItem(
                MarketItem(description = "Oil", quantity = "2L", targetPrice = 340.0, actualPrice = 330.0)
            )
            val catId = budgetDb.categoryDao().insertCategory(CategoryEntity(name = "Food", budget = 3000.0))
            budgetDb.expenseDao().insertExpense(
                ExpenseEntity(description = "Lunch", amount = 120.0, date = 1700000000000L, categoryId = catId)
            )

            val json = vm.generateBackupJsonFromDb(pretty = false)
            assertTrue("Backup JSON should not be empty", json.isNotBlank())

            // Wipe local DB before restoring
            financeDb.financeDao().clearTransactions()
            financeDb.financeDao().clearPersons()
            financeDb.financeDao().clearProfile()
            marketDb.marketItemDao().clearAllItems()
            budgetDb.expenseDao().deleteAllExpenses()
            budgetDb.categoryDao().deleteAllCategories()

            val restored = vm.restoreFromJsonString(json)
            assertTrue("Restore from backup JSON should succeed", restored)

            val restoredPersons = financeDb.financeDao().getAllPersonsFlow().first()
            val restoredTxs = financeDb.financeDao().getAllTransactionsFlow().first()
            val restoredMarket = marketDb.marketItemDao().getAllItems().first()
            val restoredCats = budgetDb.categoryDao().getAllCategories().first()
            val restoredExps = budgetDb.expenseDao().getAllExpenses().first()
            val restoredProfile = financeDb.financeDao().getProfile()

            assertEquals(1500.0, restoredProfile?.openingBalance ?: 0.0, 0.01)
            assertTrue(restoredPersons.any { it.name == "Karim" })
            assertTrue(restoredTxs.any { it.personName == "Karim" && it.amount == 600.0 })
            assertTrue(restoredMarket.any { it.description == "Oil" })
            assertTrue(restoredCats.any { it.name == "Food" })
            assertTrue(restoredExps.any { it.description == "Lunch" })
        } finally {
            financeDb.close()
            marketDb.close()
            budgetDb.close()
        }
    }

    @Test
    fun `saved accounts list persists and removes non-active accounts safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("saved_accounts_prefs", Context.MODE_PRIVATE)
        val arr = JSONArray().apply {
            put(JSONObject().apply {
                put("uid", "uid_1")
                put("email", "first@gmail.com")
                put("displayName", "First User")
                put("photoUrl", "")
                put("lastUsedAt", 1000L)
            })
            put(JSONObject().apply {
                put("uid", "uid_2")
                put("email", "second@gmail.com")
                put("displayName", "Second User")
                put("photoUrl", "")
                put("lastUsedAt", 2000L)
            })
        }
        prefs.edit().putString("accounts_json", arr.toString()).commit()

        val financeDb = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val marketDb = Room.inMemoryDatabaseBuilder(context, MarketDb::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val vm = FinanceViewModel(
                dao = financeDb.financeDao(),
                marketItemDao = marketDb.marketItemDao(),
                appContext = context
            )
            assertEquals(2, vm.savedAccounts.size)
            assertEquals("uid_2", vm.savedAccounts.first().uid)

            // Recreate ViewModel to simulate app reopen and verify all accounts remain
            val reopenedVm = FinanceViewModel(
                dao = financeDb.financeDao(),
                marketItemDao = marketDb.marketItemDao(),
                appContext = context
            )
            assertEquals(2, reopenedVm.savedAccounts.size)
            assertTrue(reopenedVm.savedAccounts.any { it.uid == "uid_1" })
            assertTrue(reopenedVm.savedAccounts.any { it.uid == "uid_2" })

            reopenedVm.removeSavedAccount("uid_1")
            assertEquals(1, reopenedVm.savedAccounts.size)
            assertFalse(reopenedVm.savedAccounts.any { it.uid == "uid_1" })

            // Verify mirror file recovers saved accounts if SharedPreferences is cleared
            prefs.edit().clear().commit()
            val recoveredVm = FinanceViewModel(
                dao = financeDb.financeDao(),
                marketItemDao = marketDb.marketItemDao(),
                appContext = context
            )
            assertEquals(1, recoveredVm.savedAccounts.size)
            assertEquals("uid_2", recoveredVm.savedAccounts.first().uid)
        } finally {
            prefs.edit().clear().commit()
            java.io.File(context.filesDir, "saved_accounts_store.json").delete()
            financeDb.close()
            marketDb.close()
        }
    }

    @Test
    fun `per-account firebase app helper normalizes emails and persists active app`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nameA1 = MenegerApplication.accountAppNameForEmail("UserOne@gmail.com")
        val nameA2 = MenegerApplication.accountAppNameForEmail("  userone@gmail.com  ")
        val nameB = MenegerApplication.accountAppNameForEmail("usertwo@gmail.com")

        assertNotNull(nameA1)
        assertEquals(nameA1, nameA2)
        assertTrue(nameA1 != nameB)
        assertNull(MenegerApplication.accountAppNameForEmail("   "))

        MenegerApplication.registerSavedAccountAppName(context, nameA1)
        MenegerApplication.registerSavedAccountAppName(context, nameB)
        val savedNames = MenegerApplication.getSavedAccountAppNames(context)
        assertTrue(savedNames.contains(nameA1))
        assertTrue(savedNames.contains(nameB))

        MenegerApplication.unregisterSavedAccountAppName(context, nameB)
        val afterUnregister = MenegerApplication.getSavedAccountAppNames(context)
        assertTrue(afterUnregister.contains(nameA1))
        assertFalse(afterUnregister.contains(nameB))

        MenegerApplication.setActiveAccountAppName(context, nameA1!!)
        assertEquals(nameA1, MenegerApplication.getActiveAccountAppName(context))

        MenegerApplication.setActiveAccountAppName(context, com.google.firebase.FirebaseApp.DEFAULT_APP_NAME)
        assertEquals(
            com.google.firebase.FirebaseApp.DEFAULT_APP_NAME,
            MenegerApplication.getActiveAccountAppName(context)
        )
    }

    @Test
    fun `reminder notification helper respects Android 13 permission check safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ReminderNotificationHelper.showReminderNotification(context)
    }
}
