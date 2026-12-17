package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase as MarketDb
import com.example.data.MarketItem
import com.example.data.MarketItemRepository
import com.example.data.export.ExportHelper
import com.example.data.local.AppDatabase as BudgetDb
import com.example.data.repository.ExpenseRepository
import com.example.ui.MarketViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FullAppLogicAndSecurityTest {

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
    fun `dues trash restore market budget export and security checks all pass`() = runBlocking {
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
            val marketVm = MarketViewModel(MarketItemRepository(marketDb.marketItemDao()))
            val expenseRepo = ExpenseRepository(budgetDb.categoryDao(), budgetDb.expenseDao())

            // Wait for FinanceViewModel init coroutine to seed default ProfileEntity
            for (attempt in 0 until 20) {
                if (financeDb.financeDao().getProfile() != null) break
                delay(50)
            }

            // Profile + Salary toggle
            vm.openingBalanceInput = "2000"
            vm.monthlySalaryInput = "15000"
            vm.updateProfileSettings()
            vm.toggleSalaryInclusion(true)

            var prof: ProfileEntity? = null
            for (attempt in 0 until 30) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                prof = financeDb.financeDao().getProfile()
                if (prof != null && prof.openingBalance == 2000.0 && prof.monthlySalary == 15000.0 && prof.isSalaryIncluded) {
                    break
                }
                delay(50)
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(2000.0, prof?.openingBalance ?: 0.0, 0.01)
            assertEquals(15000.0, prof?.monthlySalary ?: 0.0, 0.01)
            assertTrue(prof?.isSalaryIncluded == true)

            // Person + Transaction + Trash + Restore
            val person = PersonEntity(id = 10, name = "Hasan")
            financeDb.financeDao().insertPerson(person)
            val tx = TransactionEntity(
                id = 20,
                amount = 800.0,
                type = "EXPENSE",
                category = "Account",
                dateTime = 1700000000000L,
                note = "Loan",
                personName = "Hasan",
                isPersonal = true
            )
            financeDb.financeDao().insertTransaction(tx)
            vm.deleteTransactionToTrash(tx)

            var trashAfterDelete = emptyList<TrashEntity>()
            for (attempt in 0 until 20) {
                trashAfterDelete = financeDb.financeDao().getAllTrashFlow().first()
                if (trashAfterDelete.any { it.itemType == "TRANSACTION" }) break
                delay(50)
            }
            assertTrue(trashAfterDelete.any { it.itemType == "TRANSACTION" })
            assertTrue(financeDb.financeDao().getAllTransactionsFlow().first().isEmpty())

            val txTrash = trashAfterDelete.first { it.itemType == "TRANSACTION" }
            vm.restoreTrashItem(txTrash)
            var restoredTxs = emptyList<TransactionEntity>()
            for (attempt in 0 until 20) {
                restoredTxs = financeDb.financeDao().getAllTransactionsFlow().first()
                if (restoredTxs.any { it.personName == "Hasan" && it.amount == 800.0 }) break
                delay(50)
            }
            assertTrue(restoredTxs.any { it.personName == "Hasan" && it.amount == 800.0 })

            // Market items & clearAllActualPrices
            marketDb.marketItemDao().insertItem(
                MarketItem(id = 1, description = "Milk", quantity = "2L", targetPrice = 180.0, actualPrice = 175.0)
            )
            assertEquals(175.0, marketDb.marketItemDao().getAllItems().first().first().actualPrice, 0.01)
            marketVm.clearAllActualPrices()
            for (attempt in 0 until 20) {
                if (marketDb.marketItemDao().getAllItems().first().first().actualPrice == 0.0) break
                delay(50)
            }
            assertEquals(0.0, marketDb.marketItemDao().getAllItems().first().first().actualPrice, 0.01)

            // Budget categories, expenses, and ExportHelper
            val catResult = expenseRepo.insertCategory(name = "Transport", budget = 2500.0)
            assertTrue(catResult.isSuccess)
            val catId = catResult.getOrThrow()
            val expResult = expenseRepo.insertExpense(
                description = "Bus",
                amount = 60.0,
                date = 1700000000000L,
                categoryId = catId
            )
            assertTrue(expResult.isSuccess)
            val cats = expenseRepo.allCategories.first()
            val exps = expenseRepo.allExpenses.first()
            val csv = ExportHelper.generateCsv(exps, cats, "৳")
            val summary = ExportHelper.generateFormattedSummary(exps, cats, "৳")
            assertTrue(csv.contains("Bus") && csv.contains("Transport"))
            assertTrue(summary.contains("Total Budget: ৳ 2500.00"))
            assertTrue(summary.contains("Total Spent: ৳ 60.00"))

            // Security & Play Policy manifest checks
            assertEquals("com.aistudio.meneger2.hridoy", context.packageName)
            val appName = context.getString(R.string.app_name)
            assertTrue("App name length must be <= 30", appName.length <= 30)
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            val requestedPerms = pkgInfo.requestedPermissions?.toSet().orEmpty()
            assertTrue(requestedPerms.contains(android.Manifest.permission.INTERNET))
            assertTrue(requestedPerms.contains(android.Manifest.permission.ACCESS_NETWORK_STATE))
            assertFalse(requestedPerms.contains(android.Manifest.permission.READ_EXTERNAL_STORAGE))
            assertFalse(requestedPerms.contains(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
            assertFalse(requestedPerms.contains(android.Manifest.permission.USE_BIOMETRIC))
            @Suppress("DEPRECATION")
            assertFalse(requestedPerms.contains(android.Manifest.permission.USE_FINGERPRINT))

            // Allow background Room coroutines launched by ViewModel init/observers to settle before closing
            delay(150)
        } finally {
            financeDb.close()
            marketDb.close()
            budgetDb.close()
        }
    }
}
