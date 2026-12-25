package com.example.ui.screens.dashboard

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LotWithWifi
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.repository.TicketRepository
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StockBreakdownRow(
    val wifiId: Long,
    val wifiName: String,
    val duration: String,
    val currency: String,
    val availableCount: Int,
    val printedCount: Int,
    val soldCount: Int,
    val cancelledCount: Int,
    val isLowStock: Boolean,
) {
    val remainingCount: Int get() = availableCount + printedCount
}

data class RevenueSummary(
    val todaySoldCount: Int = 0,
    val todayRevenueByCurrency: Map<String, Double> = emptyMap(),
    val weekSoldCount: Int = 0,
    val weekRevenueByCurrency: Map<String, Double> = emptyMap(),
    val monthSoldCount: Int = 0,
    val monthRevenueByCurrency: Map<String, Double> = emptyMap(),
    val totalSoldCount: Int = 0,
    val totalRevenueByCurrency: Map<String, Double> = emptyMap(),
)

data class DashboardUiState(
    val totalWifis: Int = 0,
    val totalLots: Int = 0,
    val totalRemaining: Int = 0,
    val totalSold: Int = 0,
    val totalCancelled: Int = 0,
    val lowStockThreshold: Int = 20,
    val stockRows: List<StockBreakdownRow> = emptyList(),
    val lowStockRows: List<StockBreakdownRow> = emptyList(),
    val revenue: RevenueSummary = RevenueSummary(),
    val lastBackupAt: Long = 0L,
    val isBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val isLoading: Boolean = true,
)

class DashboardViewModel(private val repository: TicketRepository) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.allActiveLots,
        repository.allActiveTickets,
        repository.userSettings,
        combine(isBusy, message, error) { b, m, e -> Triple(b, m, e) },
    ) { lots, tickets, settings, (busy, msg, err) ->
        computeDashboard(
            lots = lots,
            tickets = tickets,
            lowStockThreshold = settings.lowStockThreshold,
            lastBackupAt = settings.lastBackupAt,
            isBusy = busy,
            message = msg,
            error = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(),
    )

    fun exportLotsCsv(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportLotsCsv(uri) }
                .onSuccess { stats -> message.value = "Export CSV des lots réussi (${stats.rowCount} lot(s))." }
                .onFailure { error.value = it.localizedMessage ?: "Échec de l'export CSV des lots." }
            isBusy.value = false
        }
    }

    fun exportAllTicketsCsv(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportAllTicketsCsv(uri) }
                .onSuccess { stats -> message.value = "Export CSV des tickets réussi (${stats.rowCount} ticket(s))." }
                .onFailure { error.value = it.localizedMessage ?: "Échec de l'export CSV des tickets." }
            isBusy.value = false
        }
    }

    fun exportPrintHistoryCsv(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching { repository.exportPrintHistoryCsv(uri) }
                .onSuccess { stats -> message.value = "Export CSV de l'historique réussi (${stats.rowCount} impression(s))." }
                .onFailure { error.value = it.localizedMessage ?: "Échec de l'export CSV de l'historique." }
            isBusy.value = false
        }
    }

    fun clearMessage() {
        message.value = null
        error.value = null
    }

    companion object {
        internal fun computeDashboard(
            lots: List<LotWithWifi>,
            tickets: List<TicketEntity>,
            lowStockThreshold: Int,
            lastBackupAt: Long,
            nowMillis: Long = System.currentTimeMillis(),
            isBusy: Boolean = false,
            message: String? = null,
            error: String? = null,
        ): DashboardUiState {
            val lotMap = lots.associateBy { it.id }
            val startOfToday = FormatUtils.startOfDayMillis(nowMillis)
            val startOfWeek = startOfToday - 6L * 24L * 60L * 60L * 1000L
            val startOfMonth = FormatUtils.startOfMonthMillis(nowMillis)

            val grouped = mutableMapOf<Triple<Long, String, String>, MutableList<TicketEntity>>()
            val wifiNameById = mutableMapOf<Long, String>()

            val todayRev = mutableMapOf<String, Double>()
            val weekRev = mutableMapOf<String, Double>()
            val monthRev = mutableMapOf<String, Double>()
            val totalRev = mutableMapOf<String, Double>()
            var todaySold = 0
            var weekSold = 0
            var monthSold = 0
            var totalSold = 0
            var totalRemaining = 0
            var totalCancelled = 0

            tickets.forEach { t ->
                val lot = lotMap[t.lotId] ?: return@forEach
                wifiNameById[lot.wifiId] = lot.wifiName
                val durKey = lot.duration.ifBlank { "Sans durée" }
                val curKey = lot.currency.ifBlank { "CFA" }
                grouped.getOrPut(Triple(lot.wifiId, durKey, curKey)) { mutableListOf() }.add(t)

                when (t.status) {
                    TicketStatus.DISPONIBLE, TicketStatus.IMPRIME -> totalRemaining++
                    TicketStatus.ANNULE -> totalCancelled++
                    TicketStatus.VENDU -> {
                        totalSold++
                        val amount = lot.priceValue
                        totalRev[curKey] = (totalRev[curKey] ?: 0.0) + amount
                        val saleTs = t.soldAt
                        if (saleTs != null) {
                            if (saleTs >= startOfToday) {
                                todaySold++
                                todayRev[curKey] = (todayRev[curKey] ?: 0.0) + amount
                            }
                            if (saleTs >= startOfWeek) {
                                weekSold++
                                weekRev[curKey] = (weekRev[curKey] ?: 0.0) + amount
                            }
                            if (saleTs >= startOfMonth) {
                                monthSold++
                                monthRev[curKey] = (monthRev[curKey] ?: 0.0) + amount
                            }
                        }
                    }
                }
            }

            val stockRows = grouped.entries.map { (key, list) ->
                val avail = list.count { it.status == TicketStatus.DISPONIBLE }
                val printed = list.count { it.status == TicketStatus.IMPRIME }
                val sold = list.count { it.status == TicketStatus.VENDU }
                val cancelled = list.count { it.status == TicketStatus.ANNULE }
                val remaining = avail + printed
                StockBreakdownRow(
                    wifiId = key.first,
                    wifiName = wifiNameById[key.first].orEmpty(),
                    duration = key.second,
                    currency = key.third,
                    availableCount = avail,
                    printedCount = printed,
                    soldCount = sold,
                    cancelledCount = cancelled,
                    isLowStock = remaining <= lowStockThreshold,
                )
            }.sortedWith(compareBy<StockBreakdownRow> { it.remainingCount }.thenBy { it.wifiName.lowercase() })

            return DashboardUiState(
                totalWifis = lots.map { it.wifiId }.distinct().size,
                totalLots = lots.size,
                totalRemaining = totalRemaining,
                totalSold = totalSold,
                totalCancelled = totalCancelled,
                lowStockThreshold = lowStockThreshold,
                stockRows = stockRows,
                lowStockRows = stockRows.filter { it.isLowStock },
                revenue = RevenueSummary(
                    todaySoldCount = todaySold,
                    todayRevenueByCurrency = todayRev,
                    weekSoldCount = weekSold,
                    weekRevenueByCurrency = weekRev,
                    monthSoldCount = monthSold,
                    monthRevenueByCurrency = monthRev,
                    totalSoldCount = totalSold,
                    totalRevenueByCurrency = totalRev,
                ),
                lastBackupAt = lastBackupAt,
                isBusy = isBusy,
                message = message,
                error = error,
                isLoading = false,
            )
        }

        fun factory(repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DashboardViewModel(repository) as T
            }
        }
    }
}
