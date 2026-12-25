package com.example.ui.screens.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.domain.model.PdfTemplate
import com.example.domain.util.FormatUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.InfoPill
import com.example.ui.theme.JetBrainsMono

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var customCurrency by remember(state.settings.defaultCurrency) {
        mutableStateOf(state.settings.defaultCurrency)
    }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Réglages", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Préférences locales, modèles PDF et sauvegardes JSON",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (state.isBusy) {
                    item {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                // Appearance / Theme
                item {
                    SettingsCard(title = "Apparence") {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = state.settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                                ) {
                                    Text(mode.labelFr)
                                }
                            }
                        }
                    }
                }

                // Default Currency
                item {
                    SettingsCard(title = "Devise par défaut") {
                        val presets = listOf("CFA", "FCFA", "XOF", "XAF", "GNF", "EUR", "USD")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            presets.forEach { code ->
                                FilterChip(
                                    selected = state.settings.defaultCurrency.equals(code, ignoreCase = true),
                                    onClick = {
                                        customCurrency = code
                                        viewModel.setDefaultCurrency(code)
                                    },
                                    label = { Text(code) },
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = customCurrency,
                                onValueChange = { customCurrency = it.take(8) },
                                label = { Text("Autre devise") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { viewModel.setDefaultCurrency(customCurrency) },
                                enabled = customCurrency.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(50.dp),
                            ) {
                                Text("Appliquer")
                            }
                        }
                    }
                }

                // Default PDF Template
                item {
                    SettingsCard(title = "Modèle PDF par défaut") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PdfTemplate.entries.forEach { tpl ->
                                val selected = state.settings.defaultTemplate == tpl
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { viewModel.setDefaultTemplate(tpl) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(tpl.labelFr, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "Ticket env. ${"%.1f".format(tpl.ticketWidthMm)} × ${"%.1f".format(tpl.ticketHeightMm)} mm • marge ${"%.0f".format(tpl.marginMm)} mm",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Actif",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.setDuplicataDefault(!state.settings.duplicataDefault) }
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Marquer « DUPLICATA » par défaut", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Activé automatiquement lors d'une réimpression",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.settings.duplicataDefault,
                                onCheckedChange = viewModel::setDuplicataDefault,
                            )
                        }
                    }
                }

                // Backup & Restore JSON
                item {
                    SettingsCard(title = "Sauvegarde et restauration (JSON)") {
                        Text(
                            text = "Sans sauvegarde externe, désinstaller l'application efface vos archives locales. Exportez régulièrement un fichier JSON complet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                val fileName = "Ticket_Sauvegarde_${FormatUtils.formatPdfTimestamp()}.json"
                                exportLauncher.launch(fileName)
                            },
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_export_json_button"),
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exporter une sauvegarde JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_import_json_button"),
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restaurer depuis un fichier JSON")
                        }
                    }
                }

                // CSV Export for External Analysis
                item {
                    SettingsCard(title = "Export CSV (analyse externe)") {
                        Text(
                            text = "Exportez vos lots, l'historique d'impression ou tous les tickets au format CSV compatible Excel et LibreOffice (UTF-8, séparateur point-virgule).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                exportLotsCsvLauncher.launch("Ticket_Lots_${FormatUtils.formatPdfTimestamp()}.csv")
                            },
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_export_lots_csv_button"),
                        ) {
                            Icon(Icons.Outlined.Inventory2, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exporter les lots en CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                exportHistoryCsvLauncher.launch("Ticket_Historique_Impressions_${FormatUtils.formatPdfTimestamp()}.csv")
                            },
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_export_history_csv_button"),
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exporter l'historique d'impression (CSV)")
                        }
                        OutlinedButton(
                            onClick = {
                                exportTicketsCsvLauncher.launch("Ticket_Codes_${FormatUtils.formatPdfTimestamp()}.csv")
                            },
                            enabled = !state.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("settings_export_tickets_csv_button"),
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exporter tous les tickets en CSV")
                        }
                    }
                }

                // Trash Shortcut
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenTrash)
                            .testTag("settings_trash_row"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Corbeille (30 jours)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (state.trashCount == 0) "Aucun élément supprimé"
                                    else "${state.trashCount} élément(s) récupérable(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Offline guarantee footer
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Ticket v1.0", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    InfoPill(
                                        text = "100 % hors ligne",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                                Text(
                                    text = "Aucune connexion Internet, aucun compte, aucune donnée envoyée hors de cet appareil.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        ConfirmActionDialog(
            title = "Restaurer cette sauvegarde ?",
            message = "Les dossiers Wi-Fi, lots et tickets actuels seront remplacés par le contenu du fichier JSON sélectionné.",
            confirmLabel = "Restaurer",
            isDestructive = true,
            onConfirm = {
                pendingRestoreUri = null
                viewModel.restoreBackup(uri)
            },
            onDismiss = { pendingRestoreUri = null },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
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
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
