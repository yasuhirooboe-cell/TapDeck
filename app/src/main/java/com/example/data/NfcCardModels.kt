package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class EmulationMode(val displayName: String, val badgeLabel: String) {
    STANDARD_HCE_NDEF("標準HCE (NDEF Type 4)", "HCE NDEF"),
    STANDARD_HCE_CUSTOM("標準HCE (カスタムISO-DEP)", "HCE APDU"),
    SHIZUKU_FIXED_UID("Shizuku 固定UID (Android 15+)", "SHIZUKU UID")
}

enum class NdefContentType(val label: String) {
    NONE("なし / UIDのみ"),
    URI("URL / URI"),
    TEXT("テキスト")
}

enum class CardColorPreset(val displayName: String) {
    MIDNIGHT_CYAN("ミッドナイトシアン"),
    EMERALD_PULSE("エメラルドパルス"),
    SUNSET_AMBER("サンセットアンバー"),
    CRIMSON_VELVET("クリムゾン"),
    TITANIUM_SLATE("チタニウム"),
    VIOLET_NEON("バイオレットネオン")
}

enum class ApduDirection {
    RX_COMMAND,
    TX_RESPONSE,
    SYSTEM_EVENT
}

@Entity(tableName = "nfc_cards")
data class NfcCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subtitle: String = "",
    val uidHex: String,
    val techList: String,
    val atqaHex: String = "",
    val sakHex: String = "",
    val emulationMode: EmulationMode = EmulationMode.STANDARD_HCE_NDEF,
    val ndefType: NdefContentType = NdefContentType.URI,
    val ndefPayload: String = "",
    val customAidHex: String = "F05441504445434B",
    val customResponseHex: String = "9000",
    val rawDumpHex: String = "",
    val colorPreset: CardColorPreset = CardColorPreset.MIDNIGHT_CYAN,
    val isActive: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "apdu_logs")
data class ApduLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardTitle: String,
    val direction: ApduDirection,
    val hexPayload: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)
