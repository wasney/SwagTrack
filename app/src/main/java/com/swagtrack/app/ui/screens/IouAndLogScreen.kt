package com.swagtrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.swagtrack.app.data.model.ActivityActionType
import com.swagtrack.app.data.model.ActivityLog
import com.swagtrack.app.data.model.Reservation
import com.swagtrack.app.data.model.ReservationStatus
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.ui.SwagViewModel
import com.swagtrack.app.ui.components.OneUiFocusBlock
import com.swagtrack.app.ui.components.OneUiScreenHeader
import com.swagtrack.app.ui.components.OneUiSearchPill
import com.swagtrack.app.ui.theme.LocalOneUiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogSection(val label: String) {
    IOUS("IOUs & Reserved"),
    FOLLOW_UPS("Follow-Ups"),
    HISTORY("Notes & History")
}

@Composable
fun IouAndLogScreen(
    items: List<SwagItem>,
    reservations: List<Reservation>,
    followUps: List<ActivityLog>,
    activityLogs: List<ActivityLog>,
    viewModel: SwagViewModel,
    bottomPadding: Dp
) {
    val ext = LocalOneUiColors.current
    var section by remember { mutableStateOf(LogSection.IOUS) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewIouSheet by remember { mutableStateOf(false) }
    var showNewNoteSheet by remember { mutableStateOf(false) }
    var deliverTarget by remember { mutableStateOf<Reservation?>(null) }

    val openIous = remember(reservations) {
        reservations.filter {
            it.status == ReservationStatus.PROMISED ||
                it.status == ReservationStatus.LABELED ||
                it.status == ReservationStatus.IN_CAR
        }
    }
    val pastIous = remember(reservations) {
        reservations.filter {
            it.status == ReservationStatus.DELIVERED || it.status == ReservationStatus.CANCELLED
        }
    }
    val openFollowUpsCount = remember(followUps) { followUps.count { !it.followUpCompleted } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = bottomPadding + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OneUiScreenHeader(
                title = "IOUs & Log",
                subtitle = "${openIous.size} active IOUs • $openFollowUpsCount open follow-ups",
                trailing = {
                    FilledTonalButton(
                        onClick = {
                            if (section == LogSection.IOUS) showNewIouSheet = true
                            else showNewNoteSheet = true
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (section == LogSection.IOUS) "New IOU" else "Add Note")
                    }
                },
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        // One UI segmented section pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogSection.entries.forEach { sec ->
                    val selected = section == sec
                    val badge = when (sec) {
                        LogSection.IOUS -> openIous.size
                        LogSection.FOLLOW_UPS -> openFollowUpsCount
                        LogSection.HISTORY -> 0
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { section = sec },
                        label = {
                            Text(
                                text = if (badge > 0) "${sec.label} ($badge)" else sec.label,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            OneUiSearchPill(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = when (section) {
                    LogSection.IOUS -> "Search recipient, store, item..."
                    LogSection.FOLLOW_UPS -> "Search event, store, follow-up..."
                    LogSection.HISTORY -> "Search contest winners, stores, notes..."
                }
            )
        }

        val q = searchQuery.trim().lowercase()

        when (section) {
            LogSection.IOUS -> {
                val filteredOpen = openIous.filter {
                    q.isEmpty() ||
                        it.recipient.lowercase().contains(q) ||
                        it.storeLocation.lowercase().contains(q) ||
                        it.itemName.lowercase().contains(q) ||
                        it.notes.lowercase().contains(q)
                }
                val filteredPast = pastIous.filter {
                    q.isEmpty() ||
                        it.recipient.lowercase().contains(q) ||
                        it.storeLocation.lowercase().contains(q) ||
                        it.itemName.lowercase().contains(q)
                }

                if (filteredOpen.isEmpty()) {
                    item {
                        OneUiFocusBlock {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Bookmark, null, tint = ext.subtleText, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No active IOUs or reserved items", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "When you promise swag in the field, tap 'New IOU' — it holds the item from your Garage so you can label it at home and grab it on your next store visit.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                } else {
                    val toPull = filteredOpen.filter { it.status == ReservationStatus.PROMISED }
                    val labeled = filteredOpen.filter { it.status == ReservationStatus.LABELED }
                    val inCar = filteredOpen.filter { it.status == ReservationStatus.IN_CAR }

                    if (toPull.isNotEmpty()) {
                        item { SectionLabel("1. Pull & Sticky-Note in Garage (${toPull.size})", ext.reservedAccent) }
                        items(toPull, key = { it.id }) { res ->
                            ReservationCard(
                                reservation = res,
                                onAllocate = { viewModel.allocateReservation(res) },
                                onMarkLabeled = { viewModel.markReservationLabeled(res) },
                                onLoadCar = { viewModel.loadReservationIntoCar(res) },
                                onDeliver = { deliverTarget = res },
                                onCancel = { viewModel.cancelReservation(res) },
                                onDelete = { viewModel.deleteReservation(res) }
                            )
                        }
                    }

                    if (labeled.isNotEmpty()) {
                        item { SectionLabel("2. Labeled & Waiting in Garage (${labeled.size})", ext.garageAccent) }
                        items(labeled, key = { it.id }) { res ->
                            ReservationCard(
                                reservation = res,
                                onAllocate = { viewModel.allocateReservation(res) },
                                onMarkLabeled = { viewModel.markReservationLabeled(res) },
                                onLoadCar = { viewModel.loadReservationIntoCar(res) },
                                onDeliver = { deliverTarget = res },
                                onCancel = { viewModel.cancelReservation(res) },
                                onDelete = { viewModel.deleteReservation(res) }
                            )
                        }
                    }

                    if (inCar.isNotEmpty()) {
                        item { SectionLabel("3. Loaded in Car for Delivery (${inCar.size})", ext.carAccent) }
                        items(inCar, key = { it.id }) { res ->
                            ReservationCard(
                                reservation = res,
                                onAllocate = { viewModel.allocateReservation(res) },
                                onMarkLabeled = { viewModel.markReservationLabeled(res) },
                                onLoadCar = { viewModel.loadReservationIntoCar(res) },
                                onDeliver = { deliverTarget = res },
                                onCancel = { viewModel.cancelReservation(res) },
                                onDelete = { viewModel.deleteReservation(res) }
                            )
                        }
                    }
                }

                if (filteredPast.isNotEmpty()) {
                    item { SectionLabel("Completed / Past IOUs (${filteredPast.size})", ext.subtleText) }
                    items(filteredPast.take(25), key = { it.id }) { res ->
                        ReservationCard(
                            reservation = res,
                            onAllocate = {},
                            onMarkLabeled = {},
                            onLoadCar = {},
                            onDeliver = {},
                            onCancel = {},
                            onDelete = { viewModel.deleteReservation(res) }
                        )
                    }
                }
            }

            LogSection.FOLLOW_UPS -> {
                val filtered = followUps.filter {
                    q.isEmpty() ||
                        it.itemName.lowercase().contains(q) ||
                        it.recipient.lowercase().contains(q) ||
                        it.storeLocation.lowercase().contains(q) ||
                        it.notes.lowercase().contains(q)
                }
                if (filtered.isEmpty()) {
                    item {
                        OneUiFocusBlock {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Flag, null, tint = ext.subtleText, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No follow-ups pending", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "When giving swag for a store team's community fair or offsite event, pick 'Needs Follow-Up' to track it here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { log ->
                        ActivityLogCard(
                            log = log,
                            onToggleFollowUp = { viewModel.toggleFollowUpDone(log) },
                            onDelete = { viewModel.deleteLog(log.id) }
                        )
                    }
                }
            }

            LogSection.HISTORY -> {
                val filtered = activityLogs.filter {
                    q.isEmpty() ||
                        it.itemName.lowercase().contains(q) ||
                        it.recipient.lowercase().contains(q) ||
                        it.storeLocation.lowercase().contains(q) ||
                        it.notes.lowercase().contains(q) ||
                        it.sku.lowercase().contains(q)
                }
                if (filtered.isEmpty()) {
                    item {
                        OneUiFocusBlock {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.NoteAlt, null, tint = ext.subtleText, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No logged notes or activity yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Optional contest-winner notes, event follow-ups, and car transfers will appear here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                } else {
                    items(filtered.take(100), key = { it.id }) { log ->
                        ActivityLogCard(
                            log = log,
                            onToggleFollowUp = { viewModel.toggleFollowUpDone(log) },
                            onDelete = { viewModel.deleteLog(log.id) }
                        )
                    }
                }
            }
        }
    }

    if (showNewIouSheet) {
        ReserveIouSheet(
            preselectedItem = null,
            allItems = items,
            onDismiss = { showNewIouSheet = false },
            onConfirm = { selected, custom, qty, rec, store, labeled, needed, note ->
                viewModel.createReservation(selected, custom, qty, rec, store, labeled, needed, note)
                showNewIouSheet = false
            }
        )
    }

    if (showNewNoteSheet) {
        ManualNoteSheet(
            defaultFollowUp = section == LogSection.FOLLOW_UPS,
            onDismiss = { showNewNoteSheet = false },
            onSave = { itemName, qty, rec, store, isFollowUp, fDate, note ->
                viewModel.addManualLog(null, itemName, qty, rec, store, isFollowUp, fDate, note)
                showNewNoteSheet = false
            }
        )
    }

    deliverTarget?.let { res ->
        DeliverIouSheet(
            reservation = res,
            onDismiss = { deliverTarget = null },
            onConfirm = { followUp, fDate, note ->
                viewModel.deliverReservation(res, followUp, fDate, note)
                deliverTarget = null
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
    )
}

@Composable
private fun ReservationCard(
    reservation: Reservation,
    onAllocate: () -> Unit,
    onMarkLabeled: () -> Unit,
    onLoadCar: () -> Unit,
    onDeliver: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalOneUiColors.current
    val (statusLabel, statusAccent, statusContainer) = when (reservation.status) {
        ReservationStatus.PROMISED -> Triple("IOU • Pull at Home", ext.reservedAccent, ext.reservedContainer)
        ReservationStatus.LABELED -> Triple("Sticky-Noted in Garage", ext.garageAccent, ext.garageContainer)
        ReservationStatus.IN_CAR -> Triple("In Car • Ready to Deliver", ext.carAccent, ext.carContainer)
        ReservationStatus.DELIVERED -> Triple("Delivered", ext.garageAccent, ext.garageContainer)
        else -> Triple("Cancelled", ext.subtleText, MaterialTheme.colorScheme.surfaceVariant)
    }

    OneUiFocusBlock(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(statusContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusAccent,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!reservation.isAllocatedFromStock &&
                (reservation.status == ReservationStatus.PROMISED || reservation.status == ReservationStatus.LABELED)
            ) {
                Text(
                    text = "Awaiting Stock",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.followUpAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ext.subtleText, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "${reservation.quantity} × ${reservation.itemName}",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(4.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Storefront, null, tint = ext.subtleText, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = buildString {
                    append("For: ${reservation.recipient}")
                    if (reservation.storeLocation.isNotBlank()) append(" • ${reservation.storeLocation}")
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }

        if (reservation.neededDate.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Target visit: ${reservation.neededDate}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.subtleText
            )
        }

        if (reservation.notes.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = reservation.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
        }

        val isOpen = reservation.status == ReservationStatus.PROMISED ||
            reservation.status == ReservationStatus.LABELED ||
            reservation.status == ReservationStatus.IN_CAR

        if (isOpen) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (reservation.status) {
                    ReservationStatus.PROMISED -> {
                        if (!reservation.isAllocatedFromStock && !reservation.itemId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onAllocate,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("Hold Stock", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        FilledTonalButton(
                            onClick = onMarkLabeled,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Rounded.Label, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Labeled", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onLoadCar,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Load Car", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    ReservationStatus.LABELED -> {
                        Button(
                            onClick = onLoadCar,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Load into Car", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Release", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    ReservationStatus.IN_CAR -> {
                        Button(
                            onClick = onDeliver,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.garageAccent),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Delivered", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogCard(
    log: ActivityLog,
    onToggleFollowUp: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalOneUiColors.current
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
    val typeLabel = when (log.actionType) {
        ActivityActionType.FOLLOW_UP -> if (log.followUpCompleted) "Follow-Up Done" else "Follow-Up Needed"
        ActivityActionType.NOTE -> "Reference Note"
        ActivityActionType.HANDOUT -> "Handed Out"
        ActivityActionType.LOAD_CAR -> "Loaded to Car"
        ActivityActionType.RETURN_GARAGE -> "Returned to Garage"
        ActivityActionType.RECEIVE_ORDER -> "Order Received"
        ActivityActionType.RESERVE_IOU -> "Reserved / IOU"
        ActivityActionType.DELIVER_IOU -> "IOU Delivered"
        else -> log.actionType
    }

    OneUiFocusBlock(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            if (log.followUpRequired) {
                IconButton(
                    onClick = onToggleFollowUp,
                    modifier = Modifier.size(34.dp).padding(end = 4.dp)
                ) {
                    Icon(
                        imageVector = if (log.followUpCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Toggle follow-up complete",
                        tint = if (log.followUpCompleted) ext.garageAccent else ext.followUpAccent
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$typeLabel • ${dateFmt.format(Date(log.timestamp))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (log.followUpRequired && !log.followUpCompleted) ext.followUpAccent else ext.subtleText,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete log", tint = ext.subtleText, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${log.quantity} × ${log.itemName}",
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (log.followUpRequired && log.followUpCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                val who = listOf(log.recipient, log.storeLocation).filter { it.isNotBlank() }.joinToString(" • ")
                if (who.isNotBlank()) {
                    Text(who, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                if (log.followUpDate.isNotBlank()) {
                    Text(
                        text = "Follow up: ${log.followUpDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.followUpAccent
                    )
                }
                if (log.notes.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(log.notes, style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliverIouSheet(
    reservation: Reservation,
    onDismiss: () -> Unit,
    onConfirm: (followUp: Boolean, followUpDate: String, notes: String) -> Unit
) {
    val ext = LocalOneUiColors.current
    var followUp by remember { mutableStateOf(false) }
    var followUpDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = ext.focusBlockSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Text("Complete Delivery", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${reservation.quantity} × ${reservation.itemName} → ${reservation.recipient}",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { followUp = !followUp }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Flag for Follow-Up later", style = MaterialTheme.typography.labelLarge)
                Switch(checked = followUp, onCheckedChange = { followUp = it })
            }

            if (followUp) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = followUpDate,
                    onValueChange = { followUpDate = it },
                    label = { Text("Follow-up timing (optional)") },
                    placeholder = { Text("e.g., After weekend event") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Delivery note (optional)") },
                singleLine = false,
                minLines = 2,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onConfirm(followUp, followUpDate, notes) },
                colors = ButtonDefaults.buttonColors(containerColor = ext.garageAccent),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Confirm Delivered")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualNoteSheet(
    defaultFollowUp: Boolean,
    onDismiss: () -> Unit,
    onSave: (itemName: String, qty: Int, rec: String, store: String, isFollowUp: Boolean, fDate: String, note: String) -> Unit
) {
    val ext = LocalOneUiColors.current
    var itemName by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var store by remember { mutableStateOf("") }
    var followUp by remember { mutableStateOf(defaultFollowUp) }
    var followUpDate by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = ext.focusBlockSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Text(
                text = if (followUp) "New Follow-Up Reminder" else "New Reference Note",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = itemName,
                onValueChange = { itemName = it },
                label = { Text("Item / Swag Description *") },
                placeholder = { Text("e.g., Galaxy Hoodie, 20 Pens + Beanies") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                label = { Text("Person / Team") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = store,
                onValueChange = { store = it },
                label = { Text("Store / Event Location") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { followUp = !followUp }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Flag as Follow-Up Task", style = MaterialTheme.typography.labelLarge)
                Switch(checked = followUp, onCheckedChange = { followUp = it })
            }
            if (followUp) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = followUpDate,
                    onValueChange = { followUpDate = it },
                    label = { Text("Follow-up date / timing") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Notes") },
                minLines = 2,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSave(itemName, 1, recipient, store, followUp, followUpDate, note) },
                enabled = itemName.isNotBlank() || note.isNotBlank(),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Save Entry")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
