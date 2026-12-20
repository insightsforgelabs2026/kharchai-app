package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.insightsforgelabs.kharchai.data.model.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
    @Query("SELECT * FROM accounts ORDER BY lastActivityAt DESC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY lastActivityAt DESC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE hint = :hint AND bank = :bank LIMIT 1")
    suspend fun getByHint(hint: String, bank: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE label = :label LIMIT 1")
    suspend fun getByLabel(label: String): AccountEntity?

    @Query("UPDATE accounts SET lastActivityAt = :ts WHERE id = :id")
    suspend fun touch(id: Long, ts: Long = System.currentTimeMillis())

    @Query("UPDATE accounts SET isSalaryAccount = :isSalary WHERE id = :id")
    suspend fun setSalaryAccount(id: Long, isSalary: Boolean)

    @Query("UPDATE accounts SET accountType = :type WHERE id = :id")
    suspend fun setAccountType(id: Long, type: String)
}
