package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AidatUiState
import com.example.ui.components.ApartmentCard
import com.example.ui.components.ApartmentDetailContent
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ApartmentsScreen(
    uiState: AidatUiState,
    isExpandedSplit: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onAddApartmentClick: () -> Unit,
    onApartmentClick: (Long) -> Unit,
    onCloseDetail: () -> Unit,
    onCall: (String) -> Unit,
    onMarkFullYearPaid: (aptId: Long, aptNo: Int) -> Unit,
    onOpenMessage: (Long) -> Unit,
    onUpdateInfo: (aptId: Long, no: Int, name: String, phone: String) -> Unit,
    onToggleExempt: (aptId: Long, exempt: Boolean) -> Unit,
    onDeleteApartment: (aptId: Long, label: String) -> Unit,
    onToggleMonthPaid: (aptId: Long, monthIdx: Int) -> Unit,
    onUpdateMonthPayment: (aptId: Long, monthIdx: Int, amount: Double, date: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ledger = uiState.ledger
    val filtered = remember(ledger.apartments, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) ledger.apartments
        else ledger.apartments.filter {
            it.name.lowercase().contains(q) ||
                it.no.toString().contains(q) ||
                it.phone.contains(q)
        }
    }

    if (isExpandedSplit) {
        val semantic = LocalSemanticColors.current
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left Master Pane
            Column(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ApartmentsHeaderBar(
                    totalCount = ledger.apartments.size,
                    year = ledger.year,
                    onAddApartmentClick = onAddApartmentClick
                )
                ApartmentSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchQueryChange
                )
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.DoorFront,
                        title = if (ledger.apartments.isEmpty()) "Henüz daire kaydı bulunmuyor" else "Aramanızla eşleşen daire yok",
                        subtitle = if (ledger.apartments.isEmpty()) "Yeni daire ekleyerek aidat takibini başlatın." else "Farklı bir isim veya daire numarası deneyin.",
                        actionLabel = if (ledger.apartments.isEmpty()) "Daire Ekle" else null,
                        onActionClick = if (ledger.apartments.isEmpty()) onAddApartmentClick else null
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items = filtered, key = { it.id }) { apt ->
                            ApartmentCard(
                                apartment = apt,
                                monthlyFee = ledger.monthlyFee,
                                isSelected = uiState.selectedAptId == apt.id,
                                onClick = { onApartmentClick(apt.id) }
                            )
                        }
                    }
                }
            }

            // Right Detail Pane
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
            ) {
                val selected = uiState.selectedApartment ?: filtered.firstOrNull()
                if (selected != null) {
                    ApartmentDetailContent(
                        apartment = selected,
                        year = ledger.year,
                        monthlyFee = ledger.monthlyFee,
                        showCloseButton = false,
                        onClose = onCloseDetail,
                        onCall = onCall,
                        onMarkFullYearPaid = { onMarkFullYearPaid(selected.id, selected.no) },
                        onOpenMessage = { onOpenMessage(selected.id) },
                        onUpdateInfo = { no, name, phone -> onUpdateInfo(selected.id, no, name, phone) },
                        onToggleExempt = { onToggleExempt(selected.id, it) },
                        onDeleteApartment = { onDeleteApartment(selected.id, "Daire ${selected.no} (${selected.name})") },
                        onToggleMonthPaid = { onToggleMonthPaid(selected.id, it) },
                        onUpdateMonthPayment = { idx, amt, date -> onUpdateMonthPayment(selected.id, idx, amt, date) }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Filled.DoorFront,
                            title = "Daire Detay Paneli",
                            subtitle = "Aylık aidat ödemelerini düzenlemek ve sakinle iletişime geçmek için soldan bir daire seçin veya yeni daire ekleyin.",
                            actionLabel = "Daire Ekle",
                            onActionClick = onAddApartmentClick
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "apts_header") {
                ApartmentsHeaderBar(
                    totalCount = ledger.apartments.size,
                    year = ledger.year,
                    onAddApartmentClick = onAddApartmentClick
                )
            }
            if (ledger.apartments.isNotEmpty()) {
                item(key = "apts_search") {
                    ApartmentSearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(key = "apts_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.DoorFront,
                        title = if (ledger.apartments.isEmpty()) "Henüz daire kaydı bulunmuyor" else "Eşleşen daire bulunamadı",
                        subtitle = if (ledger.apartments.isEmpty()) "Apartman sakinlerini ekleyerek ${ledger.year} yılı aidatlarını takip edin." else "Arama terimini temizleyerek tüm daireleri görebilirsiniz.",
                        actionLabel = if (ledger.apartments.isEmpty()) "İsim / Daire Ekle" else null,
                        onActionClick = if (ledger.apartments.isEmpty()) onAddApartmentClick else null
                    )
                }
            } else {
                items(items = filtered, key = { it.id }) { apt ->
                    ApartmentCard(
                        apartment = apt,
                        monthlyFee = ledger.monthlyFee,
                        onClick = { onApartmentClick(apt.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApartmentsHeaderBar(
    totalCount: Int,
    year: Int,
    onAddApartmentClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Tüm Daireler ($totalCount)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.label_year_format, year),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onAddApartmentClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier = Modifier.testTag("add_apartment_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("İsim Ekle")
        }
    }
}

@Composable
private fun ApartmentSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Daire no veya sakin adı ara...") },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Aramayı temizle",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("apartment_search_input")
    )
}
