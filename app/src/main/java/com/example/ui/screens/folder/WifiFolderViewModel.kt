package com.example.ui.screens.folder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LotWithWifi
import com.example.data.local.WifiEntity
import com.example.data.repository.TicketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WifiFolderUiState(
    val wifi: WifiEntity? = null,
    val lots: List<LotWithWifi> = emptyList(),
    val pdfAvailability: Map<Long, Boolean> = emptyMap(),
    val totalTickets: Int = 0,
    val message: String? = null,
    val error: String? = null,
    val isLoading: Boolean = true,
)

class WifiFolderViewModel(
    private val wifiId: Long,
    private val repository: TicketRepository,
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WifiFolderUiState> = combine(
        repository.observeWifiById(wifiId),
        repository.observeLotsForWifi(wifiId),
        messageFlow,
        errorFlow,
    ) { wifi, lots, message, error ->
        val availability = lots.associate { it.id to repository.pdfExists(it.pdfUri) }
        WifiFolderUiState(
            wifi = wifi,
            lots = lots,
            pdfAvailability = availability,
            totalTickets = lots.sumOf { it.ticketCount },
            message = message,
            error = error,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WifiFolderUiState(),
    )

    fun renameWifi(newName: String) {
        viewModelScope.launch {
            runCatching { repository.renameWifi(wifiId, newName) }
                .onSuccess { messageFlow.value = "Dossier renommé." }
                .onFailure { errorFlow.value = it.localizedMessage ?: "Erreur lors du renommage." }
        }
    }

    fun updateCustomization(
        contactPhone: String,
        instructions: String,
        hotspotUrl: String,
        logoPath: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.updateWifiCustomization(
                    wifiId = wifiId,
                    contactPhone = contactPhone,
                    instructions = instructions,
                    hotspotUrl = hotspotUrl,
                    logoPath = logoPath,
                )
            }
                .onSuccess { messageFlow.value = "Personnalisation enregistrée." }
                .onFailure { errorFlow.value = it.localizedMessage ?: "Erreur lors de l'enregistrement." }
        }
    }

    fun moveWifiToTrash(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.moveWifiToTrash(wifiId)
            onDone()
        }
    }

    fun moveLotToTrash(lotId: Long) {
        viewModelScope.launch {
            repository.moveLotToTrash(lotId)
            messageFlow.value = "Lot déplacé vers la corbeille (30 jours)."
        }
    }

    fun clearMessage() {
        messageFlow.value = null
        errorFlow.value = null
    }

    companion object {
        fun factory(wifiId: Long, repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WifiFolderViewModel(wifiId, repository) as T
            }
        }
    }
}
