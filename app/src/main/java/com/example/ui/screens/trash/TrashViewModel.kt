package com.example.ui.screens.trash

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

data class TrashUiState(
    val trashedWifis: List<WifiEntity> = emptyList(),
    val trashedLots: List<LotWithWifi> = emptyList(),
    val message: String? = null,
    val isLoading: Boolean = true,
) {
    val isEmpty: Boolean
        get() = trashedWifis.isEmpty() && trashedLots.isEmpty()
}

class TrashViewModel(private val repository: TicketRepository) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TrashUiState> = combine(
        repository.trashedWifis,
        repository.trashedLots,
        messageFlow,
    ) { wifis, lots, msg ->
        TrashUiState(
            trashedWifis = wifis,
            trashedLots = lots,
            message = msg,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TrashUiState(),
    )

    fun restoreWifi(wifiId: Long) {
        viewModelScope.launch {
            repository.restoreWifiFromTrash(wifiId)
            messageFlow.value = "Dossier Wi-Fi restauré."
        }
    }

    fun restoreLot(lotId: Long) {
        viewModelScope.launch {
            repository.restoreLotFromTrash(lotId)
            messageFlow.value = "Lot restauré."
        }
    }

    fun deleteWifiPermanently(wifiId: Long) {
        viewModelScope.launch {
            repository.deleteWifiPermanently(wifiId)
            messageFlow.value = "Dossier supprimé définitivement."
        }
    }

    fun deleteLotPermanently(lotId: Long) {
        viewModelScope.launch {
            repository.deleteLotPermanently(lotId)
            messageFlow.value = "Lot supprimé définitivement."
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            messageFlow.value = "Corbeille vidée."
        }
    }

    fun clearMessage() {
        messageFlow.value = null
    }

    companion object {
        fun factory(repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TrashViewModel(repository) as T
            }
        }
    }
}
