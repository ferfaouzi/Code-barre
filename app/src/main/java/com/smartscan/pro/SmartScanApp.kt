package com.smartscan.pro

import android.app.Application
import com.smartscan.pro.data.AppDatabase
import com.smartscan.pro.data.HistoryRepository
import com.smartscan.pro.data.SettingsRepository

class AppContainer(app: Application) {
    val database: AppDatabase by lazy { AppDatabase.create(app) }
    val history: HistoryRepository by lazy { HistoryRepository(database.history()) }
    val settings: SettingsRepository by lazy { SettingsRepository(app) }
}

class SmartScanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Application.container: AppContainer get() = (this as SmartScanApp).container
