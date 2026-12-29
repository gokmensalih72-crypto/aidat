package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AidatFormatters
import com.example.data.ApartmentItem
import com.example.data.BuildingSettings
import com.example.data.MONTHS_TR
import com.example.data.MonthlyPayment
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ApartmentDetailContent(
    apartment: ApartmentItem,
    year: Int,
    monthlyFee: Double,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onCall: (String) -> Unit,
    onMarkFullYearPaid: () -> Unit,
    onOpenMessage: () -> Unit,
    onUpdateInfo: (no: Int, name: String, phone: String) -> Unit,
    onToggleExempt: (Boolean) -> Unit,
    onDeleteApartment: () -> Unit,
    onToggleMonthPaid: (monthIndex: Int) -> Unit,
    onUpdateMonthPayment: (monthIndex: Int, amount: Double, date: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val stats = remember(apartment, monthlyFee) {
        AidatFormatters.computeAptStats(apartment, monthlyFee)
    }

    var editNo by remember(apartment.id, apartment.no) { mutableStateOf(apartment.no.toString()) }
    var editName by remember(apartment.id, apartment.name) { mutableStateOf(apartment.name) }
    var editPhone by remember(apartment.id, apartment.phone) { mutableStateOf(apartment.phone) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var datePickerMonthIdx by remember { mutableStateOf<Int?>(null) }

    if (datePickerMonthIdx != null) {
        val mIdx = datePickerMonthIdx!!
        TurkishDatePickerModal(
            onDateSelectedISO = { iso ->
                val amt = apartment.payments.getOrNull(mIdx)?.amount ?: 0.0
                onUpdateMonthPayment(mIdx, amt, iso)
            },
            onDismiss = { datePickerMonthIdx = null }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Daireyi Çıkar") },
            text = { Text("Daire ${apartment.no} (${apartment.name}) ve $year yılına ait ödeme kayıtları listeden çıkarılacak. Onaylıyor musunuz?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteApartment()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daire ${apartment.no}  •  ${apartment.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ödenen: ${AidatFormatters.formatTL(stats.paid)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.positive
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Kalan: ${AidatFormatters.formatTL(stats.remaining)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (stats.remaining > 0.0) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showCloseButton) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_apt_detail_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = semantic.cardBorder)

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Direct Call button if phone exists
            if (apartment.phone.isNotBlank()) {
                item(key = "call_action") {
                    Button(
                        onClick = { onCall(apartment.phone) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ara: ${AidatFormatters.formatPhoneDisplay(apartment.phone)}")
                    }
                }
            }

            // Quick Actions Row
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onMarkFullYearPaid,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_full_year_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tüm Yılı Öde",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenMessage,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_message),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Edit Resident Info Card
            item(key = "edit_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = editNo,
                                onValueChange = { editNo = it.filter { c -> c.isDigit() } },
                                label = { Text("No") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .width(78.dp)
                                    .testTag("edit_apt_no_input")
                            )
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = { Text("Ad Soyad") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_apt_name_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = editPhone,
                                onValueChange = { editPhone = it },
                                label = { Text("Telefon (05xx...)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_apt_phone_input")
                            )
                            Button(
                                onClick = {
                                    onUpdateInfo(editNo.toIntOrNull() ?: apartment.no, editName, editPhone)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("save_apt_info_button")
                            ) {
                                Text(stringResource(R.string.action_save))
                            }
                        }

                        HorizontalDivider(color = semantic.cardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Switch(
                                    checked = apartment.exempt,
                                    onCheckedChange = onToggleExempt,
                                    modifier = Modifier.testTag("exempt_switch")
                                )
                                Text(
                                    text = stringResource(R.string.label_manager_exempt),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            TextButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = semantic.danger),
                                modifier = Modifier.testTag("delete_apt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Çıkar")
                            }
                        }
                    }
                }
            }

            // 12 Monthly Payment Cards
            itemsIndexed(
                items = apartment.payments,
                key = { idx, _ -> "month_${apartment.id}_$idx" }
            ) { idx, payment ->
                MonthPaymentRowCard(
                    monthName = "${MONTHS_TR[idx]} $year",
                    payment = payment,
                    onTogglePaid = { onToggleMonthPaid(idx) },
                    onAmountChanged = { newAmt -> onUpdateMonthPayment(idx, newAmt, payment.date) },
                    onPickDate = { datePickerMonthIdx = idx }
                )
            }
        }
    }
}

@Composable
private fun MonthPaymentRowCard(
    monthName: String,
    payment: MonthlyPayment,
    onTogglePaid: () -> Unit,
    onAmountChanged: (Double) -> Unit,
    onPickDate: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val isPaid = payment.amount > 0.0
    var amountText by remember(payment.amount) {
        mutableStateOf(
            if (payment.amount == 0.0) ""
            else if (payment.amount % 1.0 == 0.0) payment.amount.toLong().toString()
            else payment.amount.toString()
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPaid) semantic.positiveContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (isPaid) semantic.positive.copy(alpha = 0.4f) else semantic.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = monthName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isPaid) {
                    Button(
                        onClick = onTogglePaid,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("toggle_month_${payment.monthIndex}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ödendi", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onTogglePaid,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("toggle_month_${payment.monthIndex}")
                    ) {
                        Text("Ödendi Yap", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = raw
                        val parsed = AidatFormatters.parseTRNumber(raw) ?: 0.0
                        onAmountChanged(parsed)
                    },
                    placeholder = { Text("Tutar (₺)", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = onPickDate,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = stringResource(R.string.cd_pick_date),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = payment.date.ifBlank { "Tarih seç" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun AddApartmentDialog(
    suggestedNo: Int,
    onDismiss: () -> Unit,
    onSave: (no: Int, name: String, exempt: Boolean, phone: String) -> Unit
) {
    var noText by remember { mutableStateOf(suggestedNo.toString()) }
    var nameText by remember { mutableStateOf("") }
    var phoneText by remember { mutableStateOf("") }
    var exempt by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.PersonAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Yeni Daire / Sakin Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = noText,
                    onValueChange = { noText = it.filter { c -> c.isDigit() } },
                    label = { Text("Daire No") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_apt_no_input")
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Ad Soyad") },
                    placeholder = { Text("Örn: Ahmet YILMAZ") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_apt_name_input")
                )
                OutlinedTextField(
                    value = phoneText,
                    onValueChange = { phoneText = it },
                    label = { Text("Telefon (Opsiyonel)") },
                    placeholder = { Text("05xx xxx xx xx") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_apt_phone_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.label_manager_exempt),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = exempt, onCheckedChange = { exempt = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val no = noText.toIntOrNull() ?: 0
                    onSave(no, nameText, exempt, phoneText)
                    if (no > 0 && nameText.isNotBlank()) onDismiss()
                },
                modifier = Modifier.testTag("confirm_add_apt_button")
            ) {
                Text("Listeye Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun AddYearDialog(
    suggestedYear: Int,
    defaultMonthlyFee: Double,
    onDismiss: () -> Unit,
    onSave: (year: Int, monthlyFee: Double) -> Unit
) {
    var yearText by remember { mutableStateOf(suggestedYear.toString()) }
    var feeText by remember {
        mutableStateOf(
            if (defaultMonthlyFee > 0.0) defaultMonthlyFee.toLong().toString() else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.action_add_year)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter { c -> c.isDigit() } },
                    label = { Text("Yıl") },
                    placeholder = { Text("Örn: 2028") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_year_input")
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it },
                    label = { Text("Aylık Aidat Tutarı (₺)") },
                    placeholder = { Text("Örn: 600") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_year_fee_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val y = yearText.toIntOrNull() ?: 0
                    val f = AidatFormatters.parseTRNumber(feeText) ?: defaultMonthlyFee
                    onSave(y, f)
                    if (y in 2000..2100) onDismiss()
                },
                modifier = Modifier.testTag("confirm_add_year_button")
            ) {
                Text("Yılı Oluştur ve Seç")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun QuickPayDialog(
    apartments: List<ApartmentItem>,
    year: Int,
    monthlyFee: Double,
    onDismiss: () -> Unit,
    onSave: (aptId: Long, monthIndex: Int, amount: Double, isoDate: String) -> Unit
) {
    var selectedAptIdx by remember { mutableIntStateOf(0) }
    var selectedMonthIdx by remember { mutableIntStateOf(0) }
    var amountText by remember {
        mutableStateOf(if (monthlyFee > 0.0) monthlyFee.toLong().toString() else "400")
    }
    var isoDate by remember { mutableStateOf(AidatFormatters.todayISO()) }
    var aptMenuOpen by remember { mutableStateOf(false) }
    var monthMenuOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        TurkishDatePickerModal(
            onDateSelectedISO = { isoDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    val currentApt = apartments.getOrNull(selectedAptIdx)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Payments,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Hızlı Tahsilat Girişi") },
        text = {
            if (apartments.isEmpty()) {
                Text("Hızlı tahsilat için önce en az bir daire eklemelisiniz.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Apartment Selector
                    Box {
                        OutlinedButton(
                            onClick = { aptMenuOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currentApt?.let { "Daire ${it.no} - ${it.name}" } ?: "Daire Seçin",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = aptMenuOpen, onDismissRequest = { aptMenuOpen = false }) {
                            apartments.forEachIndexed { idx, apt ->
                                DropdownMenuItem(
                                    text = { Text("Daire ${apt.no} - ${apt.name}") },
                                    onClick = {
                                        selectedAptIdx = idx
                                        aptMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    // Month Selector
                    Box {
                        OutlinedButton(
                            onClick = { monthMenuOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${MONTHS_TR[selectedMonthIdx]} $year",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = monthMenuOpen, onDismissRequest = { monthMenuOpen = false }) {
                            MONTHS_TR.forEachIndexed { idx, m ->
                                DropdownMenuItem(
                                    text = { Text("$m $year") },
                                    onClick = {
                                        selectedMonthIdx = idx
                                        monthMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("Tutar (₺)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(AidatFormatters.formatDateTR(isoDate), maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (currentApt != null) {
                Button(
                    onClick = {
                        val amt = AidatFormatters.parseTRNumber(amountText) ?: 0.0
                        onSave(currentApt.id, selectedMonthIdx, amt, isoDate)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("confirm_quick_pay_button")
                ) {
                    Text("Ödemeyi Kaydet")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun MessageComposerDialog(
    apartment: ApartmentItem,
    settings: BuildingSettings,
    year: Int,
    monthlyFee: Double,
    onDismiss: () -> Unit,
    onSendWhatsApp: (phone: String, text: String) -> Unit,
    onSendSms: (phone: String, text: String) -> Unit,
    onCopy: (text: String) -> Unit
) {
    val stats = remember(apartment, monthlyFee) {
        AidatFormatters.computeAptStats(apartment, monthlyFee)
    }
    var messageText by remember(apartment.id, year, monthlyFee) {
        mutableStateOf(
            AidatFormatters.buildResidentMessage(apartment, stats, settings, year, monthlyFee)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Mesaj Gönder • Daire ${apartment.no}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    minLines = 6,
                    maxLines = 9,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("message_composer_input")
                )

                Button(
                    onClick = { onSendWhatsApp(apartment.phone, messageText) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("send_whatsapp_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_whatsapp))
                }

                FilledTonalButton(
                    onClick = { onSendSms(apartment.phone, messageText) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("send_sms_button")
                ) {
                    Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_sms))
                }

                OutlinedButton(
                    onClick = { onCopy(messageText) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_message_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_copy))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
