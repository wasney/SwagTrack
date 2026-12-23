package com.swagtrack.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.swagtrack.app.BuildConfig
import com.swagtrack.app.SwagTrackApplication
import com.swagtrack.app.data.local.OrderWithLines
import com.swagtrack.app.data.local.SyncSettings
import com.swagtrack.app.data.model.ActivityLog
import com.swagtrack.app.data.model.Reservation
import com.swagtrack.app.data.model.ReservationStatus
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.data.repository.HandoutLogMode
import com.swagtrack.app.data.repository.HandoutSource
import com.swagtrack.app.parser.OrderEmailParser
import com.swagtrack.app.parser.ParsedOrder
import com.swagtrack.app.parser.PdfOrderExtractor
import com.swagtrack.app.sync.BackupExporter
import com.swagtrack.app.sync.SyncMode
import com.swagtrack.app.sync.SyncResult
import com.swagtrack.app.util.AppUpdateManager
import com.swagtrack.app.util.GitHubReleaseInfo
import com.swagtrack.app.util.UpdateCheckResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class PendingImportDraft(
    val parsedOrder: ParsedOrder,
    val thumbnailPaths: Map<Int, String> = emptyMap(),
    val sourceLabel: String = "Order Email"
)

class SwagViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SwagTrackApplication
    val repo = app.repository
    val settingsStore = app.settingsStore
    private val syncManager = app.syncManager

    val items: StateFlow<List<SwagItem>> = repo.activeItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reservations: StateFlow<List<Reservation>> = repo.reservations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activityLogs: StateFlow<List<ActivityLog>> = repo.activityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val followUps: StateFlow<List<ActivityLog>> = repo.followUps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ordersWithLines: StateFlow<List<OrderWithLines>> = repo.ordersWithLines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncSettings: StateFlow<SyncSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncSettings())

    private val _selectedTab = MutableStateFlow("inventory")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _pendingImportDraft = MutableStateFlow<PendingImportDraft?>(null)
    val pendingImportDraft: StateFlow<PendingImportDraft?> = _pendingImportDraft.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _availableUpdate = MutableStateFlow<GitHubReleaseInfo?>(null)
    val availableUpdate: StateFlow<GitHubReleaseInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateStatusText = MutableStateFlow(
        "Installed: v${BuildConfig.VERSION_NAME} • Tap below to check GitHub Releases."
    )
    val updateStatusText: StateFlow<String> = _updateStatusText.asStateFlow()

    private val _hasUpdateBadge = MutableStateFlow(false)
    val hasUpdateBadge: StateFlow<Boolean> = _hasUpdateBadge.asStateFlow()

    fun selectTab(tabId: String) {
        _selectedTab.value = tabId
    }

    fun emitMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    fun saveItem(item: SwagItem) {
        viewModelScope.launch {
            repo.saveItem(item)
            emitMessage("Saved ${item.name}")
        }
    }

    fun deleteItem(item: SwagItem) {
        viewModelScope.launch {
            repo.deleteItem(item.id)
            emitMessage("Removed ${item.name}")
        }
    }

    fun loadIntoCar(item: SwagItem, qty: Int) {
        viewModelScope.launch {
            if (repo.loadIntoCar(item.id, qty)) {
                emitMessage("Loaded $qty × ${item.name} into Car")
            } else {
                emitMessage("No available stock in Garage to load")
            }
        }
    }

    fun returnToGarage(item: SwagItem, qty: Int) {
        viewModelScope.launch {
            if (repo.returnToGarage(item.id, qty)) {
                emitMessage("Returned $qty × ${item.name} to Garage")
            }
        }
    }

    fun handOut(
        item: SwagItem,
        qty: Int,
        source: HandoutSource,
        logMode: HandoutLogMode,
        recipient: String = "",
        storeLocation: String = "",
        followUpDate: String = "",
        notes: String = ""
    ) {
        viewModelScope.launch {
            if (repo.handOutItem(item.id, qty, source, logMode, recipient, storeLocation, followUpDate, notes)) {
                val suffix = when (logMode) {
                    HandoutLogMode.FOLLOW_UP -> " (Follow-up flagged)"
                    HandoutLogMode.NOTE -> " (Note logged)"
                    HandoutLogMode.NONE -> ""
                }
                emitMessage("Handed out $qty × ${item.name}$suffix")
            } else {
                emitMessage("Not enough stock in ${if (source == HandoutSource.CAR) "Car" else "Garage"}")
            }
        }
    }

    fun addManualLog(
        item: SwagItem?,
        customItemName: String,
        qty: Int,
        recipient: String,
        storeLocation: String,
        followUpRequired: Boolean,
        followUpDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            val name = item?.name ?: customItemName.ifBlank { "Swag Note" }
            repo.addManualLog(
                itemId = item?.id,
                itemName = name,
                sku = item?.sku.orEmpty(),
                quantity = qty,
                recipient = recipient,
                storeLocation = storeLocation,
                followUpRequired = followUpRequired,
                followUpDate = followUpDate,
                notes = notes
            )
            emitMessage(if (followUpRequired) "Follow-up logged" else "Note saved")
        }
    }

    fun toggleFollowUpDone(log: ActivityLog) {
        viewModelScope.launch {
            val next = !log.followUpCompleted
            repo.toggleFollowUpCompleted(log.id, next)
            emitMessage(if (next) "Follow-up marked complete" else "Follow-up reopened")
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            repo.deleteActivityLog(logId)
            emitMessage("Log entry deleted")
        }
    }

    fun createReservation(
        item: SwagItem?,
        customItemName: String,
        qty: Int,
        recipient: String,
        storeLocation: String,
        alreadyLabeled: Boolean,
        neededDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repo.createReservation(
                itemId = item?.id,
                itemName = item?.name ?: customItemName,
                sku = item?.sku.orEmpty(),
                quantity = qty,
                recipient = recipient,
                storeLocation = storeLocation,
                alreadyLabeled = alreadyLabeled,
                neededDate = neededDate,
                notes = notes
            )
            val statusMsg = if (res.isAllocatedFromStock) {
                "Reserved ${res.quantity} × ${res.itemName} for ${res.recipient}"
            } else {
                "Added IOU for ${res.recipient} (awaiting stock in Garage)"
            }
            emitMessage(statusMsg)
        }
    }

    fun allocateReservation(res: Reservation) {
        viewModelScope.launch {
            if (repo.allocateReservationFromGarage(res.id)) {
                emitMessage("Held ${res.quantity} × ${res.itemName} from Garage")
            } else {
                emitMessage("Not enough available stock in Garage yet")
            }
        }
    }

    fun markReservationLabeled(res: Reservation) {
        viewModelScope.launch {
            if (repo.markReservationLabeled(res.id)) {
                emitMessage("Labeled & set aside for ${res.recipient}")
            }
        }
    }

    fun loadReservationIntoCar(res: Reservation) {
        viewModelScope.launch {
            if (repo.loadReservationIntoCar(res.id)) {
                emitMessage("Loaded ${res.itemName} into Car for ${res.recipient}")
            }
        }
    }

    fun deliverReservation(
        res: Reservation,
        followUpRequired: Boolean,
        followUpDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            if (repo.deliverReservation(res.id, followUpRequired, followUpDate, notes)) {
                emitMessage("Delivered to ${res.recipient}!")
            }
        }
    }

    fun cancelReservation(res: Reservation) {
        viewModelScope.launch {
            if (repo.cancelReservation(res.id)) {
                emitMessage("Reservation cancelled — stock returned to Garage")
            }
        }
    }

    fun deleteReservation(res: Reservation) {
        viewModelScope.launch {
            if (res.status == ReservationStatus.PROMISED || res.status == ReservationStatus.LABELED) {
                repo.cancelReservation(res.id)
            }
            repo.deleteReservation(res.id)
            emitMessage("IOU removed")
        }
    }

    // --- Samsung Merch Store Order PDF & Text Import ---

    fun importFromPdfUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val extraction = PdfOrderExtractor.extractFromUri(app, uri)
                if (extraction.parsedOrder.items.isEmpty()) {
                    emitMessage("No line items found in that PDF. Try Paste Email Text instead.")
                } else {
                    _selectedTab.value = "orders"
                    _pendingImportDraft.value = PendingImportDraft(
                        parsedOrder = extraction.parsedOrder,
                        thumbnailPaths = extraction.savedThumbnailPaths,
                        sourceLabel = "Outlook Order PDF (${extraction.savedThumbnailPaths.size} photos extracted)"
                    )
                }
            } catch (e: Exception) {
                emitMessage("Could not read PDF: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importFromPastedText(rawText: String) {
        val parsed = OrderEmailParser.parse(rawText)
        if (parsed.items.isEmpty()) {
            emitMessage("No order items detected. Paste the full Samsung Merch Store email text.")
            return
        }
        _selectedTab.value = "orders"
        _pendingImportDraft.value = PendingImportDraft(
            parsedOrder = parsed,
            thumbnailPaths = emptyMap(),
            sourceLabel = "Pasted Order Email"
        )
    }

    fun dismissImportDraft() {
        _pendingImportDraft.value = null
    }

    fun confirmImportDraft(expandPacks: Boolean, receiveImmediately: Boolean) {
        val draft = _pendingImportDraft.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                settingsStore.setAutoExpandPacks(expandPacks)
                val order = repo.importParsedOrder(
                    parsedOrder = draft.parsedOrder,
                    expandPacks = expandPacks,
                    receiveImmediately = receiveImmediately,
                    savedThumbPaths = draft.thumbnailPaths
                )
                _pendingImportDraft.value = null
                val dest = if (receiveImmediately) "into Garage" else "as Incoming Shipment"
                emitMessage("Imported Order #${order.orderNumber} (${draft.parsedOrder.items.size} items) $dest")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun receiveEntireOrder(orderId: String, orderNumber: String) {
        viewModelScope.launch {
            if (repo.receiveEntireOrder(orderId)) {
                emitMessage("Received Order #$orderNumber into Garage!")
            }
        }
    }

    fun receiveOrderLine(orderId: String, lineId: String, itemName: String) {
        viewModelScope.launch {
            if (repo.receiveOrderLine(orderId, lineId)) {
                emitMessage("Checked in $itemName to Garage")
            }
        }
    }

    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            repo.deleteOrder(orderId)
            emitMessage("Order removed")
        }
    }

    // --- Google Sheets Sync & Offline Backup ---

    fun saveSyncConfig(webAppUrl: String, secret: String, sheetUrl: String) {
        viewModelScope.launch {
            settingsStore.updateSyncConfig(webAppUrl, secret, sheetUrl)
            emitMessage("Sync settings saved")
        }
    }

    fun testSyncConnection(webAppUrl: String, secret: String, onResult: (SyncResult) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = syncManager.testConnection(webAppUrl, secret)
                emitMessage(res.message)
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun syncNow(mode: SyncMode = SyncMode.TWO_WAY) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = syncManager.performSync(mode)
                emitMessage(res.message)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportCsv(onReady: (File) -> Unit) {
        viewModelScope.launch {
            val file = BackupExporter.exportInventoryCsv(app, app.database)
            onReady(file)
        }
    }

    fun exportJson(onReady: (File) -> Unit) {
        viewModelScope.launch {
            val file = BackupExporter.exportFullJsonBackup(app, app.database)
            onReady(file)
        }
    }

    // --- GitHub Releases Auto-Updater & Beta Channel ---

    fun setCheckUpdatesOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setCheckUpdatesOnLaunch(enabled)
        }
    }

    fun setIncludeBetaReleases(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setIncludeBetaReleases(enabled)
        }
    }

    fun maybeCheckUpdatesOnLaunch() {
        if (hasCheckedUpdateThisSession) return
        viewModelScope.launch {
            val settings = settingsStore.getCurrent()
            if (!settings.checkUpdatesOnLaunch) return@launch
            hasCheckedUpdateThisSession = true
            val result = AppUpdateManager.checkForUpdate(settings.includeBetaReleases)
            if (result is UpdateCheckResult.UpdateAvailable) {
                val rel = result.release
                val sizeStr = AppUpdateManager.formatFileSize(rel.apkExpectedSize)
                val suffix = if (sizeStr.isNotBlank()) " ($sizeStr)" else ""
                _updateStatusText.value = "Update available: ${rel.tagName}$suffix"
                _hasUpdateBadge.value = true
                _availableUpdate.value = rel
            }
        }
    }

    fun checkForUpdatesManual() {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            _updateStatusText.value = "Checking GitHub Releases..."
            try {
                val includeBeta = settingsStore.getCurrent().includeBetaReleases
                when (val result = AppUpdateManager.checkForUpdate(includeBeta)) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val rel = result.release
                        val sizeStr = AppUpdateManager.formatFileSize(rel.apkExpectedSize)
                        val suffix = if (sizeStr.isNotBlank()) " ($sizeStr)" else ""
                        _updateStatusText.value = "Update available: ${rel.tagName}$suffix"
                        _hasUpdateBadge.value = true
                        _availableUpdate.value = rel
                    }
                    is UpdateCheckResult.UpToDate -> {
                        val suffix = if (result.latestTag != null) " (Latest in channel: ${result.latestTag})" else ""
                        _updateStatusText.value = "You're up to date on v${result.currentVersion}$suffix."
                        _hasUpdateBadge.value = false
                        emitMessage("SwagTrack is up to date.")
                    }
                    is UpdateCheckResult.Error -> {
                        _updateStatusText.value = "Update check failed: ${result.message}"
                        emitMessage(result.message)
                    }
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    fun dismissUpdatePrompt() {
        _availableUpdate.value = null
    }

    companion object {
        private var hasCheckedUpdateThisSession = false
    }
}
