package com.swagtrack.app.data.repository

import androidx.room.withTransaction
import com.swagtrack.app.data.local.OrderWithLines
import com.swagtrack.app.data.local.SwagTrackDatabase
import com.swagtrack.app.data.model.ActivityActionType
import com.swagtrack.app.data.model.ActivityLog
import com.swagtrack.app.data.model.IncomingOrder
import com.swagtrack.app.data.model.IncomingOrderLine
import com.swagtrack.app.data.model.OrderStatus
import com.swagtrack.app.data.model.Reservation
import com.swagtrack.app.data.model.ReservationStatus
import com.swagtrack.app.data.model.SwagCategories
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.parser.ParsedOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

enum class HandoutSource { CAR, GARAGE }

enum class HandoutLogMode {
    NONE,       // Fast quiet decrement — no note required
    NOTE,       // Reference note (e.g., contest winner log)
    FOLLOW_UP   // Flagged for future follow-up (e.g., community fair / team event supplies)
}

class SwagRepository(private val db: SwagTrackDatabase) {
    private val itemDao = db.swagItemDao()
    private val reservationDao = db.reservationDao()
    private val activityDao = db.activityLogDao()
    private val orderDao = db.incomingOrderDao()

    val activeItems: Flow<List<SwagItem>> = itemDao.observeActiveItems()
    val reservations: Flow<List<Reservation>> = reservationDao.observeAll()
    val activityLogs: Flow<List<ActivityLog>> = activityDao.observeAll()
    val followUps: Flow<List<ActivityLog>> = activityDao.observeFollowUps()

    val ordersWithLines: Flow<List<OrderWithLines>> = combine(
        orderDao.observeOrders(),
        orderDao.observeAllLines()
    ) { orders, allLines ->
        val byOrder = allLines.groupBy { it.orderId }
        orders.map { order -> OrderWithLines(order, byOrder[order.id].orEmpty()) }
    }

    suspend fun getItemById(id: String): SwagItem? = itemDao.getById(id)

    suspend fun saveItem(item: SwagItem) {
        val cleaned = item.copy(
            name = item.name.trim(),
            sku = item.sku.trim().uppercase(),
            color = item.color.trim(),
            size = item.size.trim(),
            garageBin = item.garageBin.trim(),
            notes = item.notes.trim(),
            garageQty = item.garageQty.coerceAtLeast(0),
            reservedQty = item.reservedQty.coerceAtLeast(0),
            carQty = item.carQty.coerceAtLeast(0),
            incomingQty = item.incomingQty.coerceAtLeast(0),
            packSize = item.packSize.coerceAtLeast(1),
            updatedAt = System.currentTimeMillis()
        )
        itemDao.upsert(cleaned)
    }

    suspend fun deleteItem(id: String) {
        itemDao.softDelete(id, System.currentTimeMillis())
    }

    /** Move available stock from Garage -> Car */
    suspend fun loadIntoCar(itemId: String, quantity: Int): Boolean {
        if (quantity <= 0) return false
        return db.withTransaction {
            val item = itemDao.getById(itemId) ?: return@withTransaction false
            val moveQty = quantity.coerceAtMost(item.garageQty)
            if (moveQty <= 0) return@withTransaction false

            val now = System.currentTimeMillis()
            itemDao.update(
                item.copy(
                    garageQty = item.garageQty - moveQty,
                    carQty = item.carQty + moveQty,
                    updatedAt = now
                )
            )
            activityDao.upsert(
                ActivityLog(
                    timestamp = now,
                    actionType = ActivityActionType.LOAD_CAR,
                    itemId = item.id,
                    itemName = item.name,
                    sku = item.sku,
                    quantity = moveQty,
                    notes = "Loaded into car from garage",
                    updatedAt = now
                )
            )
            true
        }
    }

    /** Move stock from Car -> Garage (Available) */
    suspend fun returnToGarage(itemId: String, quantity: Int): Boolean {
        if (quantity <= 0) return false
        return db.withTransaction {
            val item = itemDao.getById(itemId) ?: return@withTransaction false
            val moveQty = quantity.coerceAtMost(item.carQty)
            if (moveQty <= 0) return@withTransaction false

            val now = System.currentTimeMillis()
            itemDao.update(
                item.copy(
                    carQty = item.carQty - moveQty,
                    garageQty = item.garageQty + moveQty,
                    updatedAt = now
                )
            )
            activityDao.upsert(
                ActivityLog(
                    timestamp = now,
                    actionType = ActivityActionType.RETURN_GARAGE,
                    itemId = item.id,
                    itemName = item.name,
                    sku = item.sku,
                    quantity = moveQty,
                    notes = "Returned from car to garage",
                    updatedAt = now
                )
            )
            true
        }
    }

    /** Give out swag from Car or Garage, with fully optional Note or Follow-Up logging */
    suspend fun handOutItem(
        itemId: String,
        quantity: Int,
        source: HandoutSource = HandoutSource.CAR,
        logMode: HandoutLogMode = HandoutLogMode.NONE,
        recipient: String = "",
        storeLocation: String = "",
        followUpDate: String = "",
        notes: String = ""
    ): Boolean {
        if (quantity <= 0) return false
        return db.withTransaction {
            val item = itemDao.getById(itemId) ?: return@withTransaction false
            val available = if (source == HandoutSource.CAR) item.carQty else item.garageQty
            val giveQty = quantity.coerceAtMost(available)
            if (giveQty <= 0) return@withTransaction false

            val now = System.currentTimeMillis()
            val updated = if (source == HandoutSource.CAR) {
                item.copy(
                    carQty = item.carQty - giveQty,
                    givenOutTotal = item.givenOutTotal + giveQty,
                    updatedAt = now
                )
            } else {
                item.copy(
                    garageQty = item.garageQty - giveQty,
                    givenOutTotal = item.givenOutTotal + giveQty,
                    updatedAt = now
                )
            }
            itemDao.update(updated)

            if (logMode != HandoutLogMode.NONE || recipient.isNotBlank() || storeLocation.isNotBlank() || notes.isNotBlank()) {
                val actionType = when (logMode) {
                    HandoutLogMode.FOLLOW_UP -> ActivityActionType.FOLLOW_UP
                    HandoutLogMode.NOTE -> ActivityActionType.NOTE
                    HandoutLogMode.NONE -> ActivityActionType.HANDOUT
                }
                activityDao.upsert(
                    ActivityLog(
                        timestamp = now,
                        actionType = actionType,
                        itemId = item.id,
                        itemName = item.name,
                        sku = item.sku,
                        quantity = giveQty,
                        recipient = recipient.trim(),
                        storeLocation = storeLocation.trim(),
                        followUpRequired = logMode == HandoutLogMode.FOLLOW_UP,
                        followUpCompleted = false,
                        followUpDate = followUpDate.trim(),
                        notes = notes.trim(),
                        updatedAt = now
                    )
                )
            }
            true
        }
    }

    /** Create standalone reference note or follow-up entry without changing stock */
    suspend fun addManualLog(
        itemId: String?,
        itemName: String,
        sku: String,
        quantity: Int,
        recipient: String,
        storeLocation: String,
        followUpRequired: Boolean,
        followUpDate: String,
        notes: String
    ) {
        val now = System.currentTimeMillis()
        activityDao.upsert(
            ActivityLog(
                timestamp = now,
                actionType = if (followUpRequired) ActivityActionType.FOLLOW_UP else ActivityActionType.NOTE,
                itemId = itemId,
                itemName = itemName.trim(),
                sku = sku.trim().uppercase(),
                quantity = quantity.coerceAtLeast(1),
                recipient = recipient.trim(),
                storeLocation = storeLocation.trim(),
                followUpRequired = followUpRequired,
                followUpCompleted = false,
                followUpDate = followUpDate.trim(),
                notes = notes.trim(),
                updatedAt = now
            )
        )
    }

    suspend fun toggleFollowUpCompleted(logId: String, completed: Boolean) {
        activityDao.setFollowUpCompleted(logId, completed, System.currentTimeMillis())
    }

    suspend fun deleteActivityLog(logId: String) {
        activityDao.deleteById(logId)
    }

    /**
     * Reserve / IOU an item from Garage stock (or log a backordered IOU if stock isn't available yet).
     * Immediately removes reserved units from available Garage stock so they aren't double-promised.
     */
    suspend fun createReservation(
        itemId: String?,
        itemName: String,
        sku: String,
        quantity: Int,
        recipient: String,
        storeLocation: String,
        alreadyLabeled: Boolean = false,
        neededDate: String = "",
        notes: String = ""
    ): Reservation {
        val qty = quantity.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        return db.withTransaction {
            var allocated = false
            var resolvedName = itemName.trim()
            var resolvedSku = sku.trim().uppercase()

            if (!itemId.isNullOrBlank()) {
                val item = itemDao.getById(itemId)
                if (item != null) {
                    resolvedName = item.name
                    resolvedSku = item.sku
                    if (item.garageQty >= qty) {
                        itemDao.update(
                            item.copy(
                                garageQty = item.garageQty - qty,
                                reservedQty = item.reservedQty + qty,
                                updatedAt = now
                            )
                        )
                        allocated = true
                    }
                }
            }

            val reservation = Reservation(
                itemId = itemId,
                itemName = resolvedName,
                sku = resolvedSku,
                quantity = qty,
                recipient = recipient.trim(),
                storeLocation = storeLocation.trim(),
                status = if (alreadyLabeled) ReservationStatus.LABELED else ReservationStatus.PROMISED,
                isAllocatedFromStock = allocated,
                neededDate = neededDate.trim(),
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now
            )
            reservationDao.upsert(reservation)

            activityDao.upsert(
                ActivityLog(
                    timestamp = now,
                    actionType = ActivityActionType.RESERVE_IOU,
                    itemId = itemId,
                    itemName = resolvedName,
                    sku = resolvedSku,
                    quantity = qty,
                    recipient = recipient.trim(),
                    storeLocation = storeLocation.trim(),
                    notes = buildString {
                        append(if (allocated) "Reserved from Garage" else "Logged as backorder IOU (0 available in Garage)")
                        if (notes.isNotBlank()) append(" — ${notes.trim()}")
                    },
                    updatedAt = now
                )
            )
            reservation
        }
    }

    /** Backorder IOU -> allocate once stock is available in Garage */
    suspend fun allocateReservationFromGarage(reservationId: String): Boolean {
        return db.withTransaction {
            val res = reservationDao.getById(reservationId) ?: return@withTransaction false
            if (res.isAllocatedFromStock || res.itemId.isNullOrBlank()) return@withTransaction false
            val item = itemDao.getById(res.itemId) ?: return@withTransaction false
            if (item.garageQty < res.quantity) return@withTransaction false

            val now = System.currentTimeMillis()
            itemDao.update(
                item.copy(
                    garageQty = item.garageQty - res.quantity,
                    reservedQty = item.reservedQty + res.quantity,
                    updatedAt = now
                )
            )
            reservationDao.upsert(
                res.copy(isAllocatedFromStock = true, updatedAt = now)
            )
            true
        }
    }

    /** Stage 1 -> Stage 2: Back home in garage, pulled item & put sticky note on it */
    suspend fun markReservationLabeled(reservationId: String): Boolean {
        return db.withTransaction {
            val res = reservationDao.getById(reservationId) ?: return@withTransaction false
            val now = System.currentTimeMillis()
            var allocated = res.isAllocatedFromStock

            // If it wasn't allocated yet and stock is now in Garage, reserve it automatically
            if (!allocated && !res.itemId.isNullOrBlank()) {
                val item = itemDao.getById(res.itemId)
                if (item != null && item.garageQty >= res.quantity) {
                    itemDao.update(
                        item.copy(
                            garageQty = item.garageQty - res.quantity,
                            reservedQty = item.reservedQty + res.quantity,
                            updatedAt = now
                        )
                    )
                    allocated = true
                }
            }

            reservationDao.upsert(
                res.copy(
                    status = ReservationStatus.LABELED,
                    isAllocatedFromStock = allocated,
                    updatedAt = now
                )
            )
            true
        }
    }

    /** Stage 2 -> Stage 3: Morning of store visit — move reserved item from Garage -> Car */
    suspend fun loadReservationIntoCar(reservationId: String): Boolean {
        return db.withTransaction {
            val res = reservationDao.getById(reservationId) ?: return@withTransaction false
            if (res.status == ReservationStatus.IN_CAR || res.status == ReservationStatus.DELIVERED) {
                return@withTransaction false
            }
            val now = System.currentTimeMillis()
            var allocated = res.isAllocatedFromStock

            if (!res.itemId.isNullOrBlank()) {
                val item = itemDao.getById(res.itemId)
                if (item != null) {
                    if (allocated) {
                        val moveQty = res.quantity.coerceAtMost(item.reservedQty)
                        itemDao.update(
                            item.copy(
                                reservedQty = (item.reservedQty - moveQty).coerceAtLeast(0),
                                carQty = item.carQty + moveQty,
                                updatedAt = now
                            )
                        )
                    } else if (item.garageQty >= res.quantity) {
                        itemDao.update(
                            item.copy(
                                garageQty = item.garageQty - res.quantity,
                                carQty = item.carQty + res.quantity,
                                updatedAt = now
                            )
                        )
                        allocated = true
                    }
                }
            }

            reservationDao.upsert(
                res.copy(
                    status = ReservationStatus.IN_CAR,
                    isAllocatedFromStock = allocated,
                    updatedAt = now
                )
            )
            true
        }
    }

    /** Stage 3 -> Stage 4: Delivered to recipient at retail store */
    suspend fun deliverReservation(
        reservationId: String,
        followUpRequired: Boolean = false,
        followUpDate: String = "",
        deliveryNotes: String = ""
    ): Boolean {
        return db.withTransaction {
            val res = reservationDao.getById(reservationId) ?: return@withTransaction false
            if (res.status == ReservationStatus.DELIVERED) return@withTransaction false
            val now = System.currentTimeMillis()

            if (!res.itemId.isNullOrBlank()) {
                val item = itemDao.getById(res.itemId)
                if (item != null) {
                    when {
                        res.status == ReservationStatus.IN_CAR && res.isAllocatedFromStock -> {
                            itemDao.update(
                                item.copy(
                                    carQty = (item.carQty - res.quantity).coerceAtLeast(0),
                                    givenOutTotal = item.givenOutTotal + res.quantity,
                                    updatedAt = now
                                )
                            )
                        }
                        res.isAllocatedFromStock -> {
                            itemDao.update(
                                item.copy(
                                    reservedQty = (item.reservedQty - res.quantity).coerceAtLeast(0),
                                    givenOutTotal = item.givenOutTotal + res.quantity,
                                    updatedAt = now
                                )
                            )
                        }
                        else -> {
                            itemDao.update(
                                item.copy(
                                    givenOutTotal = item.givenOutTotal + res.quantity,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }
            }

            reservationDao.upsert(
                res.copy(
                    status = ReservationStatus.DELIVERED,
                    notes = if (deliveryNotes.isNotBlank()) {
                        listOf(res.notes, deliveryNotes.trim()).filter { it.isNotBlank() }.joinToString(" | ")
                    } else res.notes,
                    updatedAt = now
                )
            )

            activityDao.upsert(
                ActivityLog(
                    timestamp = now,
                    actionType = if (followUpRequired) ActivityActionType.FOLLOW_UP else ActivityActionType.DELIVER_IOU,
                    itemId = res.itemId,
                    itemName = res.itemName,
                    sku = res.sku,
                    quantity = res.quantity,
                    recipient = res.recipient,
                    storeLocation = res.storeLocation,
                    followUpRequired = followUpRequired,
                    followUpCompleted = false,
                    followUpDate = followUpDate.trim(),
                    notes = listOf(res.notes, deliveryNotes.trim()).filter { it.isNotBlank() }.joinToString(" — "),
                    updatedAt = now
                )
            )
            true
        }
    }

    /** Cancel Reservation/IOU and release held Garage stock back to Available */
    suspend fun cancelReservation(reservationId: String): Boolean {
        return db.withTransaction {
            val res = reservationDao.getById(reservationId) ?: return@withTransaction false
            if (res.status == ReservationStatus.DELIVERED || res.status == ReservationStatus.CANCELLED) {
                return@withTransaction false
            }
            val now = System.currentTimeMillis()
            if (res.isAllocatedFromStock && !res.itemId.isNullOrBlank()) {
                val item = itemDao.getById(res.itemId)
                if (item != null && (res.status == ReservationStatus.PROMISED || res.status == ReservationStatus.LABELED)) {
                    val releaseQty = res.quantity.coerceAtMost(item.reservedQty)
                    itemDao.update(
                        item.copy(
                            reservedQty = (item.reservedQty - releaseQty).coerceAtLeast(0),
                            garageQty = item.garageQty + releaseQty,
                            updatedAt = now
                        )
                    )
                }
            }
            reservationDao.upsert(
                res.copy(status = ReservationStatus.CANCELLED, updatedAt = now)
            )
            true
        }
    }

    suspend fun deleteReservation(reservationId: String) {
        reservationDao.deleteById(reservationId)
    }

    /**
     * Import a parsed Samsung Merch Store order either as Incoming (waiting for UPS)
     * or directly received into Garage stock. Automatically deduplicates by SKU.
     */
    suspend fun importParsedOrder(
        parsedOrder: ParsedOrder,
        expandPacks: Boolean,
        receiveImmediately: Boolean,
        savedThumbPaths: Map<Int, String> = emptyMap()
    ): IncomingOrder {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val orderId = UUID.randomUUID().toString()
            val orderStatus = if (receiveImmediately) OrderStatus.RECEIVED else OrderStatus.PENDING
            val order = IncomingOrder(
                id = orderId,
                orderNumber = parsedOrder.orderNumber.ifBlank { "ORD-${now % 100000}" },
                orderDate = parsedOrder.orderDate,
                orderedBy = parsedOrder.orderedBy,
                shippingMethod = parsedOrder.shippingMethod,
                totalCost = parsedOrder.totalCost,
                status = orderStatus,
                createdAt = now,
                receivedAt = if (receiveImmediately) now else null,
                updatedAt = now
            )

            val orderLines = mutableListOf<IncomingOrderLine>()
            val activeItemsList = itemDao.getActiveItems()

            parsedOrder.items.forEachIndexed { idx, line ->
                val unitsToAdd = if (expandPacks) line.orderedQty * line.packSize else line.orderedQty
                val unitCost = if (unitsToAdd > 0 && line.lineTotal > 0.0) line.lineTotal / unitsToAdd else 0.0
                val thumbPath = savedThumbPaths[idx].orEmpty()

                val existing = if (line.sku.isNotBlank()) {
                    itemDao.getBySku(line.sku)
                } else {
                    activeItemsList.firstOrNull {
                        it.name.equals(line.name, ignoreCase = true) &&
                            it.color.equals(line.color, ignoreCase = true) &&
                            it.size.equals(line.size, ignoreCase = true)
                    }
                }

                val itemId: String
                if (existing != null) {
                    itemId = existing.id
                    val updatedItem = existing.copy(
                        garageQty = if (receiveImmediately) existing.garageQty + unitsToAdd else existing.garageQty,
                        incomingQty = if (receiveImmediately) existing.incomingQty else existing.incomingQty + unitsToAdd,
                        packSize = if (line.packSize > 1) line.packSize else existing.packSize,
                        unitCost = if (unitCost > 0.0) unitCost else existing.unitCost,
                        localPhotoPath = if (existing.localPhotoPath.isBlank() && thumbPath.isNotBlank()) thumbPath else existing.localPhotoPath,
                        photoNeedsUpload = if (existing.localPhotoPath.isBlank() && thumbPath.isNotBlank()) true else existing.photoNeedsUpload,
                        updatedAt = now
                    )
                    itemDao.upsert(updatedItem)
                } else {
                    itemId = UUID.randomUUID().toString()
                    val newItem = SwagItem(
                        id = itemId,
                        name = line.name,
                        sku = line.sku.uppercase(),
                        category = SwagCategories.inferCategory(line.name),
                        color = line.color,
                        size = line.size,
                        garageQty = if (receiveImmediately) unitsToAdd else 0,
                        incomingQty = if (receiveImmediately) 0 else unitsToAdd,
                        packSize = line.packSize,
                        unitCost = unitCost,
                        localPhotoPath = thumbPath,
                        photoNeedsUpload = thumbPath.isNotBlank(),
                        notes = "Imported from Order #${order.orderNumber}",
                        updatedAt = now
                    )
                    itemDao.upsert(newItem)
                }

                orderLines.add(
                    IncomingOrderLine(
                        orderId = orderId,
                        itemId = itemId,
                        itemName = line.name,
                        sku = line.sku.uppercase(),
                        color = line.color,
                        size = line.size,
                        orderedPacks = line.orderedQty,
                        packSize = line.packSize,
                        totalUnits = unitsToAdd,
                        receivedUnits = if (receiveImmediately) unitsToAdd else 0,
                        lineTotal = line.lineTotal
                    )
                )
            }

            orderDao.insertOrderWithLines(order, orderLines)

            if (receiveImmediately) {
                activityDao.upsert(
                    ActivityLog(
                        timestamp = now,
                        actionType = ActivityActionType.RECEIVE_ORDER,
                        itemName = "Order #${order.orderNumber} (${orderLines.size} items)",
                        quantity = orderLines.sumOf { it.totalUnits },
                        notes = "Imported & received directly into Garage",
                        updatedAt = now
                    )
                )
            }
            order
        }
    }

    /** One-tap: receive an entire pending order into Garage */
    suspend fun receiveEntireOrder(orderId: String): Boolean {
        return db.withTransaction {
            val order = orderDao.getOrderById(orderId) ?: return@withTransaction false
            val lines = orderDao.getLinesForOrder(orderId)
            val now = System.currentTimeMillis()
            var totalReceivedNow = 0

            for (line in lines) {
                val rem = line.remainingUnits
                if (rem > 0) {
                    val item = itemDao.getById(line.itemId)
                    if (item != null) {
                        itemDao.update(
                            item.copy(
                                incomingQty = (item.incomingQty - rem).coerceAtLeast(0),
                                garageQty = item.garageQty + rem,
                                updatedAt = now
                            )
                        )
                    }
                    orderDao.upsertLine(line.copy(receivedUnits = line.totalUnits))
                    totalReceivedNow += rem
                }
            }

            orderDao.upsertOrder(
                order.copy(
                    status = OrderStatus.RECEIVED,
                    receivedAt = now,
                    updatedAt = now
                )
            )
            if (totalReceivedNow > 0) {
                activityDao.upsert(
                    ActivityLog(
                        timestamp = now,
                        actionType = ActivityActionType.RECEIVE_ORDER,
                        itemName = "Order #${order.orderNumber} (${lines.size} items)",
                        quantity = totalReceivedNow,
                        notes = "Received UPS shipment into Garage",
                        updatedAt = now
                    )
                )
            }
            true
        }
    }

    /** Partial box check-in: receive a single line item from an incoming order */
    suspend fun receiveOrderLine(orderId: String, lineId: String): Boolean {
        return db.withTransaction {
            val order = orderDao.getOrderById(orderId) ?: return@withTransaction false
            val lines = orderDao.getLinesForOrder(orderId)
            val target = lines.firstOrNull { it.id == lineId } ?: return@withTransaction false
            val rem = target.remainingUnits
            if (rem <= 0) return@withTransaction false

            val now = System.currentTimeMillis()
            val item = itemDao.getById(target.itemId)
            if (item != null) {
                itemDao.update(
                    item.copy(
                        incomingQty = (item.incomingQty - rem).coerceAtLeast(0),
                        garageQty = item.garageQty + rem,
                        updatedAt = now
                    )
                )
            }
            orderDao.upsertLine(target.copy(receivedUnits = target.totalUnits))

            val allDone = lines.all { it.id == lineId || it.remainingUnits <= 0 }
            orderDao.upsertOrder(
                order.copy(
                    status = if (allDone) OrderStatus.RECEIVED else OrderStatus.PARTIAL,
                    receivedAt = if (allDone) now else order.receivedAt,
                    updatedAt = now
                )
            )
            true
        }
    }

    suspend fun deleteOrder(orderId: String) {
        db.withTransaction {
            val lines = orderDao.getLinesForOrder(orderId)
            val now = System.currentTimeMillis()
            for (line in lines) {
                val rem = line.remainingUnits
                if (rem > 0) {
                    val item = itemDao.getById(line.itemId)
                    if (item != null) {
                        itemDao.update(
                            item.copy(
                                incomingQty = (item.incomingQty - rem).coerceAtLeast(0),
                                updatedAt = now
                            )
                        )
                    }
                }
            }
            orderDao.deleteOrder(orderId)
        }
    }
}
