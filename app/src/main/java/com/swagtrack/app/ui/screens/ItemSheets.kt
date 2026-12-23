package com.swagtrack.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.swagtrack.app.data.model.SwagCategories
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.data.repository.HandoutLogMode
import com.swagtrack.app.data.repository.HandoutSource
import com.swagtrack.app.ui.theme.LocalOneUiColors
import com.swagtrack.app.util.PhotoStorage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditorSheet(
    existingItem: SwagItem?,
    onDismiss: () -> Unit,
    onSave: (SwagItem) -> Unit,
    onDelete: ((SwagItem) -> Unit)? = null
) {
    val context = LocalContext.current
    val ext = LocalOneUiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existingItem?.name.orEmpty()) }
    var sku by remember { mutableStateOf(existingItem?.sku.orEmpty()) }
    var category by remember { mutableStateOf(existingItem?.category ?: "Other") }
    var color by remember { mutableStateOf(existingItem?.color.orEmpty()) }
    var size by remember { mutableStateOf(existingItem?.size.orEmpty()) }
    var garageBin by remember { mutableStateOf(existingItem?.garageBin.orEmpty()) }
    var garageQty by remember { mutableStateOf((existingItem?.garageQty ?: 0).toString()) }
    var carQty by remember { mutableStateOf((existingItem?.carQty ?: 0).toString()) }
    var packSize by remember { mutableStateOf((existingItem?.packSize ?: 1).toString()) }
    var notes by remember { mutableStateOf(existingItem?.notes.orEmpty()) }
    var localPhotoPath by remember { mutableStateOf(existingItem?.localPhotoPath.orEmpty()) }
    var photoChanged by remember { mutableStateOf(false) }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraFile?.let { file ->
                PhotoStorage.saveCompressedFromFile(context, file)?.let { saved ->
                    localPhotoPath = saved
                    photoChanged = true
                }
            }
        }
    }

    val launchCamera: () -> Unit = {
        val (uri, file) = PhotoStorage.createTempCameraUri(context)
        pendingCameraFile = file
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            PhotoStorage.saveCompressedFromUri(context, uri)?.let { saved ->
                localPhotoPath = saved
                photoChanged = true
            }
        }
    }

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
                .imePadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingItem == null) "Add Swag Item" else "Edit Swag Item",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existingItem != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existingItem) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete item",
                            tint = ext.followUpAccent
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Photo preview + Take Photo / Gallery buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val photoModel: Any? = when {
                    localPhotoPath.isNotBlank() && File(localPhotoPath).exists() -> File(localPhotoPath)
                    !existingItem?.drivePhotoUrl.isNullOrBlank() -> existingItem?.drivePhotoUrl
                    else -> null
                }
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, ext.glassBorder, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoModel != null) {
                        AsyncImage(
                            model = photoModel,
                            contentDescription = "Item photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = ext.subtleText,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) launchCamera()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Take Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick from Gallery")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (existingItem == null && category == "Other") {
                        val inferred = SwagCategories.inferCategory(it)
                        if (inferred != "Other") category = inferred
                    }
                },
                label = { Text("Item Name *") },
                placeholder = { Text("e.g., Premium Beanie, Galaxy Tumbler") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Text("Category", style = MaterialTheme.typography.labelLarge, color = ext.subtleText)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SwagCategories.ALL.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("SKU # (optional)") },
                    placeholder = { Text("SFSM1047-BK") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = color,
                    onValueChange = { color = it },
                    label = { Text("Color") },
                    placeholder = { Text("Black, Blue...") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = size,
                    onValueChange = { size = it },
                    label = { Text("Size (apparel)") },
                    placeholder = { Text("L, XL, One Size") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = garageBin,
                    onValueChange = { garageBin = it },
                    label = { Text("Garage Bin / Shelf") },
                    placeholder = { Text("Bin 2, Top Shelf") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            if (category == "Apparel") {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("S", "M", "L", "XL", "2XL", "3XL", "One Size").forEach { sz ->
                        FilterChip(
                            selected = size.equals(sz, ignoreCase = true),
                            onClick = { size = sz },
                            label = { Text(sz) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = garageQty,
                    onValueChange = { garageQty = it.filter { c -> c.isDigit() } },
                    label = { Text("Garage Avail") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = carQty,
                    onValueChange = { carQty = it.filter { c -> c.isDigit() } },
                    label = { Text("In Car") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = packSize,
                    onValueChange = { packSize = it.filter { c -> c.isDigit() } },
                    label = { Text("Pack Size") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("Promo details, box count, etc.") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val base = existingItem ?: SwagItem(name = name)
                        onSave(
                            base.copy(
                                name = name,
                                sku = sku,
                                category = category,
                                color = color,
                                size = size,
                                garageBin = garageBin,
                                garageQty = garageQty.toIntOrNull() ?: 0,
                                carQty = carQty.toIntOrNull() ?: 0,
                                packSize = (packSize.toIntOrNull() ?: 1).coerceAtLeast(1),
                                notes = notes,
                                localPhotoPath = localPhotoPath,
                                photoNeedsUpload = if (photoChanged) true else base.photoNeedsUpload
                            )
                        )
                    },
                    enabled = name.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1.4f).height(50.dp)
                ) {
                    Text(if (existingItem == null) "Add to Inventory" else "Save Changes")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferStockSheet(
    item: SwagItem,
    toCar: Boolean, // true = Garage -> Car, false = Car -> Garage
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val ext = LocalOneUiColors.current
    val maxQty = if (toCar) item.garageQty else item.carQty
    var qty by remember { mutableIntStateOf(minOf(if (item.packSize > 1) item.packSize else 1, maxQty).coerceAtLeast(1)) }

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
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (toCar) Icons.Rounded.DirectionsCar else Icons.Rounded.HomeWork,
                    contentDescription = null,
                    tint = if (toCar) ext.carAccent else ext.garageAccent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (toCar) "Load into Car" else "Return to Garage",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${item.name} • Available: $maxQty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            QuantityStepperRow(
                qty = qty,
                maxQty = maxQty,
                onQtyChange = { qty = it }
            )

            Spacer(Modifier.height(12.dp))

            val presets = buildList {
                add(1)
                if (maxQty >= 5) add(5)
                if (maxQty >= 10) add(10)
                if (item.packSize > 1 && item.packSize <= maxQty && item.packSize !in this) add(item.packSize)
                if (maxQty > 1 && maxQty !in this) add(maxQty)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { p ->
                    FilterChip(
                        selected = qty == p,
                        onClick = { qty = p },
                        label = { Text(if (p == maxQty && p > 1) "All ($p)" else p.toString()) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = { onConfirm(qty) },
                enabled = maxQty > 0 && qty in 1..maxQty,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (toCar) "Move $qty to Car" else "Return $qty to Garage")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandoutSheet(
    item: SwagItem,
    onDismiss: () -> Unit,
    onConfirm: (
        qty: Int,
        source: HandoutSource,
        logMode: HandoutLogMode,
        recipient: String,
        storeLocation: String,
        followUpDate: String,
        notes: String
    ) -> Unit
) {
    val ext = LocalOneUiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var source by remember {
        mutableStateOf(if (item.carQty > 0) HandoutSource.CAR else HandoutSource.GARAGE)
    }
    val maxQty = if (source == HandoutSource.CAR) item.carQty else item.garageQty
    var qty by remember(source) { mutableIntStateOf(1.coerceAtMost(maxQty).coerceAtLeast(1)) }
    var logMode by remember { mutableStateOf(HandoutLogMode.NONE) }
    var recipient by remember { mutableStateOf("") }
    var storeLocation by remember { mutableStateOf("") }
    var followUpDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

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
                .imePadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Hand Out Swag", style = MaterialTheme.typography.titleLarge)
                    Text(item.name, style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Source selector (Car vs Garage)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = source == HandoutSource.CAR,
                    onClick = { source = HandoutSource.CAR },
                    label = { Text("From Car (${item.carQty})") },
                    enabled = item.carQty > 0,
                    shape = RoundedCornerShape(50)
                )
                FilterChip(
                    selected = source == HandoutSource.GARAGE,
                    onClick = { source = HandoutSource.GARAGE },
                    label = { Text("From Garage (${item.garageQty})") },
                    enabled = item.garageQty > 0,
                    shape = RoundedCornerShape(50)
                )
            }

            Spacer(Modifier.height(12.dp))

            QuantityStepperRow(
                qty = qty,
                maxQty = maxQty.coerceAtLeast(1),
                onQtyChange = { qty = it }
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Optional Logging",
                style = MaterialTheme.typography.labelLarge,
                color = ext.subtleText
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = logMode == HandoutLogMode.NONE,
                    onClick = { logMode = HandoutLogMode.NONE },
                    label = { Text("Quick (No Note)") },
                    shape = RoundedCornerShape(50)
                )
                FilterChip(
                    selected = logMode == HandoutLogMode.NOTE,
                    onClick = { logMode = HandoutLogMode.NOTE },
                    leadingIcon = { Icon(Icons.Rounded.NoteAlt, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Log Note") },
                    shape = RoundedCornerShape(50)
                )
                FilterChip(
                    selected = logMode == HandoutLogMode.FOLLOW_UP,
                    onClick = { logMode = HandoutLogMode.FOLLOW_UP },
                    leadingIcon = { Icon(Icons.Rounded.Flag, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Needs Follow-Up") },
                    shape = RoundedCornerShape(50)
                )
            }

            if (logMode != HandoutLogMode.NONE) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = recipient,
                    onValueChange = { recipient = it },
                    label = { Text("Recipient / Team (optional)") },
                    placeholder = { Text("e.g., Mike, Best Buy Mobile Team") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = storeLocation,
                    onValueChange = { storeLocation = it },
                    label = { Text("Store / Event Location (optional)") },
                    placeholder = { Text("e.g., Best Buy #412") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (logMode == HandoutLogMode.FOLLOW_UP) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = followUpDate,
                        onValueChange = { followUpDate = it },
                        label = { Text("Follow-Up Timing (optional)") },
                        placeholder = { Text("e.g., After Saturday fair, Next week") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = {
                        Text(
                            if (logMode == HandoutLogMode.FOLLOW_UP) "What to follow up on"
                            else "Reference note (e.g., contest winner)"
                        )
                    },
                    placeholder = {
                        Text(
                            if (logMode == HandoutLogMode.FOLLOW_UP) "Supplies for community fair — check leftover count"
                            else "Won Q4 Galaxy Watch sales contest"
                        )
                    },
                    minLines = 2,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    onConfirm(qty, source, logMode, recipient, storeLocation, followUpDate, notes)
                },
                enabled = maxQty > 0 && qty in 1..maxQty,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    when (logMode) {
                        HandoutLogMode.NONE -> "Give Out $qty Now"
                        HandoutLogMode.NOTE -> "Give Out $qty & Save Note"
                        HandoutLogMode.FOLLOW_UP -> "Give Out $qty & Flag Follow-Up"
                    }
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReserveIouSheet(
    preselectedItem: SwagItem?,
    allItems: List<SwagItem>,
    onDismiss: () -> Unit,
    onConfirm: (
        item: SwagItem?,
        customItemName: String,
        qty: Int,
        recipient: String,
        storeLocation: String,
        alreadyLabeled: Boolean,
        neededDate: String,
        notes: String
    ) -> Unit
) {
    val ext = LocalOneUiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedItem by remember { mutableStateOf(preselectedItem) }
    var customItemName by remember { mutableStateOf(preselectedItem?.name.orEmpty()) }
    var qty by remember { mutableIntStateOf(1) }
    var recipient by remember { mutableStateOf("") }
    var storeLocation by remember { mutableStateOf("") }
    var alreadyLabeled by remember { mutableStateOf(false) }
    var neededDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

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
                .imePadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    tint = ext.reservedAccent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Reserve / Add IOU", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Holds item from Garage so it won't be given away to someone else",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (preselectedItem == null && allItems.isNotEmpty()) {
                Text("Pick from Inventory (or type custom item below)", style = MaterialTheme.typography.labelLarge, color = ext.subtleText)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedItem == null,
                        onClick = { selectedItem = null },
                        label = { Text("Custom / Free-Text") },
                        shape = RoundedCornerShape(50)
                    )
                    allItems.take(25).forEach { candidate ->
                        FilterChip(
                            selected = selectedItem?.id == candidate.id,
                            onClick = {
                                selectedItem = candidate
                                customItemName = candidate.name
                            },
                            label = { Text("${candidate.name.take(22)} (${candidate.garageQty}G)") },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (selectedItem != null) {
                val it = selectedItem!!
                val stockHint = if (it.garageQty >= qty) {
                    "Will reserve $qty from Garage (${it.garageQty} available)"
                } else {
                    "Garage has ${it.garageQty} available — will log as backorder IOU until restocked"
                }
                Text(
                    text = "${it.name} • $stockHint",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (it.garageQty >= qty) ext.garageAccent else ext.reservedAccent,
                    fontWeight = FontWeight.Medium
                )
            } else {
                OutlinedTextField(
                    value = customItemName,
                    onValueChange = { customItemName = it },
                    label = { Text("Swag Item Promised *") },
                    placeholder = { Text("e.g., Galaxy Hoodie XL, Yeti Tumbler") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))

            QuantityStepperRow(
                qty = qty,
                maxQty = 999,
                onQtyChange = { qty = it }
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                label = { Text("Who is this for? *") },
                placeholder = { Text("Name to write on sticky note (e.g., Sarah K.)") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = storeLocation,
                onValueChange = { storeLocation = it },
                label = { Text("Retail Store / Event (optional)") },
                placeholder = { Text("e.g., Best Buy #412, Carrier Store #18") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = neededDate,
                onValueChange = { neededDate = it },
                label = { Text("Target Visit / Date (optional)") },
                placeholder = { Text("e.g., Next store visit, Mid-January") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Sticky-Note Details (optional)") },
                placeholder = { Text("e.g., Promised during Galaxy S26 training, prefers black") },
                minLines = 2,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { alreadyLabeled = !alreadyLabeled }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Already pulled & sticky-noted in Garage", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = if (alreadyLabeled) "Saves directly as 'Labeled & Waiting'" else "Saves as 'IOU — Needs Pull at Home'",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
                Switch(checked = alreadyLabeled, onCheckedChange = { alreadyLabeled = it })
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    onConfirm(
                        selectedItem,
                        customItemName,
                        qty,
                        recipient,
                        storeLocation,
                        alreadyLabeled,
                        neededDate,
                        notes
                    )
                },
                enabled = recipient.isNotBlank() && (selectedItem != null || customItemName.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = ext.reservedAccent),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Reserve & Save IOU")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun QuantityStepperRow(
    qty: Int,
    maxQty: Int,
    onQtyChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Quantity", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (qty > 1) onQtyChange(qty - 1) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
            }
            Text(
                text = qty.toString(),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            IconButton(
                onClick = { if (qty < maxQty) onQtyChange(qty + 1) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase")
            }
        }
    }
}
