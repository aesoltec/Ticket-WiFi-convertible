package com.example.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import com.example.data.repository.TicketRepository
import com.example.domain.model.PdfTemplate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val trashCount: Int = 0,
    val isBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class SettingsViewModel(private val repository: TicketRepository) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.userSettings,
        repository.totalTrashCount,
        isBusy,
        message,
        error,
    ) { settings, trashCount, busy, msg, err ->
        SettingsUiState(
            settings = settings,
            trashCount = trashCount,
            isBusy = busy,
            message = msg,
            error = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(),
    )

    fun setDefaultCurrency(currency: String) {
        viewModelScope.launch { repository.setDefaultCurrency(currency) }
    }

    fun setDefaultTemplate(template: PdfTemplate) {
        viewModelScope.launch { repository.setDefaultTemplate(template) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDuplicataDefault(enabled: Boolean) {
        viewModelScope.launch { repository.setDuplicataDefault(enabled) }
    }

    fun setShowPdfBrandFooter(enabled: Boolean) {
        viewModelScope.launch { repository.setShowPdfBrandFooter(enabled) }
    }

    fun setLowStockThreshold(threshold: Int) {
        viewModelScope.launch {
            repository.setLowStockThreshold(threshold.coerceIn(1, 5000))
            message.value = "Seuil d'alerte de stock mis à jour (${threshold.coerceIn(1, 5000)})."
        }
    }

    fun enablePin(pin: String) {
        if (!com.example.domain.security.PinSecurity.isValidPinFormat(pin)) {
            error.value = "Le code PIN doit contenir entre 4 et 8 chiffres."
            return
        }
        viewModelScope.launch {
            val salt = com.example.domain.security.PinSecurity.generateSaltHex()
            val hash = com.example.domain.security.PinSecurity.hashPin(pin, salt)
            repository.setPinCredentials(hash, salt)
            message.value = "Verrouillage par code PIN activé."
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            repository.clearPinCredentials()
            message.value = "Verrouillage par code PIN désactivé."
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportBackup(uri) }
                .onSuccess { stats ->
                    message.value = "Sauvegarde réussie : ${stats.wifiCount} Wi-Fi, ${stats.lotCount} lot(s), ${stats.ticketCount} ticket(s)."
                }
                .onFailure {
                    error.value = it.localizedMessage ?: "Échec de la sauvegarde JSON."
                }
            isBusy.value = false
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.restoreBackup(uri) }
                .onSuccess { stats ->
                    val backupNote = stats.safetyBackupFileName?.let { "\nSauvegarde de sécurité créée : $it" }.orEmpty()
                    message.value = "Restauration réussie : ${stats.wifiCount} Wi-Fi, ${stats.lotCount} lot(s), ${stats.ticketCount} ticket(s).$backupNote"
                }
                .onFailure {
                    error.value = it.localizedMessage ?: "Échec de la restauration JSON."
                }
            isBusy.value = false
        }
    }

    fun exportLotsCsv(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportLotsCsv(uri) }
                .onSuccess { stats ->
                    message.value = "Export CSV des lots réussi (${stats.rowCount} lot(s))."
                }
                .onFailure {
                    error.value = it.localizedMessage ?: "Échec de l'export CSV des lots."
                }
            isBusy.value = false
        }
    }

    fun exportPrintHistoryCsv(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportPrintHistoryCsv(uri) }
                .onSuccess { stats ->
                    message.value = "Export CSV de l'historique réussi (${stats.rowCount} impression(s))."
                }
                .onFailure {
                    error.value = it.localizedMessage ?: "Échec de l'export CSV de l'historique."
                }
            isBusy.value = false
        }
    }

    fun exportAllTicketsCsv(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportAllTicketsCsv(uri) }
                .onSuccess { stats ->
                    message.value = "Export CSV des tickets réussi (${stats.rowCount} ticket(s))."
                }
                .onFailure {
                    error.value = it.localizedMessage ?: "Échec de l'export CSV des tickets."
                }
            isBusy.value = false
        }
    }

    fun clearMessage() {
        message.value = null
        error.value = null
    }

    companion object {
        fun factory(repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(repository) as T
            }
        }
    }
}
