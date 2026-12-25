package com.example.ui.screens.detail

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.domain.pdf.PdfFileManager
import com.example.domain.util.FormatUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.InfoPill
import com.example.ui.components.PdfPreviewView
import com.example.ui.components.PdfProgressDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LotDetailScreen(
    viewModel: LotDetailViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = PDF, 1 = Codes
    var statusFilter by remember { mutableStateOf<TicketStatus?>(null) }
    var showReprintSheet by remember { mutableStateOf(false) }
    var reprintInitialScope by remember { mutableStateOf(ReprintScope.ALL) }
    var showTrashDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }
    var showQuickSellDialog by remember { mutableStateOf(false) }
    var quickSellRange by remember { mutableStateOf("") }
    var quickSellSeller by remember { mutableStateOf("") }

    val exportLotCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportLotCsv(uri)
    }

    LaunchedEffect(state.message, state.error) {
        val msg = state.error ?: state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.lot?.name ?: "Détail du lot",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        state.lot?.let { lot ->
                            Text(
                                text = lot.wifiName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("lot_detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val lot = state.lot
                            val safeWifi = FormatUtils.sanitizeFileSegment(lot?.wifiName ?: "Wifi", "Wifi")
                            val safeLot = FormatUtils.sanitizeFileSegment(lot?.name ?: "Lot", "Lot")
                            exportLotCsvLauncher.launch("${safeWifi}_${safeLot}_${FormatUtils.formatPdfTimestamp()}.csv")
                        },
                        enabled = state.lot != null && state.tickets.isNotEmpty(),
                        modifier = Modifier.testTag("lot_export_csv_button"),
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = "Exporter le lot en CSV")
                    }
                    IconButton(
                        onClick = {
                            noteDraft = state.lot?.note.orEmpty()
                            showNoteDialog = true
                        },
                        modifier = Modifier.testTag("lot_note_button"),
                    ) {
                        Icon(Icons.Outlined.EditNote, contentDescription = "Modifier la note")
                    }
                    IconButton(
                        onClick = { showTrashDialog = true },
                        modifier = Modifier.testTag("lot_delete_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer le lot")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.lot == null -> {
                    Text(
                        text = "Lot introuvable.",
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                else -> {
                    val lot = state.lot!!
                    val displayedTickets = remember(state.tickets, statusFilter) {
                        if (statusFilter == null) state.tickets
                        else state.tickets.filter { it.status == statusFilter }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Summary Header Card
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val tariff = listOf(lot.duration, lot.currency, lot.price)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" ")
                                        if (tariff.isNotBlank()) {
                                            InfoPill(
                                                text = tariff,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                        InfoPill(
                                            text = "${lot.ticketCount} tickets • ${state.totalPages} p.",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        InfoPill(text = "${lot.printCount} imp.")
                                    }

                                    Text(
                                        text = "Créé le ${FormatUtils.formatDateTime(lot.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (lot.note.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = lot.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        }
                                    }

                                    // Main action buttons
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.prepareMainPrint { uri, fileName, ticketIds ->
                                                    val ok = PdfFileManager.printPdf(
                                                        context = context,
                                                        uri = uri,
                                                        jobName = fileName,
                                                        fileName = fileName,
                                                        onFinished = { printed ->
                                                            viewModel.handlePrintOutcome(printed, ticketIds)
                                                        },
                                                    )
                                                    if (!ok) {
                                                        viewModel.handlePrintOutcome(false, ticketIds)
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("lot_print_button"),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Print,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (state.isMainPrintReprint) "Réimprimer" else "Imprimer",
                                                maxLines = 1,
                                            )
                                        }

                                        FilledTonalButton(
                                            onClick = {
                                                val uriStr = lot.pdfUri
                                                if (uriStr != null && state.pdfExists) {
                                                    PdfFileManager.sharePdf(
                                                        context = context,
                                                        uri = Uri.parse(uriStr),
                                                        title = lot.pdfFileName ?: lot.name,
                                                    )
                                                } else {
                                                    viewModel.regeneratePdf()
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("lot_share_button"),
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Partager", maxLines = 1)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                reprintInitialScope = if (state.selectedTicketIds.isNotEmpty()) {
                                                    ReprintScope.SELECTION
                                                } else {
                                                    ReprintScope.ALL
                                                }
                                                showReprintSheet = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("lot_reprint_button"),
                                        ) {
                                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (state.selectedTicketIds.isNotEmpty()) {
                                                    "Réimp. (${state.selectedTicketIds.size})"
                                                } else {
                                                    "Réimprimer"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        FilledTonalButton(
                                            onClick = {
                                                quickSellRange = ""
                                                showQuickSellDialog = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("lot_quick_sell_button"),
                                        ) {
                                            Icon(Icons.Outlined.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Vente rapide", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        // Tab selector: Aperçu PDF / Codes
                        item {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = activeTab == 0,
                                    onClick = { activeTab = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    modifier = Modifier.testTag("lot_tab_pdf"),
                                ) {
                                    Text("Aperçu PDF")
                                }
                                SegmentedButton(
                                    selected = activeTab == 1,
                                    onClick = { activeTab = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    modifier = Modifier.testTag("lot_tab_codes"),
                                ) {
                                    Text("Codes (${state.tickets.size})")
                                }
                            }
                        }

                        if (activeTab == 0) {
                            item {
                                if (lot.pdfUri != null && state.pdfExists) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PdfPreviewView(
                                            pdfUriString = lot.pdfUri,
                                            refreshKey = state.pdfRefreshKey,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = lot.pdfFileName.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(
                                                onClick = { viewModel.regeneratePdf() },
                                                modifier = Modifier.testTag("lot_regenerate_pdf_button"),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Régénérer")
                                            }
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (lot.pdfUri == null) Icons.Outlined.PictureAsPdf else Icons.Outlined.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(40.dp),
                                            )
                                            Text(
                                                text = if (lot.pdfUri == null) "Aucun PDF généré" else "PDF introuvable sur le téléphone",
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Text(
                                                text = "Vos ${lot.ticketCount} codes sont intacts dans la base locale. Appuyez ci-dessous pour recréer la planche PDF A4.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Button(
                                                onClick = { viewModel.regeneratePdf() },
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .height(50.dp)
                                                    .testTag("lot_missing_regenerate_button"),
                                            ) {
                                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Régénérer le PDF")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Status filter chips
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = statusFilter == null,
                                        onClick = { statusFilter = null },
                                        label = { Text("Tous (${state.tickets.size})") },
                                    )
                                    TicketStatus.entries.forEach { st ->
                                        val count = state.statusCounts[st] ?: 0
                                        FilterChip(
                                            selected = statusFilter == st,
                                            onClick = { statusFilter = if (statusFilter == st) null else st },
                                            label = { Text("${st.labelFr} ($count)") },
                                        )
                                    }
                                }
                            }

                            // Selection toolbar
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (state.selectedTicketIds.isEmpty()) {
                                            Text(
                                                text = "Cochez des tickets pour les réimprimer ou changer leur statut",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 6.dp),
                                            )
                                            IconButton(onClick = viewModel::selectAllTickets) {
                                                Icon(Icons.Outlined.SelectAll, contentDescription = "Tout sélectionner")
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .horizontalScroll(rememberScrollState()),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                TextButton(onClick = { viewModel.updateSelectedTicketsStatus(TicketStatus.VENDU) }) {
                                                    Text("Vendu")
                                                }
                                                TextButton(onClick = { viewModel.updateSelectedTicketsStatus(TicketStatus.DISPONIBLE) }) {
                                                    Text("Dispo.")
                                                }
                                                TextButton(onClick = { viewModel.updateSelectedTicketsStatus(TicketStatus.ANNULE) }) {
                                                    Text("Annulé")
                                                }
                                            }
                                            IconButton(onClick = viewModel::clearSelection) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Effacer la sélection")
                                            }
                                        }
                                    }
                                }
                            }

                            items(displayedTickets, key = { it.id }) { ticket ->
                                TicketRowCard(
                                    ticket = ticket,
                                    isSelected = ticket.id in state.selectedTicketIds,
                                    onToggleSelect = { viewModel.toggleTicketSelection(ticket.id) },
                                    onChangeStatus = { newStatus ->
                                        viewModel.updateTicketStatus(ticket.id, newStatus)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReprintSheet) {
        ReprintBottomSheet(
            state = state,
            initialScope = reprintInitialScope,
            computeSubset = viewModel::computeTicketsForReprint,
            onPrint = { tickets, isDuplicata, suffix ->
                showReprintSheet = false
                viewModel.generateReprintPdf(tickets, isDuplicata, suffix) { uri, fileName, ids ->
                    val ok = PdfFileManager.printPdf(
                        context = context,
                        uri = uri,
                        jobName = fileName,
                        fileName = fileName,
                        onFinished = { printed -> viewModel.handlePrintOutcome(printed, ids) },
                    )
                    if (!ok) {
                        viewModel.handlePrintOutcome(false, ids)
                    }
                }
            },
            onShare = { tickets, isDuplicata, suffix ->
                showReprintSheet = false
                viewModel.generateReprintPdf(tickets, isDuplicata, suffix) { uri, fileName, _ ->
                    PdfFileManager.sharePdf(context, uri, fileName)
                }
            },
            onDismiss = { showReprintSheet = false },
        )
    }

    if (showTrashDialog) {
        ConfirmActionDialog(
            title = "Supprimer ce lot ?",
            message = "Le lot « ${state.lot?.name} » sera placé dans la corbeille pendant 30 jours avant suppression définitive.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                showTrashDialog = false
                viewModel.moveLotToTrash(onBack)
            },
            onDismiss = { showTrashDialog = false },
        )
    }

    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Note du lot") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Note interne") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateNote(noteDraft)
                        showNoteDialog = false
                    }
                ) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Annuler") }
            },
        )
    }

    if (showQuickSellDialog) {
        AlertDialog(
            onDismissRequest = { showQuickSellDialog = false },
            title = { Text("Vente rapide") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Marquez un ticket ou une plage comme Vendu (ex. « 1 à 20 », « 5-12 » ou « 3, 7, 9 »). Les tickets annulés sont ignorés.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = quickSellRange,
                        onValueChange = { quickSellRange = it },
                        label = { Text("Numéro ou plage") },
                        placeholder = { Text("ex. 1 à 20") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_sell_range_input"),
                    )
                    OutlinedTextField(
                        value = quickSellSeller,
                        onValueChange = { quickSellSeller = it },
                        label = { Text("Vendeur (optionnel)") },
                        placeholder = { Text("ex. Ali") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_sell_seller_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.quickSellRange(quickSellRange, quickSellSeller)
                        showQuickSellDialog = false
                    },
                    enabled = quickSellRange.isNotBlank(),
                    modifier = Modifier.testTag("quick_sell_confirm_button"),
                ) { Text("Marquer Vendu") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickSellDialog = false }) { Text("Annuler") }
            },
        )
    }

    if (state.isGenerating) {
        PdfProgressDialog(
            title = "Génération du PDF A4…",
            progress = state.pdfProgress,
            onCancel = viewModel::cancelGeneration,
        )
    }
}

@Composable
private fun TicketRowCard(
    ticket: TicketEntity,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onChangeStatus: (TicketStatus) -> Unit,
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                width = 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onToggleSelect)
            .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onToggleSelect() },
        )
        Text(
            text = "[${ticket.number}]",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ticket.code,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (ticket.status == TicketStatus.VENDU && (ticket.soldBy.isNotBlank() || ticket.soldAt != null)) {
                val saleInfo = buildList {
                    if (ticket.soldBy.isNotBlank()) add("Par ${ticket.soldBy}")
                    if (ticket.soldAt != null) add(FormatUtils.formatDateShort(ticket.soldAt))
                }.joinToString(" • ")
                Text(
                    text = saleInfo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { statusMenuExpanded = true }
                    .padding(4.dp),
            ) {
                StatusBadge(status = ticket.status)
            }
            DropdownMenu(
                expanded = statusMenuExpanded,
                onDismissRequest = { statusMenuExpanded = false },
            ) {
                TicketStatus.entries.forEach { st ->
                    DropdownMenuItem(
                        text = { Text(st.labelFr) },
                        leadingIcon = if (st == ticket.status) {
                            { Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else null,
                        onClick = {
                            statusMenuExpanded = false
                            onChangeStatus(st)
                        },
                    )
                }
            }
        }
    }
}
