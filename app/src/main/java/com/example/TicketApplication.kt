package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.TicketRepository
import com.example.domain.backup.BackupManager
import com.example.domain.export.CsvExporter
import com.example.domain.pdf.TicketPdfGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(application) }
    val preferences: PreferencesManager by lazy { PreferencesManager(application) }
    val pdfGenerator: TicketPdfGenerator by lazy { TicketPdfGenerator(application) }
    val backupManager: BackupManager by lazy { BackupManager(application) }
    val csvExporter: CsvExporter by lazy { CsvExporter(application) }
    val repository: TicketRepository by lazy {
        TicketRepository(
            context = application,
            dao = database.ticketDao(),
            preferences = preferences,
            pdfGenerator = pdfGenerator,
            backupManager = backupManager,
            csvExporter = csvExporter,
        )
    }
}

class TicketApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Automatically purge items that spent more than 30 days in Trash
        appScope.launch {
            runCatching { container.repository.purgeExpiredTrash() }
        }
    }
}
