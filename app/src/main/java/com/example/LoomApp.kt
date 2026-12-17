package com.example

import android.app.Application
import com.example.data.card.CharacterCardCodec
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.remote.AiClient
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class LoomApp : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var cardCodec: CharacterCardCodec
        private set
    lateinit var aiClient: AiClient
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.build(this)
        settingsStore = SettingsStore(this)
        cardCodec = CharacterCardCodec(this)
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
        aiClient = AiClient(okHttp)
    }
}
