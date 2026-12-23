package com.swagtrack.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.swagtrack.app.data.model.ActivityLog
import com.swagtrack.app.data.model.IncomingOrder
import com.swagtrack.app.data.model.IncomingOrderLine
import com.swagtrack.app.data.model.Reservation
import com.swagtrack.app.data.model.SwagItem
import kotlinx.coroutines.flow.Flow

@Dao
interface SwagItemDao {
    @Query("SELECT * FROM swag_items WHERE isDeleted = 0 ORDER BY carQty DESC, garageQty DESC, name ASC")
    fun observeActiveItems(): Flow<List<SwagItem>>

    @Query("SELECT * FROM swag_items")
    suspend fun getAllIncludingDeleted(): List<SwagItem>

    @Query("SELECT * FROM swag_items WHERE isDeleted = 0")
    suspend fun getActiveItems(): List<SwagItem>

    @Query("SELECT * FROM swag_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SwagItem?

    @Query("SELECT * FROM swag_items WHERE isDeleted = 0 AND UPPER(sku) = UPPER(:sku) AND sku != '' LIMIT 1")
    suspend fun getBySku(sku: String): SwagItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SwagItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SwagItem>)

    @Update
    suspend fun update(item: SwagItem)

    @Query("UPDATE swag_items SET isDeleted = 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long = System.currentTimeMillis())
}

@Dao
interface ReservationDao {
    @Query("SELECT * FROM reservations ORDER BY CASE status WHEN 'PROMISED' THEN 0 WHEN 'LABELED' THEN 1 WHEN 'IN_CAR' THEN 2 WHEN 'DELIVERED' THEN 3 ELSE 4 END, updatedAt DESC")
    fun observeAll(): Flow<List<Reservation>>

    @Query("SELECT * FROM reservations")
    suspend fun getAll(): List<Reservation>

    @Query("SELECT * FROM reservations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Reservation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reservation: Reservation)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reservations: List<Reservation>)

    @Query("DELETE FROM reservations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ActivityLog>>

    @Query("SELECT * FROM activity_logs WHERE followUpRequired = 1 ORDER BY followUpCompleted ASC, timestamp DESC")
    fun observeFollowUps(): Flow<List<ActivityLog>>

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC")
    suspend fun getAll(): List<ActivityLog>

    @Query("SELECT * FROM activity_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ActivityLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: ActivityLog)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<ActivityLog>)

    @Query("UPDATE activity_logs SET followUpCompleted = :completed, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFollowUpCompleted(id: String, completed: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM activity_logs WHERE id = :id")
    suspend fun deleteById(id: String)
}

data class OrderWithLines(
    val order: IncomingOrder,
    val lines: List<IncomingOrderLine>
)

@Dao
interface IncomingOrderDao {
    @Query("SELECT * FROM incoming_orders ORDER BY CASE status WHEN 'PENDING' THEN 0 WHEN 'PARTIAL' THEN 1 ELSE 2 END, createdAt DESC")
    fun observeOrders(): Flow<List<IncomingOrder>>

    @Query("SELECT * FROM incoming_order_lines")
    fun observeAllLines(): Flow<List<IncomingOrderLine>>

    @Query("SELECT * FROM incoming_orders ORDER BY createdAt DESC")
    suspend fun getAllOrders(): List<IncomingOrder>

    @Query("SELECT * FROM incoming_order_lines WHERE orderId = :orderId")
    suspend fun getLinesForOrder(orderId: String): List<IncomingOrderLine>

    @Query("SELECT * FROM incoming_order_lines")
    suspend fun getAllLines(): List<IncomingOrderLine>

    @Query("SELECT * FROM incoming_orders WHERE id = :id LIMIT 1")
    suspend fun getOrderById(id: String): IncomingOrder?

    @Query("SELECT * FROM incoming_orders WHERE orderNumber = :orderNumber LIMIT 1")
    suspend fun getOrderByNumber(orderNumber: String): IncomingOrder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: IncomingOrder)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLines(lines: List<IncomingOrderLine>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLine(line: IncomingOrderLine)

    @Transaction
    suspend fun insertOrderWithLines(order: IncomingOrder, lines: List<IncomingOrderLine>) {
        upsertOrder(order)
        upsertLines(lines)
    }

    @Query("DELETE FROM incoming_orders WHERE id = :orderId")
    suspend fun deleteOrder(orderId: String)
}
