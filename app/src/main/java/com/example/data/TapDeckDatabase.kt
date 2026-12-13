package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class TapDeckConverters {
    @TypeConverter
    fun fromEmulationMode(value: EmulationMode): String = value.name

    @TypeConverter
    fun toEmulationMode(value: String): EmulationMode =
        runCatching { EmulationMode.valueOf(value) }.getOrDefault(EmulationMode.STANDARD_HCE_NDEF)

    @TypeConverter
    fun fromNdefType(value: NdefContentType): String = value.name

    @TypeConverter
    fun toNdefType(value: String): NdefContentType =
        runCatching { NdefContentType.valueOf(value) }.getOrDefault(NdefContentType.NONE)

    @TypeConverter
    fun fromColorPreset(value: CardColorPreset): String = value.name

    @TypeConverter
    fun toColorPreset(value: String): CardColorPreset =
        runCatching { CardColorPreset.valueOf(value) }.getOrDefault(CardColorPreset.MIDNIGHT_CYAN)

    @TypeConverter
    fun fromApduDirection(value: ApduDirection): String = value.name

    @TypeConverter
    fun toApduDirection(value: String): ApduDirection =
        runCatching { ApduDirection.valueOf(value) }.getOrDefault(ApduDirection.SYSTEM_EVENT)
}

@Database(
    entities = [NfcCardEntity::class, ApduLogEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(TapDeckConverters::class)
abstract class TapDeckDatabase : RoomDatabase() {
    abstract fun nfcCardDao(): NfcCardDao
    abstract fun apduLogDao(): ApduLogDao

    companion object {
        @Volatile
        private var INSTANCE: TapDeckDatabase? = null

        fun getInstance(context: Context): TapDeckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TapDeckDatabase::class.java,
                    "tapdeck_nfc.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
