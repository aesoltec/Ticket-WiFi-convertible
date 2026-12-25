package com.example.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.WifiSummary
import com.example.data.repository.TicketRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val wifis: List<WifiSummary> = emptyList(),
    val totalLots: Int = 0,
    val totalTickets: Int = 0,
    val trashCount: Int = 0,
    val isLoading: Boolean = true,
)

class HomeViewModel(private val repository: TicketRepository) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.wifiSummaries,
        repository.totalTrashCount,
    ) { wifis, trashCount ->
        HomeUiState(
            wifis = wifis,
            totalLots = wifis.sumOf { it.lotCount },
            totalTickets = wifis.sumOf { it.ticketCount },
            trashCount = trashCount,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    fun moveWifiToTrash(wifiId: Long) {
        viewModelScope.launch {
            repository.moveWifiToTrash(wifiId)
        }
    }

    companion object {
        fun factory(repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(repository) as T
            }
        }
    }
}
