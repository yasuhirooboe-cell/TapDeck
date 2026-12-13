package com.example.data

import kotlinx.coroutines.flow.Flow

class NfcRepository(
    private val cardDao: NfcCardDao,
    private val logDao: ApduLogDao
) {
    val allCards: Flow<List<NfcCardEntity>> = cardDao.getAllCards()
    val activeCard: Flow<NfcCardEntity?> = cardDao.getActiveCard()
    val recentLogs: Flow<List<ApduLogEntity>> = logDao.getRecentLogs()

    suspend fun getActiveCardOnce(): NfcCardEntity? = cardDao.getActiveCardOnce()

    suspend fun getCardById(id: Long): NfcCardEntity? = cardDao.getCardById(id)

    suspend fun saveCard(card: NfcCardEntity, activateImmediately: Boolean = false): Long {
        val id = cardDao.insertCard(card)
        if (activateImmediately) {
            cardDao.setActiveCard(id)
        }
        return id
    }

    suspend fun updateCard(card: NfcCardEntity) {
        cardDao.updateCard(card)
    }

    suspend fun setActiveCard(cardId: Long) {
        cardDao.setActiveCard(cardId)
    }

    suspend fun deactivateAllCards() {
        cardDao.deactivateAllCards()
    }

    suspend fun deleteCard(cardId: Long) {
        cardDao.deleteCardById(cardId)
    }

    suspend fun addApduLog(
        cardTitle: String,
        direction: ApduDirection,
        hexPayload: String,
        description: String
    ) {
        logDao.insertLog(
            ApduLogEntity(
                cardTitle = cardTitle,
                direction = direction,
                hexPayload = hexPayload,
                description = description
            )
        )
    }

    suspend fun clearLogs() {
        logDao.clearLogs()
    }
}
