package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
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
import com.example.data.ApartmentItem
import com.example.data.MONTHS_TR
import com.example.ui.AidatUiState
import com.example.ui.theme.LocalSemanticColors

@Composable
fun SettingsScreen(
    uiState: AidatUiState,
    isWideScreen: Boolean,
    onUpdateBuildingInfo: (name: String, location: String) -> Unit,
    onUpdateMonthlyFee: (Double) -> Unit,
    onUpdateResidentPhone: (aptNo: Int, phone: String) -> Unit,
    onCallResident: (String) -> Unit,
    onDownloadResidentTemplate: () -> Unit,
    onImportResidentsCsv: () -> Unit,
    onExportMonthlyPdf: (year: Int, monthIndex: Int) -> Unit,
    onExportAnnualPdf: (year: Int) -> Unit,
    onExportDuesCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onResetAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            icon = {
                Icon(
                    Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Tüm Verileri Sıfırla") },
            text = {
                Text("Tüm daireler, aidat ödemeleri, giderler ve ek gelirler kalıcı olarak silinecek ve rakamlar sıfırlanacaktır. Devam etmeden önce JSON yedeği almanız önerilir.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Evet, Sıfırla")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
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
        item(key = "residents_card") {
            ResidentsDirectoryCard(
                apartments = uiState.ledger.apartments,
                onDownloadTemplate = onDownloadResidentTemplate,
                onImportCsv = onImportResidentsCsv,
                onUpdatePhone = onUpdateResidentPhone,
                onCall = onCallResident
            )
        }

        item(key = "building_and_fee") {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BuildingInfoCard(
                        apartmentName = uiState.settings.apartmentName,
                        location = uiState.settings.location,
                        onSave = onUpdateBuildingInfo,
                        modifier = Modifier.weight(1f)
                    )
                    MonthlyFeeCard(
                        year = uiState.ledger.year,
                        monthlyFee = uiState.ledger.monthlyFee,
                        onSave = onUpdateMonthlyFee,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    BuildingInfoCard(
                        apartmentName = uiState.settings.apartmentName,
                        location = uiState.settings.location,
                        onSave = onUpdateBuildingInfo
                    )
                    MonthlyFeeCard(
                        year = uiState.ledger.year,
                        monthlyFee = uiState.ledger.monthlyFee,
                        onSave = onUpdateMonthlyFee
                    )
                }
            }
        }

        item(key = "reports_and_backup") {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PdfReportCard(
                        currentYear = uiState.ledger.year,
                        availableYears = uiState.availableYears,
                        onExportMonthlyPdf = onExportMonthlyPdf,
                        onExportAnnualPdf = onExportAnnualPdf,
                        modifier = Modifier.weight(1f)
                    )
                    BackupAndCsvCard(
                        year = uiState.ledger.year,
                        onExportDuesCsv = onExportDuesCsv,
                        onExportJsonBackup = onExportJsonBackup,
                        onImportJsonBackup = onImportJsonBackup,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PdfReportCard(
                        currentYear = uiState.ledger.year,
                        availableYears = uiState.availableYears,
                        onExportMonthlyPdf = onExportMonthlyPdf,
                        onExportAnnualPdf = onExportAnnualPdf
                    )
                    BackupAndCsvCard(
                        year = uiState.ledger.year,
                        onExportDuesCsv = onExportDuesCsv,
                        onExportJsonBackup = onExportJsonBackup,
                        onImportJsonBackup = onImportJsonBackup
                    )
                }
            }
        }

        item(key = "reset_danger_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = semantic.dangerContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SIFIRLA",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.onDangerContainer
                    )
                    Text(
                        text = "Tüm daireleri, ödemeleri, giderleri ve ek gelirleri siler; rakamlar 0 olur. Önce JSON yedeği alın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onDangerContainer
                    )
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.danger),
                        modifier = Modifier.testTag("reset_data_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verileri Sıfırla")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResidentsDirectoryCard(
    apartments: List<ApartmentItem>,
    onDownloadTemplate: () -> Unit,
    onImportCsv: () -> Unit,
    onUpdatePhone: (aptNo: Int, phone: String) -> Unit,
    onCall: (String) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val filledResidents = remember(apartments) { apartments.filter { AidatFormatters.isResidentInfoFilled(it) } }
    val unfilledResidents = remember(apartments) { apartments.filter { !AidatFormatters.isResidentInfoFilled(it) } }
    var filledExpanded by remember { mutableStateOf(false) }
    var unfilledExpanded by remember { mutableStateOf(false) }

    SettingsSectionCard(
        icon = Icons.Filled.Contacts,
        iconBg = semantic.positiveContainer,
        iconTint = semantic.positive,
        title = "Sakinler ve Telefonlar",
        subtitle = "CSV sütunları: Daire No, Ad Soyad, Telefon"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDownloadTemplate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("download_resident_template_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Şablon (CSV)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onImportCsv,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("import_residents_csv_button")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("CSV Yükle", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (filledResidents.isNotEmpty()) {
            ExpandableResidentGroup(
                title = "Sakin Listesi (${filledResidents.size})",
                expanded = filledExpanded,
                onToggle = { filledExpanded = !filledExpanded },
                residents = filledResidents,
                onUpdatePhone = onUpdatePhone,
                onCall = onCall
            )
        }

        if (unfilledResidents.isNotEmpty()) {
            ExpandableResidentGroup(
                title = "Bilgisi Girilmemiş Daireler (${unfilledResidents.size})",
                expanded = unfilledExpanded,
                onToggle = { unfilledExpanded = !unfilledExpanded },
                residents = unfilledResidents,
                onUpdatePhone = onUpdatePhone,
                onCall = onCall
            )
        }
    }
}

@Composable
private fun ExpandableResidentGroup(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    residents: List<ApartmentItem>,
    onUpdatePhone: (aptNo: Int, phone: String) -> Unit,
    onCall: (String) -> Unit
) {
    val semantic = LocalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Surface(
                onClick = onToggle,
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = semantic.cardBorder)
                    residents.forEach { apt ->
                        var phoneDraft by remember(apt.id, apt.phone) { mutableStateOf(apt.phone) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${apt.no}. ${apt.name}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.9f)
                            )
                            OutlinedTextField(
                                value = phoneDraft,
                                onValueChange = { phoneDraft = it },
                                placeholder = { Text("05xx...", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onUpdatePhone(apt.no, phoneDraft) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = stringResource(R.string.action_save),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (apt.phone.isNotBlank()) {
                                IconButton(
                                    onClick = { onCall(apt.phone) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = stringResource(R.string.cd_call_resident),
                                        tint = semantic.positive,
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun BuildingInfoCard(
    apartmentName: String,
    location: String,
    onSave: (name: String, location: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var nameDraft by remember(apartmentName) { mutableStateOf(apartmentName) }
    var locationDraft by remember(location) { mutableStateOf(location) }

    SettingsSectionCard(
        icon = Icons.Filled.Apartment,
        iconBg = semantic.infoContainer,
        iconTint = semantic.info,
        title = "Apartman Adı ve Konum",
        subtitle = "Başlıkta ve PDF raporlarında görünür",
        modifier = modifier
    ) {
        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it.take(60) },
            label = { Text("Apartman Adı") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("building_name_input")
        )
        OutlinedTextField(
            value = locationDraft,
            onValueChange = { locationDraft = it.take(60) },
            label = { Text("Konum / Şehir") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("building_location_input")
        )
        Button(
            onClick = { onSave(nameDraft, locationDraft) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_building_info_button")
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

@Composable
private fun MonthlyFeeCard(
    year: Int,
    monthlyFee: Double,
    onSave: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var feeText by remember(year, monthlyFee) {
        mutableStateOf(
            if (monthlyFee == 0.0) "0"
            else if (monthlyFee % 1.0 == 0.0) monthlyFee.toLong().toString()
            else monthlyFee.toString()
        )
    }

    SettingsSectionCard(
        icon = Icons.Filled.Payments,
        iconBg = semantic.warningContainer,
        iconTint = semantic.warning,
        title = "Aylık Aidat Tutarı",
        subtitle = "$year yılı için aylık aidat miktarını belirleyin",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = feeText,
                onValueChange = { feeText = it },
                label = { Text("Aylık Tutar (₺)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("monthly_fee_input")
            )
            Button(
                onClick = {
                    val parsed = AidatFormatters.parseTRNumber(feeText) ?: -1.0
                    onSave(parsed)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("save_monthly_fee_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@Composable
private fun PdfReportCard(
    currentYear: Int,
    availableYears: List<Int>,
    onExportMonthlyPdf: (year: Int, monthIndex: Int) -> Unit,
    onExportAnnualPdf: (year: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var selectedMonthIdx by remember { mutableIntStateOf(0) }
    var monthlyYear by remember(currentYear) { mutableIntStateOf(currentYear) }
    var annualYear by remember(currentYear) { mutableIntStateOf(currentYear) }

    var monthMenuOpen by remember { mutableStateOf(false) }
    var mYearMenuOpen by remember { mutableStateOf(false) }
    var aYearMenuOpen by remember { mutableStateOf(false) }

    SettingsSectionCard(
        icon = Icons.Filled.PictureAsPdf,
        iconBg = semantic.dangerContainer,
        iconTint = semantic.danger,
        title = "PDF Gelir & Gider Raporu",
        subtitle = "Aylık veya yıllık toplu A4 PDF raporu oluşturun",
        modifier = modifier
    ) {
        // Monthly PDF row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { monthMenuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(MONTHS_TR[selectedMonthIdx], maxLines = 1, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = monthMenuOpen, onDismissRequest = { monthMenuOpen = false }) {
                    MONTHS_TR.forEachIndexed { idx, m ->
                        DropdownMenuItem(
                            text = { Text(m) },
                            onClick = {
                                selectedMonthIdx = idx
                                monthMenuOpen = false
                            }
                        )
                    }
                }
            }

            Box {
                OutlinedButton(
                    onClick = { mYearMenuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(monthlyYear.toString())
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = mYearMenuOpen, onDismissRequest = { mYearMenuOpen = false }) {
                    availableYears.forEach { y ->
                        DropdownMenuItem(
                            text = { Text(y.toString()) },
                            onClick = {
                                monthlyYear = y
                                mYearMenuOpen = false
                            }
                        )
                    }
                }
            }
        }

        Button(
            onClick = { onExportMonthlyPdf(monthlyYear, selectedMonthIdx) },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = semantic.danger),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("export_monthly_pdf_button")
        ) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("${MONTHS_TR[selectedMonthIdx]} $monthlyYear Aylık PDF İndir")
        }

        HorizontalDivider(color = semantic.cardBorder)

        // Annual PDF row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                OutlinedButton(
                    onClick = { aYearMenuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(annualYear.toString())
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = aYearMenuOpen, onDismissRequest = { aYearMenuOpen = false }) {
                    availableYears.forEach { y ->
                        DropdownMenuItem(
                            text = { Text(y.toString()) },
                            onClick = {
                                annualYear = y
                                aYearMenuOpen = false
                            }
                        )
                    }
                }
            }

            Button(
                onClick = { onExportAnnualPdf(annualYear) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_annual_pdf_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Yıllık Toplu PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BackupAndCsvCard(
    year: Int,
    onExportDuesCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsSectionCard(
            icon = Icons.Filled.TableChart,
            iconBg = semantic.positiveContainer,
            iconTint = semantic.positive,
            title = "Excel / CSV Aidat Tablosu",
            subtitle = "$year yılına ait tüm dairelerin ödeme tablosunu indir"
        ) {
            Button(
                onClick = onExportDuesCsv,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_dues_csv_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("CSV Tablosu İndir")
            }
        }

        SettingsSectionCard(
            icon = Icons.Filled.Storage,
            iconBg = MaterialTheme.colorScheme.surfaceVariant,
            iconTint = MaterialTheme.colorScheme.onSurface,
            title = "Veri Yedekleme & Geri Yükleme",
            subtitle = "Web sürümüyle uyumlu JSON yedeği alın veya geri yükleyin"
        ) {
            Button(
                onClick = onExportJsonBackup,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_json_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("JSON Yedeği İndir")
            }

            FilledTonalButton(
                onClick = onImportJsonBackup,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("import_json_button")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Yedekten Geri Yükle (JSON)")
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val semantic = LocalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = iconBg
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}
