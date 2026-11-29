package com.nanowallet.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(n: PendingNotification): Long

    @Query("SELECT * FROM pending_notifications ORDER BY postedAt ASC")
    suspend fun pending(): List<PendingNotification>

    @Query("SELECT COUNT(*) FROM pending_notifications")
    fun pendingCount(): Flow<Int>

    @Query("DELETE FROM pending_notifications WHERE id = :id")
    suspend fun deletePending(id: Long)

    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun transactions(): Flow<List<TransactionEntity>>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM pending_notifications")
    suspend fun clearPending()
}

class Converters {
    @TypeConverter fun originToString(o: Origin) = o.name
    @TypeConverter fun stringToOrigin(s: String) = Origin.valueOf(s)
    @TypeConverter fun typeToString(t: TxType) = t.name
    @TypeConverter fun stringToType(s: String) = TxType.valueOf(s)
}

@Database(entities = [PendingNotification::class, TransactionEntity::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class WalletDatabase : RoomDatabase() {
    abstract fun dao(): WalletDao

    companion object {
        @Volatile private var instance: WalletDatabase? = null
        fun get(context: Context): WalletDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WalletDatabase::class.java, "nanowallet.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build().also { instance = it }
        }
    }
}
