package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AidatDao {

    @Query("SELECT * FROM building_settings WHERE id = 1")
    fun observeSettings(): Flow<BuildingSettingsEntity?>

    @Query("SELECT * FROM building_settings WHERE id = 1")
    suspend fun getSettings(): BuildingSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: BuildingSettingsEntity)

    @Query("SELECT * FROM year_configs ORDER BY year ASC")
    fun observeYearConfigs(): Flow<List<YearConfigEntity>>

    @Query("SELECT * FROM year_configs ORDER BY year ASC")
    suspend fun getAllYearConfigs(): List<YearConfigEntity>

    @Query("SELECT * FROM year_configs WHERE year = :year")
    suspend fun getYearConfig(year: Int): YearConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertYearConfig(config: YearConfigEntity)

    @Query("SELECT * FROM apartments WHERE year = :year ORDER BY no ASC, id ASC")
    fun observeApartmentsForYear(year: Int): Flow<List<ApartmentEntity>>

    @Query("SELECT * FROM apartments WHERE year = :year ORDER BY no ASC, id ASC")
    suspend fun getApartmentsForYear(year: Int): List<ApartmentEntity>

    @Query("SELECT * FROM apartments ORDER BY year ASC, no ASC, id ASC")
    suspend fun getAllApartments(): List<ApartmentEntity>

    @Query("SELECT * FROM apartments WHERE id = :id")
    suspend fun getApartmentById(id: Long): ApartmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApartment(apartment: ApartmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApartments(apartments: List<ApartmentEntity>)

    @Update
    suspend fun updateApartment(apartment: ApartmentEntity)

    @Query("DELETE FROM apartments WHERE id = :id")
    suspend fun deleteApartmentById(id: Long)

    @Query("SELECT * FROM transactions WHERE year = :year ORDER BY createdAt DESC, id DESC")
    fun observeTransactionsForYear(year: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE year = :year ORDER BY createdAt DESC, id DESC")
    suspend fun getTransactionsForYear(year: Int): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY year ASC, createdAt DESC, id DESC")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM apartments")
    suspend fun clearAllApartments()

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM year_configs")
    suspend fun clearAllYearConfigs()

    @Query("DELETE FROM building_settings")
    suspend fun clearSettings()

    @Transaction
    suspend fun replaceAllData(
        settings: BuildingSettingsEntity,
        years: List<YearConfigEntity>,
        apartments: List<ApartmentEntity>,
        transactions: List<TransactionEntity>
    ) {
        clearAllApartments()
        clearAllTransactions()
        clearAllYearConfigs()
        clearSettings()
        upsertSettings(settings)
        years.forEach { upsertYearConfig(it) }
        if (apartments.isNotEmpty()) insertApartments(apartments)
        if (transactions.isNotEmpty()) insertTransactions(transactions)
    }
}
