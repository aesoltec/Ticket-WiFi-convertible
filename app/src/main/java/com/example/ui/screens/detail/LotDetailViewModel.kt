package com.example.ui.screens.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LotWithWifi
import com.example.data.local.StatusCount
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.data.local.UserSettings
import com.example.data.repository.TicketRepository
import com.example.domain.model.PdfTemplate
import com.example.domain.pdf.PdfProgress
import com.example.domain.pdf.PrintPolicy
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

    val mainPrintableTickets: List<TicketEntity>
        get() = PrintPolicy.selectTicketsForMainPrint(tickets)

    val isMainPrintReprint: Boolean
        get() = PrintPolicy.isReprintForLot(lot?.printCount ?: 0)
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
    private var pendingPrintIsDuplicata: Boolean = false
    private var pendingPrintLabel: String = "Impression principale"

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
        val settings = values[3] as UserSettings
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
            if (status == TicketStatus.VENDU) {
                repository.markTicketsSold(ids, soldBy = "")
            } else {
                repository.updateTicketsStatus(ids, status)
            }
            selectedIds.value = emptySet()
            messageFlow.value = "${ids.size} ticket(s) marqué(s) « ${status.labelFr} »."
        }
    }

    fun quickSellRange(rangeText: String, soldBy: String) {
        val nums = FormatUtils.parseNumberRange(rangeText)
        if (nums.isEmpty()) {
            errorFlow.value = "Plage invalide. Exemple : 1 à 20 ou 5, 8, 12."
            return
        }
        val targets = uiState.value.tickets.filter { it.number in nums && it.status != TicketStatus.ANNULE }
        if (targets.isEmpty()) {
            errorFlow.value = "Aucun ticket vendable dans cette plage (tickets introuvables ou annulés)."
            return
        }
        viewModelScope.launch {
            repository.markTicketsSold(
                ticketIds = targets.map { it.id },
                soldBy = soldBy,
                soldAt = System.currentTimeMillis(),
            )
            messageFlow.value = "${targets.size} ticket(s) marqué(s) Vendu."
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

    /**
     * Prepares the main Print action:
     * - Excludes VENDU and ANNULE tickets strictly.
     * - Marks DUPLICATA automatically when lot.printCount > 0.
     * - Reuses existing PDF only on first print when no tickets were excluded and the PDF exists.
     */
    fun prepareMainPrint(
        onReady: (uri: Uri, fileName: String, ticketIds: List<Long>) -> Unit,
    ) {
        val state = uiState.value
        val lot = state.lot ?: return
        val printable = PrintPolicy.selectTicketsForMainPrint(state.tickets)
        if (printable.isEmpty()) {
            errorFlow.value = "Aucun ticket imprimable : tous les tickets sont vendus ou annulés."
            return
        }

        val shouldMarkDuplicata = PrintPolicy.shouldMarkMainPrintDuplicata(
            printCount = lot.printCount,
            duplicataOptionEnabled = state.duplicataDefault,
        )
        val hasExcluded = printable.size != state.tickets.size
        val canReuseBasePdf = !shouldMarkDuplicata && !hasExcluded && lot.pdfUri != null && state.pdfExists

        pendingPrintIsDuplicata = shouldMarkDuplicata
        pendingPrintLabel = if (shouldMarkDuplicata) "Impression principale (DUPLICATA)" else "Impression principale"

        if (canReuseBasePdf) {
            onReady(
                Uri.parse(lot.pdfUri!!),
                lot.pdfFileName ?: "${lot.name}.pdf",
                printable.map { it.id },
            )
            return
        }

        generateReprintPdf(
            tickets = printable,
            isDuplicata = shouldMarkDuplicata,
            labelSuffix = if (shouldMarkDuplicata) "principale" else "impr",
            onReady = onReady,
        )
    }

    /**
     * Records a print ONLY when the PrintJob succeeded (neither cancelled nor failed).
     */
    fun handlePrintOutcome(
        printed: Boolean,
        ticketIds: List<Long>,
        isDuplicata: Boolean = pendingPrintIsDuplicata,
        label: String = pendingPrintLabel,
    ) {
        if (!printed) {
            messageFlow.value = "Impression annulée ou échouée : aucune impression enregistrée."
            return
        }
        viewModelScope.launch {
            repository.recordPrint(
                lotId = lotId,
                printedTicketIds = ticketIds,
                isDuplicata = isDuplicata,
                label = label,
            )
            messageFlow.value = "Impression enregistrée (${ticketIds.size} ticket(s))."
        }
    }

    fun exportLotCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching { repository.exportLotTicketsCsv(lotId, uri) }
                .onSuccess { stats ->
                    messageFlow.value = "Export CSV du lot réussi (${stats.rowCount} ticket(s))."
                }
                .onFailure {
                    errorFlow.value = it.localizedMessage ?: "Échec de l'export CSV du lot."
                }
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
                pendingPrintIsDuplicata = isDuplicata
                pendingPrintLabel = when (labelSuffix) {
                    "principale" -> if (isDuplicata) "Impression principale (DUPLICATA)" else "Impression principale"
                    "impr" -> "Impression principale"
                    "complet" -> if (isDuplicata) "Réimpression complète (DUPLICATA)" else "Réimpression complète"
                    "plage" -> if (isDuplicata) "Réimpression plage (DUPLICATA)" else "Réimpression plage"
                    "selection" -> if (isDuplicata) "Réimpression sélection (DUPLICATA)" else "Réimpression sélection"
                    else -> if (labelSuffix.startsWith("page")) {
                        val p = labelSuffix.removePrefix("page")
                        if (isDuplicata) "Réimpression page $p (DUPLICATA)" else "Réimpression page $p"
                    } else if (isDuplicata) "Réimpression (DUPLICATA)" else "Réimpression"
                }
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
