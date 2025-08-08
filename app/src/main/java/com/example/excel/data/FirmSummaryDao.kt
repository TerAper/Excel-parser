package com.example.excel.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FirmSummaryDao {
    @Insert
    suspend fun insertFirmSummaries(firmSummaries: List<FirmSummaryEntity>)

    @Insert
    suspend fun insertFirmSummary(firmSummary: FirmSummaryEntity): Long

    @Query("SELECT * FROM firm_summaries")
    fun getAllFirmSummaries(): Flow<List<FirmSummaryEntity>>

    // New: Corrected function to get a firm by ID
    @Query("SELECT * FROM firm_summaries WHERE id = :firmId")
    fun getFirmSummaryById(firmId: Long): Flow<FirmSummaryEntity?>

    @Update
    suspend fun updateFirmSummary(firmSummary: FirmSummaryEntity)

    @Transaction
    @Update
    suspend fun updateFirmSummaries(firmSummaries: List<FirmSummaryEntity>)

    @Delete
    suspend fun deleteFirmSummary(firmSummary: FirmSummaryEntity)

    @Delete
    suspend fun deleteFirmSummaries(firmSummaries: List<FirmSummaryEntity>)

    @Query("DELETE FROM firm_summaries")
    suspend fun deleteAllFirmSummaries()
}