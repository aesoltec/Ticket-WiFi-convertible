package com.example.ui.screens.importer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.WifiEntity
import com.example.data.repository.TicketRepository
import com.example.domain.model.ImportMode
import com.example.domain.model.ImportPreviewResult
import com.example.domain.model.PdfTemplate
import com.example.domain.parser.TicketTextParser
import com.example.domain.pdf.PdfProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImportUiState(
    val mode: ImportMode = ImportMode.MIKHMON,
    val rawText: String = "",
    val selectedFileName: String? = null,
    val wifiName: String = "",
    val lotName: String = "",
    val duration: String = "",
    val price: String = "",
    val currency: String = "CFA",
    val note: String = "",
    val template: PdfTemplate = PdfTemplate.A4_50,
    val existingWifis: List<WifiEntity> = emptyList(),
    val preview: ImportPreviewResult? = null,
    val skipDuplicatesInBatch: Boolean = true,
    val skipExistingInDb: Boolean = true,
    val isAnalyzing: Boolean = false,
    val isSaving: Boolean = false,
    val pdfProgress: PdfProgress? = null,
    val error: String? = null,
    val warningMessage: String? = null,
)

class ImportViewModel(
    private val initialWifiName: String?,
    private val repository: TicketRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState(wifiName = initialWifiName.orEmpty()))
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    private var activeCodesCache: Set<String> = emptySet()
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = repository.userSettings.first()
            activeCodesCache = withContext(Dispatchers.IO) { repository.getAllActiveCodes() }
            _uiState.update {
                it.copy(
                    currency = settings.defaultCurrency,
                    template = settings.defaultTemplate,
                )
            }
        }
        viewModelScope.launch {
            repository.activeWifis.collect { wifis ->
                _uiState.update { it.copy(existingWifis = wifis) }
            }
        }
    }

    fun setMode(mode: ImportMode) {
        _uiState.update { it.copy(mode = mode, preview = null, error = null) }
    }

    fun setRawText(text: String) {
        _uiState.update { it.copy(rawText = text, error = null) }
    }

    fun setWifiName(value: String) {
        _uiState.update { it.copy(wifiName = value, error = null) }
    }

    fun setLotName(value: String) {
        _uiState.update { it.copy(lotName = value) }
    }

    fun setDuration(value: String) {
        _uiState.update { it.copy(duration = value) }
    }

    fun setPrice(value: String) {
        _uiState.update { it.copy(price = value) }
    }

    fun setCurrency(value: String) {
        _uiState.update { it.copy(currency = value.uppercase()) }
    }

    fun setNote(value: String) {
        _uiState.update { it.copy(note = value) }
    }

    fun setTemplate(template: PdfTemplate) {
        _uiState.update { it.copy(template = template) }
    }

    fun setSkipDuplicatesInBatch(skip: Boolean) {
        _uiState.update { it.copy(skipDuplicatesInBatch = skip) }
    }

    fun setSkipExistingInDb(skip: Boolean) {
        _uiState.update { it.copy(skipExistingInDb = skip) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null, warningMessage = null) }
    }

    fun loadTextFromFile(context: Context, uri: Uri, displayName: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, error = null) }
            try {
                val content = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Impossible de lire le fichier sélectionné.")
                }
                if (content.isBlank()) {
                    _uiState.update {
                        it.copy(isAnalyzing = false, error = "Le fichier sélectionné est vide.")
                    }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        rawText = content,
                        selectedFileName = displayName ?: "fichier_importe",
                        isAnalyzing = false,
                    )
                }
                analyze()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        error = e.localizedMessage ?: "Erreur lors de la lecture du fichier.",
                    )
                }
            }
        }
    }

    fun analyze() {
        val state = _uiState.value
        if (state.rawText.isBlank()) {
            _uiState.update { it.copy(error = "Collez du texte ou importez un fichier avant d'analyser.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, error = null) }
            val result = withContext(Dispatchers.Default) {
                // Refresh cache on IO for accuracy
                val dbCodes = withContext(Dispatchers.IO) { repository.getAllActiveCodes() }
                activeCodesCache = dbCodes

                when (state.mode) {
                    ImportMode.MIKHMON -> TicketTextParser.parseMikhmon(
                        rawText = state.rawText,
                        fallbackWifiName = state.wifiName,
                        fallbackDuration = state.duration,
                        fallbackCurrency = state.currency,
                        fallbackPrice = state.price,
                        existingCodesInDb = dbCodes,
                    )
                    ImportMode.FILE -> TicketTextParser.parseAuto(
                        rawText = state.rawText,
                        defaultWifiName = state.wifiName,
                        defaultDuration = state.duration,
                        defaultCurrency = state.currency,
                        defaultPrice = state.price,
                        existingCodesInDb = dbCodes,
                    )
                    ImportMode.SIMPLE_LIST -> TicketTextParser.parseSimpleList(
                        rawText = state.rawText,
                        wifiName = state.wifiName,
                        duration = state.duration,
                        currency = state.currency,
                        price = state.price,
                        existingCodesInDb = dbCodes,
                    )
                }
            }

            _uiState.update { current ->
                current.copy(
                    isAnalyzing = false,
                    preview = result,
                    wifiName = if (current.wifiName.isBlank()) result.detectedWifiName else current.wifiName,
                    duration = if (current.duration.isBlank()) result.detectedDuration else current.duration,
                    currency = if (result.detectedCurrency.isNotBlank() && current.mode != ImportMode.SIMPLE_LIST) {
                        result.detectedCurrency
                    } else {
                        current.currency
                    },
                    price = if (current.price.isBlank()) result.detectedPrice else current.price,
                )
            }
        }
    }

    fun editAgain() {
        _uiState.update { it.copy(preview = null, error = null) }
    }

    fun saveAndGenerate(
        generatePdfNow: Boolean,
        onSaved: (lotId: Long) -> Unit,
    ) {
        val state = _uiState.value
        val preview = state.preview ?: run {
            _uiState.update { it.copy(error = "Analysez d'abord les codes avant d'enregistrer.") }
            return
        }
        if (state.wifiName.isBlank()) {
            _uiState.update { it.copy(error = "Veuillez saisir le nom du Wi-Fi.") }
            return
        }

        val normalizedExisting = preview.existingInDb.map { it.lowercase() }.toSet()
        val seen = mutableSetOf<String>()
        val filtered = preview.detectedTickets.filter { ticket ->
            val key = ticket.code.trim().lowercase()
            if (state.skipExistingInDb && key in normalizedExisting) return@filter false
            if (state.skipDuplicatesInBatch && !seen.add(key)) return@filter false
            true
        }

        if (filtered.isEmpty()) {
            _uiState.update {
                it.copy(error = "Aucun ticket restant après exclusion des doublons.")
            }
            return
        }

        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, pdfProgress = null, error = null) }
            try {
                val (lotId, _) = repository.createLotWithTickets(
                    wifiName = state.wifiName,
                    lotName = state.lotName,
                    duration = state.duration,
                    currency = state.currency,
                    price = state.price,
                    note = state.note,
                    template = state.template,
                    drafts = filtered,
                    generatePdfNow = generatePdfNow,
                    onPdfProgress = { progress ->
                        _uiState.update { it.copy(pdfProgress = progress) }
                    },
                )
                _uiState.update { it.copy(isSaving = false, pdfProgress = null) }
                onSaved(lotId)
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update {
                    it.copy(isSaving = false, pdfProgress = null, warningMessage = "Opération interrompue.")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        pdfProgress = null,
                        error = e.localizedMessage ?: "Erreur lors de l'enregistrement.",
                    )
                }
            }
        }
    }

    fun cancelSave() {
        saveJob?.cancel()
    }

    companion object {
        fun factory(initialWifiName: String?, repository: TicketRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ImportViewModel(initialWifiName, repository) as T
                }
            }
    }
}
