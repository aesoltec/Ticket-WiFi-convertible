package com.example.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReprintBottomSheet(
    state: LotDetailUiState,
    initialScope: ReprintScope = ReprintScope.ALL,
    computeSubset: (ReprintScope, Int, String) -> List<TicketEntity>,
    onPrint: (tickets: List<TicketEntity>, isDuplicata: Boolean, suffix: String) -> Unit,
    onShare: (tickets: List<TicketEntity>, isDuplicata: Boolean, suffix: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var scope by remember { mutableStateOf(initialScope) }
    var pageNumber by remember { mutableIntStateOf(1) }
    var pageInput by remember { mutableStateOf("1") }
    var rangeText by remember { mutableStateOf("1 à ${minOf(10, state.tickets.size)}") }
    var isDuplicata by remember(state.duplicataDefault) { mutableStateOf(state.duplicataDefault) }
    var includeSoldTickets by remember { mutableStateOf(false) }
    var includeCancelledTickets by remember { mutableStateOf(false) }

    val totalPages = state.totalPages.coerceAtLeast(1)
    val rawSubset = remember(scope, pageNumber, rangeText, state.tickets, state.selectedTicketIds) {
        computeSubset(scope, pageNumber, rangeText)
    }
    val soldCount = remember(rawSubset) { rawSubset.count { it.status == TicketStatus.VENDU } }
    val cancelledCount = remember(rawSubset) { rawSubset.count { it.status == TicketStatus.ANNULE } }
    val finalTickets = remember(rawSubset, includeSoldTickets, includeCancelledTickets) {
        com.example.domain.pdf.PrintPolicy.filterReprintTickets(
            rawTickets = rawSubset,
            includeSold = includeSoldTickets,
            includeCancelled = includeCancelledTickets,
        )
    }
    val suffix = when (scope) {
        ReprintScope.ALL -> "complet"
        ReprintScope.SINGLE_PAGE -> "page$pageNumber"
        ReprintScope.RANGE -> "plage"
        ReprintScope.SELECTION -> "selection"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Réimprimer les tickets",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Reprend exactement les mêmes codes et numéros d'origine.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Scope options
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReprintScope.entries.forEach { option ->
                    val enabled = option != ReprintScope.SELECTION || state.selectedTicketIds.isNotEmpty()
                    val selected = scope == option
                    val subtitle = when (option) {
                        ReprintScope.ALL -> "${state.tickets.size} ticket(s)"
                        ReprintScope.SINGLE_PAGE -> "De 1 à $totalPages"
                        ReprintScope.RANGE -> "Par numéros [n]"
                        ReprintScope.SELECTION -> {
                            if (state.selectedTicketIds.isEmpty()) "Sélectionnez des tickets dans l'onglet Codes"
                            else "${state.selectedTicketIds.size} sélectionné(s)"
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .clickable(enabled = enabled) { scope = option }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = if (enabled) { { scope = option } } else null,
                            enabled = enabled,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.labelFr,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (scope == ReprintScope.SINGLE_PAGE) {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { raw ->
                        pageInput = raw.filter { it.isDigit() }
                        pageNumber = (pageInput.toIntOrNull() ?: 1).coerceIn(1, totalPages)
                    },
                    label = { Text("Numéro de page (1 à $totalPages)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (scope == ReprintScope.RANGE) {
                OutlinedTextField(
                    value = rangeText,
                    onValueChange = { rangeText = it },
                    label = { Text("Plage de numéros") },
                    placeholder = { Text("Ex. 12 à 40  ou  1, 5, 10-15") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reprint_range_input"),
                )
            }

            // Sold tickets warning & exclusion by default
            if (soldCount > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "$soldCount ticket(s) déjà vendu(s) détecté(s)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = "Par sécurité, les tickets marqués « Vendu » sont exclus par défaut de la réimpression.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeSoldTickets = !includeSoldTickets },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = includeSoldTickets,
                                onCheckedChange = { includeSoldTickets = it },
                            )
                            Text(
                                text = "Inclure quand même les tickets vendus",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Cancelled tickets warning & exclusion by default
            if (cancelledCount > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "$cancelledCount ticket(s) annulé(s) détecté(s)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Text(
                            text = "Les tickets marqués « Annulé » sont exclus par défaut et leur statut ne sera jamais modifié.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeCancelledTickets = !includeCancelledTickets },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = includeCancelledTickets,
                                onCheckedChange = { includeCancelledTickets = it },
                                modifier = Modifier.testTag("reprint_include_cancelled_checkbox"),
                            )
                            Text(
                                text = "Inclure quand même les tickets annulés",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // DUPLICATA switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable { isDuplicata = !isDuplicata }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Marquer « DUPLICATA »",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Ajoute un filigrane discret sur chaque page réimprimée",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isDuplicata,
                    onCheckedChange = { isDuplicata = it },
                    modifier = Modifier.testTag("reprint_duplicata_switch"),
                )
            }

            Text(
                text = "Prêt à générer : ${finalTickets.size} ticket(s) • ${state.template.pageCount(finalTickets.size)} page(s)",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onShare(finalTickets, isDuplicata, suffix) },
                    enabled = finalTickets.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("reprint_share_button"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Partager")
                }
                Button(
                    onClick = { onPrint(finalTickets, isDuplicata, suffix) },
                    enabled = finalTickets.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("reprint_print_button"),
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Imprimer")
                }
            }
        }
    }
}
