package com.example.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LotWithWifi
import com.example.data.local.TicketSearchResult
import com.example.data.local.TicketStatus
import com.example.data.local.WifiEntity
import com.example.data.repository.TicketRepository
import com.example.domain.model.PeriodFilter
import com.example.domain.model.SearchFilters
import com.example.domain.model.SortOption
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val filters: SearchFilters = SearchFilters(),
    val wifis: List<WifiEntity> = emptyList(),
    val durations: List<String> = emptyList(),
    val prices: List<String> = emptyList(),
    val ticketResults: List<TicketSearchResult> = emptyList(),
    val totalTicketCount: Int = 0,
    val lotResults: List<LotWithWifi> = emptyList(),
    val isLoading: Boolean = true,
) {
    val hasMoreTickets: Boolean get() = ticketResults.size < totalTicketCount
}

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(private val repository: TicketRepository) : ViewModel() {

    private val filtersFlow = MutableStateFlow(SearchFilters())
    private val limitFlow = MutableStateFlow(PAGE_SIZE)

    private fun dateBounds(filters: SearchFilters): Pair<Long?, Long?> {
        val now = System.currentTimeMillis()
        return when (filters.period) {
            PeriodFilter.ALL -> null to null
            PeriodFilter.TODAY -> FormatUtils.startOfDayMillis(now) to FormatUtils.endOfDayMillis(now)
            PeriodFilter.LAST_7_DAYS -> (FormatUtils.startOfDayMillis(now) - 6L * 24L * 60L * 60L * 1000L) to FormatUtils.endOfDayMillis(now)
            PeriodFilter.THIS_MONTH -> FormatUtils.startOfMonthMillis(now) to FormatUtils.endOfDayMillis(now)
            PeriodFilter.CUSTOM -> {
                val start = filters.customStartMillis?.let { FormatUtils.startOfDayMillis(it) }
                val end = filters.customEndMillis?.let { FormatUtils.endOfDayMillis(it) }
                start to end
            }
        }
    }

    private val ticketResultsFlow = combine(filtersFlow, limitFlow) { f, limit -> f to limit }
        .flatMapLatest { (f, limit) ->
            val (fromMs, toMs) = dateBounds(f)
            repository.searchTickets(
                query = f.query,
                wifiId = f.wifiId,
                duration = f.duration,
                price = f.price,
                status = f.status,
                fromMillis = fromMs,
                toMillis = toMs,
                limit = limit,
                offset = 0,
            )
        }

    private val ticketCountFlow = filtersFlow.flatMapLatest { f ->
        val (fromMs, toMs) = dateBounds(f)
        repository.countSearchTickets(
            query = f.query,
            wifiId = f.wifiId,
            duration = f.duration,
            price = f.price,
            status = f.status,
            fromMillis = fromMs,
            toMillis = toMs,
        )
    }

    val uiState: StateFlow<SearchUiState> = combine(
        filtersFlow,
        repository.activeWifis,
        repository.distinctDurations,
        repository.distinctPrices,
        combine(ticketResultsFlow, ticketCountFlow, repository.allActiveLots) { tickets, total, lots ->
            Triple(tickets, total, lots)
        },
    ) { filters, wifis, durations, prices, (rawTickets, totalTickets, allLots) ->
        val (fromMs, toMs) = dateBounds(filters)
        val q = filters.query.trim().lowercase()

        val sortedTickets = when (filters.sort) {
            SortOption.DATE_DESC -> rawTickets.sortedWith(compareByDescending<TicketSearchResult> { it.createdAt }.thenBy { it.number })
            SortOption.DATE_ASC -> rawTickets.sortedWith(compareBy<TicketSearchResult> { it.createdAt }.thenBy { it.number })
            SortOption.NAME_ASC -> rawTickets.sortedWith(compareBy<TicketSearchResult> { it.wifiName.lowercase() }.thenBy { it.number })
            SortOption.NAME_DESC -> rawTickets.sortedWith(compareByDescending<TicketSearchResult> { it.wifiName.lowercase() }.thenBy { it.number })
            SortOption.QTY_DESC -> rawTickets.sortedWith(compareByDescending<TicketSearchResult> { it.ticketCount }.thenBy { it.number })
            SortOption.QTY_ASC -> rawTickets.sortedWith(compareBy<TicketSearchResult> { it.ticketCount }.thenBy { it.number })
        }

        val matchingLotIdsFromTickets = rawTickets.map { it.lotId }.toSet()
        val filteredLots = allLots.filter { lot ->
            val matchQuery = q.isEmpty() ||
                lot.wifiName.lowercase().contains(q) ||
                lot.name.lowercase().contains(q) ||
                lot.id in matchingLotIdsFromTickets
            val matchWifi = filters.wifiId == null || lot.wifiId == filters.wifiId
            val matchDur = filters.duration == null || lot.duration == filters.duration
            val matchPrice = filters.price == null || lot.price == filters.price
            val matchDate = (fromMs == null || lot.createdAt >= fromMs) && (toMs == null || lot.createdAt <= toMs)
            val matchStatus = filters.status == null || lot.id in matchingLotIdsFromTickets
            matchQuery && matchWifi && matchDur && matchPrice && matchDate && matchStatus
        }

        val sortedLots = when (filters.sort) {
            SortOption.DATE_DESC -> filteredLots.sortedByDescending { it.createdAt }
            SortOption.DATE_ASC -> filteredLots.sortedBy { it.createdAt }
            SortOption.NAME_ASC -> filteredLots.sortedWith(compareBy({ it.wifiName.lowercase() }, { it.name.lowercase() }))
            SortOption.NAME_DESC -> filteredLots.sortedWith(compareByDescending<LotWithWifi> { it.wifiName.lowercase() }.thenByDescending { it.name.lowercase() })
            SortOption.QTY_DESC -> filteredLots.sortedByDescending { it.ticketCount }
            SortOption.QTY_ASC -> filteredLots.sortedBy { it.ticketCount }
        }

        SearchUiState(
            filters = filters,
            wifis = wifis,
            durations = durations.filter { it.isNotBlank() },
            prices = prices.filter { it.isNotBlank() },
            ticketResults = sortedTickets,
            totalTicketCount = totalTickets,
            lotResults = sortedLots,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SearchUiState(),
    )

    private fun resetPagination() {
        limitFlow.value = PAGE_SIZE
    }

    fun loadMoreTickets() {
        limitFlow.update { it + PAGE_SIZE }
    }

    fun setQuery(query: String) {
        resetPagination()
        filtersFlow.update { it.copy(query = query) }
    }

    fun setWifi(wifiId: Long?) {
        resetPagination()
        filtersFlow.update { it.copy(wifiId = wifiId) }
    }

    fun setPeriod(period: PeriodFilter) {
        resetPagination()
        filtersFlow.update { it.copy(period = period) }
    }

    fun setCustomDateRange(startMillis: Long?, endMillis: Long?) {
        resetPagination()
        filtersFlow.update { it.copy(period = PeriodFilter.CUSTOM, customStartMillis = startMillis, customEndMillis = endMillis) }
    }

    fun setDuration(duration: String?) {
        resetPagination()
        filtersFlow.update { it.copy(duration = duration) }
    }

    fun setPrice(price: String?) {
        resetPagination()
        filtersFlow.update { it.copy(price = price) }
    }

    fun setStatus(status: TicketStatus?) {
        resetPagination()
        filtersFlow.update { it.copy(status = status) }
    }

    fun setSort(sort: SortOption) = filtersFlow.update { it.copy(sort = sort) }

    fun clearFilters() {
        resetPagination()
        filtersFlow.update { SearchFilters(query = it.query) }
    }

    fun updateTicketStatus(ticketId: Long, status: TicketStatus) {
        viewModelScope.launch {
            repository.updateTicketStatus(ticketId, status)
        }
    }

    companion object {
        const val PAGE_SIZE = 50

        fun factory(repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SearchViewModel(repository) as T
            }
        }
    }
}
