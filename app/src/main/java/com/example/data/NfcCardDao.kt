package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NfcCardDao {
    @Query("SELECT * FROM nfc_cards ORDER BY isActive DESC, lastUsedAt DESC, createdAt DESC")
    fun getAllCards(): Flow<List<NfcCardEntity>>

    @Query("SELECT * FROM nfc_cards WHERE isActive = 1 LIMIT 1")
    fun getActiveCard(): Flow<NfcCardEntity?>

    @Query("SELECT * FROM nfc_cards WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveCardOnce(): NfcCardEntity?

    @Query("SELECT * FROM nfc_cards WHERE id = :id LIMIT 1")
    suspend fun getCardById(id: Long): NfcCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: NfcCardEntity): Long

    @Update
    suspend fun updateCard(card: NfcCardEntity)

    @Query("DELETE FROM nfc_cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: Long)

    @Query("UPDATE nfc_cards SET isActive = 0")
    suspend fun deactivateAllCards()

    @Query("UPDATE nfc_cards SET isActive = 1, lastUsedAt = :timestamp WHERE id = :cardId")
    suspend fun markCardActive(cardId: Long, timestamp: Long)

    @Transaction
    suspend fun setActiveCard(cardId: Long) {
        deactivateAllCards()
        markCardActive(cardId, System.currentTimeMillis())
    }
}

@Dao
interface ApduLogDao {
    @Query("SELECT * FROM apdu_logs ORDER BY timestamp DESC LIMIT 120")
    fun getRecentLogs(): Flow<List<ApduLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ApduLogEntity)

    @Query("DELETE FROM apdu_logs")
    suspend fun clearLogs()
}
