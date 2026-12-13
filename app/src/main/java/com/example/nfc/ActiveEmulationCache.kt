package com.example.nfc

import android.content.ComponentName
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import com.example.TapDeckApplication
import com.example.data.ApduDirection
import com.example.data.EmulationMode
import com.example.data.NfcCardEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object ActiveEmulationCache {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var activeCard: NfcCardEntity? = null
        private set

    @Volatile
    private var appRef: TapDeckApplication? = null

    fun initialize(application: TapDeckApplication) {
        appRef = application
        scope.launch {
            application.repository.activeCard.collect { card ->
                activeCard = card
                syncDynamicAids(application, card)
            }
        }
    }

    fun updateImmediate(card: NfcCardEntity?) {
        activeCard = card
        appRef?.let { syncDynamicAids(it, card) }
    }

    fun recordApduEvent(
        cardTitle: String,
        direction: ApduDirection,
        hexPayload: String,
        description: String
    ) {
        val app = appRef ?: return
        scope.launch {
            app.repository.addApduLog(
                cardTitle = cardTitle,
                direction = direction,
                hexPayload = hexPayload,
                description = description
            )
        }
    }

    private fun syncDynamicAids(context: Context, card: NfcCardEntity?) {
        if (card == null || card.emulationMode != EmulationMode.STANDARD_HCE_CUSTOM) return
        val cleanAid = card.customAidHex.replace(Regex("[:\\s-]"), "").uppercase()
        if (cleanAid.length !in 10..32 || cleanAid.length % 2 != 0) return

        runCatching {
            val adapter = NfcAdapter.getDefaultAdapter(context) ?: return
            val cardEmulation = CardEmulation.getInstance(adapter) ?: return
            val component = ComponentName(context, WalletHceService::class.java)
            cardEmulation.registerAidsForService(component, CardEmulation.CATEGORY_OTHER, listOf(cleanAid))
        }
    }
}
