package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AidatFormatters
import com.example.data.MONTHS_TR
import com.example.ui.components.AddApartmentDialog
import com.example.ui.components.AddYearDialog
import com.example.ui.components.ApartmentDetailContent
import com.example.ui.components.AppTopHeader
import com.example.ui.components.MessageComposerDialog
import com.example.ui.components.QuickPayDialog
import com.example.ui.screens.ApartmentsScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalSemanticColors
import com.example.util.CommunicationIntents
import com.example.util.CsvTools

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(AppTab.OVERVIEW, R.string.nav_overview, Icons.Filled.PieChart, Icons.Outlined.PieChart, "nav_overview"),
    NavDestination(AppTab.APARTMENTS, R.string.nav_apartments, Icons.Filled.DoorFront, Icons.Outlined.DoorFront, "nav_apartments"),
    NavDestination(AppTab.EXPENSES, R.string.nav_expenses, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_expenses"),
    NavDestination(AppTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

private data class PendingPdfRequest(
    val year: Int,
    val isMonthly: Boolean,
    val monthIndex: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AidatTakipApp(viewModel: AidatViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddAptDialog by remember { mutableStateOf(false) }
    var showAddYearDialog by remember { mutableStateOf(false) }
    var showQuickPayDialog by remember { mutableStateOf(false) }
    var pendingPdfRequest by remember { mutableStateOf<PendingPdfRequest?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // --- SAF File Launchers (Zero Storage Permissions) ---
    val importResidentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importResidentsFromUri(context, uri)
    }

    val importBankCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBankCsvFromUri(context, uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importJsonFromUri(context, uri)
    }

    val exportResidentTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val apts = uiState.ledger.apartments
            viewModel.exportTextToUri(
                context = context,
                uri = uri,
                contentProvider = { CsvTools.buildResidentTemplateCsv(apts) },
                successMsg = "Sakin şablonu CSV olarak kaydedildi"
            )
        }
    }

    val exportDuesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val ledger = uiState.ledger
            viewModel.exportTextToUri(
                context = context,
                uri = uri,
                contentProvider = { CsvTools.buildAnnualDuesCsv(ledger) },
                successMsg = "${ledger.year} aidat CSV tablosu kaydedildi"
            )
        }
    }

    val exportExpensesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val ledger = uiState.ledger
            viewModel.exportTextToUri(
                context = context,
                uri = uri,
                contentProvider = { CsvTools.buildExpensesAndIncomeCsv(ledger) },
                successMsg = "Gider ve gelir CSV dosyası kaydedildi"
            )
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportJsonToUri(context, uri)
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val req = pendingPdfRequest
        pendingPdfRequest = null
        if (uri != null && req != null) {
            viewModel.exportPdfToUri(
                context = context,
                uri = uri,
                reportYear = req.year,
                isMonthly = req.isMonthly,
                monthIndex = req.monthIndex
            )
        }
    }

    // Back handling for non-overview tabs or active apartment sheet
    BackHandler(enabled = uiState.selectedAptId != null || uiState.currentTab != AppTab.OVERVIEW) {
        when {
            uiState.selectedAptId != null -> viewModel.openApartmentDetail(null)
            uiState.currentTab != AppTab.OVERVIEW -> viewModel.selectTab(AppTab.OVERVIEW)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp
        val isExpandedSplit = maxWidth >= 840.dp
        val semantic = LocalSemanticColors.current

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                val showQuickPayFab = !isWideScreen &&
                    (uiState.currentTab == AppTab.OVERVIEW || uiState.currentTab == AppTab.APARTMENTS) &&
                    uiState.ledger.apartments.isNotEmpty()
                if (showQuickPayFab) {
                    ExtendedFloatingActionButton(
                        onClick = { showQuickPayDialog = true },
                        icon = { Icon(Icons.Filled.Payments, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_quick_pay)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("quick_pay_fab")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Spacer(modifier = Modifier.height(12.dp))
                            if (uiState.ledger.apartments.isNotEmpty()) {
                                FloatingActionButton(
                                    onClick = { showQuickPayDialog = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("rail_quick_pay_fab")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Payments,
                                        contentDescription = stringResource(R.string.action_quick_pay)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                    VerticalDivider(color = semantic.cardBorder)
                }

                // Main Content Column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    AppTopHeader(
                        settings = uiState.settings,
                        availableYears = uiState.availableYears,
                        isWideScreen = isWideScreen,
                        onSelectYear = { viewModel.switchYear(it) },
                        onAddYearClick = { showAddYearDialog = true }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = if (isExpandedSplit && uiState.currentTab == AppTab.APARTMENTS) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .widthIn(max = 1080.dp)
                                .fillMaxSize()
                        }

                        when (uiState.currentTab) {
                            AppTab.OVERVIEW -> {
                                OverviewScreen(
                                    uiState = uiState,
                                    isWideScreen = isWideScreen,
                                    onSelectFilter = { viewModel.selectFilter(it) },
                                    onApartmentClick = { aptId ->
                                        if (isExpandedSplit) {
                                            viewModel.openApartmentDetail(aptId)
                                            viewModel.selectTab(AppTab.APARTMENTS)
                                        } else {
                                            viewModel.openApartmentDetail(aptId)
                                        }
                                    },
                                    onEditMonthlyFeeClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                    onNavigateExpenses = { viewModel.selectTab(AppTab.EXPENSES) },
                                    onAddApartmentClick = { showAddAptDialog = true },
                                    modifier = contentModifier
                                )
                            }

                            AppTab.APARTMENTS -> {
                                ApartmentsScreen(
                                    uiState = uiState,
                                    isExpandedSplit = isExpandedSplit,
                                    onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                    onAddApartmentClick = { showAddAptDialog = true },
                                    onApartmentClick = { viewModel.openApartmentDetail(it) },
                                    onCloseDetail = { viewModel.openApartmentDetail(null) },
                                    onCall = { phone ->
                                        if (!CommunicationIntents.dialPhone(context, phone)) {
                                            viewModel.emitMessage("Arama uygulaması açılamadı")
                                        }
                                    },
                                    onMarkFullYearPaid = { id, no -> viewModel.markFullYearPaid(id, no) },
                                    onOpenMessage = { viewModel.openMessageModal(it) },
                                    onUpdateInfo = { id, no, name, phone -> viewModel.updateApartmentInfo(id, no, name, phone) },
                                    onToggleExempt = { id, exempt -> viewModel.toggleExempt(id, exempt) },
                                    onDeleteApartment = { id, label -> viewModel.deleteApartment(id, label) },
                                    onToggleMonthPaid = { id, idx -> viewModel.toggleMonthPaid(id, idx) },
                                    onUpdateMonthPayment = { id, idx, amt, date -> viewModel.updateMonthPayment(id, idx, amt, date) },
                                    modifier = contentModifier
                                )
                            }

                            AppTab.EXPENSES -> {
                                ExpensesScreen(
                                    uiState = uiState,
                                    isWideScreen = isWideScreen,
                                    onAddTransaction = { type, title, cat, amt, date ->
                                        viewModel.addTransaction(type, title, cat, amt, date)
                                    },
                                    onDeleteTransaction = { id, type -> viewModel.deleteTransaction(id, type) },
                                    onImportBankCsvClick = {
                                        importBankCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                                    },
                                    onExportExpensesCsvClick = {
                                        if (uiState.ledger.expenses.isEmpty() && uiState.ledger.extraIncomes.isEmpty()) {
                                            viewModel.emitMessage("İndirilecek gider veya gelir kaydı yok")
                                        } else {
                                            val fileBase = AidatFormatters.sanitizeFileName(uiState.settings.apartmentName)
                                            exportExpensesCsvLauncher.launch("${fileBase}_Gider_Gelir_${uiState.ledger.year}.csv")
                                        }
                                    },
                                    onConfirmBankImport = { viewModel.confirmBankImport(it) },
                                    onDismissBankImport = { viewModel.dismissBankImport() },
                                    modifier = contentModifier
                                )
                            }

                            AppTab.SETTINGS -> {
                                SettingsScreen(
                                    uiState = uiState,
                                    isWideScreen = isWideScreen,
                                    onUpdateBuildingInfo = { name, loc -> viewModel.updateBuildingInfo(name, loc) },
                                    onUpdateMonthlyFee = { fee -> viewModel.updateMonthlyFee(fee) },
                                    onUpdateResidentPhone = { no, phone -> viewModel.updateResidentPhone(no, phone) },
                                    onCallResident = { phone ->
                                        if (!CommunicationIntents.dialPhone(context, phone)) {
                                            viewModel.emitMessage("Arama uygulaması açılamadı")
                                        }
                                    },
                                    onDownloadResidentTemplate = {
                                        exportResidentTemplateLauncher.launch("sakin_listesi.csv")
                                    },
                                    onImportResidentsCsv = {
                                        importResidentsLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                                    },
                                    onExportMonthlyPdf = { year, monthIdx ->
                                        val fileBase = AidatFormatters.sanitizeFileName(uiState.settings.apartmentName)
                                        pendingPdfRequest = PendingPdfRequest(year, isMonthly = true, monthIndex = monthIdx)
                                        exportPdfLauncher.launch("${fileBase}_${year}_${MONTHS_TR[monthIdx]}_Rapor.pdf")
                                    },
                                    onExportAnnualPdf = { year ->
                                        val fileBase = AidatFormatters.sanitizeFileName(uiState.settings.apartmentName)
                                        pendingPdfRequest = PendingPdfRequest(year, isMonthly = false, monthIndex = -1)
                                        exportPdfLauncher.launch("${fileBase}_${year}_Yillik_Toplu_Rapor.pdf")
                                    },
                                    onExportDuesCsv = {
                                        val fileBase = AidatFormatters.sanitizeFileName(uiState.settings.apartmentName)
                                        exportDuesCsvLauncher.launch("${fileBase}_${uiState.ledger.year}_Aidat.csv")
                                    },
                                    onExportJsonBackup = {
                                        val fileBase = AidatFormatters.sanitizeFileName(uiState.settings.apartmentName)
                                        exportJsonLauncher.launch("${fileBase}_Yedek.json")
                                    },
                                    onImportJsonBackup = {
                                        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onResetAllData = { viewModel.resetAllData() },
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apartment Detail ModalBottomSheet (on Compact/Medium screens, or from Overview)
        val detailApt = uiState.selectedApartment
        val showSheet = detailApt != null && !(isExpandedSplit && uiState.currentTab == AppTab.APARTMENTS)
        if (showSheet && detailApt != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.openApartmentDetail(null) },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                ApartmentDetailContent(
                    apartment = detailApt,
                    year = uiState.ledger.year,
                    monthlyFee = uiState.ledger.monthlyFee,
                    showCloseButton = true,
                    onClose = { viewModel.openApartmentDetail(null) },
                    onCall = { phone ->
                        if (!CommunicationIntents.dialPhone(context, phone)) {
                            viewModel.emitMessage("Arama uygulaması açılamadı")
                        }
                    },
                    onMarkFullYearPaid = { viewModel.markFullYearPaid(detailApt.id, detailApt.no) },
                    onOpenMessage = { viewModel.openMessageModal(detailApt.id) },
                    onUpdateInfo = { no, name, phone -> viewModel.updateApartmentInfo(detailApt.id, no, name, phone) },
                    onToggleExempt = { viewModel.toggleExempt(detailApt.id, it) },
                    onDeleteApartment = {
                        viewModel.deleteApartment(detailApt.id, "Daire ${detailApt.no} (${detailApt.name})")
                    },
                    onToggleMonthPaid = { viewModel.toggleMonthPaid(detailApt.id, it) },
                    onUpdateMonthPayment = { idx, amt, date -> viewModel.updateMonthPayment(detailApt.id, idx, amt, date) },
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }

        // Modals
        if (showAddAptDialog) {
            val suggestedNo = (uiState.ledger.apartments.maxOfOrNull { it.no } ?: 0) + 1
            AddApartmentDialog(
                suggestedNo = suggestedNo,
                onDismiss = { showAddAptDialog = false },
                onSave = { no, name, exempt, phone ->
                    viewModel.addApartment(no, name, exempt, phone)
                }
            )
        }

        if (showAddYearDialog) {
            val nextYear = (uiState.availableYears.maxOrNull() ?: uiState.ledger.year) + 1
            AddYearDialog(
                suggestedYear = nextYear,
                defaultMonthlyFee = uiState.ledger.monthlyFee,
                onDismiss = { showAddYearDialog = false },
                onSave = { y, fee -> viewModel.createNewYear(y, fee) }
            )
        }

        if (showQuickPayDialog) {
            QuickPayDialog(
                apartments = uiState.ledger.apartments,
                year = uiState.ledger.year,
                monthlyFee = uiState.ledger.monthlyFee,
                onDismiss = { showQuickPayDialog = false },
                onSave = { aptId, mIdx, amt, iso ->
                    viewModel.saveQuickPayment(aptId, mIdx, amt, iso)
                }
            )
        }

        val msgApt = uiState.messageTargetApartment
        if (msgApt != null) {
            MessageComposerDialog(
                apartment = msgApt,
                settings = uiState.settings,
                year = uiState.ledger.year,
                monthlyFee = uiState.ledger.monthlyFee,
                onDismiss = { viewModel.openMessageModal(null) },
                onSendWhatsApp = { phone, text ->
                    if (!CommunicationIntents.openWhatsApp(context, phone, text)) {
                        viewModel.emitMessage("WhatsApp açılamadı")
                    }
                },
                onSendSms = { phone, text ->
                    if (!CommunicationIntents.openSms(context, phone, text)) {
                        viewModel.emitMessage("Mesaj uygulaması açılamadı")
                    }
                },
                onCopy = { text ->
                    CommunicationIntents.copyToClipboard(context, "Aidat Mesajı", text)
                    viewModel.emitMessage("Mesaj panoya kopyalandı")
                }
            )
        }
    }
}
