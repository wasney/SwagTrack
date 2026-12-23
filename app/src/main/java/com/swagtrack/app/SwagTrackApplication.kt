package com.swagtrack.app

import android.app.Application
import com.swagtrack.app.data.local.SettingsStore
import com.swagtrack.app.data.local.SwagTrackDatabase
import com.swagtrack.app.data.repository.SwagRepository
import com.swagtrack.app.parser.PdfOrderExtractor
import com.swagtrack.app.sync.GoogleSheetsSyncManager

class SwagTrackApplication : Application() {
    lateinit var database: SwagTrackDatabase
        private set
    lateinit var repository: SwagRepository
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var syncManager: GoogleSheetsSyncManager
        private set

    override fun onCreate() {
        super.onCreate()
        PdfOrderExtractor.ensureInitialized(this)
        database = SwagTrackDatabase.getInstance(this)
        repository = SwagRepository(database)
        settingsStore = SettingsStore(this)
        syncManager = GoogleSheetsSyncManager(this, database, settingsStore)
    }
}
