package com.example.ui.screens.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LotWithWifi
import com.example.data.local.PrintHistoryWithLot
import com.example.data.local.TicketSearchResult
import com.example.data.local.TicketStatus
import com.example.domain.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoPill
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMono

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onOpenLot: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Impressions, 1 = Lots
    var showExportMenu by remember { mutableStateOf(false) }

    val exportLotsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportLotsCsv(uri)
    }

    val exportHistoryCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportPrintHistoryCsv(uri)
    }

    val exportTicketsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportAllTicketsCsv(uri)
    }

    LaunchedEffect(state.message, state.error) {
        val text = state.error ?: state.message
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                val hasQuery = state.query.isNotBlank()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header + Export CSV Menu
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Historique",
                                        style = MaterialTheme.typography.headlineMedium,
                                    )
                                    Text(
                                        text = "Impressions, lots archivés et export CSV",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Box {
                                    FilledTonalButton(
                                        onClick = { showExportMenu = true },
                                        enabled = !state.isExporting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("history_export_csv_button"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.FileDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("CSV", maxLines = 1)
                                    }

                                    DropdownMenu(
                                        expanded = showExportMenu,
                                        onDismissRequest = { showExportMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Exporter les lots (CSV)") },
                                            leadingIcon = { Icon(Icons.Outlined.Inventory2, contentDescription = null) },
                                            onClick = {
                                                showExportMenu = false
                                                exportLotsCsvLauncher.launch("Ticket_Lots_${FormatUtils.formatPdfTimestamp()}.csv")
                                            },
                                            modifier = Modifier.testTag("history_export_lots_csv"),
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Exporter l'historique d'impression (CSV)") },
                                            leadingIcon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                                            onClick = {
                                                showExportMenu = false
                                                exportHistoryCsvLauncher.launch("Ticket_Historique_Impressions_${FormatUtils.formatPdfTimestamp()}.csv")
                                            },
                                            modifier = Modifier.testTag("history_export_prints_csv"),
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Exporter tous les tickets (CSV)") },
                                            leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                                            onClick = {
                                                showExportMenu = false
                                                exportTicketsCsvLauncher.launch("Ticket_Codes_${FormatUtils.formatPdfTimestamp()}.csv")
                                            },
                                            modifier = Modifier.testTag("history_export_tickets_csv"),
                                        )
                                    }
                                }
                            }

                            if (state.isExporting) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }

                            // Instant Quick Search Bar
                            OutlinedTextField(
                                value = state.query,
                                onValueChange = viewModel::setQuery,
                                placeholder = { Text("Code ticket ou nom de Wi-Fi…") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (state.query.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.setQuery("") },
                                            modifier = Modifier.testTag("history_quick_search_clear"),
                                        ) {
                                            Icon(Icons.Outlined.Clear, contentDescription = "Effacer la recherche")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_quick_search_field"),
                            )
                        }
                    }

                    // Instant Ticket Matches when user types a query
                    if (hasQuery) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Tickets correspondants",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                InfoPill(
                                    text = "${state.matchingTickets.size}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        if (state.matchingTickets.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Aucun ticket trouvé pour « ${state.query.trim()} ».",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        } else {
                            items(state.matchingTickets.take(50), key = { "t_${it.ticketId}" }) { ticket ->
                                HistoryTicketMatchCard(
                                    item = ticket,
                                    onClick = { onOpenLot(ticket.lotId) },
                                    onStatusChange = { status -> viewModel.updateTicketStatus(ticket.ticketId, status) },
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    // Tabs: Impressions / Lots
                    item {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                modifier = Modifier.testTag("history_tab_prints"),
                            ) {
                                Text("Impressions (${state.printHistory.size + state.legacyPrintedLots.size})")
                            }
                            SegmentedButton(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                modifier = Modifier.testTag("history_tab_lots"),
                            ) {
                                Text("Lots (${state.lots.size})")
                            }
                        }
                    }

                    if (activeTab == 0) {
                        if (state.printHistory.isEmpty() && state.legacyPrintedLots.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Outlined.History,
                                    title = if (hasQuery) "Aucune impression trouvée" else "Aucune impression enregistrée",
                                    description = if (hasQuery) {
                                        "Aucune impression ne correspond à « ${state.query.trim()} »."
                                    } else {
                                        "Chaque impression validée apparaîtra ici avec sa date, son lot et le nombre de tickets."
                                    },
                                )
                            }
                        } else {
                            items(state.printHistory, key = { "h_${it.id}" }) { entry ->
                                PrintHistoryCard(
                                    entry = entry,
                                    onClick = { onOpenLot(entry.lotId) },
                                )
                            }

                            if (state.legacyPrintedLots.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Lots imprimés précédemment (sans détail horodaté)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                                items(state.legacyPrintedLots, key = { "leg_${it.id}" }) { lot ->
                                    HistoryLotCard(
                                        lot = lot,
                                        onClick = { onOpenLot(lot.id) },
                                    )
                                }
                            }
                        }
                    } else {
                        if (state.lots.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Outlined.Inventory2,
                                    title = if (hasQuery) "Aucun lot trouvé" else "Aucun lot enregistré",
                                    description = if (hasQuery) {
                                        "Modifiez votre recherche rapide pour afficher d'autres lots."
                                    } else {
                                        "Importez un premier lot depuis l'onglet Accueil."
                                    },
                                )
                            }
                        } else {
                            items(state.lots, key = { "l_${it.id}" }) { lot ->
                                HistoryLotCard(
                                    lot = lot,
                                    onClick = { onOpenLot(lot.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrintHistoryCard(
    entry: PrintHistoryWithLot,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("history_print_card_${entry.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.wifiName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (entry.isDuplicata) {
                    Spacer(modifier = Modifier.width(8.dp))
                    InfoPill(
                        text = "DUPLICATA",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Text(
                text = "${entry.lotName}  •  ${FormatUtils.formatDateTime(entry.printedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoPill(
                    text = "${entry.ticketCount} tickets",
                    icon = Icons.Outlined.ConfirmationNumber,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (entry.label.isNotBlank()) {
                    InfoPill(
                        text = entry.label,
                        icon = Icons.Outlined.Print,
                    )
                }
                if (entry.ticketNumbersSummary.isNotBlank()) {
                    Text(
                        text = "N° ${entry.ticketNumbersSummary}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLotCard(
    lot: LotWithWifi,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("history_lot_card_${lot.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = lot.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${lot.wifiName}  •  ${FormatUtils.formatDateTime(lot.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPill(
                    text = "${lot.ticketCount} tickets",
                    icon = Icons.Outlined.ConfirmationNumber,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (lot.printCount > 0) {
                    InfoPill(
                        text = "${lot.printCount} imp.",
                        icon = Icons.Outlined.Print,
                    )
                }
                val tariff = listOf(lot.duration, lot.currency, lot.price).filter { it.isNotBlank() }.joinToString(" ")
                if (tariff.isNotBlank()) {
                    InfoPill(text = tariff)
                }
            }
        }
    }
}

@Composable
private fun HistoryTicketMatchCard(
    item: TicketSearchResult,
    onClick: () -> Unit,
    onStatusChange: (TicketStatus) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("history_ticket_match_${item.ticketId}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "[${item.number}]",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = item.code,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${item.wifiName}  •  ${item.lotName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = true }
                        .padding(4.dp),
                ) {
                    StatusBadge(status = item.status)
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    TicketStatus.entries.forEach { st ->
                        DropdownMenuItem(
                            text = { Text(st.labelFr) },
                            onClick = {
                                expanded = false
                                onStatusChange(st)
                            },
                        )
                    }
                }
            }
        }
    }
}
