package com.example.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import com.example.data.ApduDirection
import com.example.data.EmulationMode
import com.example.data.NdefContentType
import com.example.data.NfcCardEntity

class WalletHceService : HostApduService() {

    private enum class SelectedFile {
        NONE,
        CAPABILITY_CONTAINER,
        NDEF_FILE
    }

    private var ndefAppSelected = false
    private var selectedFile = SelectedFile.NONE

    internal var activeCardProvider: () -> NfcCardEntity? = { ActiveEmulationCache.activeCard }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        if (commandApdu == null || commandApdu.size < 4) {
            return SW_WRONG_LENGTH
        }

        val card = activeCardProvider()
        val cardTitle = card?.title ?: "未選択"
        val rxHex = NdefType4Codec.bytesToHex(commandApdu)

        if (card == null) {
            ActiveEmulationCache.recordApduEvent(
                cardTitle = cardTitle,
                direction = ApduDirection.RX_COMMAND,
                hexPayload = rxHex,
                description = "受信（アクティブカード未選択）"
            )
            ActiveEmulationCache.recordApduEvent(
                cardTitle = cardTitle,
                direction = ApduDirection.TX_RESPONSE,
                hexPayload = "6A 82",
                description = "ファイル/アプリなし (6A82)"
            )
            return SW_FILE_NOT_FOUND
        }

        val response: ByteArray
        val desc: String

        if (card.emulationMode == EmulationMode.STANDARD_HCE_CUSTOM) {
            val result = handleCustomIsoDep(commandApdu, card)
            response = result.first
            desc = result.second
        } else {
            val result = handleType4Ndef(commandApdu, card)
            response = result.first
            desc = result.second
        }

        ActiveEmulationCache.recordApduEvent(
            cardTitle = cardTitle,
            direction = ApduDirection.RX_COMMAND,
            hexPayload = rxHex,
            description = desc.substringBefore(" -> ")
        )
        ActiveEmulationCache.recordApduEvent(
            cardTitle = cardTitle,
            direction = ApduDirection.TX_RESPONSE,
            hexPayload = NdefType4Codec.bytesToHex(response),
            description = desc.substringAfter(" -> ", "応答送信")
        )
        return response
    }

    override fun onDeactivated(reason: Int) {
        ndefAppSelected = false
        selectedFile = SelectedFile.NONE
        val reasonLabel = when (reason) {
            DEACTIVATION_LINK_LOSS -> "NFCリンク切断"
            DEACTIVATION_DESELECTED -> "別AID選択により非アクティブ化"
            else -> "セッション終了 ($reason)"
        }
        val title = ActiveEmulationCache.activeCard?.title ?: "HCEサービス"
        ActiveEmulationCache.recordApduEvent(
            cardTitle = title,
            direction = ApduDirection.SYSTEM_EVENT,
            hexPayload = "--",
            description = reasonLabel
        )
    }

    private fun handleCustomIsoDep(apdu: ByteArray, card: NfcCardEntity): Pair<ByteArray, String> {
        val isSelect = apdu.size >= 5 &&
            apdu[0] == 0x00.toByte() &&
            apdu[1] == 0xA4.toByte() &&
            apdu[2] == 0x04.toByte()

        if (isSelect) {
            val lc = apdu[4].toInt() and 0xFF
            if (apdu.size >= 5 + lc) {
                val aidBytes = apdu.copyOfRange(5, 5 + lc)
                val targetAid = NdefType4Codec.hexToBytes(card.customAidHex)
                if (aidBytes.contentEquals(targetAid)) {
                    val customPayload = NdefType4Codec.hexToBytes(card.customResponseHex)
                    val resp = ensureStatusWord(customPayload)
                    return resp to "SELECT Custom AID -> カスタム応答 (${NdefType4Codec.bytesToHex(resp)})"
                }
            }
            return SW_FILE_NOT_FOUND to "SELECT AID不一致 -> 6A 82"
        }

        val customPayload = NdefType4Codec.hexToBytes(card.customResponseHex)
        val resp = ensureStatusWord(customPayload)
        return resp to "カスタムAPDU受信 -> 応答送信"
    }

    private fun handleType4Ndef(apdu: ByteArray, card: NfcCardEntity): Pair<ByteArray, String> {
        if (matchesPrefix(apdu, SELECT_NDEF_APP)) {
            ndefAppSelected = true
            selectedFile = SelectedFile.NONE
            return SW_OK to "SELECT NDEF Tag App -> 90 00 OK"
        }

        if (ndefAppSelected && matchesExact(apdu, SELECT_CC_FILE)) {
            selectedFile = SelectedFile.CAPABILITY_CONTAINER
            return SW_OK to "SELECT CC File (E103) -> 90 00 OK"
        }

        if (ndefAppSelected && matchesExact(apdu, SELECT_NDEF_FILE)) {
            selectedFile = SelectedFile.NDEF_FILE
            return SW_OK to "SELECT NDEF File (E104) -> 90 00 OK"
        }

        if (ndefAppSelected && apdu.size >= 5 && apdu[0] == 0x00.toByte() && apdu[1] == 0xB0.toByte()) {
            val offset = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
            val leRaw = apdu[4].toInt() and 0xFF
            val le = if (leRaw == 0) 256 else leRaw

            val sourceFile = when (selectedFile) {
                SelectedFile.CAPABILITY_CONTAINER -> NdefType4Codec.CAPABILITY_CONTAINER
                SelectedFile.NDEF_FILE -> {
                    val effectiveType = if (card.ndefType == NdefContentType.NONE) {
                        NdefContentType.TEXT
                    } else {
                        card.ndefType
                    }
                    val effectivePayload = card.ndefPayload.ifBlank { "TapDeck UID:${card.uidHex}" }
                    NdefType4Codec.buildNdefFileBytes(effectiveType, effectivePayload)
                }
                SelectedFile.NONE -> return SW_FILE_NOT_FOUND to "READ BINARY (未選択) -> 6A 82"
            }

            if (offset > sourceFile.size) {
                return SW_WRONG_P1P2 to "READ BINARY 範囲外 -> 6B 00"
            }
            val end = minOf(offset + le, sourceFile.size)
            val slice = sourceFile.copyOfRange(offset, end)
            return (slice + SW_OK) to "READ BINARY @$offset ($le B) -> ${slice.size}B + 9000"
        }

        // Also answer SELECT with default UID info if custom AID selected while in NDEF/UID mode
        if (apdu.size >= 5 && apdu[0] == 0x00.toByte() && apdu[1] == 0xA4.toByte() && apdu[2] == 0x04.toByte()) {
            val uidBytes = NdefType4Codec.hexToBytes(card.uidHex)
            return (uidBytes + SW_OK) to "SELECT Fallback -> UID応答"
        }

        return SW_INS_NOT_SUPPORTED to "未対応APDU -> 6D 00"
    }

    private fun ensureStatusWord(bytes: ByteArray): ByteArray {
        if (bytes.isEmpty()) return SW_OK
        if (bytes.size >= 2) {
            val sw1 = bytes[bytes.size - 2].toInt() and 0xFF
            if (sw1 == 0x90 || sw1 in 0x61..0x6F) {
                return bytes
            }
        }
        return bytes + SW_OK
    }

    private fun matchesPrefix(apdu: ByteArray, prefix: ByteArray): Boolean {
        if (apdu.size < prefix.size) return false
        for (i in prefix.indices) {
            if (apdu[i] != prefix[i]) return false
        }
        return true
    }

    private fun matchesExact(apdu: ByteArray, target: ByteArray): Boolean {
        return apdu.contentEquals(target)
    }

    companion object {
        private val SELECT_NDEF_APP = byteArrayOf(
            0x00, 0xA4.toByte(), 0x04, 0x00, 0x07,
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01
        )
        private val SELECT_CC_FILE = byteArrayOf(
            0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x03
        )
        private val SELECT_NDEF_FILE = byteArrayOf(
            0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x04
        )
        private val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val SW_WRONG_LENGTH = byteArrayOf(0x67, 0x00)
        private val SW_WRONG_P1P2 = byteArrayOf(0x6B, 0x00)
        private val SW_FILE_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        private val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D, 0x00)
    }
}
