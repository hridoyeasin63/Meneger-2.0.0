package com.example

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val openingBalance: Double = 0.0,
    val monthlySalary: Double = 0.0,
    val isSalaryIncluded: Boolean = false
)

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val type: String, // "INCOME" or "EXPENSE"
    val category: String,
    val dateTime: Long,
    val note: String,
    val personName: String = "General",
    val paidAmount: Double = 0.0,
    val repaymentsCsv: String = "",
    val isPersonal: Boolean = false
)

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val content: String,
    val timestamp: Long,
    val colorHex: String
)

@Entity(tableName = "trash_bin")
data class TrashEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val itemType: String, // "MARKET_ITEM", "TRANSACTION", "NOTICE", "PERSON"
    val title: String,
    val subtitle: String = "",
    val itemJson: String,
    val deletedAt: Long = System.currentTimeMillis()
)

@Dao
interface FinanceDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun getProfileFlow(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ProfileEntity)

    @Query("UPDATE profile SET openingBalance = :openingBalance, monthlySalary = :monthlySalary WHERE id = 1")
    suspend fun updateProfileAmounts(openingBalance: Double, monthlySalary: Double): Int

    @Query("UPDATE profile SET isSalaryIncluded = :included WHERE id = 1")
    suspend fun updateProfileSalaryInclusion(included: Boolean): Int

    @Query("SELECT * FROM transactions ORDER BY dateTime DESC")
    fun getAllTransactionsFlow(): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("SELECT * FROM notices ORDER BY timestamp DESC")
    fun getAllNoticesFlow(): Flow<List<NoticeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotice(notice: NoticeEntity)

    @Delete
    suspend fun deleteNotice(notice: NoticeEntity)

    @Query("SELECT * FROM persons ORDER BY id ASC")
    fun getAllPersonsFlow(): Flow<List<PersonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPerson(person: PersonEntity)

    @Delete
    suspend fun deletePerson(person: PersonEntity)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM persons")
    suspend fun clearPersons()

    @Query("DELETE FROM notices")
    suspend fun clearNotices()

    @Query("DELETE FROM profile")
    suspend fun clearProfile()

    @Query("SELECT * FROM trash_bin ORDER BY deletedAt DESC")
    fun getAllTrashFlow(): Flow<List<TrashEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrash(trash: TrashEntity)

    @Delete
    suspend fun deleteTrash(trash: TrashEntity)

    @Query("DELETE FROM trash_bin")
    suspend fun clearAllTrash()

    @Query("DELETE FROM trash_bin WHERE deletedAt < :cutoffTimestamp")
    suspend fun autoPurgeOldTrash(cutoffTimestamp: Long)
}

@Database(
    entities = [ProfileEntity::class, TransactionEntity::class, NoticeEntity::class, PersonEntity::class, TrashEntity::class],
    version = 6,
    exportSchema = false
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        private val INSTANCES = HashMap<String, FinanceDatabase>()

        fun getDatabase(context: Context, accountName: String = "Default"): FinanceDatabase {
            val dbName = if (accountName == "Default") "finance_database" else "finance_database_$accountName"
            return synchronized(this) {
                INSTANCES.getOrPut(dbName) {
                    Room.databaseBuilder(
                        context.applicationContext,
                        FinanceDatabase::class.java,
                        dbName
                    )
                        .fallbackToDestructiveMigration()
                        .build()
                }
            }
        }
    }
}
