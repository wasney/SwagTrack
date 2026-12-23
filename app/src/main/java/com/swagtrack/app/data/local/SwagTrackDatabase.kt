package com.swagtrack.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.swagtrack.app.data.model.ActivityLog
import com.swagtrack.app.data.model.IncomingOrder
import com.swagtrack.app.data.model.IncomingOrderLine
import com.swagtrack.app.data.model.Reservation
import com.swagtrack.app.data.model.SwagItem

@Database(
    entities = [
        SwagItem::class,
        Reservation::class,
        ActivityLog::class,
        IncomingOrder::class,
        IncomingOrderLine::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SwagTrackDatabase : RoomDatabase() {
    abstract fun swagItemDao(): SwagItemDao
    abstract fun reservationDao(): ReservationDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun incomingOrderDao(): IncomingOrderDao

    companion object {
        @Volatile
        private var INSTANCE: SwagTrackDatabase? = null

        fun getInstance(context: Context): SwagTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SwagTrackDatabase::class.java,
                    "swagtrack.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
