package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlertFilter
import com.example.data.ApplicantProfile
import com.example.data.CafeFirestoreRepository
import com.example.data.CafeTab
import com.example.data.CatalogData
import com.example.data.CountdownEngine
import com.example.data.CustomerEntry
import com.example.data.CustomerStatus
import com.example.data.DeadlineUrgency
import com.example.data.DeliveryMode
import com.example.data.DirectUrlValidator
import com.example.data.DocStatus
import com.example.data.ExamAlert
import com.example.data.ExpenseEntry
import com.example.data.FeedSourceConfig
import com.example.data.FeedWorkerEngine
import com.example.data.GlobalNotificationDoc
import com.example.data.LinkVerificationStatus
import com.example.data.LiveNotificationAggregator
import com.example.data.LocalDemoStore
import com.example.data.LocalExamStore
import com.example.data.LocalFeedSourceStore
import com.example.data.PassportLayout
import com.example.data.ResizePreset
import com.example.data.ServiceCategory
import com.example.data.ToolkitTool
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.utils.CompressedImageResult
import com.example.utils.ImageProcessor
import com.example.utils.LoadedSourceImage
import com.example.utils.PassportSheetResult
import com.example.utils.PdfAndPrintToolkit
import com.example.utils.PdfResult
import com.example.utils.PosterTheme
import com.example.utils.SaveResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ResizerUiState(
    val sourceImage: LoadedSourceImage? = null,
    val selectedPreset: ResizePreset = ResizePreset.SSC_PHOTO,
    val customMinKb: Int = 15,
    val customMaxKb: Int = 50,
    val rotationDegrees: Int = 0,
    val enhanceContrast: Boolean = false,
    val cropToPresetAspect: Boolean = true,
    val isProcessing: Boolean = false,
    val result: CompressedImageResult? = null,
    val errorMessage: String? = null
)

data class PassportUiState(
    val sourceImage: LoadedSourceImage? = null,
    val selectedLayout: PassportLayout = PassportLayout.FOUR_BY_SIX_6,
    val addBlackBorder: Boolean = true,
    val addCutGuides: Boolean = true,
    val brightnessBoost: Float = 0f,
    val isProcessing: Boolean = false,
    val previewResult: PassportSheetResult? = null,
    val errorMessage: String? = null
)

data class AlertsUiState(
    val alerts: List<ExamAlert> = CatalogData.fallbackAlerts.map { CountdownEngine.enrichAlert(it) },
    val activeFilter: AlertFilter = AlertFilter.ALL,
    val searchQuery: String = "",
    val hideExpired: Boolean = false,
    val applicantNameInput: String = "",
    val isSyncing: Boolean = false,
    val lastSyncedLabel: String = "Not synced yet",
    val statusNote: String = "Offline-safe verified catalog loaded",
    val pushEnabled: Boolean = false,
    val feedSources: List<FeedSourceConfig> = LocalFeedSourceStore.DEFAULT_SOURCES
)

data class PvcUiState(
    val frontImage: LoadedSourceImage? = null,
    val backImage: LoadedSourceImage? = null,
    val cardTypeLabel: String = "Aadhaar Card",
    val copies: Int = 1,
    val addCutMarks: Boolean = true,
    val isProcessing: Boolean = false,
    val previewResult: PassportSheetResult? = null
)

data class PosterUiState(
    val headline: String = "SSC GD & WB Police Form Open",
    val subheadline: String = "Photo Resize • PDF Scan • Fast Online Application",
    val feeLine: String = "₹100 Govt Fee",
    val lastDateLine: String = "Apply Soon",
    val badgeText: String = "FORM FILL-UP & SERVICES",
    val badgeColor: Int? = null,
    val linkedAlertId: String? = null,
    val theme: PosterTheme = PosterTheme.ROYAL_BLUE,
    val statusFormat: Boolean = true,
    val localLogoBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val previewResult: PassportSheetResult? = null
)

data class PdfUiState(
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val lastResult: PdfResult? = null,
    val errorMessage: String? = null
)

data class KhataKpi(
    val totalCustomers: Int = 0,
    val todayCollection: Double = 0.0,
    val totalPendingDue: Double = 0.0,
    val todayExpense: Double = 0.0
) {
    val todayProfit: Double get() = todayCollection - todayExpense
}

class CafeSathiViewModel(
    private val appContext: Context,
    private val localStore: LocalDemoStore,
    private val repository: CafeFirestoreRepository?,
    val userId: String?
) : ViewModel() {

    val isGuestMode: Boolean = userId.isNullOrBlank() || repository == null

    private val _currentTab = MutableStateFlow(CafeTab.HOME)
    val currentTab: StateFlow<CafeTab> = _currentTab.asStateFlow()

    private val _activeTool = MutableStateFlow(ToolkitTool.RESIZER)
    val activeTool: StateFlow<ToolkitTool> = _activeTool.asStateFlow()

    private val _autoFillSubTab = MutableStateFlow(0)
    val autoFillSubTab: StateFlow<Int> = _autoFillSubTab.asStateFlow()

    private val _selectedApplicantId = MutableStateFlow<String?>(null)
    val selectedApplicantId: StateFlow<String?> = _selectedApplicantId.asStateFlow()

    private val _draftApplicant = MutableStateFlow<ApplicantProfile?>(null)
    val draftApplicant: StateFlow<ApplicantProfile?> = _draftApplicant.asStateFlow()

    private val _homeSearchQuery = MutableStateFlow("")
    val homeSearchQuery: StateFlow<String> = _homeSearchQuery.asStateFlow()

    private val _resizerState = MutableStateFlow(ResizerUiState())
    val resizerState: StateFlow<ResizerUiState> = _resizerState.asStateFlow()

    private val _passportState = MutableStateFlow(PassportUiState())
    val passportState: StateFlow<PassportUiState> = _passportState.asStateFlow()

    private val _pvcState = MutableStateFlow(PvcUiState())
    val pvcState: StateFlow<PvcUiState> = _pvcState.asStateFlow()

    private val _posterState = MutableStateFlow(PosterUiState())
    val posterState: StateFlow<PosterUiState> = _posterState.asStateFlow()

    private val _pdfState = MutableStateFlow(PdfUiState())
    val pdfState: StateFlow<PdfUiState> = _pdfState.asStateFlow()

    private val _alertsState = MutableStateFlow(AlertsUiState())
    val alertsState: StateFlow<AlertsUiState> = _alertsState.asStateFlow()

    private val examStore = LocalExamStore(appContext)
    private val feedSourceStore = LocalFeedSourceStore(appContext)
    private val _resizerSuggestedFileName = MutableStateFlow<String?>(null)
    val resizerSuggestedFileName: StateFlow<String?> = _resizerSuggestedFileName.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var latestGlobalDocs: List<GlobalNotificationDoc> = emptyList()
    private var previousAlertCount: Int = 0
    private var resizeJob: Job? = null
    private var passportJob: Job? = null
    private var pvcJob: Job? = null
    private var posterJob: Job? = null

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        if (isGuestMode) {
            localStore.profile
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localStore.profile.value))
        } else {
            repository!!.observeUserProfile(userId!!)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load profile"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val customersState: StateFlow<UiState<List<CustomerEntry>>> =
        if (isGuestMode) {
            localStore.customers
                .map<List<CustomerEntry>, UiState<List<CustomerEntry>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localStore.customers.value))
        } else {
            repository!!.observeCustomers(userId!!)
                .map<List<CustomerEntry>, UiState<List<CustomerEntry>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load Khata"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val expensesState: StateFlow<UiState<List<ExpenseEntry>>> =
        if (isGuestMode) {
            localStore.expenses
                .map<List<ExpenseEntry>, UiState<List<ExpenseEntry>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localStore.expenses.value))
        } else {
            repository!!.observeExpenses(userId!!)
                .map<List<ExpenseEntry>, UiState<List<ExpenseEntry>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load expenses"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val applicantsState: StateFlow<UiState<List<ApplicantProfile>>> =
        if (isGuestMode) {
            localStore.applicants
                .map<List<ApplicantProfile>, UiState<List<ApplicantProfile>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localStore.applicants.value))
        } else {
            repository!!.observeApplicants(userId!!)
                .map<List<ApplicantProfile>, UiState<List<ApplicantProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load applicants"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    init {
        if (!isGuestMode) {
            viewModelScope.launch {
                repository!!.observeGlobalNotifications(userId!!)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                    }
                    .collect { docs ->
                        val hadNew = docs.size > previousAlertCount && previousAlertCount > 0
                        previousAlertCount = docs.size
                        latestGlobalDocs = docs
                        refreshAlertsNow(notifyOnNew = hadNew)
                    }
            }
        }
        val initialExams = examStore.loadAlerts()
        val initialSources = feedSourceStore.loadSources()
        _alertsState.update {
            it.copy(
                alerts = initialExams,
                feedSources = initialSources,
                statusNote = "Loaded ${initialExams.size} saved notices • ${initialSources.count { s -> s.enabled }} active feeds"
            )
        }
        refreshAlertsNow(notifyOnNew = false)
        rebuildPosterPreview()

        // Auto-refresh countdown status & Job Poster urgency badges at local midnight
        viewModelScope.launch {
            while (true) {
                delay(CountdownEngine.millisUntilNextMidnight())
                recomputeCountdownsNow()
            }
        }
    }

    fun selectTab(tab: CafeTab) {
        _currentTab.value = tab
    }

    fun selectTool(tool: ToolkitTool) {
        _activeTool.value = tool
        _currentTab.value = CafeTab.TOOLS
        if (tool == ToolkitTool.POSTER && _posterState.value.previewResult == null) {
            rebuildPosterPreview()
        }
    }

    fun updateHomeSearch(query: String) {
        _homeSearchQuery.value = query
    }

    fun postMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun consumeMessage() {
        _toastMessage.value = null
    }

    fun openResizerWithPreset(preset: ResizePreset, suggestedFileName: String? = null) {
        _resizerSuggestedFileName.value = suggestedFileName?.takeIf { it.isNotBlank() }
        _resizerState.update { it.copy(selectedPreset = preset, enhanceContrast = preset.isSignature) }
        _activeTool.value = ToolkitTool.RESIZER
        _currentTab.value = CafeTab.TOOLS
        if (_resizerState.value.sourceImage != null) triggerResizeCompression()
        if (!suggestedFileName.isNullOrBlank()) {
            postMessage("Download filename set: $suggestedFileName")
        }
    }

    fun openPosterForAlert(alert: ExamAlert) {
        val enriched = CountdownEngine.enrichAlert(alert)
        val badgeColor = when (enriched.deadlineUrgency) {
            DeadlineUrgency.EXPIRED -> android.graphics.Color.parseColor("#64748B")
            DeadlineUrgency.CLOSING_TODAY -> android.graphics.Color.parseColor("#DC2626")
            DeadlineUrgency.CLOSING_SOON -> android.graphics.Color.parseColor("#D97706")
            else -> null
        }
        _posterState.update {
            it.copy(
                headline = enriched.posterHeadline.ifBlank { enriched.title }.take(64),
                subheadline = "${enriched.authority} • Photo & Form Helpdesk",
                feeLine = enriched.vacancyFeeSummary.substringAfter("• ", "Check Notice").take(22),
                lastDateLine = enriched.mandatoryLastDateText.take(26),
                badgeText = enriched.posterBadgeText,
                badgeColor = badgeColor,
                linkedAlertId = enriched.id
            )
        }
        _activeTool.value = ToolkitTool.POSTER
        _currentTab.value = CafeTab.TOOLS
        rebuildPosterPreview()
    }

    // --- Live Alerts Engine + JSON Importer + URL Validation ---
    fun setAlertFilter(filter: AlertFilter) {
        _alertsState.update { it.copy(activeFilter = filter) }
    }

    fun setAlertSearch(query: String) {
        _alertsState.update { it.copy(searchQuery = query) }
    }

    fun setHideExpired(hide: Boolean) {
        _alertsState.update { it.copy(hideExpired = hide) }
    }

    fun updateApplicantNameInput(name: String) {
        _alertsState.update { it.copy(applicantNameInput = name) }
    }

    fun setPushNotificationsEnabled(enabled: Boolean) {
        _alertsState.update { it.copy(pushEnabled = enabled) }
        postMessage(if (enabled) "Exam Alert notifications enabled" else "Notifications paused")
    }

    fun recomputeCountdownsNow() {
        val refreshed = _alertsState.value.alerts.map { CountdownEngine.enrichAlert(it) }
        _alertsState.update { it.copy(alerts = refreshed) }
        val linkedId = _posterState.value.linkedAlertId
        if (!linkedId.isNullOrBlank()) {
            refreshed.firstOrNull { it.id == linkedId }?.let { updatedAlert ->
                val badgeColor = when (updatedAlert.deadlineUrgency) {
                    DeadlineUrgency.EXPIRED -> android.graphics.Color.parseColor("#64748B")
                    DeadlineUrgency.CLOSING_TODAY -> android.graphics.Color.parseColor("#DC2626")
                    DeadlineUrgency.CLOSING_SOON -> android.graphics.Color.parseColor("#D97706")
                    else -> null
                }
                _posterState.update {
                    it.copy(
                        lastDateLine = updatedAlert.mandatoryLastDateText.take(26),
                        badgeText = updatedAlert.posterBadgeText,
                        badgeColor = badgeColor
                    )
                }
                rebuildPosterPreview()
            }
        }
    }

    fun importExamsFromJson(incoming: List<ExamAlert>, replaceAll: Boolean) {
        val next = if (replaceAll) {
            examStore.replaceAll(incoming)
        } else {
            examStore.mergeById(_alertsState.value.alerts, incoming)
        }
        val stamp = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        _alertsState.update {
            it.copy(
                alerts = next,
                lastSyncedLabel = stamp,
                statusNote = if (replaceAll) {
                    "Replaced demo exams with ${incoming.size} imported items (cafesathi_exams_v1)"
                } else {
                    "Merged ${incoming.size} items • ${next.size} total saved locally"
                }
            )
        }
        postMessage(if (replaceAll) "Replaced with ${incoming.size} imported exams" else "Merged ${incoming.size} exams by ID")
    }

    fun updateAlertUrlAndStatus(
        alertId: String,
        newUrl: String,
        desiredStatus: LinkVerificationStatus
    ): Result<Unit> {
        val validation = DirectUrlValidator.validate(newUrl)
        if (desiredStatus == LinkVerificationStatus.VERIFIED_DIRECT && !validation.canMarkVerifiedDirect) {
            return Result.failure(
                IllegalArgumentException(validation.issues.firstOrNull() ?: "Direct HTTPS notice URL required")
            )
        }
        val updatedList = _alertsState.value.alerts.map { alert ->
            if (alert.id == alertId) {
                CountdownEngine.enrichAlert(
                    alert.copy(
                        directNotificationUrl = newUrl.trim(),
                        officialUrl = newUrl.trim(),
                        linkStatus = desiredStatus
                    )
                )
            } else alert
        }
        examStore.saveAlerts(updatedList)
        _alertsState.update { it.copy(alerts = updatedList) }
        postMessage("Updated link status: ${desiredStatus.label}")
        return Result.success(Unit)
    }

    fun toggleFeedSource(id: String, enabled: Boolean) {
        val updated = _alertsState.value.feedSources.map { if (it.id == id) it.copy(enabled = enabled) else it }
        feedSourceStore.saveSources(updated)
        _alertsState.update { it.copy(feedSources = updated) }
    }

    fun addFeedSource(name: String, type: String, url: String, region: String, recordType: String) {
        val newSrc = FeedSourceConfig(
            id = "src_${System.currentTimeMillis()}",
            name = name,
            type = type,
            url = url,
            defaultRegion = region,
            defaultRecordType = recordType,
            enabled = true
        )
        val updated = _alertsState.value.feedSources + newSrc
        feedSourceStore.saveSources(updated)
        _alertsState.update { it.copy(feedSources = updated) }
        postMessage("Added feed: $name")
    }

    fun deleteFeedSource(id: String) {
        val updated = _alertsState.value.feedSources.filterNot { it.id == id }
        feedSourceStore.saveSources(updated)
        _alertsState.update { it.copy(feedSources = updated) }
        postMessage("Removed feed source")
    }

    fun resetFeedSources() {
        val defaults = feedSourceStore.resetDefaults()
        _alertsState.update { it.copy(feedSources = defaults) }
        postMessage("Restored default RSS feeds")
    }

    fun refreshAlertsNow(notifyOnNew: Boolean = false) {
        viewModelScope.launch {
            _alertsState.update { it.copy(isSyncing = true) }
            val savedLocal = examStore.loadAlerts()
            val sources = _alertsState.value.feedSources
            val result = LiveNotificationAggregator.fetchMergedAlerts(latestGlobalDocs, sources)
            val upserted = FeedWorkerEngine.dedupeAndUpsert(savedLocal, result.alerts)
            val merged = upserted.items
            val stamp = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val preservedNote = if (upserted.preservedVerifiedCount > 0) {
                " • ${upserted.preservedVerifiedCount} verified kept"
            } else ""
            _alertsState.update {
                it.copy(
                    alerts = merged,
                    isSyncing = false,
                    lastSyncedLabel = stamp,
                    statusNote = "${result.statusNote} • +${upserted.addedCount} new$preservedNote"
                )
            }
            if (notifyOnNew && _alertsState.value.pushEnabled && merged.isNotEmpty()) {
                val top = merged.first()
                LiveNotificationAggregator.showLocalAlertNotification(
                    appContext,
                    "New Exam Alert: ${top.title}",
                    "${top.authority} • Last Date: ${top.lastDate}"
                )
            }
        }
    }

    // --- Demo Data Controls (Guest Mode) ---
    fun loadSampleCafeData() {
        localStore.loadSampleCafeData()
        _draftApplicant.value = null
        _selectedApplicantId.value = localStore.applicants.value.firstOrNull()?.id
        postMessage("Sample West Bengal cafe data loaded")
        rebuildPosterPreview()
    }

    fun resetDemoData() {
        localStore.resetDemoData()
        _draftApplicant.value = null
        _selectedApplicantId.value = null
        postMessage("Demo records cleared")
        rebuildPosterPreview()
    }

    // --- Shop Profile ---
    fun saveShopProfile(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        upiNote: String
    ) {
        if (isGuestMode) {
            localStore.saveProfile(shopName, ownerName, phone, address, upiNote)
            postMessage("Shop profile saved locally (Demo Mode)")
            rebuildPosterPreview()
            return
        }
        viewModelScope.launch {
            val res = repository!!.saveUserProfile(shopName, ownerName, phone, address, upiNote)
            if (res.isSuccess) {
                postMessage("Shop profile synced to cloud")
                rebuildPosterPreview()
            } else {
                postMessage(res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile")
            }
        }
    }

    // --- Auto Form Fill Vault ---
    fun setAutoFillSubTab(index: Int) {
        _autoFillSubTab.value = index.coerceIn(0, 1)
    }

    fun selectApplicantForAutoFill(applicantId: String?) {
        _draftApplicant.value = null
        _selectedApplicantId.value = applicantId
        _autoFillSubTab.value = 0
    }

    fun clearDraftApplicant() {
        _draftApplicant.value = null
    }

    fun saveApplicant(existingId: String?, profile: ApplicantProfile) {
        if (isGuestMode) {
            val saved = localStore.saveApplicant(existingId, profile)
            _draftApplicant.value = null
            _selectedApplicantId.value = saved.id
            postMessage(if (existingId.isNullOrBlank()) "Saved ${saved.fullName} to Local Vault" else "Updated ${saved.fullName}")
            return
        }
        viewModelScope.launch {
            if (existingId.isNullOrBlank()) {
                val res = repository!!.addApplicant(profile)
                res.onSuccess { newId ->
                    _draftApplicant.value = null
                    _selectedApplicantId.value = newId
                    postMessage("Synced ${profile.fullName} to Cloud Vault")
                }.onFailure {
                    postMessage(it.localizedMessage ?: "Could not save profile")
                }
            } else {
                val res = repository!!.updateApplicant(existingId, profile)
                res.onSuccess {
                    _draftApplicant.value = null
                    _selectedApplicantId.value = existingId
                    postMessage("Updated ${profile.fullName}")
                }.onFailure {
                    postMessage(it.localizedMessage ?: "Could not update profile")
                }
            }
        }
    }

    fun deleteApplicant(applicantId: String) {
        if (isGuestMode) {
            localStore.deleteApplicant(applicantId)
            if (_selectedApplicantId.value == applicantId) _selectedApplicantId.value = null
            postMessage("Profile deleted from Vault")
            return
        }
        viewModelScope.launch {
            val res = repository!!.deleteApplicant(applicantId)
            if (res.isSuccess && _selectedApplicantId.value == applicantId) {
                _selectedApplicantId.value = null
            }
            postMessage(if (res.isSuccess) "Profile deleted" else "Delete failed")
        }
    }

    fun sendCustomerToAutoFill(entry: CustomerEntry) {
        val currentApplicants = (applicantsState.value as? UiState.Success)?.data ?: emptyList()
        val match = currentApplicants.firstOrNull { app ->
            (entry.phone.isNotBlank() && app.mobile.filter(Char::isDigit).takeLast(10) == entry.phone.filter(Char::isDigit).takeLast(10)) ||
                app.fullName.equals(entry.name.trim(), ignoreCase = true)
        }
        if (match != null) {
            _draftApplicant.value = null
            _selectedApplicantId.value = match.id
            postMessage("Loaded ${match.fullName} from Vault")
        } else {
            _draftApplicant.value = ApplicantProfile(
                id = "",
                userId = userId ?: LocalDemoStore.GUEST_UID,
                fullName = entry.name.trim(),
                mobile = entry.phone.filter(Char::isDigit).take(10),
                state = "West Bengal",
                photoPreset = ResizePreset.SSC_PHOTO.id
            )
            _selectedApplicantId.value = null
            postMessage("Drafted ${entry.name} — tap Save to Vault anytime")
        }
        _autoFillSubTab.value = 0
        _currentTab.value = CafeTab.AUTO_FILL
    }

    // --- Customer Khata & Expenses ---
    private fun nextTokenNumber(): Int {
        val current = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val startToday = startOfTodayMs()
        val todayMax = current
            .filter { (it.createdAt?.toDate()?.time ?: 0L) >= startToday }
            .maxOfOrNull { it.tokenNo } ?: 0
        return (todayMax + 1).coerceIn(1, 99999)
    }

    fun saveCustomer(
        existingId: String?,
        tokenNo: Int,
        name: String,
        phone: String,
        serviceName: String,
        serviceCategory: ServiceCategory,
        totalCharge: Double,
        paidAmount: Double,
        status: CustomerStatus,
        docStatus: DocStatus,
        deliveryMode: DeliveryMode,
        notes: String
    ) {
        val entry = CustomerEntry(
            tokenNo = if (tokenNo > 0) tokenNo else nextTokenNumber(),
            name = name,
            phone = phone,
            serviceName = serviceName,
            serviceCategory = serviceCategory.displayName,
            totalCharge = totalCharge,
            paidAmount = paidAmount,
            status = status.displayName,
            docStatus = docStatus.displayName,
            deliveryMode = deliveryMode.displayName,
            notes = notes
        )
        if (isGuestMode) {
            if (existingId.isNullOrBlank()) {
                localStore.addCustomer(entry)
                postMessage("Added Token #${entry.tokenNo} (Local Demo)")
            } else {
                localStore.updateCustomer(existingId, entry)
                postMessage("Updated Token #${entry.tokenNo}")
            }
            return
        }
        viewModelScope.launch {
            val res = if (existingId.isNullOrBlank()) {
                repository!!.addCustomer(entry)
            } else {
                repository!!.updateCustomer(existingId, entry)
            }
            if (res.isSuccess) {
                postMessage(if (existingId.isNullOrBlank()) "Added Token #${entry.tokenNo} to Khata" else "Updated Khata entry")
            } else {
                postMessage(res.exceptionOrNull()?.localizedMessage ?: "Save failed")
            }
        }
    }

    fun saveAlertToKhata(alert: ExamAlert) {
        val cat = when {
            alert.category.contains("Scholarship", ignoreCase = true) -> ServiceCategory.SCHOLARSHIP
            else -> ServiceCategory.EXAM
        }
        saveCustomer(
            existingId = null,
            tokenNo = nextTokenNumber(),
            name = "Walk-in Customer",
            phone = "",
            serviceName = alert.title.take(100),
            serviceCategory = cat,
            totalCharge = 100.0,
            paidAmount = 0.0,
            status = CustomerStatus.PENDING,
            docStatus = DocStatus.PENDING,
            deliveryMode = DeliveryMode.WHATSAPP_PDF,
            notes = "Last date: ${alert.lastDate}"
        )
        _currentTab.value = CafeTab.KHATA
    }

    fun markCustomerPaid(entry: CustomerEntry) {
        val updated = entry.copy(paidAmount = entry.totalCharge, status = CustomerStatus.COMPLETED.displayName)
        if (isGuestMode) {
            localStore.updateCustomer(entry.id, updated)
            postMessage("${entry.name} marked Completed & Paid")
            return
        }
        viewModelScope.launch {
            val res = repository!!.updateCustomer(entry.id, updated)
            postMessage(if (res.isSuccess) "${entry.name} marked Completed & Paid" else "Update failed")
        }
    }

    fun toggleCustomerDocStatus(entry: CustomerEntry) {
        val nextDoc = if (entry.docsCollectedFlag) DocStatus.PENDING else DocStatus.COLLECTED
        val updated = entry.copy(docStatus = nextDoc.displayName)
        if (isGuestMode) {
            localStore.updateCustomer(entry.id, updated)
            postMessage("Docs marked ${nextDoc.displayName}")
            return
        }
        viewModelScope.launch {
            val res = repository!!.updateCustomer(entry.id, updated)
            if (res.isSuccess) postMessage("Docs marked ${nextDoc.displayName}")
        }
    }

    fun deleteCustomer(customerId: String) {
        if (isGuestMode) {
            localStore.deleteCustomer(customerId)
            postMessage("Entry deleted")
            return
        }
        viewModelScope.launch {
            val res = repository!!.deleteCustomer(customerId)
            postMessage(if (res.isSuccess) "Entry deleted" else "Delete failed")
        }
    }

    fun addExpense(title: String, category: String, amount: Double) {
        if (isGuestMode) {
            localStore.addExpense(title, category, amount)
            postMessage("Expense logged locally")
            return
        }
        viewModelScope.launch {
            val res = repository!!.addExpense(title, category, amount)
            postMessage(if (res.isSuccess) "Expense logged" else "Could not save expense")
        }
    }

    fun deleteExpense(expenseId: String) {
        if (isGuestMode) {
            localStore.deleteExpense(expenseId)
            return
        }
        viewModelScope.launch {
            repository!!.deleteExpense(expenseId)
        }
    }

    // --- Photo & Sig Resizer ---
    fun loadResizerImage(uri: Uri) {
        viewModelScope.launch {
            _resizerState.update { it.copy(isProcessing = true, errorMessage = null) }
            runCatching {
                withContext(Dispatchers.IO) { ImageProcessor.loadImageFromUri(appContext, uri, 1800) }
            }.onSuccess { loaded ->
                _resizerState.update { it.copy(sourceImage = loaded, rotationDegrees = 0) }
                triggerResizeCompression()
            }.onFailure { e ->
                _resizerState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun selectResizePreset(preset: ResizePreset) {
        _resizerState.update { it.copy(selectedPreset = preset, enhanceContrast = preset.isSignature) }
        triggerResizeCompression()
    }

    fun updateCustomKb(minKb: Int, maxKb: Int) {
        val safeMin = minKb.coerceIn(5, 490)
        val safeMax = maxKb.coerceIn(safeMin + 2, 500)
        _resizerState.update { it.copy(customMinKb = safeMin, customMaxKb = safeMax) }
        triggerResizeCompression(220L)
    }

    fun rotateResizerImage() {
        _resizerState.update { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
        triggerResizeCompression()
    }

    fun toggleEnhanceContrast(enabled: Boolean) {
        _resizerState.update { it.copy(enhanceContrast = enabled) }
        triggerResizeCompression()
    }

    fun toggleCropToPreset(enabled: Boolean) {
        _resizerState.update { it.copy(cropToPresetAspect = enabled) }
        triggerResizeCompression()
    }

    private fun triggerResizeCompression(debounceMs: Long = 0L) {
        val s = _resizerState.value
        val src = s.sourceImage ?: return
        resizeJob?.cancel()
        resizeJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _resizerState.update { it.copy(isProcessing = true, errorMessage = null) }
            runCatching {
                withContext(Dispatchers.Default) {
                    ImageProcessor.compressForPreset(
                        src.bitmap, s.rotationDegrees, s.selectedPreset,
                        s.customMinKb, s.customMaxKb, s.enhanceContrast, s.cropToPresetAspect
                    )
                }
            }.onSuccess { result ->
                _resizerState.update { it.copy(isProcessing = false, result = result) }
            }.onFailure { e ->
                _resizerState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun saveResizedToGallery(onNeedSaf: (ByteArray, String) -> Unit) {
        val res = _resizerState.value.result ?: return
        val customName = _resizerSuggestedFileName.value?.takeIf { it.isNotBlank() }?.let { raw ->
            if (raw.endsWith(".jpg", ignoreCase = true) || raw.endsWith(".jpeg", ignoreCase = true)) raw else "$raw.jpg"
        }
        val name = customName ?: "cafesathi_${_resizerState.value.selectedPreset.id}_${System.currentTimeMillis() / 1000}.jpg"
        viewModelScope.launch {
            when (val saved = withContext(Dispatchers.IO) { ImageProcessor.saveJpegToGallery(appContext, res.jpegBytes, name) }) {
                is SaveResult.Saved -> postMessage("Saved $name to ${saved.locationLabel}")
                SaveResult.NeedsSafFallback -> onNeedSaf(res.jpegBytes, name)
                is SaveResult.Error -> postMessage(saved.message)
            }
        }
    }

    fun shareResizedImage() {
        val res = _resizerState.value.result ?: return
        runCatching {
            ImageProcessor.shareJpeg(appContext, res.jpegBytes, "cafesathi_resized.jpg", "Share Resized JPG")
        }.onFailure { postMessage("No share target found") }
    }

    // --- Passport Sheet Maker ---
    fun loadPassportImage(uri: Uri) {
        viewModelScope.launch {
            _passportState.update { it.copy(isProcessing = true, errorMessage = null) }
            runCatching {
                withContext(Dispatchers.IO) { ImageProcessor.loadImageFromUri(appContext, uri, 1800) }
            }.onSuccess { loaded ->
                _passportState.update { it.copy(sourceImage = loaded) }
                triggerPassportPreview()
            }.onFailure { e ->
                _passportState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun selectPassportLayout(layout: PassportLayout) {
        _passportState.update { it.copy(selectedLayout = layout) }
        triggerPassportPreview()
    }

    fun togglePassportBorder(enabled: Boolean) {
        _passportState.update { it.copy(addBlackBorder = enabled) }
        triggerPassportPreview()
    }

    fun togglePassportCutGuides(enabled: Boolean) {
        _passportState.update { it.copy(addCutGuides = enabled) }
        triggerPassportPreview()
    }

    fun updatePassportBrightness(value: Float) {
        _passportState.update { it.copy(brightnessBoost = value) }
        triggerPassportPreview(180L)
    }

    private fun triggerPassportPreview(debounceMs: Long = 0L) {
        val s = _passportState.value
        val src = s.sourceImage ?: return
        passportJob?.cancel()
        passportJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _passportState.update { it.copy(isProcessing = true) }
            runCatching {
                withContext(Dispatchers.Default) {
                    ImageProcessor.generatePassportSheet(src.bitmap, s.selectedLayout, s.addBlackBorder, s.addCutGuides, s.brightnessBoost, true)
                }
            }.onSuccess { preview ->
                _passportState.update { it.copy(isProcessing = false, previewResult = preview) }
            }.onFailure { e ->
                _passportState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun exportFullPassportSheet(shareAfter: Boolean, onNeedSaf: (ByteArray, String) -> Unit) {
        val s = _passportState.value
        val src = s.sourceImage ?: return
        val name = "cafesathi_passport_${s.selectedLayout.id}_${System.currentTimeMillis() / 1000}.jpg"
        viewModelScope.launch {
            _passportState.update { it.copy(isProcessing = true) }
            runCatching {
                withContext(Dispatchers.Default) {
                    ImageProcessor.generatePassportSheet(src.bitmap, s.selectedLayout, s.addBlackBorder, s.addCutGuides, s.brightnessBoost, false)
                }
            }.onSuccess { full ->
                _passportState.update { it.copy(isProcessing = false) }
                if (shareAfter) {
                    ImageProcessor.shareJpeg(appContext, full.jpegBytes, name, "Share Passport Sheet")
                } else {
                    when (val saved = withContext(Dispatchers.IO) { ImageProcessor.saveJpegToGallery(appContext, full.jpegBytes, name) }) {
                        is SaveResult.Saved -> postMessage("Saved ${s.selectedLayout.label} to ${saved.locationLabel}")
                        SaveResult.NeedsSafFallback -> onNeedSaf(full.jpegBytes, name)
                        is SaveResult.Error -> postMessage(saved.message)
                    }
                }
            }.onFailure { e ->
                _passportState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    // --- PDF Toolkit ---
    fun mergePdfs(uris: List<Uri>) {
        viewModelScope.launch {
            _pdfState.update { it.copy(isProcessing = true, errorMessage = null, statusMessage = "Merging ${uris.size} PDFs locally…") }
            runCatching {
                withContext(Dispatchers.Default) { PdfAndPrintToolkit.mergePdfs(appContext, uris) }
            }.onSuccess { res ->
                _pdfState.update { it.copy(isProcessing = false, lastResult = res, statusMessage = "Merged ${res.pageCount} pages (${ImageProcessor.formatKb(res.bytes.size.toLong())})") }
            }.onFailure { e ->
                _pdfState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage ?: "Merge failed") }
            }
        }
    }

    fun splitPdf(uri: Uri, fromPage: Int, toPage: Int) {
        viewModelScope.launch {
            _pdfState.update { it.copy(isProcessing = true, errorMessage = null, statusMessage = "Extracting pages $fromPage–$toPage…") }
            runCatching {
                withContext(Dispatchers.Default) { PdfAndPrintToolkit.splitPdfRange(appContext, uri, fromPage, toPage) }
            }.onSuccess { res ->
                _pdfState.update { it.copy(isProcessing = false, lastResult = res, statusMessage = "Extracted ${res.pageCount} pages (${ImageProcessor.formatKb(res.bytes.size.toLong())})") }
            }.onFailure { e ->
                _pdfState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage ?: "Split failed") }
            }
        }
    }

    fun compressPdf(uri: Uri, targetKb: Int) {
        viewModelScope.launch {
            _pdfState.update { it.copy(isProcessing = true, errorMessage = null, statusMessage = "Compressing PDF toward ${targetKb}KB…") }
            runCatching {
                withContext(Dispatchers.Default) { PdfAndPrintToolkit.compressPdfToTargetKb(appContext, uri, targetKb) }
            }.onSuccess { res ->
                _pdfState.update { it.copy(isProcessing = false, lastResult = res, statusMessage = "Compressed ${res.pageCount} pages → ${ImageProcessor.formatKb(res.bytes.size.toLong())}") }
            }.onFailure { e ->
                _pdfState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage ?: "Compression failed") }
            }
        }
    }

    fun rotateReorderPdf(uri: Uri, rotationDegrees: Int, reverseOrder: Boolean) {
        viewModelScope.launch {
            _pdfState.update { it.copy(isProcessing = true, errorMessage = null, statusMessage = "Rebuilding PDF locally…") }
            runCatching {
                withContext(Dispatchers.Default) { PdfAndPrintToolkit.rotateAndReorderPdf(appContext, uri, rotationDegrees, reverseOrder) }
            }.onSuccess { res ->
                _pdfState.update { it.copy(isProcessing = false, lastResult = res, statusMessage = "Updated ${res.pageCount} pages (${ImageProcessor.formatKb(res.bytes.size.toLong())})") }
            }.onFailure { e ->
                _pdfState.update { it.copy(isProcessing = false, errorMessage = e.localizedMessage ?: "PDF edit failed") }
            }
        }
    }

    fun saveLastPdf(onNeedSaf: (ByteArray, String) -> Unit) {
        val pdf = _pdfState.value.lastResult ?: return
        viewModelScope.launch {
            when (val saved = withContext(Dispatchers.IO) { PdfAndPrintToolkit.savePdfToDownloads(appContext, pdf.bytes, pdf.fileName) }) {
                is SaveResult.Saved -> postMessage("Saved PDF to ${saved.locationLabel}")
                SaveResult.NeedsSafFallback -> onNeedSaf(pdf.bytes, pdf.fileName)
                is SaveResult.Error -> postMessage(saved.message)
            }
        }
    }

    fun shareLastPdf() {
        val pdf = _pdfState.value.lastResult ?: return
        runCatching {
            PdfAndPrintToolkit.shareFile(appContext, pdf.bytes, pdf.fileName, "application/pdf", "Share PDF")
        }.onFailure { postMessage("No share target available") }
    }

    // --- PVC / ID Card Layout ---
    fun loadPvcSide(isFront: Boolean, uri: Uri) {
        viewModelScope.launch {
            _pvcState.update { it.copy(isProcessing = true) }
            runCatching {
                withContext(Dispatchers.IO) { ImageProcessor.loadImageFromUri(appContext, uri, 1600) }
            }.onSuccess { loaded ->
                _pvcState.update { if (isFront) it.copy(frontImage = loaded) else it.copy(backImage = loaded) }
                rebuildPvcPreview()
            }.onFailure {
                _pvcState.update { it.copy(isProcessing = false) }
                postMessage("Could not load card image")
            }
        }
    }

    fun updatePvcOptions(cardType: String? = null, copies: Int? = null, cutMarks: Boolean? = null) {
        _pvcState.update {
            it.copy(
                cardTypeLabel = cardType ?: it.cardTypeLabel,
                copies = copies ?: it.copies,
                addCutMarks = cutMarks ?: it.addCutMarks
            )
        }
        rebuildPvcPreview()
    }

    private fun rebuildPvcPreview() {
        val s = _pvcState.value
        pvcJob?.cancel()
        pvcJob = viewModelScope.launch {
            _pvcState.update { it.copy(isProcessing = true) }
            val preview = withContext(Dispatchers.Default) {
                PdfAndPrintToolkit.generatePvcIdSheet(s.frontImage?.bitmap, s.backImage?.bitmap, s.cardTypeLabel, s.copies, s.addCutMarks, true)
            }
            _pvcState.update { it.copy(isProcessing = false, previewResult = preview) }
        }
    }

    fun exportPvcSheet(shareAfter: Boolean, onNeedSaf: (ByteArray, String) -> Unit) {
        val s = _pvcState.value
        val name = "cafesathi_pvc_${System.currentTimeMillis() / 1000}.jpg"
        viewModelScope.launch {
            _pvcState.update { it.copy(isProcessing = true) }
            val full = withContext(Dispatchers.Default) {
                PdfAndPrintToolkit.generatePvcIdSheet(s.frontImage?.bitmap, s.backImage?.bitmap, s.cardTypeLabel, s.copies, s.addCutMarks, false)
            }
            _pvcState.update { it.copy(isProcessing = false) }
            if (shareAfter) {
                ImageProcessor.shareJpeg(appContext, full.jpegBytes, name, "Share PVC A4 Layout")
            } else {
                when (val saved = withContext(Dispatchers.IO) { ImageProcessor.saveJpegToGallery(appContext, full.jpegBytes, name) }) {
                    is SaveResult.Saved -> postMessage("Saved A4 PVC layout to ${saved.locationLabel}")
                    SaveResult.NeedsSafFallback -> onNeedSaf(full.jpegBytes, name)
                    is SaveResult.Error -> postMessage(saved.message)
                }
            }
        }
    }

    // --- Shop & Exam Poster Generator ---
    fun updatePosterFields(
        headline: String? = null,
        subheadline: String? = null,
        feeLine: String? = null,
        lastDateLine: String? = null,
        theme: PosterTheme? = null,
        statusFormat: Boolean? = null
    ) {
        _posterState.update {
            it.copy(
                headline = headline ?: it.headline,
                subheadline = subheadline ?: it.subheadline,
                feeLine = feeLine ?: it.feeLine,
                lastDateLine = lastDateLine ?: it.lastDateLine,
                theme = theme ?: it.theme,
                statusFormat = statusFormat ?: it.statusFormat
            )
        }
        rebuildPosterPreview(180L)
    }

    fun loadPosterLogo(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ImageProcessor.loadImageFromUri(appContext, uri, 512).bitmap }
            }.onSuccess { bmp ->
                _posterState.update { it.copy(localLogoBitmap = bmp) }
                rebuildPosterPreview()
            }
        }
    }

    fun rebuildPosterPreview(debounceMs: Long = 0L) {
        val s = _posterState.value
        val profile = (userProfileState.value as? UiState.Success)?.data
        posterJob?.cancel()
        posterJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _posterState.update { it.copy(isProcessing = true) }
            val result = withContext(Dispatchers.Default) {
                PdfAndPrintToolkit.generateShopPoster(
                    shopName = profile?.shopName ?: "My Cyber Cafe",
                    phone = profile?.phone ?: "",
                    address = profile?.address ?: "",
                    upiNote = profile?.upiNote ?: "",
                    headline = s.headline,
                    subheadline = s.subheadline,
                    feeLine = s.feeLine,
                    lastDateLine = s.lastDateLine,
                    theme = s.theme,
                    statusFormat = s.statusFormat,
                    logoBitmap = s.localLogoBitmap,
                    badgeText = s.badgeText,
                    badgeColor = s.badgeColor
                )
            }
            _posterState.update { it.copy(isProcessing = false, previewResult = result) }
        }
    }

    fun exportPoster(shareAfter: Boolean, onNeedSaf: (ByteArray, String) -> Unit) {
        val res = _posterState.value.previewResult ?: return
        val name = "cafesathi_poster_${System.currentTimeMillis() / 1000}.jpg"
        if (shareAfter) {
            ImageProcessor.shareJpeg(appContext, res.jpegBytes, name, "Share WhatsApp Status Poster")
        } else {
            viewModelScope.launch {
                when (val saved = withContext(Dispatchers.IO) { ImageProcessor.saveJpegToGallery(appContext, res.jpegBytes, name) }) {
                    is SaveResult.Saved -> postMessage("Saved Poster to ${saved.locationLabel}")
                    SaveResult.NeedsSafFallback -> onNeedSaf(res.jpegBytes, name)
                    is SaveResult.Error -> postMessage(saved.message)
                }
            }
        }
    }

    companion object {
        private fun startOfTodayMs(): Long = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun computeKpis(customers: List<CustomerEntry>, expenses: List<ExpenseEntry>): KhataKpi {
            val today = startOfTodayMs()
            val todayPaid = customers
                .filter { (it.createdAt?.toDate()?.time ?: 0L) >= today }
                .sumOf { it.paidAmount }
            val todayExp = expenses
                .filter { (it.createdAt?.toDate()?.time ?: 0L) >= today }
                .sumOf { it.amount }
            return KhataKpi(
                totalCustomers = customers.size,
                todayCollection = todayPaid,
                totalPendingDue = customers.sumOf { it.dueAmount },
                todayExpense = todayExp
            )
        }
    }
}
