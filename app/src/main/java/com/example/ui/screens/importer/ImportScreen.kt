package com.example.ui.screens.importer

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ImportMode
import com.example.domain.model.ImportPreviewResult
import com.example.domain.model.PdfTemplate
import com.example.ui.components.InfoPill
import com.example.ui.components.PdfProgressDialog
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    viewModel: ImportViewModel,
    onBack: () -> Unit,
    onLotCreated: (Long) -> Unit,
    onGoHome: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            viewModel.loadTextFromFile(context, uri, name)
        }
    }

    LaunchedEffect(state.error, state.warningMessage) {
        val msg = state.error ?: state.warningMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nouveau lot", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("import_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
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
            val groups = remember(
                state.preview,
                state.skipDuplicatesInBatch,
                state.skipExistingInDb,
                state.wifiName,
                state.duration,
                state.price,
                state.currency,
            ) {
                state.computeFilteredGroups()
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ImportMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.mode == mode,
                                onClick = { viewModel.setMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = ImportMode.entries.size),
                                modifier = Modifier.testTag("import_mode_${mode.name.lowercase()}"),
                            ) {
                                Text(
                                    text = mode.labelFr,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (state.savedOutcomes != null) {
                    val outcomes = state.savedOutcomes!!
                    item {
                        SavedOutcomesCard(
                            outcomes = outcomes,
                            onRegeneratePdf = { lotId -> viewModel.regenerateOutcomePdf(lotId) },
                            onOpenLot = onLotCreated,
                            onGoHome = onGoHome,
                        )
                    }
                } else if (state.preview == null) {
                    item {
                        ImportInputCard(
                            state = state,
                            onRawTextChange = viewModel::setRawText,
                            onPasteClipboard = {
                                val clipText = clipboard.getText()?.text.orEmpty()
                                if (clipText.isNotBlank()) {
                                    viewModel.setRawText(clipText)
                                }
                            },
                            onPickFile = {
                                filePicker.launch(arrayOf("text/plain", "text/csv", "text/*", "application/csv"))
                            },
                            onWifiNameChange = viewModel::setWifiName,
                            onDurationChange = viewModel::setDuration,
                            onPriceChange = viewModel::setPrice,
                            onCurrencyChange = viewModel::setCurrency,
                        )
                    }

                    item {
                        Button(
                            onClick = viewModel::analyze,
                            enabled = !state.isAnalyzing && state.rawText.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("import_analyze_button"),
                        ) {
                            if (state.isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Analyse en cours…")
                            } else {
                                Icon(Icons.Outlined.Description, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analyser et prévisualiser", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                } else {
                    val preview = state.preview!!
                    item {
                        ImportPreviewDiagnosticsCard(
                            preview = preview,
                            groups = groups,
                            skipDuplicatesInBatch = state.skipDuplicatesInBatch,
                            skipExistingInDb = state.skipExistingInDb,
                            onToggleSkipBatch = viewModel::setSkipDuplicatesInBatch,
                            onToggleSkipDb = viewModel::setSkipExistingInDb,
                            onEditText = viewModel::editAgain,
                        )
                    }

                    item {
                        ImportMetadataCard(
                            state = state,
                            hasMultipleGroups = groups.size > 1,
                            onWifiNameChange = viewModel::setWifiName,
                            onLotNameChange = viewModel::setLotName,
                            onDurationChange = viewModel::setDuration,
                            onPriceChange = viewModel::setPrice,
                            onCurrencyChange = viewModel::setCurrency,
                            onNoteChange = viewModel::setNote,
                            onTemplateChange = viewModel::setTemplate,
                        )
                    }

                    item {
                        val effectiveCount = groups.sumOf { it.tickets.size }
                        val pageEstimate = groups.sumOf { state.template.pageCount(it.tickets.size) }
                        val canSave = effectiveCount > 0 && groups.all { it.wifiName.isNotBlank() } && !state.isSaving

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    viewModel.saveAndGenerate(
                                        generatePdfNow = true,
                                        onSingleLotReady = onLotCreated,
                                    )
                                },
                                enabled = canSave,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("import_save_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (groups.size > 1) {
                                        "Créer ${groups.size} lots & PDF ($effectiveCount • $pageEstimate p.)"
                                    } else {
                                        "Enregistrer & Générer PDF ($effectiveCount • $pageEstimate p.)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.saveAndGenerate(
                                        generatePdfNow = false,
                                        onSingleLotReady = onLotCreated,
                                    )
                                },
                                enabled = canSave,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("import_save_only_button"),
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Enregistrer sans PDF pour l'instant")
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.isSaving) {
        PdfProgressDialog(
            title = state.progressLabel,
            progress = state.pdfProgress,
            onCancel = viewModel::cancelSave,
        )
    }
}

@Composable
private fun ImportInputCard(
    state: ImportUiState,
    onRawTextChange: (String) -> Unit,
    onPasteClipboard: () -> Unit,
    onPickFile: () -> Unit,
    onWifiNameChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.mode) {
                ImportMode.MIKHMON -> {
                    Text(
                        text = "Collez vos blocs Mikhmon",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Format détecté automatiquement :\nSOUL RESTO 1[1]\nCode Ticket\n3h12utn379\n3h CFA 100.00",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                ImportMode.FILE -> {
                    Text(
                        text = "Importer un fichier TXT ou CSV",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedButton(
                        onClick = onPickFile,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("import_pick_file_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(state.selectedFileName ?: "Choisir un fichier TXT ou CSV")
                    }
                }
                ImportMode.SIMPLE_LIST -> {
                    Text(
                        text = "Liste simple de codes (1 par ligne)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedTextField(
                        value = state.wifiName,
                        onValueChange = onWifiNameChange,
                        label = { Text("Nom du Wi-Fi *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.duration,
                            onValueChange = onDurationChange,
                            label = { Text("Durée (ex. 3h)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.price,
                            onValueChange = onPriceChange,
                            label = { Text("Prix (ex. 100.00)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.currency,
                            onValueChange = onCurrencyChange,
                            label = { Text("Devise") },
                            singleLine = true,
                            modifier = Modifier.width(86.dp),
                        )
                    }
                }
            }

            if (state.mode != ImportMode.FILE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.rawText.lines().count { it.isNotBlank() }} ligne(s)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = onPasteClipboard,
                        modifier = Modifier.testTag("import_paste_button"),
                    ) {
                        Icon(
                            Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Coller")
                    }
                }
            }

            OutlinedTextField(
                value = state.rawText,
                onValueChange = onRawTextChange,
                placeholder = {
                    Text(
                        when (state.mode) {
                            ImportMode.MIKHMON -> "Collez ici le texte Mikhmon…"
                            ImportMode.FILE -> "Le contenu du fichier s'affichera ici…"
                            ImportMode.SIMPLE_LIST -> "3h12utn379\n3h88kpa102\n…"
                        }
                    )
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                minLines = 7,
                maxLines = 14,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("import_raw_text_field"),
            )
        }
    }
}

@Composable
private fun ImportPreviewDiagnosticsCard(
    preview: ImportPreviewResult,
    groups: List<com.example.domain.model.ImportLotGroup>,
    skipDuplicatesInBatch: Boolean,
    skipExistingInDb: Boolean,
    onToggleSkipBatch: (Boolean) -> Unit,
    onToggleSkipDb: (Boolean) -> Unit,
    onEditText: () -> Unit,
) {
    var showUnrecognized by remember { mutableStateOf(preview.unrecognizedLines.isNotEmpty()) }
    var showSampleTickets by remember { mutableStateOf(true) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Aperçu avant enregistrement", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = preview.detectedFormatLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onEditText) {
                    Text("Modifier")
                }
            }

            // Summary badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoPill(
                    text = "${preview.detectedTickets.size} détecté(s)",
                    icon = Icons.Outlined.CheckCircle,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                if (groups.size > 1) {
                    InfoPill(
                        text = "${groups.size} lots distincts",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                if (preview.unrecognizedLines.isNotEmpty()) {
                    InfoPill(
                        text = "${preview.unrecognizedLines.size} non reconnue(s)",
                        icon = Icons.Outlined.ErrorOutline,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                if (preview.missingNumbers.isNotEmpty()) {
                    InfoPill(
                        text = "${preview.missingNumbers.size} n° manquant(s)",
                        icon = Icons.Outlined.WarningAmber,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (groups.size > 1) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .testTag("import_groups_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${groups.size} lots distincts seront créés :",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        groups.forEachIndexed { idx, group ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${group.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${group.tickets.size} ticket(s)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            if (preview.missingNumbers.isNotEmpty()) {
                val previewNums = preview.missingNumbers.take(15).joinToString(", ") { "[$it]" }
                val suffix = if (preview.missingNumbers.size > 15) "…" else ""
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Numéros manquants : $previewNums$suffix",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            if (preview.duplicatesInBatch.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                        .clickable { onToggleSkipBatch(!skipDuplicatesInBatch) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = skipDuplicatesInBatch,
                        onCheckedChange = onToggleSkipBatch,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${preview.duplicatesInBatch.size} doublon(s) dans le lot",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "Exclure automatiquement (${preview.duplicatesInBatch.take(5).joinToString(", ")})",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (preview.existingInDb.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
                        .clickable { onToggleSkipDb(!skipExistingInDb) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = skipExistingInDb,
                        onCheckedChange = onToggleSkipDb,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${preview.existingInDb.size} code(s) déjà en base",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Exclure pour éviter les doublons (${preview.existingInDb.take(5).joinToString(", ")})",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (preview.unrecognizedLines.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showUnrecognized = !showUnrecognized },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Lignes non reconnues (${preview.unrecognizedLines.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Icon(
                                if (showUnrecognized) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Afficher/Masquer les lignes non reconnues",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        AnimatedVisibility(visible = showUnrecognized) {
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                preview.unrecognizedLines.take(30).forEach { line ->
                                    Column {
                                        Text(
                                            text = "Ligne ${line.lineNumber} : ${line.content}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = line.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                if (preview.unrecognizedLines.size > 30) {
                                    Text(
                                        text = "… et ${preview.unrecognizedLines.size - 30} autre(s) ligne(s).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (preview.detectedTickets.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showSampleTickets = !showSampleTickets },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val first = preview.detectedTickets.first()
                            val last = preview.detectedTickets.last()
                            Text(
                                text = "Contrôle rapide ([${first.number}] … [${last.number}])",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Icon(
                                if (showSampleTickets) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Afficher/Masquer l'aperçu des tickets",
                            )
                        }
                        AnimatedVisibility(visible = showSampleTickets) {
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val shown = if (preview.detectedTickets.size <= 6) {
                                    preview.detectedTickets
                                } else {
                                    preview.detectedTickets.take(3) + preview.detectedTickets.takeLast(3)
                                }
                                shown.forEachIndexed { idx, t ->
                                    if (preview.detectedTickets.size > 6 && idx == 3) {
                                        Text(
                                            text = "   ⋯  (${preview.detectedTickets.size - 6} autres tickets)  ⋯",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "[${t.number}]  ${t.code}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                        Text(
                                            text = listOf(t.duration, t.currency, t.price)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" "),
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
        }
    }
}

@Composable
private fun ImportMetadataCard(
    state: ImportUiState,
    hasMultipleGroups: Boolean,
    onWifiNameChange: (String) -> Unit,
    onLotNameChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onTemplateChange: (PdfTemplate) -> Unit,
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
            Text(
                if (hasMultipleGroups) "Options communes des lots" else "Informations du lot",
                style = MaterialTheme.typography.titleMedium,
            )

            if (hasMultipleGroups) {
                Text(
                    text = "Chaque combinaison (Wi-Fi, durée, prix, devise) créera son propre lot. Les champs ci-dessous servent uniquement de valeurs par défaut si un ticket ne les précise pas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = state.wifiName,
                onValueChange = onWifiNameChange,
                label = { Text("Nom du Wi-Fi (dossier) *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("import_wifi_name_field"),
            )

            if (state.existingWifis.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.existingWifis.forEach { wifi ->
                        FilterChip(
                            selected = state.wifiName.equals(wifi.name, ignoreCase = true),
                            onClick = { onWifiNameChange(wifi.name) },
                            label = { Text(wifi.name) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.lotName,
                onValueChange = onLotNameChange,
                label = { Text("Nom du lot (optionnel)") },
                placeholder = { Text("Ex. Matin du 25 déc.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.duration,
                    onValueChange = onDurationChange,
                    label = { Text("Durée") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.price,
                    onValueChange = onPriceChange,
                    label = { Text("Prix") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.currency,
                    onValueChange = onCurrencyChange,
                    label = { Text("Devise") },
                    singleLine = true,
                    modifier = Modifier.width(86.dp),
                )
            }

            Text(
                text = "Modèle de planche A4",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PdfTemplate.entries.forEach { tpl ->
                    val selected = state.template == tpl
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onTemplateChange(tpl) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(tpl.labelFr, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "Ticket env. ${"%.1f".format(tpl.ticketWidthMm)} × ${"%.1f".format(tpl.ticketHeightMm)} mm",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = "Sélectionné",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.note,
                onValueChange = onNoteChange,
                label = { Text("Note interne (optionnelle)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SavedOutcomesCard(
    outcomes: List<com.example.data.repository.CreatedLotOutcome>,
    onRegeneratePdf: (Long) -> Unit,
    onOpenLot: (Long) -> Unit,
    onGoHome: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .testTag("import_saved_outcomes_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val anyFailed = outcomes.any { !it.pdfGenerated }
            Text(
                text = if (outcomes.size > 1) "${outcomes.size} lots enregistrés en base" else "Lot enregistré en base",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (anyFailed) {
                Text(
                    text = "Vos tickets sont sauvegardés. Vous pouvez régénérer les PDF manquants sans rien réimporter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            outcomes.forEach { outcome ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (outcome.pdfGenerated) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${outcome.wifiName} — ${outcome.lotName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${outcome.ticketCount} ticket(s) • ${if (outcome.pdfGenerated) "PDF prêt" else "PDF à générer"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onOpenLot(outcome.lotId) }) {
                                Text("Ouvrir")
                            }
                        }
                        if (!outcome.pdfGenerated) {
                            outcome.pdfError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Button(
                                onClick = { onRegeneratePdf(outcome.lotId) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("outcome_regenerate_pdf_${outcome.lotId}"),
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Régénérer le PDF")
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onGoHome,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("outcomes_go_home_button"),
            ) {
                Text("Retour à l'accueil")
            }
        }
    }
}
