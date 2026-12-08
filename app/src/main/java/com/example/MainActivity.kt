package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.SabirTopHeader
import com.example.ui.components.StoreEditDialog
import com.example.ui.components.StoreSwitcherSheet
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.DeveloperProfileScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.MultiStoreScreen
import com.example.ui.screens.OwnerLockScreen
import com.example.ui.screens.OwnerProfileScreen
import com.example.ui.screens.PosBillingScreen
import com.example.ui.screens.ProfitAndAiScreen
import com.example.ui.screens.StockExpiryScreen
import com.example.ui.screens.UdhaarKhataScreen
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.SabirMedicateTheme
import com.example.ui.viewmodel.SabirViewModel

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    POS("POS", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    STOCK("Stock", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    UDHAAR("Udhaar", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    PROFIT_AI("Profit & AI", Icons.Filled.TrendingUp, Icons.Outlined.TrendingUp),
    MORE("More", Icons.Filled.GridView, Icons.Outlined.GridView)
}

private enum class MoreSubScreen {
    NONE,
    OWNER_PROFILE,
    DEVELOPER_PROFILE,
    MULTI_STORE,
    ADMIN_SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SabirMedicateTheme {
                SabirMedicateApp()
            }
        }
    }
}

@Composable
fun SabirMedicateApp(viewModel: SabirViewModel = viewModel()) {
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()
    val transfers by viewModel.transfers.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val udhaarCustomers by viewModel.udhaarCustomers.collectAsStateWithLifecycle()
    val udhaarTransactions by viewModel.udhaarTransactions.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val wholesalerDues by viewModel.wholesalerDues.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
    val posDraft by viewModel.posDraft.collectAsStateWithLifecycle()
    val lastCompletedBill by viewModel.lastCompletedBill.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val otpSent by viewModel.otpSentState.collectAsStateWithLifecycle()
    val prescriptionState by viewModel.prescriptionState.collectAsStateWithLifecycle()
    val substituteState by viewModel.substituteState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableStateOf(MainTab.POS) }
    var moreSubScreen by remember { mutableStateOf(MoreSubScreen.NONE) }
    var showStoreSwitcher by remember { mutableStateOf(false) }
    var showQuickAddStore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Owner PIN Lock Gate
    if (settings.isPinLockEnabled && !isAppUnlocked) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                OwnerLockScreen(
                    settings = settings,
                    isSyncing = isSyncing,
                    otpSent = otpSent,
                    onVerifyPin = viewModel::verifyPin,
                    onRequestGmailOtp = viewModel::requestGmailOtpForRecovery,
                    onVerifyOtpAndResetPin = viewModel::verifyGmailOtpAndResetPin
                )
            }
        }
        return
    }

    // Handle system back cleanly when inside secondary sub-screens
    BackHandler(enabled = activeTab == MainTab.MORE && moreSubScreen != MoreSubScreen.NONE) {
        if (moreSubScreen == MoreSubScreen.ADMIN_SETTINGS) {
            viewModel.lockAdminPanel()
        }
        moreSubScreen = MoreSubScreen.NONE
    }

    val activeStore = remember(stores, settings.selectedStoreId) {
        stores.firstOrNull { it.id == settings.selectedStoreId } ?: stores.firstOrNull()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SabirTopHeader(
                stores = stores,
                selectedStoreId = settings.selectedStoreId,
                isSyncing = isSyncing,
                hasCloudSyncConfigured = settings.appsScriptUrl.isNotBlank(),
                onOpenStoreSwitcher = { showStoreSwitcher = true },
                onQuickSyncClick = {
                    if (settings.appsScriptUrl.isBlank()) {
                        activeTab = MainTab.MORE
                        moreSubScreen = MoreSubScreen.ADMIN_SETTINGS
                    } else {
                        viewModel.syncToGoogleSheets(sendEmail = true)
                    }
                },
                onLockClick = {
                    if (settings.isPinLockEnabled) {
                        viewModel.lockApp()
                    } else {
                        activeTab = MainTab.MORE
                        moreSubScreen = MoreSubScreen.ADMIN_SETTINGS
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (tab == MainTab.MORE && activeTab == MainTab.MORE) {
                                moreSubScreen = MoreSubScreen.NONE
                            }
                            activeTab = tab
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DeepEmerald,
                            selectedTextColor = DeepEmerald,
                            indicatorColor = DeepEmeraldLight
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MainTab.POS -> PosBillingScreen(
                    activeStore = activeStore,
                    selectedStoreId = settings.selectedStoreId,
                    medicines = medicines,
                    bills = bills,
                    udhaarCustomers = udhaarCustomers,
                    draft = posDraft,
                    lastCompletedBill = lastCompletedBill,
                    onAddToCart = viewModel::addMedicineToCart,
                    onUpdateCartQty = viewModel::updateCartItemQty,
                    onCustomerNameChange = viewModel::updatePosCustomerName,
                    onCustomerPhoneChange = viewModel::updatePosCustomerPhone,
                    onDiscountChange = viewModel::updatePosDiscount,
                    onGstIncludedChange = viewModel::updatePosGstIncluded,
                    onGstPercentChange = viewModel::updatePosGstPercent,
                    onPaymentModeChange = viewModel::updatePosPaymentMode,
                    onSelectUdhaarCustomer = viewModel::selectPosUdhaarCustomer,
                    onCheckout = viewModel::checkoutCurrentBill,
                    onClearCart = viewModel::clearPosCart,
                    onDismissCompletedBill = viewModel::dismissCompletedBillBanner,
                    onBuildReceiptText = viewModel::buildWhatsAppReceiptText,
                    onNavigateToStock = { activeTab = MainTab.STOCK }
                )

                MainTab.STOCK -> StockExpiryScreen(
                    stores = stores,
                    selectedStoreId = settings.selectedStoreId,
                    medicines = medicines,
                    onSaveMedicine = viewModel::saveMedicine,
                    onAdjustStock = viewModel::adjustMedicineStock,
                    onDeleteMedicine = viewModel::deleteMedicine,
                    onTransferStock = viewModel::transferStock
                )

                MainTab.UDHAAR -> UdhaarKhataScreen(
                    stores = stores,
                    selectedStoreId = settings.selectedStoreId,
                    customers = udhaarCustomers,
                    transactions = udhaarTransactions,
                    onAddCustomer = viewModel::addUdhaarCustomer,
                    onRecordTransaction = viewModel::recordUdhaarTransaction,
                    onDeleteCustomer = viewModel::deleteUdhaarCustomer
                )

                MainTab.PROFIT_AI -> ProfitAndAiScreen(
                    stores = stores,
                    selectedStoreId = settings.selectedStoreId,
                    bills = bills,
                    expenses = expenses,
                    wholesalerDues = wholesalerDues,
                    prescriptionState = prescriptionState,
                    substituteState = substituteState,
                    onAddExpense = viewModel::addExpense,
                    onDeleteExpense = viewModel::deleteExpense,
                    onAddWholesalerDue = viewModel::addWholesalerDue,
                    onRecordWholesalerPayment = viewModel::recordWholesalerPayment,
                    onDeleteWholesalerDue = viewModel::deleteWholesalerDue,
                    onDecodePrescription = viewModel::decodePrescriptionBitmap,
                    onClearPrescription = viewModel::clearPrescriptionResult,
                    onSearchSubstitutes = viewModel::searchSaltSubstitutes
                )

                MainTab.MORE -> when (moreSubScreen) {
                    MoreSubScreen.NONE -> MoreHubScreen(
                        settings = settings,
                        storeCount = stores.size,
                        transferCount = transfers.size,
                        onOpenOwnerProfile = { moreSubScreen = MoreSubScreen.OWNER_PROFILE },
                        onOpenDeveloperProfile = { moreSubScreen = MoreSubScreen.DEVELOPER_PROFILE },
                        onOpenMultiStore = { moreSubScreen = MoreSubScreen.MULTI_STORE },
                        onOpenAdminSettings = { moreSubScreen = MoreSubScreen.ADMIN_SETTINGS }
                    )

                    MoreSubScreen.OWNER_PROFILE -> OwnerProfileScreen(
                        ownerPhotoPath = settings.ownerPhotoPath,
                        stores = stores,
                        onReplaceOwnerPhoto = viewModel::updateOwnerPhoto,
                        onBack = { moreSubScreen = MoreSubScreen.NONE }
                    )

                    MoreSubScreen.DEVELOPER_PROFILE -> DeveloperProfileScreen(
                        developerPhotoPath = settings.developerPhotoPath,
                        supportEmail = settings.developerSupportEmail,
                        onReplaceDeveloperPhoto = viewModel::updateDeveloperPhoto,
                        onBack = { moreSubScreen = MoreSubScreen.NONE }
                    )

                    MoreSubScreen.MULTI_STORE -> MultiStoreScreen(
                        stores = stores,
                        medicines = medicines,
                        transfers = transfers,
                        onSaveStore = viewModel::saveStore,
                        onDeleteStore = viewModel::deleteStore,
                        onTransferStock = viewModel::transferStock,
                        onBack = { moreSubScreen = MoreSubScreen.NONE }
                    )

                    MoreSubScreen.ADMIN_SETTINGS -> AdminSettingsScreen(
                        settings = settings,
                        isAdminUnlocked = isAdminUnlocked,
                        isSyncing = isSyncing,
                        onVerifyAdminPin = viewModel::verifyAdminPin,
                        onSaveCloudConfig = viewModel::saveCloudSyncConfig,
                        onSyncNow = { viewModel.syncToGoogleSheets(sendEmail = true) },
                        onRestoreFromSheets = viewModel::restoreFromGoogleSheets,
                        onExportJson = viewModel::exportJsonBackupAndShare,
                        onExportExcelCsv = viewModel::exportExcelCsvAndShare,
                        onExportPdf = viewModel::exportPdfReportAndShare,
                        onRestoreJsonUri = viewModel::restoreJsonFromUri,
                        onChangePin = viewModel::changeOwnerPin,
                        onTogglePinLock = viewModel::setPinLockEnabled,
                        onSafeCacheRepair = viewModel::runSafeCacheRepair,
                        onFactoryReset = viewModel::runFactoryResetStorage,
                        onBack = {
                            viewModel.lockAdminPanel()
                            moreSubScreen = MoreSubScreen.NONE
                        }
                    )
                }
            }
        }
    }

    if (showStoreSwitcher) {
        StoreSwitcherSheet(
            stores = stores,
            selectedStoreId = settings.selectedStoreId,
            onSelectStore = viewModel::selectStore,
            onAddStoreClick = { showQuickAddStore = true },
            onDismiss = { showStoreSwitcher = false }
        )
    }

    if (showQuickAddStore) {
        StoreEditDialog(
            initialStore = null,
            onSave = viewModel::saveStore,
            onDismiss = { showQuickAddStore = false }
        )
    }
}
