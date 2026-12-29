package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AidatFormatters
import com.example.data.CashTransaction
import com.example.data.EXPENSE_CATEGORIES
import com.example.data.EXTRA_INCOME_CATEGORIES
import com.example.data.TransactionType
import com.example.ui.AidatUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TurkishDatePickerModal
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ExpensesScreen(
    uiState: AidatUiState,
    isWideScreen: Boolean,
    onAddTransaction: (type: TransactionType, title: String, category: String, amount: Double, isoDate: String) -> Unit,
    onDeleteTransaction: (id: Long, type: TransactionType) -> Unit,
    onImportBankCsvClick: () -> Unit,
    onExportExpensesCsvClick: () -> Unit,
    onConfirmBankImport: (includeExtraIncome: Boolean) -> Unit,
    onDismissBankImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val stats = uiState.stats
    val ledger = uiState.ledger

    // Bank CSV income confirmation dialog
    val bankPreview = uiState.pendingBankImport
    if (bankPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissBankImport,
            title = { Text("Gelir Satırları Bulundu") },
            text = {
                Text(
                    "${bankPreview.expenses.size} gider ve ${bankPreview.extraIncomes.size} gelir satırı tespit edildi. " +
                        "Gelir satırları Ek Gelir olarak eklensin mi?\n(Aidat ödemesi iseler 'Sadece Giderler' seçin; dairelerde zaten sayılıyor.)"
                )
            },
            confirmButton = {
                Button(onClick = { onConfirmBankImport(true) }) {
                    Text("Ek Gelirleri de Ekle")
                }
            },
            dismissButton = {
                TextButton(onClick = { onConfirmBankImport(false) }) {
                    Text("Sadece Giderler")
                }
            }
        )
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
        // 3-Metric Summary Card
        item(key = "cashflow_summary") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CashflowMetricColumn(
                        label = "EK GELİR",
                        value = "+${AidatFormatters.formatTL(stats.totalExtraIncome)}",
                        color = semantic.extraIncome,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(36.dp),
                        color = semantic.cardBorder
                    )
                    CashflowMetricColumn(
                        label = "GİDER",
                        value = "-${AidatFormatters.formatTL(stats.totalExpenses)}",
                        color = semantic.danger,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(36.dp),
                        color = semantic.cardBorder
                    )
                    CashflowMetricColumn(
                        label = "NET KASA",
                        value = AidatFormatters.formatTL(stats.netBalance),
                        color = if (stats.netBalance < 0.0) semantic.danger else semantic.positive,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Forms (Side-by-side on wide screens, stacked on phones)
        item(key = "entry_forms") {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TransactionEntryCard(
                        type = TransactionType.EXPENSE,
                        onSubmit = { title, cat, amt, date ->
                            onAddTransaction(TransactionType.EXPENSE, title, cat, amt, date)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TransactionEntryCard(
                        type = TransactionType.EXTRA_INCOME,
                        onSubmit = { title, cat, amt, date ->
                            onAddTransaction(TransactionType.EXTRA_INCOME, title, cat, amt, date)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TransactionEntryCard(
                        type = TransactionType.EXPENSE,
                        onSubmit = { title, cat, amt, date ->
                            onAddTransaction(TransactionType.EXPENSE, title, cat, amt, date)
                        }
                    )
                    TransactionEntryCard(
                        type = TransactionType.EXTRA_INCOME,
                        onSubmit = { title, cat, amt, date ->
                            onAddTransaction(TransactionType.EXTRA_INCOME, title, cat, amt, date)
                        }
                    )
                }
            }
        }

        // Bank CSV Import / Export Card
        item(key = "bank_csv_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Banka CSV (Gider-Gelir)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onExportExpensesCsvClick,
                            modifier = Modifier.testTag("export_expenses_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV İndir")
                        }
                    }
                    Text(
                        text = "Bankadan indirdiğiniz CSV hesap hareketleri tablosunu seçerek gider ve ek gelirleri topluca ekleyebilir veya CSV formatında dışa aktarabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onImportBankCsvClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("import_bank_csv_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CSV Hesap Hareketi Seç ve İçe Aktar")
                    }
                }
            }
        }

        // Extra Incomes List Section
        item(key = "extra_incomes_header") {
            Text(
                text = "KAYITLI EK GELİRLER (${ledger.extraIncomes.size})",
                style = MaterialTheme.typography.labelMedium,
                color = semantic.extraIncome,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        if (ledger.extraIncomes.isEmpty()) {
            item(key = "extra_incomes_empty") {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    title = "${ledger.year} yılı için ek gelir kaydı yok",
                    subtitle = "Demirbaş, onarım katkısı veya ortak alan gelirlerini yukarıdaki formdan ekleyebilirsiniz."
                )
            }
        } else {
            items(items = ledger.extraIncomes, key = { "inc_${it.id}" }) { item ->
                TransactionRowCard(
                    tx = item,
                    onDelete = { onDeleteTransaction(item.id, TransactionType.EXTRA_INCOME) }
                )
            }
        }

        // Expenses List Section
        item(key = "expenses_header") {
            Text(
                text = "KAYITLI GİDERLER (${ledger.expenses.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        if (ledger.expenses.isEmpty()) {
            item(key = "expenses_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = "${ledger.year} yılı için henüz gider eklenmedi",
                    subtitle = "Elektrik, su, doğalgaz, asansör ve bakım harcamalarınızı buradan takip edebilirsiniz."
                )
            }
        } else {
            items(items = ledger.expenses, key = { "exp_${it.id}" }) { item ->
                TransactionRowCard(
                    tx = item,
                    onDelete = { onDeleteTransaction(item.id, TransactionType.EXPENSE) }
                )
            }
        }
    }
}

@Composable
private fun CashflowMetricColumn(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TransactionEntryCard(
    type: TransactionType,
    onSubmit: (title: String, category: String, amount: Double, isoDate: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val isExtra = type == TransactionType.EXTRA_INCOME
    val categories = if (isExtra) EXTRA_INCOME_CATEGORIES else EXPENSE_CATEGORIES

    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var amountText by remember { mutableStateOf("") }
    var isoDate by remember { mutableStateOf(AidatFormatters.todayISO()) }
    var catMenuOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        TurkishDatePickerModal(
            onDateSelectedISO = { isoDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isExtra) semantic.extraIncomeContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isExtra) semantic.extraIncome.copy(alpha = 0.3f) else semantic.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AddCircle,
                    contentDescription = null,
                    tint = if (isExtra) semantic.extraIncome else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isExtra) "Ek Gelir Ekle" else "Yeni Gider Ekle",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        if (isExtra) "Açıklama (örn: Çatı onarımı ek toplama)"
                        else "Açıklama (örn: Merdiven elektriği)"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (isExtra) "extra_income_title_input" else "expense_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { catMenuOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text(
                            text = selectedCategory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    selectedCategory = cat
                                    catMenuOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    placeholder = { Text("Tutar (₺)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag(if (isExtra) "extra_income_amount_input" else "expense_amount_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(AidatFormatters.formatDateTR(isoDate), maxLines = 1)
                }

                Button(
                    onClick = {
                        val amt = AidatFormatters.parseTRNumber(amountText) ?: 0.0
                        onSubmit(title, selectedCategory, amt, isoDate)
                        if (title.isNotBlank() && amt > 0.0) {
                            title = ""
                            amountText = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = if (isExtra) ButtonDefaults.buttonColors(containerColor = semantic.extraIncome)
                    else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(48.dp)
                        .testTag(if (isExtra) "save_extra_income_button" else "save_expense_button")
                ) {
                    Text(if (isExtra) "Ek Geliri Kaydet" else "Gideri Kaydet")
                }
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: CashTransaction,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val isExtra = tx.type == TransactionType.EXTRA_INCOME

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isExtra) semantic.positive.copy(alpha = 0.35f) else semantic.cardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isExtra) semantic.positiveContainer else semantic.warningContainer
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForCategory(tx.category, isExtra),
                            contentDescription = null,
                            tint = if (isExtra) semantic.positive else semantic.warning,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tx.category}  •  ${tx.date.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${if (isExtra) "+" else "-"}${AidatFormatters.formatTL(tx.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isExtra) semantic.positive else semantic.danger
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_tx_${tx.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun iconForCategory(category: String, isExtra: Boolean): ImageVector {
    if (isExtra) return Icons.AutoMirrored.Filled.TrendingUp
    return when {
        category.contains("Elektrik", ignoreCase = true) -> Icons.Filled.Bolt
        category.contains("Su", ignoreCase = true) -> Icons.Filled.WaterDrop
        category.contains("Doğalgaz", ignoreCase = true) -> Icons.Filled.LocalFireDepartment
        category.contains("Temizlik", ignoreCase = true) -> Icons.Filled.CleaningServices
        category.contains("Asansör", ignoreCase = true) -> Icons.Filled.Elevator
        category.contains("Bakım", ignoreCase = true) -> Icons.Filled.Build
        else -> Icons.Filled.ReceiptLong
    }
}
