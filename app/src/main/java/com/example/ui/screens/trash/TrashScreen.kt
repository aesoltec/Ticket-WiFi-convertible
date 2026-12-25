package com.example.ui.screens.trash

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.util.FormatUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: TrashViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var deleteConfirmAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Corbeille (30 jours)", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    if (!state.isEmpty) {
                        TextButton(onClick = { showEmptyConfirm = true }) {
                            Text("Vider", color = MaterialTheme.colorScheme.error)
                        }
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
                state.isEmpty -> {
                    EmptyStateView(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Corbeille vide",
                        description = "Les dossiers Wi-Fi et lots supprimés sont conservés ici 30 jours avant effacement définitif.",
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.trashedWifis.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Dossiers Wi-Fi supprimés",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(state.trashedWifis, key = { "w_${it.id}" }) { wifi ->
                                val daysLeft = FormatUtils.daysRemainingInTrash(wifi.trashedAt)
                                TrashItemCard(
                                    icon = Icons.Outlined.Folder,
                                    title = wifi.name,
                                    subtitle = "Supprimé le ${FormatUtils.formatDateShort(wifi.trashedAt)}",
                                    daysLeft = daysLeft,
                                    onRestore = { viewModel.restoreWifi(wifi.id) },
                                    onDeleteForever = {
                                        deleteConfirmAction = "Supprimer définitivement « ${wifi.name} » et tous ses tickets ?" to {
                                            viewModel.deleteWifiPermanently(wifi.id)
                                        }
                                    },
                                )
                            }
                        }

                        if (state.trashedLots.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Lots supprimés",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            items(state.trashedLots, key = { "l_${it.id}" }) { lot ->
                                val daysLeft = FormatUtils.daysRemainingInTrash(lot.trashedAt)
                                TrashItemCard(
                                    icon = Icons.Outlined.PictureAsPdf,
                                    title = lot.name,
                                    subtitle = "${lot.wifiName} • ${lot.ticketCount} tickets",
                                    daysLeft = daysLeft,
                                    onRestore = { viewModel.restoreLot(lot.id) },
                                    onDeleteForever = {
                                        deleteConfirmAction = "Supprimer définitivement le lot « ${lot.name} » ?" to {
                                            viewModel.deleteLotPermanently(lot.id)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        ConfirmActionDialog(
            title = "Vider la corbeille ?",
            message = "Tous les éléments de la corbeille seront définitivement supprimés. Cette action est irréversible.",
            confirmLabel = "Tout supprimer",
            isDestructive = true,
            onConfirm = {
                showEmptyConfirm = false
                viewModel.emptyTrash()
            },
            onDismiss = { showEmptyConfirm = false },
        )
    }

    deleteConfirmAction?.let { (message, action) ->
        ConfirmActionDialog(
            title = "Suppression définitive",
            message = message,
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                deleteConfirmAction = null
                action()
            },
            onDismiss = { deleteConfirmAction = null },
        )
    }
}

@Composable
private fun TrashItemCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    daysLeft: Int,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InfoPill(
                    text = if (daysLeft <= 1) "Expire bientôt" else "$daysLeft jours restants",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            IconButton(onClick = onRestore) {
                Icon(
                    Icons.Outlined.RestoreFromTrash,
                    contentDescription = "Restaurer",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onDeleteForever) {
                Icon(
                    Icons.Outlined.DeleteForever,
                    contentDescription = "Supprimer définitivement",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
