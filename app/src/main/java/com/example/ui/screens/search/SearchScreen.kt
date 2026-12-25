package com.example.ui.screens.search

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LotWithWifi
import com.example.data.local.TicketSearchResult
import com.example.data.local.TicketStatus
import com.example.domain.model.PeriodFilter
import com.example.domain.model.SortOption
import com.example.domain.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoPill
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenLot: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filters = state.filters

    var showFilters by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Tickets, 1 = Lots

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recherche globale",
                        style = MaterialTheme.typography.headlineMedium,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = filters.query,
                            onValueChange = viewModel::setQuery,
                            placeholder = { Text("Code partiel, Wi-Fi ou nom de lot…") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (filters.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setQuery("") }) {
                                        Icon(Icons.Outlined.Clear, contentDescription = "Effacer la recherche")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_input_field"),
                        )

                        IconButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier.testTag("search_toggle_filters_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (filters.activeFilterCount > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                            Text(filters.activeFilterCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.FilterList, contentDescription = "Filtres")
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("search_sort_button"),
                            ) {
                                Icon(Icons.Outlined.Sort, contentDescription = "Trier")
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.labelFr,
                                                fontWeight = if (filters.sort == option) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = {
                                            viewModel.setSort(option)
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showFilters) {
                        FilterPanel(
                            state = state,
                            onSelectWifi = viewModel::setWifi,
                            onSelectPeriod = { period ->
                                if (period == PeriodFilter.CUSTOM) {
                                    showDatePicker = true
                                } else {
                                    viewModel.setPeriod(period)
                                }
                            },
                            onSelectDuration = viewModel::setDuration,
                            onSelectPrice = viewModel::setPrice,
                            onSelectStatus = viewModel::setStatus,
                            onClearAll = viewModel::clearFilters,
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("search_tab_tickets"),
                        ) {
                            Text("Tickets (${state.totalTicketCount})")
                        }
                        SegmentedButton(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("search_tab_lots"),
                        ) {
                            Text("Lots (${state.lotResults.size})")
                        }
                    }
                }
            }

            if (activeTab == 0) {
                if (state.ticketResults.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Outlined.Search,
                            title = "Aucun ticket trouvé",
                            description = "Essayez un autre fragment de code ou réinitialisez les filtres actifs.",
                            actionLabel = if (filters.activeFilterCount > 0) "Effacer les filtres" else null,
                            onAction = if (filters.activeFilterCount > 0) viewModel::clearFilters else null,
                        )
                    }
                } else {
                    item {
                        Text(
                            text = "${state.ticketResults.size} / ${state.totalTicketCount} tickets affichés",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("search_pagination_count"),
                        )
                    }
                    items(state.ticketResults, key = { it.ticketId }) { item ->
                        SearchTicketCard(
                            item = item,
                            onClick = { onOpenLot(item.lotId) },
                            onStatusChange = { status -> viewModel.updateTicketStatus(item.ticketId, status) },
                        )
                    }
                    if (state.hasMoreTickets) {
                        item {
                            OutlinedButton(
                                onClick = viewModel::loadMoreTickets,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("search_load_more_button"),
                            ) {
                                Text("Charger plus (${state.totalTicketCount - state.ticketResults.size} restants)")
                            }
                        }
                    }
                }
            } else {
                if (state.lotResults.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Outlined.Folder,
                            title = "Aucun lot trouvé",
                            description = "Modifiez votre recherche ou vos critères de filtrage.",
                        )
                    }
                } else {
                    items(state.lotResults, key = { it.id }) { lot ->
                        SearchLotCard(lot = lot, onClick = { onOpenLot(lot.id) })
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filters.customStartMillis,
            initialSelectedEndDateMillis = filters.customEndMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setCustomDateRange(
                            pickerState.selectedStartDateMillis,
                            pickerState.selectedEndDateMillis,
                        )
                        showDatePicker = false
                    }
                ) { Text("Appliquer") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            },
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        "Choisir une période",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                modifier = Modifier.height(440.dp),
            )
        }
    }
}

@Composable
private fun FilterPanel(
    state: SearchUiState,
    onSelectWifi: (Long?) -> Unit,
    onSelectPeriod: (PeriodFilter) -> Unit,
    onSelectDuration: (String?) -> Unit,
    onSelectPrice: (String?) -> Unit,
    onSelectStatus: (TicketStatus?) -> Unit,
    onClearAll: () -> Unit,
) {
    val filters = state.filters
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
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
                Text("Filtres combinables", style = MaterialTheme.typography.titleSmall)
                if (filters.activeFilterCount > 0) {
                    TextButton(onClick = onClearAll) { Text("Tout effacer") }
                }
            }

            if (state.wifis.isNotEmpty()) {
                Text("Wi-Fi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = filters.wifiId == null,
                        onClick = { onSelectWifi(null) },
                        label = { Text("Tous") },
                    )
                    state.wifis.forEach { w ->
                        FilterChip(
                            selected = filters.wifiId == w.id,
                            onClick = { onSelectWifi(if (filters.wifiId == w.id) null else w.id) },
                            label = { Text(w.name) },
                        )
                    }
                }
            }

            Text("Période", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PeriodFilter.entries.forEach { period ->
                    val label = if (period == PeriodFilter.CUSTOM && filters.period == PeriodFilter.CUSTOM && filters.customStartMillis != null) {
                        "${FormatUtils.formatDateShort(filters.customStartMillis)} – ${FormatUtils.formatDateShort(filters.customEndMillis)}"
                    } else {
                        period.labelFr
                    }
                    FilterChip(
                        selected = filters.period == period,
                        onClick = { onSelectPeriod(period) },
                        leadingIcon = if (period == PeriodFilter.CUSTOM) {
                            { Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(label) },
                    )
                }
            }

            if (state.durations.isNotEmpty()) {
                Text("Durée", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = filters.duration == null,
                        onClick = { onSelectDuration(null) },
                        label = { Text("Toutes") },
                    )
                    state.durations.forEach { dur ->
                        FilterChip(
                            selected = filters.duration == dur,
                            onClick = { onSelectDuration(if (filters.duration == dur) null else dur) },
                            label = { Text(dur) },
                        )
                    }
                }
            }

            if (state.prices.isNotEmpty()) {
                Text("Prix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = filters.price == null,
                        onClick = { onSelectPrice(null) },
                        label = { Text("Tous") },
                    )
                    state.prices.forEach { price ->
                        FilterChip(
                            selected = filters.price == price,
                            onClick = { onSelectPrice(if (filters.price == price) null else price) },
                            label = { Text(price) },
                        )
                    }
                }
            }

            Text("Statut", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = filters.status == null,
                    onClick = { onSelectStatus(null) },
                    label = { Text("Tous") },
                )
                TicketStatus.entries.forEach { st ->
                    FilterChip(
                        selected = filters.status == st,
                        onClick = { onSelectStatus(if (filters.status == st) null else st) },
                        label = { Text(st.labelFr) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTicketCard(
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
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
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

@Composable
private fun SearchLotCard(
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
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = lot.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${lot.wifiName}  •  ${FormatUtils.formatDateTime(lot.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPill(
                    text = "${lot.ticketCount} tickets",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                val tariff = listOf(lot.duration, lot.currency, lot.price).filter { it.isNotBlank() }.joinToString(" ")
                if (tariff.isNotBlank()) {
                    InfoPill(text = tariff)
                }
            }
        }
    }
}
