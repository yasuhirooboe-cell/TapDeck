package com.example.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import com.example.data.NdefContentType
import java.nio.charset.StandardCharsets

object NdefType4Codec {

    // NFC Forum Type 4 Tag Capability Container (E103)
    // Mapping v2.0, MLe=0x003B (59 bytes), MLc=0x0034 (52 bytes), NDEF TLV (E104, 1024 bytes, R/W=00/00)
    val CAPABILITY_CONTAINER: ByteArray = byteArrayOf(
        0x00, 0x0F, // CCLEN (15 bytes)
        0x20,       // Mapping Version 2.0
        0x00, 0x3B, // MLe (59 bytes)
        0x00, 0x34, // MLc (52 bytes)
        0x04,       // NDEF File Control TLV Tag
        0x06,       // Length
        0xE1.toByte(), 0x04, // NDEF File ID
        0x04, 0x00, // Max NDEF size (1024 bytes)
        0x00,       // Read access: always
        0x00        // Write access: always (or read-only 0xFF)
    )

    fun buildNdefFileBytes(type: NdefContentType, payload: String): ByteArray {
        val ndefMessageBytes = encodeNdefMessage(type, payload)
        val nlen = ndefMessageBytes.size
        return byteArrayOf(
            ((nlen ushr 8) and 0xFF).toByte(),
            (nlen and 0xFF).toByte()
        ) + ndefMessageBytes
    }

    fun encodeNdefMessage(type: NdefContentType, payload: String): ByteArray {
        val trimmed = payload.trim()
        if (type == NdefContentType.NONE || trimmed.isEmpty()) {
            return ByteArray(0)
        }
        return runCatching {
            val record = when (type) {
                NdefContentType.URI -> NdefRecord.createUri(trimmed)
                NdefContentType.TEXT -> NdefRecord.createTextRecord("ja", trimmed)
                NdefContentType.NONE -> return ByteArray(0)
            }
            NdefMessage(arrayOf(record)).toByteArray()
        }.getOrElse {
            encodeFallbackNdefBytes(type, trimmed)
        }
    }

    /**
     * Pure-Kotlin fallback encoder useful in JVM unit tests or edge cases.
     */
    fun encodeFallbackNdefBytes(type: NdefContentType, payload: String): ByteArray {
        val textBytes = payload.toByteArray(StandardCharsets.UTF_8)
        return when (type) {
            NdefContentType.URI -> {
                val (prefixCode, stripped) = matchUriPrefix(payload)
                val uriBytes = stripped.toByteArray(StandardCharsets.UTF_8)
                val fullPayload = byteArrayOf(prefixCode.toByte()) + uriBytes
                buildShortRecord(tnf = 0x01, typeBytes = byteArrayOf('U'.code.toByte()), payload = fullPayload)
            }
            NdefContentType.TEXT -> {
                val lang = "ja".toByteArray(StandardCharsets.US_ASCII)
                val statusByte = (lang.size and 0x3F).toByte()
                val fullPayload = byteArrayOf(statusByte) + lang + textBytes
                buildShortRecord(tnf = 0x01, typeBytes = byteArrayOf('T'.code.toByte()), payload = fullPayload)
            }
            NdefContentType.NONE -> ByteArray(0)
        }
    }

    private fun buildShortRecord(tnf: Int, typeBytes: ByteArray, payload: ByteArray): ByteArray {
        val header = (0x80 or 0x40 or 0x10 or (tnf and 0x07)).toByte() // MB=1, ME=1, SR=1
        return byteArrayOf(header, typeBytes.size.toByte(), payload.size.toByte()) + typeBytes + payload
    }

    private fun matchUriPrefix(uri: String): Pair<Int, String> {
        val prefixes = listOf(
            0x01 to "http://www.",
            0x02 to "https://www.",
            0x03 to "http://",
            0x04 to "https://",
            0x05 to "tel:",
            0x06 to "mailto:"
        )
        for ((code, prefix) in prefixes) {
            if (uri.startsWith(prefix, ignoreCase = true)) {
                return code to uri.substring(prefix.length)
            }
        }
        return 0x00 to uri
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(":", "").replace(" ", "").replace("-", "").trim()
        if (clean.isEmpty() || clean.length % 2 != 0) return ByteArray(0)
        return ByteArray(clean.length / 2) { index ->
            val i = index * 2
            clean.substring(i, i + 2).toIntOrNull(16)?.toByte() ?: 0
        }
    }

    fun bytesToHex(bytes: ByteArray, separator: String = " "): String {
        if (bytes.isEmpty()) return ""
        return bytes.joinToString(separator) { "%02X".format(it) }
    }

    fun normalizeUidHex(input: String): String {
        val clean = input.uppercase().replace(Regex("[^0-9A-F]"), "")
        if (clean.isEmpty()) return ""
        return clean.chunked(2).joinToString(":")
    }

    fun isValidHex(input: String, minBytes: Int = 1, maxBytes: Int = 64): Boolean {
        val clean = input.replace(Regex("[:\\s-]"), "")
        if (clean.length % 2 != 0) return false
        val byteLen = clean.length / 2
        if (byteLen < minBytes || byteLen > maxBytes) return false
        return clean.all { it in '0'..'9' || it in 'A'..'F' || it in 'a'..'f' }
    }
}
