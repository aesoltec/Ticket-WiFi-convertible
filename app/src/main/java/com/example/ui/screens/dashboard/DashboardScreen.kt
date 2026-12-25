package com.example.ui.screens.dashboard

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoPill
import com.example.ui.theme.JetBrainsMono
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenWifi: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val exportLotsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportLotsCsv(uri) }

    val exportTicketsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportAllTicketsCsv(uri) }

    val exportHistoryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportPrintHistoryCsv(uri) }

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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Tableau de bord", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Stock restant, ventes, recettes et alertes (100 % local)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (state.isBusy) {
                    item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }

                // Backup reminder banner (if never backed up or > 7 days)
                val backupOld = state.totalLots > 0 && (
                    state.lastBackupAt == 0L ||
                        (System.currentTimeMillis() - state.lastBackupAt) > 7L * 24L * 60L * 60L * 1000L
                    )
                if (backupOld) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenSettings)
                                .testTag("dashboard_backup_reminder"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Outlined.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Rappel de sauvegarde JSON", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (state.lastBackupAt == 0L) "Aucune sauvegarde externe enregistrée. Touchez pour ouvrir Réglages."
                                        else "Dernière sauvegarde le ${FormatUtils.formatDateShort(state.lastBackupAt)}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Global KPI row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KpiTile(
                            label = "Stock restant",
                            value = state.totalRemaining.toString(),
                            modifier = Modifier.weight(1f),
                            highlight = false,
                        )
                        KpiTile(
                            label = "Vendus",
                            value = state.totalSold.toString(),
                            modifier = Modifier.weight(1f),
                            highlight = true,
                        )
                        KpiTile(
                            label = "Annulés",
                            value = state.totalCancelled.toString(),
                            modifier = Modifier.weight(1f),
                            highlight = false,
                        )
                    }
                }

                // Revenue card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Ventes et recettes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            RevenueRow(
                                label = "Aujourd'hui (ventes datées)",
                                count = state.revenue.todaySoldCount,
                                revenues = state.revenue.todayRevenueByCurrency,
                            )
                            RevenueRow(
                                label = "7 derniers jours (ventes datées)",
                                count = state.revenue.weekSoldCount,
                                revenues = state.revenue.weekRevenueByCurrency,
                            )
                            RevenueRow(
                                label = "Ce mois (ventes datées)",
                                count = state.revenue.monthSoldCount,
                                revenues = state.revenue.monthRevenueByCurrency,
                            )
                            RevenueRow(
                                label = "Total cumulé (tous vendus)",
                                count = state.revenue.totalSoldCount,
                                revenues = state.revenue.totalRevenueByCurrency,
                            )
                        }
                    }
                }

                // Low stock alert
                if (state.lowStockRows.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_low_stock_alert"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = "Alerte stock faible (≤ ${state.lowStockThreshold})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                                state.lowStockRows.forEach { row ->
                                    Text(
                                        text = "• ${row.wifiName} (${row.duration}) : ${row.remainingCount} restant(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Stock breakdown by Wi-Fi and duration
                item {
                    Text(
                        text = "Stock par Wi-Fi et durée",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                if (state.stockRows.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Outlined.BarChart,
                            title = "Aucune statistique pour l'instant",
                            description = "Importez un premier lot de tickets pour suivre votre stock et vos ventes.",
                        )
                    }
                } else {
                    items(
                        items = state.stockRows,
                        key = { "${it.wifiId}_${it.duration}_${it.currency}" },
                    ) { row ->
                        StockBreakdownCard(row = row, onClick = { onOpenWifi(row.wifiId) })
                    }
                }

                // CSV exports
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Exports CSV", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = { exportLotsLauncher.launch("Ticket_Lots_${FormatUtils.formatPdfTimestamp()}.csv") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.Inventory2, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Exporter les lots (CSV)")
                            }
                            OutlinedButton(
                                onClick = { exportTicketsLauncher.launch("Ticket_Codes_${FormatUtils.formatPdfTimestamp()}.csv") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.TableChart, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Exporter tous les tickets (CSV)")
                            }
                            OutlinedButton(
                                onClick = { exportHistoryLauncher.launch("Ticket_Historique_${FormatUtils.formatPdfTimestamp()}.csv") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.Print, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Exporter l'historique (CSV)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surface,
        modifier = modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            RoundedCornerShape(16.dp),
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RevenueRow(
    label: String,
    count: Int,
    revenues: Map<String, Double>,
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale.FRANCE) }
    val amountText = if (revenues.isEmpty()) {
        "0"
    } else {
        revenues.entries.joinToString(" • ") { (cur, value) ->
            "${formatter.format(value)} $cur"
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$count ticket(s) vendu(s)", style = MaterialTheme.typography.labelSmall)
        }
        Text(
            text = amountText,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun StockBreakdownCard(
    row: StockBreakdownRow,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (row.isLowStock) MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.wifiName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(row.duration, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                InfoPill(
                    text = "${row.remainingCount} restant(s)",
                    containerColor = if (row.isLowStock) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    contentColor = if (row.isLowStock) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dispo: ${row.availableCount}", style = MaterialTheme.typography.labelSmall)
                Text("Impr: ${row.printedCount}", style = MaterialTheme.typography.labelSmall)
                Text("Vendus: ${row.soldCount}", style = MaterialTheme.typography.labelSmall)
                Text("Annulés: ${row.cancelledCount}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
