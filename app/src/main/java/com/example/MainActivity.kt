package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CafeTab
import com.example.data.LocalDemoStore
import com.example.data.ToolkitTool
import com.example.data.UiState
import com.example.ui.CafeSathiViewModel
import com.example.ui.components.PrivacyBadge
import com.example.ui.components.ProfileSettingsDialog
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AutoFormFillScreen
import com.example.ui.screens.CustomerKhataScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PassportMakerScreen
import com.example.ui.screens.PdfToolkitView
import com.example.ui.screens.PhotoResizerScreen
import com.example.ui.screens.PosterGeneratorView
import com.example.ui.screens.PvcCardLayoutView
import com.example.ui.screens.ServicesHubScreen
import com.example.ui.screens.ToolkitSelectorStrip
import com.example.ui.theme.CafeSathiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CafeSathiTheme {
                CafeSathiRoot()
            }
        }
    }
}

private data class NavMeta(
    val tab: CafeTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NavItems = listOf(
    NavMeta(CafeTab.HOME, Icons.Rounded.Home, Icons.Outlined.Home),
    NavMeta(CafeTab.ALERTS, Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    NavMeta(CafeTab.SERVICES, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    NavMeta(CafeTab.TOOLS, Icons.Rounded.Build, Icons.Outlined.Build),
    NavMeta(CafeTab.AUTO_FILL, Icons.Rounded.AutoFixHigh, Icons.Outlined.AutoFixHigh),
    NavMeta(CafeTab.KHATA, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)
)

@Composable
private fun CafeSathiRoot() {
    val context = LocalContext.current.applicationContext
    val localStore = remember(context) { LocalDemoStore(context) }

    val vm: CafeSathiViewModel = viewModel(
        key = "cafesathi_local",
        factory = viewModelFactory {
            initializer {
                CafeSathiViewModel(
                    appContext = context,
                    localStore = localStore,
                    repository = null,
                    userId = null
                )
            }
        }
    )

    CafeSathiWorkspace(viewModel = vm)
}

@Composable
private fun CafeSathiWorkspace(
    viewModel: CafeSathiViewModel
) {
    val context = LocalContext.current

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val autoFillSubTab by viewModel.autoFillSubTab.collectAsStateWithLifecycle()
    val selectedApplicantId by viewModel.selectedApplicantId.collectAsStateWithLifecycle()
    val draftApplicant by viewModel.draftApplicant.collectAsStateWithLifecycle()
    val homeSearch by viewModel.homeSearchQuery.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val resizerState by viewModel.resizerState.collectAsStateWithLifecycle()
    val passportState by viewModel.passportState.collectAsStateWithLifecycle()
    val pvcState by viewModel.pvcState.collectAsStateWithLifecycle()
    val posterState by viewModel.posterState.collectAsStateWithLifecycle()
    val pdfState by viewModel.pdfState.collectAsStateWithLifecycle()
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val customersUi by viewModel.customersState.collectAsStateWithLifecycle()
    val expensesUi by viewModel.expensesState.collectAsStateWithLifecycle()
    val applicantsUi by viewModel.applicantsState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val customers = (customersUi as? UiState.Success)?.data ?: emptyList()
    val expenses = (expensesUi as? UiState.Success)?.data ?: emptyList()
    val applicants = (applicantsUi as? UiState.Success)?.data ?: emptyList()
    val shopName = profile?.shopName?.takeIf { it.isNotBlank() } ?: "CafeSathi"

    var showProfileDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingSafBytes by remember { mutableStateOf<ByteArray?>(null) }
    val safJpgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val bytes = pendingSafBytes
        pendingSafBytes = null
        if (uri != null && bytes != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
                .onSuccess { viewModel.postMessage("JPG saved!") }
        }
    }
    val safPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val bytes = pendingSafBytes
        pendingSafBytes = null
        if (uri != null && bytes != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
                .onSuccess { viewModel.postMessage("PDF saved!") }
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val pendingDue = remember(customers) { customers.sumOf { it.dueAmount } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 840.dp
        val showWidePrivacyBadge = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Badge, "CafeSathi logo", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                Column {
                                    Text(
                                        "CafeSathi",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1
                                    )
                                    Text(
                                        shopName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                PrivacyBadge(expanded = showWidePrivacyBadge)
                                IconButton(
                                    onClick = { showProfileDialog = true },
                                    modifier = Modifier.testTag("open_profile_btn")
                                ) {
                                    Icon(Icons.Rounded.Storefront, contentDescription = "Shop Profile & Data", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            },
            bottomBar = {
                if (!isExpandedWidth) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                            NavItems.forEach { item ->
                                val selected = item.tab == currentTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}"),
                                    icon = { Icon(if (selected) item.selectedIcon else item.unselectedIcon, item.tab.label, modifier = Modifier.size(21.dp)) },
                                    label = {
                                        Text(
                                            item.tab.shortLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isExpandedWidth) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxHeight()) {
                        NavItems.forEach { item ->
                            val selected = item.tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                modifier = Modifier.testTag("rail_${item.tab.name.lowercase()}"),
                                icon = { Icon(if (selected) item.selectedIcon else item.unselectedIcon, item.tab.label) },
                                label = { Text(item.tab.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Box(modifier = Modifier.fillMaxSize().widthIn(max = if (isExpandedWidth) 1140.dp else 720.dp)) {
                        when (currentTab) {
                            CafeTab.HOME -> HomeScreen(
                                shopName = shopName,
                                isGuestMode = true,
                                searchQuery = homeSearch,
                                onSearchChange = viewModel::updateHomeSearch,
                                alerts = alertsState.alerts,
                                lastSyncedLabel = alertsState.lastSyncedLabel,
                                customerCount = customers.size,
                                pendingDue = pendingDue,
                                isExpandedWidth = isExpandedWidth,
                                onNavigateTab = viewModel::selectTab,
                                onSelectTool = viewModel::selectTool,
                                onOpenResizerPreset = { viewModel.openResizerWithPreset(it) }
                            )

                            CafeTab.ALERTS -> AlertsScreen(
                                state = alertsState,
                                onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                onFilterChange = viewModel::setAlertFilter,
                                onSearchChange = viewModel::setAlertSearch,
                                onToggleHideExpired = viewModel::setHideExpired,
                                onApplicantNameChange = viewModel::updateApplicantNameInput,
                                onRefreshNow = { viewModel.refreshAlertsNow(notifyOnNew = false) },
                                onTogglePush = viewModel::setPushNotificationsEnabled,
                                onImportJson = viewModel::importExamsFromJson,
                                onUpdateUrlAndStatus = viewModel::updateAlertUrlAndStatus,
                                onSaveToKhata = viewModel::saveAlertToKhata,
                                onMakePoster = viewModel::openPosterForAlert,
                                onOpenResizer = { preset, fileName -> viewModel.openResizerWithPreset(preset, fileName) },
                                onOpenPdfTool = { fileName ->
                                    viewModel.selectTool(ToolkitTool.PDF)
                                    viewModel.postMessage("Target PDF: $fileName")
                                },
                                onToggleFeedSource = viewModel::toggleFeedSource,
                                onAddFeedSource = viewModel::addFeedSource,
                                onDeleteFeedSource = viewModel::deleteFeedSource,
                                onResetFeedSources = viewModel::resetFeedSources,
                                onMessage = viewModel::postMessage
                            )

                            CafeTab.SERVICES -> ServicesHubScreen(
                                shopName = shopName,
                                onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                onOpenResizerPreset = { viewModel.openResizerWithPreset(it) },
                                onMessage = viewModel::postMessage
                            )

                            CafeTab.TOOLS -> Column(modifier = Modifier.fillMaxSize()) {
                                ToolkitSelectorStrip(
                                    activeTool = activeTool,
                                    onSelectTool = viewModel::selectTool
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Box(modifier = Modifier.weight(1f)) {
                                    when (activeTool) {
                                        ToolkitTool.RESIZER -> PhotoResizerScreen(
                                            state = resizerState,
                                            isExpandedWidth = isExpandedWidth,
                                            onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                            onPickImageUri = viewModel::loadResizerImage,
                                            onSelectPreset = viewModel::selectResizePreset,
                                            onUpdateCustomKb = viewModel::updateCustomKb,
                                            onRotate = viewModel::rotateResizerImage,
                                            onToggleEnhance = viewModel::toggleEnhanceContrast,
                                            onToggleCrop = viewModel::toggleCropToPreset,
                                            onSaveJpg = {
                                                viewModel.saveResizedToGallery { bytes, name ->
                                                    pendingSafBytes = bytes
                                                    safJpgLauncher.launch(name)
                                                }
                                            },
                                            onShareJpg = viewModel::shareResizedImage
                                        )

                                        ToolkitTool.PASSPORT -> PassportMakerScreen(
                                            state = passportState,
                                            isExpandedWidth = isExpandedWidth,
                                            onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                            onPickImageUri = viewModel::loadPassportImage,
                                            onSelectLayout = viewModel::selectPassportLayout,
                                            onToggleBorder = viewModel::togglePassportBorder,
                                            onToggleCutGuides = viewModel::togglePassportCutGuides,
                                            onBrightnessChange = viewModel::updatePassportBrightness,
                                            onDownloadSheet = {
                                                viewModel.exportFullPassportSheet(false) { bytes, name ->
                                                    pendingSafBytes = bytes
                                                    safJpgLauncher.launch(name)
                                                }
                                            },
                                            onShareSheet = { viewModel.exportFullPassportSheet(true) { _, _ -> } }
                                        )

                                        ToolkitTool.PDF -> PdfToolkitView(
                                            state = pdfState,
                                            onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                            onMergePdfs = viewModel::mergePdfs,
                                            onSplitPdf = viewModel::splitPdf,
                                            onCompressPdf = viewModel::compressPdf,
                                            onRotateReorderPdf = viewModel::rotateReorderPdf,
                                            onSavePdf = {
                                                viewModel.saveLastPdf { bytes, name ->
                                                    pendingSafBytes = bytes
                                                    safPdfLauncher.launch(name)
                                                }
                                            },
                                            onSharePdf = viewModel::shareLastPdf
                                        )

                                        ToolkitTool.PVC -> PvcCardLayoutView(
                                            state = pvcState,
                                            onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                            onPickSide = viewModel::loadPvcSide,
                                            onUpdateOptions = viewModel::updatePvcOptions,
                                            onDownload = {
                                                viewModel.exportPvcSheet(false) { bytes, name ->
                                                    pendingSafBytes = bytes
                                                    safJpgLauncher.launch(name)
                                                }
                                            },
                                            onShare = { viewModel.exportPvcSheet(true) { _, _ -> } }
                                        )

                                        ToolkitTool.POSTER -> PosterGeneratorView(
                                            state = posterState,
                                            shopName = shopName,
                                            onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                            onUpdateFields = viewModel::updatePosterFields,
                                            onPickLogo = viewModel::loadPosterLogo,
                                            onDownload = {
                                                viewModel.exportPoster(false) { bytes, name ->
                                                    pendingSafBytes = bytes
                                                    safJpgLauncher.launch(name)
                                                }
                                            },
                                            onShare = { viewModel.exportPoster(true) { _, _ -> } }
                                        )
                                    }
                                }
                            }

                            CafeTab.AUTO_FILL -> AutoFormFillScreen(
                                shopName = shopName,
                                isGuestMode = true,
                                applicants = applicants,
                                activeSubTab = autoFillSubTab,
                                selectedApplicantId = selectedApplicantId,
                                draftApplicant = draftApplicant,
                                onSubTabChange = viewModel::setAutoFillSubTab,
                                onSelectApplicant = viewModel::selectApplicantForAutoFill,
                                onClearDraft = viewModel::clearDraftApplicant,
                                onSaveApplicant = viewModel::saveApplicant,
                                onDeleteApplicant = viewModel::deleteApplicant,
                                onOpenResizerPreset = { viewModel.openResizerWithPreset(it) },
                                onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                onMessage = viewModel::postMessage
                            )

                            CafeTab.KHATA -> CustomerKhataScreen(
                                shopName = shopName,
                                isGuestMode = true,
                                customers = customers,
                                expenses = expenses,
                                onBackHome = { viewModel.selectTab(CafeTab.HOME) },
                                onSaveCustomer = viewModel::saveCustomer,
                                onMarkPaid = viewModel::markCustomerPaid,
                                onToggleDocs = viewModel::toggleCustomerDocStatus,
                                onDeleteCustomer = viewModel::deleteCustomer,
                                onSendToAutoFill = viewModel::sendCustomerToAutoFill,
                                onAddExpense = viewModel::addExpense,
                                onDeleteExpense = viewModel::deleteExpense,
                                onLoadSampleData = viewModel::loadSampleCafeData,
                                onResetDemoData = viewModel::resetDemoData,
                                onRequestSignIn = {},
                                onMessage = viewModel::postMessage
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        ProfileSettingsDialog(
            isGuestMode = true,
            firebaseConfigured = false,
            email = "Local Mode",
            profile = profile,
            onDismiss = { showProfileDialog = false },
            onSave = viewModel::saveShopProfile,
            onRequestSignIn = {},
            onLoadSampleData = viewModel::loadSampleCafeData,
            onResetDemoData = viewModel::resetDemoData,
            onSignOut = {}
        )
    }
}
