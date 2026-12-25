package com.example.ui.screens.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LotWithWifi
import com.example.data.local.StatusCount
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.repository.TicketRepository
import com.example.domain.model.PdfTemplate
import com.example.domain.pdf.PdfProgress
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReprintScope(val labelFr: String) {
    ALL("Tout le lot"),
    SINGLE_PAGE("Une page"),
    RANGE("Plage (ex. 12 à 40)"),
    SELECTION("Sélection manuelle"),
}

data class LotDetailUiState(
    val lot: LotWithWifi? = null,
    val tickets: List<TicketEntity> = emptyList(),
    val statusCounts: Map<TicketStatus, Int> = emptyMap(),
    val pdfExists: Boolean = false,
    val pdfRefreshKey: Long = 0L,
    val duplicataDefault: Boolean = true,
    val selectedTicketIds: Set<Long> = emptySet(),
    val isGenerating: Boolean = false,
    val pdfProgress: PdfProgress? = null,
    val message: String? = null,
    val error: String? = null,
    val isLoading: Boolean = true,
) {
    val template: PdfTemplate
        get() = PdfTemplate.fromKey(lot?.templateKey)

    val totalPages: Int
        get() = template.pageCount(tickets.size)
}

class LotDetailViewModel(
    private val lotId: Long,
    private val repository: TicketRepository,
) : ViewModel() {

    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val refreshKey = MutableStateFlow(System.currentTimeMillis())
    private val isGenerating = MutableStateFlow(false)
    private val progressFlow = MutableStateFlow<PdfProgress?>(null)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private var activeJob: Job? = null

    val uiState: StateFlow<LotDetailUiState> = combine(
        repository.observeLotWithWifi(lotId),
        repository.observeTicketsForLot(lotId),
        repository.observeTicketStatusCounts(lotId),
        repository.userSettings,
        combine(selectedIds, refreshKey, isGenerating, progressFlow, messageFlow) { sel, rk, gen, prog, msg ->
            listOf(sel, rk, gen, prog, msg)
        },
        errorFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val lot = values[0] as LotWithWifi?
        @Suppress("UNCHECKED_CAST")
        val tickets = values[1] as List<TicketEntity>
        @Suppress("UNCHECKED_CAST")
        val counts = values[2] as List<StatusCount>
        val settings = values[3] as com.example.data.local.UserSettings
        @Suppress("UNCHECKED_CAST")
        val extras = values[4] as List<Any?>
        val error = values[5] as String?

        @Suppress("UNCHECKED_CAST")
        val sel = extras[0] as Set<Long>
        val rk = extras[1] as Long
        val gen = extras[2] as Boolean
        val prog = extras[3] as PdfProgress?
        val msg = extras[4] as String?

        val countMap = TicketStatus.entries.associateWith { st ->
            counts.firstOrNull { it.status == st }?.count ?: 0
        }

        LotDetailUiState(
            lot = lot,
            tickets = tickets,
            statusCounts = countMap,
            pdfExists = repository.pdfExists(lot?.pdfUri),
            pdfRefreshKey = rk,
            duplicataDefault = settings.duplicataDefault,
            selectedTicketIds = sel,
            isGenerating = gen,
            pdfProgress = prog,
            message = msg,
            error = error,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LotDetailUiState(),
    )

    fun toggleTicketSelection(ticketId: Long) {
        val current = selectedIds.value.toMutableSet()
        if (!current.add(ticketId)) current.remove(ticketId)
        selectedIds.value = current
    }

    fun selectAllTickets() {
        selectedIds.value = uiState.value.tickets.map { it.id }.toSet()
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun updateTicketStatus(ticketId: Long, status: TicketStatus) {
        viewModelScope.launch {
            repository.updateTicketStatus(ticketId, status)
        }
    }

    fun updateSelectedTicketsStatus(status: TicketStatus) {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.updateTicketsStatus(ids, status)
            selectedIds.value = emptySet()
            messageFlow.value = "${ids.size} ticket(s) marqué(s) « ${status.labelFr} »."
        }
    }

    fun updateNote(note: String) {
        viewModelScope.launch {
            repository.updateLotNote(lotId, note)
            messageFlow.value = "Note enregistrée."
        }
    }

    fun regeneratePdf(templateOverride: PdfTemplate? = null) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            isGenerating.value = true
            progressFlow.value = null
            try {
                val res = repository.regenerateLotPdf(
                    lotId = lotId,
                    templateOverride = templateOverride,
                    onProgress = { progressFlow.value = it },
                )
                refreshKey.value = System.currentTimeMillis()
                messageFlow.value = "PDF généré (${res.pageCount} page(s)) : ${res.fileName}"
            } catch (_: CancellationException) {
                messageFlow.value = "Génération interrompue."
            } catch (e: Exception) {
                errorFlow.value = e.localizedMessage ?: "Erreur lors de la régénération du PDF."
            } finally {
                isGenerating.value = false
                progressFlow.value = null
            }
        }
    }

    fun recordMainPrint() {
        viewModelScope.launch {
            repository.recordPrint(lotId, null)
            messageFlow.value = "Impression enregistrée."
        }
    }

    fun computeTicketsForReprint(
        scope: ReprintScope,
        singlePageNumber: Int,
        rangeText: String,
    ): List<TicketEntity> {
        val state = uiState.value
        val all = state.tickets
        return when (scope) {
            ReprintScope.ALL -> all
            ReprintScope.SINGLE_PAGE -> {
                val range = state.template.ticketsOnPage(all.size, (singlePageNumber - 1).coerceAtLeast(0))
                if (range != null) all.slice(range) else emptyList()
            }
            ReprintScope.RANGE -> {
                val nums = FormatUtils.parseNumberRange(rangeText)
                all.filter { it.number in nums }
            }
            ReprintScope.SELECTION -> {
                all.filter { it.id in state.selectedTicketIds }
            }
        }
    }

    fun generateReprintPdf(
        tickets: List<TicketEntity>,
        isDuplicata: Boolean,
        labelSuffix: String,
        onReady: (uri: Uri, fileName: String, ticketIds: List<Long>) -> Unit,
    ) {
        if (tickets.isEmpty()) {
            errorFlow.value = "Aucun ticket correspondant à cette sélection."
            return
        }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            isGenerating.value = true
            progressFlow.value = null
            try {
                val res = repository.generateReprintPdf(
                    lotId = lotId,
                    selectedTickets = tickets,
                    isDuplicata = isDuplicata,
                    labelSuffix = labelSuffix,
                    onProgress = { progressFlow.value = it },
                )
                onReady(res.uri, res.fileName, tickets.map { it.id })
            } catch (_: CancellationException) {
                messageFlow.value = "Réimpression annulée."
            } catch (e: Exception) {
                errorFlow.value = e.localizedMessage ?: "Erreur lors de la préparation de la réimpression."
            } finally {
                isGenerating.value = false
                progressFlow.value = null
            }
        }
    }

    fun recordReprint(ticketIds: List<Long>) {
        viewModelScope.launch {
            repository.recordPrint(lotId, ticketIds)
            messageFlow.value = "Réimpression enregistrée (${ticketIds.size} ticket(s))."
        }
    }

    fun cancelGeneration() {
        activeJob?.cancel()
    }

    fun moveLotToTrash(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.moveLotToTrash(lotId)
            onDone()
        }
    }

    fun clearMessage() {
        messageFlow.value = null
        errorFlow.value = null
    }

    companion object {
        fun factory(lotId: Long, repository: TicketRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LotDetailViewModel(lotId, repository) as T
            }
        }
    }
}
