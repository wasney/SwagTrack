package com.swagtrack.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

object SwagCategories {
    val ALL = listOf(
        "Drinkware",
        "Pens & Writing",
        "Tech & Tools",
        "Apparel",
        "Notebooks",
        "Accessories",
        "Other"
    )

    fun inferCategory(name: String): String {
        val lower = name.lowercase()
        return when {
            listOf("pen", "stylus", "marker", "highlighter", "pencil").any { it in lower } -> "Pens & Writing"
            listOf("tumbler", "cup", "bottle", "mug", "flask", "cooler", "koozie", "drink").any { it in lower } -> "Drinkware"
            listOf("hat", "beanie", "cap", "sweater", "hoodie", "shirt", "jacket", "polo", "sock", "vest", "pullover", "apparel").any { it in lower } -> "Apparel"
            listOf("notebook", "journal", "notepad", "padfolio", "planner", "sticky").any { it in lower } -> "Notebooks"
            listOf("tool", "charger", "cable", "earbud", "cleaner", "power", "speaker", "usb", "adapter", "tech", "flashlight", "stand", "mount").any { it in lower } -> "Tech & Tools"
            listOf("bag", "tote", "backpack", "lanyard", "keychain", "umbrella", "sunglass", "pouch", "badge").any { it in lower } -> "Accessories"
            else -> "Other"
        }
    }
}

object ReservationStatus {
    const val PROMISED = "PROMISED"     // Logged in field (IOU) -> Needs to be pulled & labeled in Garage
    const val LABELED = "LABELED"       // Pulled & sticky-note labeled in Garage, waiting for next visit
    const val IN_CAR = "IN_CAR"         // Moved from Garage Reserved -> Car for delivery
    const val DELIVERED = "DELIVERED"   // Handed off to recipient
    const val CANCELLED = "CANCELLED"   // Released back to Garage Available
}

object ActivityActionType {
    const val HANDOUT = "HANDOUT"
    const val NOTE = "NOTE"
    const val FOLLOW_UP = "FOLLOW_UP"
    const val LOAD_CAR = "LOAD_CAR"
    const val RETURN_GARAGE = "RETURN_GARAGE"
    const val RECEIVE_ORDER = "RECEIVE_ORDER"
    const val RESERVE_IOU = "RESERVE_IOU"
    const val DELIVER_IOU = "DELIVER_IOU"
}

object OrderStatus {
    const val PENDING = "PENDING"
    const val PARTIAL = "PARTIAL"
    const val RECEIVED = "RECEIVED"
}

@Entity(
    tableName = "swag_items",
    indices = [Index(value = ["sku"])]
)
data class SwagItem(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sku: String = "",
    val category: String = "Other",
    val color: String = "",
    val size: String = "",
    val garageQty: Int = 0,          // Available (unreserved) units sitting in Garage
    val reservedQty: Int = 0,        // Units set aside / reserved in Garage (IOUs & holds)
    val carQty: Int = 0,             // Units currently loaded in Car / Vehicle
    val incomingQty: Int = 0,        // Units on order, awaiting UPS delivery
    val givenOutTotal: Int = 0,      // Cumulative count handed out
    val garageBin: String = "",      // Optional storage bin/shelf in garage
    val packSize: Int = 1,           // Original pack multiplier (e.g., 20, 10, 5)
    val unitCost: Double = 0.0,
    val localPhotoPath: String = "",
    val drivePhotoUrl: String = "",
    val photoNeedsUpload: Boolean = false,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val totalOnHand: Int get() = garageQty + reservedQty + carQty
    val totalInGarage: Int get() = garageQty + reservedQty
}

@Entity(
    tableName = "reservations",
    indices = [Index(value = ["itemId"]), Index(value = ["status"])]
)
data class Reservation(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val itemId: String? = null,
    val itemName: String,
    val sku: String = "",
    val quantity: Int = 1,
    val recipient: String,
    val storeLocation: String = "",
    val status: String = ReservationStatus.PROMISED,
    val isAllocatedFromStock: Boolean = true,
    val neededDate: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["followUpRequired"])]
)
data class ActivityLog(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: String = ActivityActionType.HANDOUT,
    val itemId: String? = null,
    val itemName: String,
    val sku: String = "",
    val quantity: Int = 1,
    val recipient: String = "",
    val storeLocation: String = "",
    val followUpRequired: Boolean = false,
    val followUpCompleted: Boolean = false,
    val followUpDate: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "incoming_orders")
data class IncomingOrder(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val orderNumber: String,
    val orderDate: String = "",
    val orderedBy: String = "",
    val shippingMethod: String = "",
    val totalCost: Double = 0.0,
    val status: String = OrderStatus.PENDING,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val receivedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "incoming_order_lines",
    foreignKeys = [
        ForeignKey(
            entity = IncomingOrder::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["orderId"]), Index(value = ["itemId"])]
)
data class IncomingOrderLine(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val orderId: String,
    val itemId: String,
    val itemName: String,
    val sku: String = "",
    val color: String = "",
    val size: String = "",
    val orderedPacks: Int = 1,
    val packSize: Int = 1,
    val totalUnits: Int = 1,
    val receivedUnits: Int = 0,
    val lineTotal: Double = 0.0
) {
    val remainingUnits: Int get() = (totalUnits - receivedUnits).coerceAtLeast(0)
}
