package com.example

import android.app.Application
import com.example.data.NfcRepository
import com.example.data.TapDeckDatabase
import com.example.nfc.ActiveEmulationCache

class TapDeckApplication : Application() {
    val database: TapDeckDatabase by lazy { TapDeckDatabase.getInstance(this) }
    val repository: NfcRepository by lazy {
        NfcRepository(database.nfcCardDao(), database.apduLogDao())
    }

    override fun onCreate() {
        super.onCreate()
        ActiveEmulationCache.initialize(this)
    }
}
