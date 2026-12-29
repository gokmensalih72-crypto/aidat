package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AidatFormatters
import com.example.data.ApartmentItem
import com.example.data.GlobalStats
import com.example.data.OverviewFilter
import com.example.ui.AidatUiState
import com.example.ui.components.ApartmentCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.Emerald500
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.Teal600

@Composable
fun OverviewScreen(
    uiState: AidatUiState,
    isWideScreen: Boolean,
    onSelectFilter: (OverviewFilter) -> Unit,
    onApartmentClick: (Long) -> Unit,
    onEditMonthlyFeeClick: () -> Unit,
    onNavigateExpenses: () -> Unit,
    onAddApartmentClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledger = uiState.ledger
    val stats = uiState.stats

    val filteredApartments = remember(ledger.apartments, ledger.monthlyFee, uiState.overviewFilter) {
        ledger.apartments.filter { apt ->
            val s = AidatFormatters.computeAptStats(apt, ledger.monthlyFee)
            when (uiState.overviewFilter) {
                OverviewFilter.ALL -> true
                OverviewFilter.PAID -> !apt.exempt && s.paid > 0.0
                OverviewFilter.PENDING -> !apt.exempt && s.remaining > 0.0
                OverviewFilter.FULL -> !apt.exempt && s.remaining == 0.0 && ledger.monthlyFee > 0.0
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = if (isWideScreen) 24.dp else 16.dp,
            end = if (isWideScreen) 24.dp else 16.dp,
            top = 16.dp,
            bottom = 104.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hero_summary") {
            FinancialSummaryHeroCard(
                year = ledger.year,
                monthlyFee = ledger.monthlyFee,
                stats = stats,
                isWideScreen = isWideScreen,
                onEditMonthlyFeeClick = onEditMonthlyFeeClick,
                onNavigateExpenses = onNavigateExpenses
            )
        }

        item(key = "filter_chips") {
            OverviewFilterRow(
                currentFilter = uiState.overviewFilter,
                totalCount = ledger.apartments.size,
                stats = stats,
                isWideScreen = isWideScreen,
                onSelectFilter = onSelectFilter
            )
        }

        if (filteredApartments.isEmpty()) {
            item(key = "empty_overview") {
                if (ledger.apartments.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Apartment,
                        title = "Henüz daire kaydı yok",
                        subtitle = "Apartmanınızdaki daireleri ekleyerek ${ledger.year} yılı aidat takibine başlayın.",
                        actionLabel = "İlk Daireyi Ekle",
                        onActionClick = onAddApartmentClick
                    )
                } else {
                    EmptyStateCard(
                        icon = Icons.Filled.Apartment,
                        title = "Bu filtreye uygun daire bulunamadı",
                        subtitle = "Tüm daireleri görmek için 'Tümü' filtresini seçebilirsiniz."
                    )
                }
            }
        } else if (isWideScreen) {
            val rows = filteredApartments.chunked(2)
            items(items = rows, key = { row -> row.joinToString("_") { it.id.toString() } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { apt ->
                        ApartmentCard(
                            apartment = apt,
                            monthlyFee = ledger.monthlyFee,
                            isSelected = uiState.selectedAptId == apt.id,
                            onClick = { onApartmentClick(apt.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(items = filteredApartments, key = { it.id }) { apt ->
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

@Composable
private fun FinancialSummaryHeroCard(
    year: Int,
    monthlyFee: Double,
    stats: GlobalStats,
    isWideScreen: Boolean,
    onEditMonthlyFeeClick: () -> Unit,
    onNavigateExpenses: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val animatedPercent by animateFloatAsState(
        targetValue = (stats.percent / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 220f),
        label = "global_progress"
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$year TAHSİLAT DURUMU",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = semantic.positiveContainer
                ) {
                    Text(
                        text = "%${formatPercent(stats.percent)} Tamamlandı",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onPositiveContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = AidatFormatters.formatTL(stats.totalPaid),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    onClick = onEditMonthlyFeeClick,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("monthly_fee_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Aylık: ${AidatFormatters.formatTL(monthlyFee)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedPercent)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Emerald500, Teal600)))
                )
            }

            // 4 KPI Grid (2x2 on phone, 4-across on wide screen)
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        icon = Icons.Filled.Schedule,
                        label = "Kalan Alacak",
                        value = AidatFormatters.formatTL(stats.totalRemaining),
                        containerColor = semantic.dangerContainer,
                        accentColor = semantic.onDangerContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        icon = Icons.Filled.TrackChanges,
                        label = "Yıllık Hedef",
                        value = AidatFormatters.formatTL(stats.totalTarget),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        icon = Icons.Filled.ReceiptLong,
                        label = "Toplam Gider",
                        value = AidatFormatters.formatTL(stats.totalExpenses),
                        containerColor = semantic.warningContainer,
                        accentColor = semantic.onWarningContainer,
                        onClick = onNavigateExpenses,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        icon = Icons.Filled.AccountBalanceWallet,
                        label = "Net Kasa",
                        value = AidatFormatters.formatTL(stats.netBalance),
                        containerColor = semantic.positiveContainer,
                        accentColor = if (stats.netBalance < 0.0) semantic.danger else semantic.onPositiveContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            icon = Icons.Filled.Schedule,
                            label = "Kalan Alacak",
                            value = AidatFormatters.formatTL(stats.totalRemaining),
                            containerColor = semantic.dangerContainer,
                            accentColor = semantic.onDangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            icon = Icons.Filled.TrackChanges,
                            label = "Yıllık Hedef",
                            value = AidatFormatters.formatTL(stats.totalTarget),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            icon = Icons.Filled.ReceiptLong,
                            label = "Toplam Gider",
                            value = AidatFormatters.formatTL(stats.totalExpenses),
                            containerColor = semantic.warningContainer,
                            accentColor = semantic.onWarningContainer,
                            onClick = onNavigateExpenses,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            icon = Icons.Filled.AccountBalanceWallet,
                            label = "Net Kasa",
                            value = AidatFormatters.formatTL(stats.netBalance),
                            containerColor = semantic.positiveContainer,
                            accentColor = if (stats.netBalance < 0.0) semantic.danger else semantic.onPositiveContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Extra income ribbon when > 0
            if (stats.totalExtraIncome > 0.0) {
                Surface(
                    onClick = onNavigateExpenses,
                    shape = RoundedCornerShape(16.dp),
                    color = semantic.extraIncomeContainer,
                    border = BorderStroke(1.dp, semantic.extraIncome.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddCircle,
                                contentDescription = null,
                                tint = semantic.extraIncome,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Ek Gelirler (Olağan Dışı Toplanan)",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.onExtraIncomeContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "+${AidatFormatters.formatTL(stats.totalExtraIncome)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = semantic.onExtraIncomeContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    icon: ImageVector,
    label: String,
    value: String,
    containerColor: Color,
    accentColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            modifier = modifier
        ) {
            content()
        }
    } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            modifier = modifier
        ) {
            content()
        }
    }
}

@Composable
private fun OverviewFilterRow(
    currentFilter: OverviewFilter,
    totalCount: Int,
    stats: GlobalStats,
    isWideScreen: Boolean,
    onSelectFilter: (OverviewFilter) -> Unit
) {
    val items = listOf(
        Triple(OverviewFilter.ALL, "Tümü ($totalCount)", "filter_all"),
        Triple(OverviewFilter.PENDING, "Bekleyen (${stats.pendingCount})", "filter_pending"),
        Triple(OverviewFilter.FULL, "Tamamlandı (${stats.fullyPaidCount})", "filter_full"),
        Triple(OverviewFilter.PAID, "Ödeyen (${stats.paidAnyCount}/${stats.activeCount})", "filter_paid")
    )

    if (isWideScreen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { (filter, label, tag) ->
                FilterPill(
                    label = label,
                    selected = currentFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag(tag)
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (filter, label, tag) ->
                        FilterPill(
                            label = label,
                            selected = currentFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.tertiary else semantic.cardBorder
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onTertiary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatPercent(percent: Double): String {
    return if (percent % 1.0 == 0.0) percent.toInt().toString()
    else String.format(java.util.Locale.forLanguageTag("tr-TR"), "%.1f", percent)
}
