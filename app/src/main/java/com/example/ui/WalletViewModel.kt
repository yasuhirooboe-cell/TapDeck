package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ApduDirection
import com.example.data.ApduLogEntity
import com.example.data.CardColorPreset
import com.example.data.EmulationMode
import com.example.data.NdefContentType
import com.example.data.NfcCardEntity
import com.example.data.NfcRepository
import com.example.nfc.ActiveEmulationCache
import com.example.nfc.NdefType4Codec
import com.example.nfc.ScannedTagResult
import com.example.shizuku.EnvironmentDiagnosticsState
import com.example.shizuku.ShizukuManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WalletFilter(val label: String) {
    ALL("すべて"),
    STANDARD_HCE("標準HCE"),
    SHIZUKU_UID("Shizuku UID")
}

data class WalletUiState(
    val cards: List<NfcCardEntity> = emptyList(),
    val filteredCards: List<NfcCardEntity> = emptyList(),
    val activeCard: NfcCardEntity? = null,
    val searchQuery: String = "",
    val selectedFilter: WalletFilter = WalletFilter.ALL,
    val selectedDetailCard: NfcCardEntity? = null,
    val scannedTag: ScannedTagResult? = null,
    val isReaderActive: Boolean = false,
    val toastMessage: String? = null
)

class WalletViewModel(
    private val repository: NfcRepository,
    val shizukuManager: ShizukuManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(WalletFilter.ALL)
    private val selectedDetailCard = MutableStateFlow<NfcCardEntity?>(null)
    private val scannedTag = MutableStateFlow<ScannedTagResult?>(null)
    private val isReaderActive = MutableStateFlow(false)
    private val toastMessage = MutableStateFlow<String?>(null)

    private val filterParams = combine(searchQuery, selectedFilter) { query, filter -> query to filter }
    private val modalParams = combine(selectedDetailCard, scannedTag, isReaderActive, toastMessage) { detail, scan, reader, toast ->
        ModalSlice(detail, scan, reader, toast)
    }

    val uiState: StateFlow<WalletUiState> = combine(
        repository.allCards,
        repository.activeCard,
        filterParams,
        modalParams
    ) { allCards, activeCard, (query, filter), modal ->
        val filtered = allCards.filter { card ->
            val matchesFilter = when (filter) {
                WalletFilter.ALL -> true
                WalletFilter.STANDARD_HCE -> card.emulationMode != EmulationMode.SHIZUKU_FIXED_UID
                WalletFilter.SHIZUKU_UID -> card.emulationMode == EmulationMode.SHIZUKU_FIXED_UID
            }
            val matchesQuery = query.isBlank() ||
                card.title.contains(query, ignoreCase = true) ||
                card.subtitle.contains(query, ignoreCase = true) ||
                card.uidHex.contains(query, ignoreCase = true) ||
                card.ndefPayload.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        WalletUiState(
            cards = allCards,
            filteredCards = filtered,
            activeCard = activeCard,
            searchQuery = query,
            selectedFilter = filter,
            selectedDetailCard = modal.detail,
            scannedTag = modal.scan,
            isReaderActive = modal.reader,
            toastMessage = modal.toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WalletUiState()
    )

    val diagnosticsState: StateFlow<EnvironmentDiagnosticsState> = shizukuManager.state

    val apduLogs: StateFlow<List<ApduLogEntity>> = repository.recentLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateFilter(filter: WalletFilter) {
        selectedFilter.value = filter
    }

    fun openCardDetail(card: NfcCardEntity?) {
        selectedDetailCard.value = card
    }

    fun onTagScanned(result: ScannedTagResult) {
        scannedTag.value = result
        viewModelScope.launch {
            repository.addApduLog(
                cardTitle = "NFCリーダー",
                direction = ApduDirection.SYSTEM_EVENT,
                hexPayload = result.uidHex,
                description = "タグ検出 (${result.techList})"
            )
        }
    }

    fun clearScannedTag() {
        scannedTag.value = null
    }

    fun setReaderActive(active: Boolean) {
        isReaderActive.value = active
    }

    fun activateCard(card: NfcCardEntity) {
        viewModelScope.launch {
            repository.setActiveCard(card.id)
            ActiveEmulationCache.updateImmediate(card.copy(isActive = true))

            if (card.emulationMode == EmulationMode.SHIZUKU_FIXED_UID) {
                shizukuManager.applyFixedUid(card.uidHex) { msg ->
                    toastMessage.value = "「${card.title}」切替: $msg"
                }
            } else {
                shizukuManager.clearFixedUid()
                toastMessage.value = "「${card.title}」をHCEエミュレーション対象に設定しました"
            }

            repository.addApduLog(
                cardTitle = card.title,
                direction = ApduDirection.SYSTEM_EVENT,
                hexPayload = card.uidHex,
                description = "アクティブカード切替 (${card.emulationMode.badgeLabel})"
            )
        }
    }

    fun deactivateCurrentCard() {
        viewModelScope.launch {
            repository.deactivateAllCards()
            ActiveEmulationCache.updateImmediate(null)
            shizukuManager.clearFixedUid()
            toastMessage.value = "エミュレーションを待機停止にしました"
        }
    }

    fun saveScannedCard(
        title: String,
        subtitle: String,
        colorPreset: CardColorPreset,
        emulationMode: EmulationMode,
        activateImmediately: Boolean = true
    ) {
        val scan = scannedTag.value ?: return
        viewModelScope.launch {
            val card = NfcCardEntity(
                title = title.ifBlank { "NFCカード (${scan.uidHex.take(8)})" },
                subtitle = subtitle.trim(),
                uidHex = scan.uidHex,
                techList = scan.techList,
                atqaHex = scan.atqaHex,
                sakHex = scan.sakHex,
                emulationMode = emulationMode,
                ndefType = scan.ndefType,
                ndefPayload = scan.ndefPayload,
                rawDumpHex = scan.rawDumpHex,
                colorPreset = colorPreset,
                isActive = activateImmediately
            )
            val id = repository.saveCard(card, activateImmediately = activateImmediately)
            val saved = card.copy(id = id)
            if (activateImmediately) {
                ActiveEmulationCache.updateImmediate(saved)
                if (emulationMode == EmulationMode.SHIZUKU_FIXED_UID) {
                    shizukuManager.applyFixedUid(saved.uidHex) { msg ->
                        toastMessage.value = "保存＆有効化: $msg"
                    }
                } else {
                    toastMessage.value = "「${saved.title}」を保存して有効化しました"
                }
            } else {
                toastMessage.value = "「${saved.title}」をウォレットに保存しました"
            }
            scannedTag.value = null
        }
    }

    fun createManualCard(
        title: String,
        subtitle: String,
        uidHexInput: String,
        emulationMode: EmulationMode,
        ndefType: NdefContentType,
        ndefPayload: String,
        customAidHex: String,
        customResponseHex: String,
        colorPreset: CardColorPreset,
        activateImmediately: Boolean = true
    ) {
        viewModelScope.launch {
            val normalizedUid = NdefType4Codec.normalizeUidHex(uidHexInput)
                .ifBlank { "04:A1:B2:C3:D4:E5:F6" }
            val cleanAid = customAidHex.replace(Regex("[:\\s-]"), "").uppercase()
                .ifBlank { "F05441504445434B" }
            val cleanResp = customResponseHex.replace(Regex("[:\\s-]"), "").uppercase()
                .ifBlank { "9000" }
            val tech = when (emulationMode) {
                EmulationMode.STANDARD_HCE_NDEF -> "IsoDep, Ndef, NfcA"
                EmulationMode.STANDARD_HCE_CUSTOM -> "IsoDep, NfcA"
                EmulationMode.SHIZUKU_FIXED_UID -> "NfcA (Fixed UID)"
            }
            val card = NfcCardEntity(
                title = title.trim().ifBlank { "カスタムカード" },
                subtitle = subtitle.trim(),
                uidHex = normalizedUid,
                techList = tech,
                emulationMode = emulationMode,
                ndefType = ndefType,
                ndefPayload = ndefPayload.trim(),
                customAidHex = cleanAid,
                customResponseHex = cleanResp,
                colorPreset = colorPreset,
                isActive = activateImmediately
            )
            val id = repository.saveCard(card, activateImmediately = activateImmediately)
            val saved = card.copy(id = id)
            if (activateImmediately) {
                ActiveEmulationCache.updateImmediate(saved)
                if (emulationMode == EmulationMode.SHIZUKU_FIXED_UID) {
                    shizukuManager.applyFixedUid(saved.uidHex) { msg ->
                        toastMessage.value = "作成＆切替: $msg"
                    }
                } else {
                    toastMessage.value = "「${saved.title}」を作成して有効化しました"
                }
            }
        }
    }

    fun updateExistingCard(card: NfcCardEntity) {
        viewModelScope.launch {
            repository.updateCard(card)
            if (card.isActive) {
                ActiveEmulationCache.updateImmediate(card)
            }
            selectedDetailCard.value = null
            toastMessage.value = "「${card.title}」を更新しました"
        }
    }

    fun deleteCard(card: NfcCardEntity) {
        viewModelScope.launch {
            repository.deleteCard(card.id)
            if (card.isActive) {
                ActiveEmulationCache.updateImmediate(null)
            }
            selectedDetailCard.value = null
            toastMessage.value = "「${card.title}」を削除しました"
        }
    }

    fun clearApduLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    fun consumeToastMessage() {
        toastMessage.value = null
    }

    private data class ModalSlice(
        val detail: NfcCardEntity?,
        val scan: ScannedTagResult?,
        val reader: Boolean,
        val toast: String?
    )

    class Factory(
        private val repository: NfcRepository,
        private val shizukuManager: ShizukuManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WalletViewModel(repository, shizukuManager) as T
        }
    }
}
