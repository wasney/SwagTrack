package com.swagtrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.swagtrack.app.data.model.SwagCategories
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.ui.SwagViewModel
import com.swagtrack.app.ui.components.DeviceWidthClass
import com.swagtrack.app.ui.components.OneUiFocusBlock
import com.swagtrack.app.ui.components.OneUiScreenHeader
import com.swagtrack.app.ui.components.OneUiSearchPill
import com.swagtrack.app.ui.components.StockBadgePill
import com.swagtrack.app.ui.theme.LocalOneUiColors
import java.io.File

private enum class StockFilter(val label: String) {
    ALL("All"),
    IN_CAR("In Car"),
    GARAGE("Garage Avail"),
    RESERVED("Reserved"),
    INCOMING("Incoming")
}

@Composable
fun InventoryScreen(
    items: List<SwagItem>,
    widthClass: DeviceWidthClass,
    viewModel: SwagViewModel,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    val ext = LocalOneUiColors.current
    var searchQuery by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf(StockFilter.ALL) }
    var selectedCategory by remember { mutableStateOf("All") }

    var editingItem by remember { mutableStateOf<SwagItem?>(null) }
    var showAddNew by remember { mutableStateOf(false) }
    var transferTarget by remember { mutableStateOf<Pair<SwagItem, Boolean>?>(null) }
    var handoutTarget by remember { mutableStateOf<SwagItem?>(null) }
    var reserveTarget by remember { mutableStateOf<SwagItem?>(null) }

    val totalCar = remember(items) { items.sumOf { it.carQty } }
    val totalGarage = remember(items) { items.sumOf { it.garageQty } }
    val totalReserved = remember(items) { items.sumOf { it.reservedQty } }
    val totalIncoming = remember(items) { items.sumOf { it.incomingQty } }

    val filteredItems = remember(items, searchQuery, stockFilter, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            val matchesBucket = when (stockFilter) {
                StockFilter.ALL -> true
                StockFilter.IN_CAR -> item.carQty > 0
                StockFilter.GARAGE -> item.garageQty > 0
                StockFilter.RESERVED -> item.reservedQty > 0
                StockFilter.INCOMING -> item.incomingQty > 0
            }
            val matchesCategory = selectedCategory == "All" || item.category == selectedCategory
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.sku.lowercase().contains(q) ||
                item.color.lowercase().contains(q) ||
                item.size.lowercase().contains(q) ||
                item.garageBin.lowercase().contains(q) ||
                item.notes.lowercase().contains(q)
            matchesBucket && matchesCategory && matchesQuery
        }
    }

    // Adaptive grid columns: Phone = 1, Fold 8 unfolded = 2, Tab S10+ = 3
    val gridColumns = when (widthClass) {
        DeviceWidthClass.COMPACT -> 1
        DeviceWidthClass.MEDIUM -> 2
        DeviceWidthClass.EXPANDED -> 3
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(gridColumns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = bottomPadding + 24.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Large One UI Header
        item(span = { GridItemSpan(gridColumns) }) {
            OneUiScreenHeader(
                title = "Swag Inventory",
                subtitle = "${items.size} items • ${totalCar + totalGarage + totalReserved} total on hand",
                trailing = {
                    FilledTonalButton(
                        onClick = { showAddNew = true },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Item")
                    }
                },
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        // 4-Bucket Summary Focus Block (tap any tile to filter!)
        item(span = { GridItemSpan(gridColumns) }) {
            OneUiFocusBlock(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BucketTile(
                        label = "In Car",
                        count = totalCar,
                        accent = ext.carAccent,
                        container = ext.carContainer,
                        selected = stockFilter == StockFilter.IN_CAR,
                        onClick = {
                            stockFilter = if (stockFilter == StockFilter.IN_CAR) StockFilter.ALL else StockFilter.IN_CAR
                        },
                        modifier = Modifier.weight(1f)
                    )
                    BucketTile(
                        label = "Garage",
                        count = totalGarage,
                        accent = ext.garageAccent,
                        container = ext.garageContainer,
                        selected = stockFilter == StockFilter.GARAGE,
                        onClick = {
                            stockFilter = if (stockFilter == StockFilter.GARAGE) StockFilter.ALL else StockFilter.GARAGE
                        },
                        modifier = Modifier.weight(1f)
                    )
                    BucketTile(
                        label = "Reserved",
                        count = totalReserved,
                        accent = ext.reservedAccent,
                        container = ext.reservedContainer,
                        selected = stockFilter == StockFilter.RESERVED,
                        onClick = {
                            stockFilter = if (stockFilter == StockFilter.RESERVED) StockFilter.ALL else StockFilter.RESERVED
                        },
                        modifier = Modifier.weight(1f)
                    )
                    BucketTile(
                        label = "Incoming",
                        count = totalIncoming,
                        accent = ext.incomingAccent,
                        container = ext.incomingContainer,
                        selected = stockFilter == StockFilter.INCOMING,
                        onClick = {
                            stockFilter = if (stockFilter == StockFilter.INCOMING) StockFilter.ALL else StockFilter.INCOMING
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // One UI 9.5 Frosted Finder Search Bar + Category Filter Chips
        item(span = { GridItemSpan(gridColumns) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OneUiSearchPill(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (listOf("All") + SwagCategories.ALL).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item(span = { GridItemSpan(gridColumns) }) {
                OneUiFocusBlock {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = ext.subtleText,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (items.isEmpty()) "No swag items yet" else "No matching items",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (items.isEmpty())
                                "Tap 'Add Item' to snap a photo, or import a Samsung Merch Store order PDF in the Orders tab."
                            else
                                "Try clearing your search or tapping the active bucket filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText
                        )
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { item ->
                SwagItemCard(
                    item = item,
                    onEdit = { editingItem = item },
                    onLoadCar = { transferTarget = item to true },
                    onReturnGarage = { transferTarget = item to false },
                    onHandOut = { handoutTarget = item },
                    onReserve = { reserveTarget = item }
                )
            }
        }
    }

    // Action Sheets
    if (showAddNew || editingItem != null) {
        ItemEditorSheet(
            existingItem = editingItem,
            onDismiss = {
                showAddNew = false
                editingItem = null
            },
            onSave = { saved ->
                viewModel.saveItem(saved)
                showAddNew = false
                editingItem = null
            },
            onDelete = if (editingItem != null) {
                { toDelete ->
                    viewModel.deleteItem(toDelete)
                    editingItem = null
                }
            } else null
        )
    }

    transferTarget?.let { (item, toCar) ->
        TransferStockSheet(
            item = item,
            toCar = toCar,
            onDismiss = { transferTarget = null },
            onConfirm = { qty ->
                if (toCar) viewModel.loadIntoCar(item, qty)
                else viewModel.returnToGarage(item, qty)
                transferTarget = null
            }
        )
    }

    handoutTarget?.let { item ->
        HandoutSheet(
            item = item,
            onDismiss = { handoutTarget = null },
            onConfirm = { qty, src, mode, rec, store, fDate, note ->
                viewModel.handOut(item, qty, src, mode, rec, store, fDate, note)
                handoutTarget = null
            }
        )
    }

    reserveTarget?.let { item ->
        ReserveIouSheet(
            preselectedItem = item,
            allItems = items,
            onDismiss = { reserveTarget = null },
            onConfirm = { selected, custom, qty, rec, store, labeled, needed, note ->
                viewModel.createReservation(selected, custom, qty, rec, store, labeled, needed, note)
                reserveTarget = null
            }
        )
    }
}

@Composable
private fun BucketTile(
    label: String,
    count: Int,
    accent: Color,
    container: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) accent else container)
            .border(
                width = if (selected) 0.dp else 0.7.dp,
                color = accent.copy(alpha = 0.25f),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White.copy(alpha = 0.92f) else accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SwagItemCard(
    item: SwagItem,
    onEdit: () -> Unit,
    onLoadCar: () -> Unit,
    onReturnGarage: () -> Unit,
    onHandOut: () -> Unit,
    onReserve: () -> Unit
) {
    val ext = LocalOneUiColors.current
    val photoModel: Any? = when {
        item.localPhotoPath.isNotBlank() && File(item.localPhotoPath).exists() -> File(item.localPhotoPath)
        item.drivePhotoUrl.isNotBlank() -> item.drivePhotoUrl
        else -> null
    }

    OneUiFocusBlock(
        onClick = onEdit,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Product photo thumbnail
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(0.7.dp, ext.glassBorder, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (photoModel != null) {
                    AsyncImage(
                        model = photoModel,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = ext.subtleText,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = listOfNotNull(
                    item.sku.takeIf { it.isNotBlank() },
                    item.color.takeIf { it.isNotBlank() },
                    item.size.takeIf { it.isNotBlank() }?.let { "Size $it" },
                    item.garageBin.takeIf { it.isNotBlank() }?.let { "Bin: $it" }
                )
                if (metaParts.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Stock bucket pills
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StockBadgePill("Car", item.carQty, ext.carAccent, ext.carContainer)
                    StockBadgePill("Garage", item.garageQty, ext.garageAccent, ext.garageContainer)
                    if (item.reservedQty > 0) {
                        StockBadgePill("Rsvd", item.reservedQty, ext.reservedAccent, ext.reservedContainer)
                    }
                    if (item.incomingQty > 0) {
                        StockBadgePill("In", item.incomingQty, ext.incomingAccent, ext.incomingContainer)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Quick 1-tap action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Load into Car
            FilledTonalButton(
                onClick = onLoadCar,
                enabled = item.garageQty > 0,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Icon(Icons.Rounded.DirectionsCar, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Load", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }

            // Hand Out
            FilledTonalButton(
                onClick = onHandOut,
                enabled = item.carQty > 0 || item.garageQty > 0,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1.1f).height(38.dp)
            ) {
                Icon(Icons.Rounded.CardGiftcard, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Give", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }

            // Reserve / IOU
            FilledTonalButton(
                onClick = onReserve,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("IOU", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }

            // Return from Car to Garage (compact icon button when car has stock)
            if (item.carQty > 0) {
                FilledTonalIconButton(
                    onClick = onReturnGarage,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HomeWork,
                        contentDescription = "Return to Garage",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
