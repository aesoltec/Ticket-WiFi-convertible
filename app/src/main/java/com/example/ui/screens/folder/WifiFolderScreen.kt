package com.example.ui.screens.folder

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import com.example.data.local.LotWithWifi
import com.example.domain.util.FormatUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoPill
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiFolderScreen(
    viewModel: WifiFolderViewModel,
    onBack: () -> Unit,
    onOpenLot: (Long) -> Unit,
    onNewLotForWifi: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf("") }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var customPhone by remember { mutableStateOf("") }
    var customInstructions by remember { mutableStateOf("") }
    var customHotspotUrl by remember { mutableStateOf("") }
    var customLogoPath by remember { mutableStateOf("") }
    var showTrashWifiDialog by remember { mutableStateOf(false) }
    var lotToTrash by remember { mutableStateOf<LotWithWifi?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val logosDir = File(context.filesDir, "logos").apply { mkdirs() }
                val dest = File(logosDir, "wifi_${state.wifi?.id ?: "tmp"}_${System.currentTimeMillis()}.img")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                if (dest.exists() && dest.length() > 0L) {
                    customLogoPath = dest.absolutePath
                }
            }
        }
    }

    LaunchedEffect(state.message, state.error) {
        val text = state.error ?: state.message
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.wifi?.name ?: "Dossier Wi-Fi",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        state.wifi?.let {
                            Text(
                                text = "Documents/Ticket/${it.folderPrefix}/",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("folder_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val w = state.wifi
                            customPhone = w?.contactPhone.orEmpty()
                            customInstructions = w?.instructions.orEmpty()
                            customHotspotUrl = w?.hotspotUrl.orEmpty()
                            customLogoPath = w?.logoPath.orEmpty()
                            showCustomizeDialog = true
                        },
                        modifier = Modifier.testTag("folder_customize_button"),
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = "Personnaliser le Wi-Fi")
                    }
                    IconButton(
                        onClick = {
                            renameValue = state.wifi?.name.orEmpty()
                            showRenameDialog = true
                        },
                        modifier = Modifier.testTag("folder_rename_button"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Renommer le dossier")
                    }
                    IconButton(
                        onClick = { showTrashWifiDialog = true },
                        modifier = Modifier.testTag("folder_delete_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Supprimer le dossier")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            state.wifi?.let { wifi ->
                ExtendedFloatingActionButton(
                    onClick = { onNewLotForWifi(wifi.name) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Nouveau lot") },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("folder_new_lot_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.lots.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Dossier vide",
                        description = "Aucun lot actif pour ce Wi-Fi. Importez de nouveaux codes pour générer une planche PDF.",
                        actionLabel = "Importer un lot",
                        onAction = { state.wifi?.name?.let(onNewLotForWifi) },
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${FormatUtils.formatDurationLabel(state.lots.size, "lot", "lots")} • ${state.totalTickets} tickets",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Du plus récent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        items(state.lots, key = { it.id }) { lot ->
                            val pdfOk = state.pdfAvailability[lot.id] == true
                            LotCard(
                                lot = lot,
                                pdfExists = pdfOk,
                                onClick = { onOpenLot(lot.id) },
                                onTrash = { lotToTrash = lot },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Renommer le dossier Wi-Fi") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    label = { Text("Nom du Wi-Fi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameWifi(renameValue)
                        showRenameDialog = false
                    },
                    enabled = renameValue.isNotBlank(),
                ) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Annuler") }
            },
        )
    }

    if (showCustomizeDialog) {
        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = { Text("Personnaliser le Wi-Fi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customPhone,
                        onValueChange = { customPhone = it },
                        label = { Text("Téléphone de contact (PDF)") },
                        placeholder = { Text("ex. +226 ...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customize_phone_input"),
                    )
                    OutlinedTextField(
                        value = customInstructions,
                        onValueChange = { customInstructions = it },
                        label = { Text("Consignes de connexion (PDF)") },
                        placeholder = { Text("ex. Connectez-vous puis saisissez le code") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customize_instructions_input"),
                    )
                    OutlinedTextField(
                        value = customHotspotUrl,
                        onValueChange = { customHotspotUrl = it },
                        label = { Text("URL portail hotspot (optionnel)") },
                        placeholder = { Text("ex. http://wifi.local/login") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customize_hotspot_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("customize_pick_logo_button"),
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (customLogoPath.isNotBlank()) "Changer logo" else "Ajouter logo")
                        }
                        if (customLogoPath.isNotBlank()) {
                            TextButton(onClick = { customLogoPath = "" }) {
                                Text("Retirer")
                            }
                        }
                    }
                    if (customLogoPath.isNotBlank()) {
                        Text(
                            text = "Logo local enregistré (hors ligne).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateCustomization(
                            contactPhone = customPhone,
                            instructions = customInstructions,
                            hotspotUrl = customHotspotUrl,
                            logoPath = customLogoPath,
                        )
                        showCustomizeDialog = false
                    },
                    modifier = Modifier.testTag("customize_save_button"),
                ) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomizeDialog = false }) { Text("Annuler") }
            },
        )
    }

    if (showTrashWifiDialog) {
        ConfirmActionDialog(
            title = "Supprimer ce dossier ?",
            message = "Le dossier « ${state.wifi?.name} » et tous ses lots seront placés dans la corbeille pendant 30 jours.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                showTrashWifiDialog = false
                viewModel.moveWifiToTrash(onBack)
            },
            onDismiss = { showTrashWifiDialog = false },
        )
    }

    lotToTrash?.let { lot ->
        ConfirmActionDialog(
            title = "Déplacer ce lot à la corbeille ?",
            message = "Le lot « ${lot.name} » (${lot.ticketCount} tickets) sera conservé 30 jours avant effacement définitif.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.moveLotToTrash(lot.id)
                lotToTrash = null
            },
            onDismiss = { lotToTrash = null },
        )
    }
}

@Composable
private fun LotCard(
    lot: LotWithWifi,
    pdfExists: Boolean,
    onClick: () -> Unit,
    onTrash: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("lot_card_${lot.id}"),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lot.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = FormatUtils.formatDateTime(lot.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onTrash) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Supprimer le lot",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (lot.duration.isNotBlank() || lot.price.isNotBlank()) {
                    val tariff = listOf(lot.duration, lot.currency, lot.price)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    InfoPill(
                        text = tariff,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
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
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (pdfExists) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = lot.pdfFileName ?: "PDF disponible",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (lot.pdfUri == null) "PDF non généré" else "PDF introuvable — régénérable",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
