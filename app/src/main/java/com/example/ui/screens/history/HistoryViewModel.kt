package com.example.ui.screens.history

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LotWithWifi
import com.example.data.local.PrintHistoryWithLot
import com.example.data.local.TicketSearchResult
import com.example.data.local.TicketStatus
import com.example.data.repository.TicketRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val query: String = "",
    val printHistory: List<PrintHistoryWithLot> = emptyList(),
    val lots: List<LotWithWifi> = emptyList(),
    val legacyPrintedLots: List<LotWithWifi> = emptyList(),
    val matchingTickets: List<TicketSearchResult> = emptyList(),
    val isExporting: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val isLoading: Boolean = true,
) {
    val totalPrintRecords: Int
        get() = printHistory.size
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val repository: TicketRepository) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val isExportingFlow = MutableStateFlow(false)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val matchingTicketsFlow = queryFlow.flatMapLatest { raw ->
        val trimmed = raw.trim()
        repository.searchTickets(
            query = trimmed,
            wifiId = null,
            duration = null,
            price = null,
            status = null,
            fromMillis = null,
            toMillis = null,
        )
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        queryFlow,
        repository.printHistory,
        repository.allActiveLots,
        matchingTicketsFlow,
        combine(isExportingFlow, messageFlow, errorFlow) { exp, msg, err -> Triple(exp, msg, err) },
    ) { query, allHistory, allLots, tickets, (exporting, msg, err) ->
        val q = query.trim().lowercase()

        val filteredHistory = if (q.isEmpty()) {
            allHistory
        } else {
            val matchingLotIds = tickets.map { it.lotId }.toSet()
            allHistory.filter { entry ->
                entry.wifiName.lowercase().contains(q) ||
                    entry.lotName.lowercase().contains(q) ||
                    entry.label.lowercase().contains(q) ||
                    entry.ticketNumbersSummary.lowercase().contains(q) ||
                    entry.lotId in matchingLotIds
            }
        }

        val filteredLots = if (q.isEmpty()) {
            allLots
        } else {
            val matchingLotIds = tickets.map { it.lotId }.toSet()
            allLots.filter { lot ->
                lot.wifiName.lowercase().contains(q) ||
                    lot.name.lowercase().contains(q) ||
                    lot.duration.lowercase().contains(q) ||
                    lot.id in matchingLotIds
            }
        }

        val lotIdsWithExplicitHistory = allHistory.map { it.lotId }.toSet()
        val legacyPrinted = filteredLots.filter { it.printCount > 0 && it.id !in lotIdsWithExplicitHistory }

        val instantTickets = if (q.isEmpty()) emptyList() else tickets

        HistoryUiState(
            query = query,
            printHistory = filteredHistory,
            lots = filteredLots,
            legacyPrintedLots = legacyPrinted,
            matchingTickets = instantTickets,
            isExporting = exporting,
            message = msg,
            error = err,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState(),
    )

    fun setQuery(value: String) {
        queryFlow.value = value
    }

    fun updateTicketStatus(ticketId: Long, status: TicketStatus) {
        viewModelScope.launch {
            repository.updateTicketStatus(ticketId, status)
        }
    }

    fun exportLotsCsv(uri: Uri) {
        viewModelScope.launch {
            isExportingFlow.value = true
            runCatching { repository.exportLotsCsv(uri) }
                .onSuccess { stats ->
                    messageFlow.value = "Export CSV des lots réussi (${stats.rowCount} lot(s))."
                }
                .onFailure {
                    errorFlow.value = it.localizedMessage ?: "Échec de l'export CSV des lots."
                }
            isExportingFlow.value = false
        }
    }

    fun exportPrintHistoryCsv(uri: Uri) {
        viewModelScope.launch {
            isExportingFlow.value = true
            runCatching { repository.exportPrintHistoryCsv(uri) }
                .onSuccess { stats ->
                    messageFlow.value = "Export CSV de l'historique réussi (${stats.rowCount} impression(s))."
                }
                .onFailure {
                    errorFlow.value = it.localizedMessage ?: "Échec de l'export CSV de l'historique."
                }
            isExportingFlow.value = false
        }
    }

    fun exportAllTicketsCsv(uri: Uri) {
        viewModelScope.launch {
            isExportingFlow.value = true
            runCatching { repository.exportAllTicketsCsv(uri) }
                .onSuccess { stats ->
                    messageFlow.value = "Export CSV des tickets réussi (${stats.rowCount} ticket(s))."
                }
                .onFailure {
                    errorFlow.value = it.localizedMessage ?: "Échec de l'export CSV des tickets."
                }
            isExportingFlow.value = false
        }
    }

    fun clearMessage() {
        messageFlow.value = null
        errorFlow.value = null
    }

    companion object {
        fun factory(repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HistoryViewModel(repository) as T
            }
        }
    }
}
