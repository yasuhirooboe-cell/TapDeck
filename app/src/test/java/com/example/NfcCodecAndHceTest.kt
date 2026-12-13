package com.example

import com.example.data.EmulationMode
import com.example.data.NdefContentType
import com.example.data.NfcCardEntity
import com.example.nfc.ActiveEmulationCache
import com.example.nfc.NdefType4Codec
import com.example.nfc.WalletHceService
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NfcCodecAndHceTest {

    @Test
    fun `uid normalization and validation handles 4 and 7 byte hex`() {
        assertEquals("04:A1:B2:C3", NdefType4Codec.normalizeUidHex("04a1b2c3"))
        assertTrue(NdefType4Codec.isValidHex("04:A1:B2:C3:D4:E5:F6", minBytes = 4, maxBytes = 10))
        assertFalse(NdefType4Codec.isValidHex("04A1", minBytes = 4, maxBytes = 10))
        assertFalse(NdefType4Codec.isValidHex("ZZZZ", minBytes = 1, maxBytes = 10))
    }

    @Test
    fun `type 4 hce service responds to ndef select and read binary`() {
        val card = NfcCardEntity(
            id = 1L,
            title = "Test URI",
            uidHex = "04:A1:B2:C3:D4:E5:F6",
            techList = "IsoDep, Ndef",
            emulationMode = EmulationMode.STANDARD_HCE_NDEF,
            ndefType = NdefContentType.URI,
            ndefPayload = "https://example.com",
            isActive = true
        )
        val service = WalletHceService().apply {
            activeCardProvider = { card }
        }

        // 1. SELECT NDEF Tag App (D2760000850101)
        val selectApp = NdefType4Codec.hexToBytes("00 A4 04 00 07 D2 76 00 00 85 01 01 00")
        assertArrayEquals(byteArrayOf(0x90.toByte(), 0x00), service.processCommandApdu(selectApp, null))

        // 2. SELECT CC File (E103)
        val selectCc = NdefType4Codec.hexToBytes("00 A4 00 0C 02 E1 03")
        assertArrayEquals(byteArrayOf(0x90.toByte(), 0x00), service.processCommandApdu(selectCc, null))

        // 3. READ BINARY CC (15 bytes)
        val readCc = NdefType4Codec.hexToBytes("00 B0 00 00 0F")
        val ccResp = service.processCommandApdu(readCc, null)
        assertEquals(17, ccResp.size)
        assertEquals(0x90.toByte(), ccResp[15])
        assertEquals(0x00.toByte(), ccResp[16])

        // 4. SELECT NDEF File (E104)
        val selectNdef = NdefType4Codec.hexToBytes("00 A4 00 0C 02 E1 04")
        assertArrayEquals(byteArrayOf(0x90.toByte(), 0x00), service.processCommandApdu(selectNdef, null))

        // 5. READ BINARY NLEN (2 bytes)
        val readNlen = NdefType4Codec.hexToBytes("00 B0 00 00 02")
        val nlenResp = service.processCommandApdu(readNlen, null)
        assertEquals(4, nlenResp.size)
        val nlen = ((nlenResp[0].toInt() and 0xFF) shl 8) or (nlenResp[1].toInt() and 0xFF)
        assertTrue(nlen > 0)

        ActiveEmulationCache.updateImmediate(null)
    }
}
