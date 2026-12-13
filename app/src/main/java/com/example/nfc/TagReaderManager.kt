package com.example.nfc

import android.app.Activity
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.Ndef
import android.nfc.tech.NfcA
import com.example.data.EmulationMode
import com.example.data.NdefContentType
import java.nio.charset.StandardCharsets

data class ScannedTagResult(
    val uidHex: String,
    val uidLengthBytes: Int,
    val techList: String,
    val atqaHex: String,
    val sakHex: String,
    val ndefType: NdefContentType,
    val ndefPayload: String,
    val rawDumpHex: String,
    val recommendedMode: EmulationMode,
    val hasEncryptedWarning: Boolean,
    val scannedAt: Long = System.currentTimeMillis()
)

class TagReaderManager {

    fun enableReader(activity: Activity, onTagScanned: (ScannedTagResult) -> Unit) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        if (!adapter.isEnabled) return

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

        adapter.enableReaderMode(
            activity,
            { tag ->
                val parsed = parseTag(tag)
                onTagScanned(parsed)
            },
            flags,
            null
        )
    }

    fun disableReader(activity: Activity) {
        runCatching {
            NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
        }
    }

    fun parseTag(tag: Tag): ScannedTagResult {
        val uidBytes = tag.id ?: ByteArray(0)
        val uidHex = NdefType4Codec.bytesToHex(uidBytes, separator = ":")
        val shortTechs = tag.techList.map { it.substringAfterLast('.') }
        val techSummary = shortTechs.joinToString(", ")

        var atqaHex = ""
        var sakHex = ""
        NfcA.get(tag)?.let { nfcA ->
            atqaHex = NdefType4Codec.bytesToHex(nfcA.atqa)
            sakHex = "%02X".format(nfcA.sak.toInt() and 0xFF)
        }

        var ndefType = NdefContentType.NONE
        var ndefPayload = ""
        var rawDumpHex = ""

        Ndef.get(tag)?.let { ndef ->
            runCatching {
                ndef.connect()
                val msg: NdefMessage? = ndef.ndefMessage ?: ndef.cachedNdefMessage
                if (msg != null) {
                    rawDumpHex = NdefType4Codec.bytesToHex(msg.toByteArray())
                    val firstRecord = msg.records.firstOrNull()
                    if (firstRecord != null) {
                        val decoded = decodeNdefRecord(firstRecord)
                        ndefType = decoded.first
                        ndefPayload = decoded.second
                    }
                }
                ndef.close()
            }
        }

        if (rawDumpHex.isEmpty()) {
            IsoDep.get(tag)?.let { isoDep ->
                val hist = isoDep.historicalBytes ?: isoDep.hiLayerResponse
                if (hist != null && hist.isNotEmpty()) {
                    rawDumpHex = NdefType4Codec.bytesToHex(hist)
                }
            }
        }

        val hasEncryptedWarning = shortTechs.any {
            it.equals("MifareClassic", ignoreCase = true) || it.equals("NfcF", ignoreCase = true)
        }

        val recommendedMode = when {
            ndefType != NdefContentType.NONE && ndefPayload.isNotBlank() -> EmulationMode.STANDARD_HCE_NDEF
            shortTechs.any { it.equals("IsoDep", ignoreCase = true) } -> EmulationMode.STANDARD_HCE_CUSTOM
            else -> EmulationMode.SHIZUKU_FIXED_UID
        }

        return ScannedTagResult(
            uidHex = uidHex.ifBlank { "00:00:00:00" },
            uidLengthBytes = uidBytes.size,
            techList = techSummary.ifBlank { "Unknown" },
            atqaHex = atqaHex,
            sakHex = sakHex,
            ndefType = ndefType,
            ndefPayload = ndefPayload,
            rawDumpHex = rawDumpHex,
            recommendedMode = recommendedMode,
            hasEncryptedWarning = hasEncryptedWarning
        )
    }

    private fun decodeNdefRecord(record: NdefRecord): Pair<NdefContentType, String> {
        val uri = record.toUri()
        if (uri != null) {
            return NdefContentType.URI to uri.toString()
        }
        if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT)) {
            val payload = record.payload
            if (payload.isNotEmpty()) {
                val status = payload[0].toInt() and 0xFF
                val isUtf16 = (status and 0x80) != 0
                val langCodeLen = status and 0x3F
                if (1 + langCodeLen <= payload.size) {
                    val charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
                    val text = String(payload, 1 + langCodeLen, payload.size - 1 - langCodeLen, charset)
                    return NdefContentType.TEXT to text
                }
            }
        }
        return if (record.payload.isNotEmpty()) {
            NdefContentType.TEXT to NdefType4Codec.bytesToHex(record.payload)
        } else {
            NdefContentType.NONE to ""
        }
    }
}
