package com.swagtrack.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.swagtrack.app.data.model.OrderStatus
import com.swagtrack.app.data.model.ReservationStatus
import com.swagtrack.app.ui.SwagViewModel
import com.swagtrack.app.ui.components.DeviceWidthClass
import com.swagtrack.app.ui.components.NavTabItem
import com.swagtrack.app.ui.components.OneUiAdaptiveRail
import com.swagtrack.app.ui.components.OneUiFloatingPillBar
import com.swagtrack.app.ui.components.rememberDeviceWidthClass
import com.swagtrack.app.ui.screens.InventoryScreen
import com.swagtrack.app.ui.screens.IouAndLogScreen
import com.swagtrack.app.ui.screens.OrdersScreen
import com.swagtrack.app.ui.screens.SyncScreen
import com.swagtrack.app.ui.screens.UpdateAvailableSheet
import com.swagtrack.app.ui.theme.LocalOneUiColors
import com.swagtrack.app.ui.theme.OneUiTheme

class MainActivity : ComponentActivity() {
    private val viewModel: SwagViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            OneUiTheme {
                SwagTrackRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                if (type == "application/pdf") {
                    val uri = extractStreamUri(intent)
                    if (uri != null) viewModel.importFromPdfUri(uri)
                } else if (type.startsWith("text/")) {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!text.isNullOrBlank()) viewModel.importFromPastedText(text)
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null && (intent.type == "application/pdf" || uri.toString().endsWith(".pdf", ignoreCase = true))) {
                    viewModel.importFromPdfUri(uri)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}

@Composable
private fun SwagTrackRoot(viewModel: SwagViewModel) {
    val ext = LocalOneUiColors.current
    val widthClass = rememberDeviceWidthClass()

    val items by viewModel.items.collectAsState()
    val reservations by viewModel.reservations.collectAsState()
    val followUps by viewModel.followUps.collectAsState()
    val activityLogs by viewModel.activityLogs.collectAsState()
    val orders by viewModel.ordersWithLines.collectAsState()
    val syncSettings by viewModel.syncSettings.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val pendingDraft by viewModel.pendingImportDraft.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val updateStatusText by viewModel.updateStatusText.collectAsState()
    val hasUpdateBadge by viewModel.hasUpdateBadge.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.maybeCheckUpdatesOnLaunch()
    }

    val openIouAndFollowUpBadge = remember(reservations, followUps) {
        val ious = reservations.count {
            it.status == ReservationStatus.PROMISED ||
                it.status == ReservationStatus.LABELED ||
                it.status == ReservationStatus.IN_CAR
        }
        val fups = followUps.count { !it.followUpCompleted }
        ious + fups
    }
    val pendingOrdersBadge = remember(orders) {
        orders.count { it.order.status != OrderStatus.RECEIVED }
    }

    val tabs = remember(openIouAndFollowUpBadge, pendingOrdersBadge, hasUpdateBadge) {
        listOf(
            NavTabItem("inventory", "Inventory", Icons.Rounded.Inventory2),
            NavTabItem("ious", "IOUs & Log", Icons.Rounded.Bookmark, badgeCount = openIouAndFollowUpBadge),
            NavTabItem("orders", "Orders", Icons.Rounded.LocalShipping, badgeCount = pendingOrdersBadge),
            NavTabItem("sync", "Settings", Icons.Rounded.Settings, badgeCount = if (hasUpdateBadge) 1 else 0)
        )
    }

    // Fold 8 unfolded starts collapsed rail (80dp), Tab S10+ starts expanded drawer (224dp)
    var railExpanded by remember(widthClass) {
        mutableStateOf(widthClass == DeviceWidthClass.EXPANDED)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.canvasBackground)
    ) {
        if (widthClass == DeviceWidthClass.COMPACT) {
            // Phone layout (Galaxy S26/S27 Ultra & Z Fold 8 cover screen):
            // One UI 9.5 floating frosted pill bottom bar!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                ScreenContent(
                    selectedTab = selectedTab,
                    widthClass = widthClass,
                    items = items,
                    reservations = reservations,
                    followUps = followUps,
                    activityLogs = activityLogs,
                    orders = orders,
                    syncSettings = syncSettings,
                    pendingDraft = pendingDraft,
                    isBusy = isBusy,
                    isCheckingUpdate = isCheckingUpdate,
                    updateStatusText = updateStatusText,
                    viewModel = viewModel,
                    bottomPadding = 92.dp
                )
            }

            OneUiFloatingPillBar(
                tabs = tabs,
                selectedId = selectedTab,
                onSelect = { viewModel.selectTab(it) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else {
            // Large-screen adaptive layout (Galaxy Z Fold 8 unfolded & Galaxy Tab S10+ / DeX):
            // One UI 9 responsive left rail + multi-column Focus Block grid!
            Row(modifier = Modifier.fillMaxSize()) {
                OneUiAdaptiveRail(
                    tabs = tabs,
                    selectedId = selectedTab,
                    expanded = railExpanded,
                    onToggleExpand = { railExpanded = !railExpanded },
                    onSelect = { viewModel.selectTab(it) }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    ScreenContent(
                        selectedTab = selectedTab,
                        widthClass = widthClass,
                        items = items,
                        reservations = reservations,
                        followUps = followUps,
                        activityLogs = activityLogs,
                        orders = orders,
                        syncSettings = syncSettings,
                        pendingDraft = pendingDraft,
                        isBusy = isBusy,
                        isCheckingUpdate = isCheckingUpdate,
                        updateStatusText = updateStatusText,
                        viewModel = viewModel,
                        bottomPadding = 24.dp
                    )
                }
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (widthClass == DeviceWidthClass.COMPACT) 96.dp else 20.dp)
        )

        availableUpdate?.let { release ->
            UpdateAvailableSheet(
                release = release,
                onDismiss = { viewModel.dismissUpdatePrompt() }
            )
        }
    }
}

@Composable
private fun ScreenContent(
    selectedTab: String,
    widthClass: DeviceWidthClass,
    items: List<com.swagtrack.app.data.model.SwagItem>,
    reservations: List<com.swagtrack.app.data.model.Reservation>,
    followUps: List<com.swagtrack.app.data.model.ActivityLog>,
    activityLogs: List<com.swagtrack.app.data.model.ActivityLog>,
    orders: List<com.swagtrack.app.data.local.OrderWithLines>,
    syncSettings: com.swagtrack.app.data.local.SyncSettings,
    pendingDraft: com.swagtrack.app.ui.PendingImportDraft?,
    isBusy: Boolean,
    isCheckingUpdate: Boolean,
    updateStatusText: String,
    viewModel: SwagViewModel,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    when (selectedTab) {
        "inventory" -> InventoryScreen(
            items = items,
            widthClass = widthClass,
            viewModel = viewModel,
            bottomPadding = bottomPadding
        )
        "ious" -> IouAndLogScreen(
            items = items,
            reservations = reservations,
            followUps = followUps,
            activityLogs = activityLogs,
            viewModel = viewModel,
            bottomPadding = bottomPadding
        )
        "orders" -> OrdersScreen(
            orders = orders,
            existingItems = items,
            pendingDraft = pendingDraft,
            autoExpandDefault = syncSettings.autoExpandPacks,
            viewModel = viewModel,
            bottomPadding = bottomPadding
        )
        "sync" -> SyncScreen(
            settings = syncSettings,
            isBusy = isBusy,
            isCheckingUpdate = isCheckingUpdate,
            updateStatusText = updateStatusText,
            viewModel = viewModel,
            bottomPadding = bottomPadding
        )
    }
}
