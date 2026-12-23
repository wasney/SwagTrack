package com.swagtrack.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.swagtrack.app.data.local.OrderWithLines
import com.swagtrack.app.data.model.OrderStatus
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.ui.PendingImportDraft
import com.swagtrack.app.ui.SwagViewModel
import com.swagtrack.app.ui.components.OneUiFocusBlock
import com.swagtrack.app.ui.components.OneUiScreenHeader
import com.swagtrack.app.ui.components.OneUiSwitchBar
import com.swagtrack.app.ui.theme.LocalOneUiColors
import java.io.File
import java.util.Locale

@Composable
fun OrdersScreen(
    orders: List<OrderWithLines>,
    existingItems: List<SwagItem>,
    pendingDraft: PendingImportDraft?,
    autoExpandDefault: Boolean,
    viewModel: SwagViewModel,
    bottomPadding: Dp
) {
    val ext = LocalOneUiColors.current
    var showPasteSheet by remember { mutableStateOf(false) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFromPdfUri(uri)
        }
    }

    val pendingOrders = remember(orders) { orders.filter { it.order.status != OrderStatus.RECEIVED } }
    val receivedOrders = remember(orders) { orders.filter { it.order.status == OrderStatus.RECEIVED } }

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
                title = "Orders & Shipments",
                subtitle = "${pendingOrders.size} incoming • ${receivedOrders.size} received",
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        // Samsung Merch Store Importer Focus Block
        item {
            OneUiFocusBlock {
                Text("Import Samsung Merch Store Order", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Parses SKUs, colors, sizes, pack counts (e.g., Packs of 20), and extracts product thumbnails automatically from Outlook PDFs. You can also use Share → SwagTrack directly from Outlook!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import PDF", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { showPasteSheet = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Email", maxLines = 1)
                    }
                }
            }
        }

        if (pendingOrders.isNotEmpty()) {
            item {
                Text(
                    text = "Incoming Shipments (${pendingOrders.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.incomingAccent,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                )
            }
            items(pendingOrders, key = { it.order.id }) { orderWithLines ->
                OrderCard(
                    orderWithLines = orderWithLines,
                    onReceiveAll = {
                        viewModel.receiveEntireOrder(orderWithLines.order.id, orderWithLines.order.orderNumber)
                    },
                    onReceiveLine = { lineId, name ->
                        viewModel.receiveOrderLine(orderWithLines.order.id, lineId, name)
                    },
                    onDelete = { viewModel.deleteOrder(orderWithLines.order.id) }
                )
            }
        }

        if (receivedOrders.isNotEmpty()) {
            item {
                Text(
                    text = "Received History (${receivedOrders.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.subtleText,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                )
            }
            items(receivedOrders, key = { it.order.id }) { orderWithLines ->
                OrderCard(
                    orderWithLines = orderWithLines,
                    onReceiveAll = {},
                    onReceiveLine = { _, _ -> },
                    onDelete = { viewModel.deleteOrder(orderWithLines.order.id) }
                )
            }
        }

        if (orders.isEmpty()) {
            item {
                OneUiFocusBlock {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.LocalShipping, null, tint = ext.subtleText, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No imported orders yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap 'Import PDF' above to load an Outlook order confirmation (e.g., Order #1042).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText
                        )
                    }
                }
            }
        }
    }

    if (showPasteSheet) {
        PasteOrderEmailSheet(
            onDismiss = { showPasteSheet = false },
            onParse = { raw ->
                showPasteSheet = false
                viewModel.importFromPastedText(raw)
            }
        )
    }

    if (pendingDraft != null) {
        OrderImportReviewSheet(
            draft = pendingDraft,
            existingItems = existingItems,
            defaultExpandPacks = autoExpandDefault,
            onDismiss = { viewModel.dismissImportDraft() },
            onConfirm = { expandPacks, receiveImmediately ->
                viewModel.confirmImportDraft(expandPacks, receiveImmediately)
            }
        )
    }
}

@Composable
private fun OrderCard(
    orderWithLines: OrderWithLines,
    onReceiveAll: () -> Unit,
    onReceiveLine: (lineId: String, itemName: String) -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalOneUiColors.current
    val order = orderWithLines.order
    val lines = orderWithLines.lines
    val isReceived = order.status == OrderStatus.RECEIVED
    var expanded by remember { mutableStateOf(!isReceived) }

    val totalUnits = lines.sumOf { it.totalUnits }
    val remainingUnits = lines.sumOf { it.remainingUnits }

    OneUiFocusBlock(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Order #${order.orderNumber}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isReceived) ext.garageContainer else ext.incomingContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = when (order.status) {
                                OrderStatus.RECEIVED -> "In Garage"
                                OrderStatus.PARTIAL -> "Partial ($remainingUnits left)"
                                else -> "Incoming ($totalUnits units)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isReceived) ext.garageAccent else ext.incomingAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                val meta = listOfNotNull(
                    order.orderDate.takeIf { it.isNotBlank() },
                    order.shippingMethod.takeIf { it.isNotBlank() },
                    order.totalCost.takeIf { it > 0.0 }?.let { "$" + String.format(Locale.US, "%.2f", it) }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete order", tint = ext.subtleText, modifier = Modifier.size(18.dp))
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Expand order",
                tint = ext.subtleText
            )
        }

        if (!isReceived) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onReceiveAll,
                colors = ButtonDefaults.buttonColors(containerColor = ext.garageAccent),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Receive All ($remainingUnits units) into Garage")
            }
        }

        if (expanded && lines.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = ext.glassBorder)
            Spacer(Modifier.height(8.dp))
            lines.forEach { line ->
                val lineDone = line.remainingUnits <= 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = line.itemName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detail = buildString {
                            if (line.sku.isNotBlank()) append(line.sku)
                            if (line.color.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(line.color)
                            }
                            if (line.packSize > 1) {
                                if (isNotEmpty()) append(" • ")
                                append("${line.orderedPacks}× pack of ${line.packSize} = ${line.totalUnits} units")
                            } else {
                                if (isNotEmpty()) append(" • ")
                                append("${line.totalUnits} units")
                            }
                        }
                        Text(detail, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                    }
                    if (!lineDone) {
                        FilledTonalButton(
                            onClick = { onReceiveLine(line.id, line.itemName) },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Check In", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Received",
                            tint = ext.garageAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasteOrderEmailSheet(
    onDismiss: () -> Unit,
    onParse: (String) -> Unit
) {
    val ext = LocalOneUiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var rawText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            Text("Paste Samsung Merch Store Email", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Copy the confirmation email text from Outlook and paste it below.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                placeholder = { Text("Paste order confirmation text here...") },
                minLines = 7,
                maxLines = 12,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onParse(rawText) },
                    enabled = rawText.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1.4f).height(48.dp)
                ) {
                    Text("Parse Order")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderImportReviewSheet(
    draft: PendingImportDraft,
    existingItems: List<SwagItem>,
    defaultExpandPacks: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (expandPacks: Boolean, receiveImmediately: Boolean) -> Unit
) {
    val ext = LocalOneUiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var expandPacks by remember { mutableStateOf(defaultExpandPacks) }

    val order = draft.parsedOrder
    val existingSkus = remember(existingItems) {
        existingItems.map { it.sku.uppercase() }.filter { it.isNotBlank() }.toSet()
    }
    val totalUnits = order.items.sumOf { if (expandPacks) it.expandedTotalUnits else it.orderedQty }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = ext.focusBlockSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Review Order #${order.orderNumber.ifBlank { "Import" }}",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = listOfNotNull(
                    draft.sourceLabel,
                    order.shippingMethod.takeIf { it.isNotBlank() },
                    order.totalCost.takeIf { it > 0.0 }?.let { "$" + String.format(Locale.US, "%.2f", it) }
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )

            Spacer(Modifier.height(12.dp))

            OneUiSwitchBar(
                title = "Expand packs into individual units",
                subtitle = "e.g., 2 × Packs of 20 → 40 individual items (Total: $totalUnits units)",
                checked = expandPacks,
                onCheckedChange = { expandPacks = it }
            )

            Spacer(Modifier.height(12.dp))

            order.items.forEachIndexed { idx, line ->
                val thumbPath = draft.thumbnailPaths[idx]
                val finalUnits = if (expandPacks) line.expandedTotalUnits else line.orderedQty
                val matchedExisting = line.sku.isNotBlank() && line.sku.uppercase() in existingSkus

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(0.6.dp, ext.glassBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!thumbPath.isNullOrBlank() && File(thumbPath).exists()) {
                            AsyncImage(
                                model = File(thumbPath),
                                contentDescription = line.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Icon(Icons.Rounded.Inventory2, null, tint = ext.subtleText, modifier = Modifier.size(22.dp))
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = line.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val info = buildString {
                            if (line.sku.isNotBlank()) append(line.sku)
                            if (line.color.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(line.color)
                            }
                            if (matchedExisting) append(" • Matches existing")
                        }
                        Text(info, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                    }

                    Spacer(Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "+$finalUnits",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (line.packSize > 1) {
                            Text(
                                text = "${line.orderedQty}×${line.packSize}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.subtleText
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { onConfirm(expandPacks, false) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.LocalShipping, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add as Incoming Shipment ($totalUnits units)")
            }

            Spacer(Modifier.height(8.dp))

            FilledTonalButton(
                onClick = { onConfirm(expandPacks, true) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Already Arrived — Put Straight in Garage")
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
