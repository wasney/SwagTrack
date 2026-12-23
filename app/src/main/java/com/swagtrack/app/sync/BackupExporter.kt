package com.swagtrack.app.sync

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.google.gson.GsonBuilder
import com.swagtrack.app.data.local.SwagTrackDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupExporter {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US)

    suspend fun exportInventoryCsv(context: Context, db: SwagTrackDatabase): File =
        withContext(Dispatchers.IO) {
            val items = db.swagItemDao().getActiveItems()
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "SwagTrack_Inventory_${dateFmt.format(Date())}.csv")

            val sb = StringBuilder()
            sb.appendLine("Name,SKU,Category,Color,Size,Garage_Available,Garage_Reserved,In_Car,Incoming,Total_Given_Out,Garage_Bin,Pack_Size,Unit_Cost,Notes,Drive_Photo_URL")
            items.forEach { it ->
                sb.appendLine(
                    listOf(
                        it.name,
                        it.sku,
                        it.category,
                        it.color,
                        it.size,
                        it.garageQty.toString(),
                        it.reservedQty.toString(),
                        it.carQty.toString(),
                        it.incomingQty.toString(),
                        it.givenOutTotal.toString(),
                        it.garageBin,
                        it.packSize.toString(),
                        String.format(Locale.US, "%.2f", it.unitCost),
                        it.notes,
                        it.drivePhotoUrl
                    ).joinToString(",") { cell -> csvEscape(cell) }
                )
            }
            file.writeText(sb.toString())
            file
        }

    suspend fun exportFullJsonBackup(context: Context, db: SwagTrackDatabase): File =
        withContext(Dispatchers.IO) {
            val snapshot = mapOf(
                "exportedAt" to System.currentTimeMillis(),
                "items" to db.swagItemDao().getActiveItems(),
                "reservations" to db.reservationDao().getAll(),
                "activityLogs" to db.activityLogDao().getAll(),
                "orders" to db.incomingOrderDao().getAllOrders(),
                "orderLines" to db.incomingOrderDao().getAllLines()
            )
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "SwagTrack_Backup_${dateFmt.format(Date())}.json")
            file.writeText(GsonBuilder().setPrettyPrinting().create().toJson(snapshot))
            file
        }

    fun buildShareIntent(context: Context, file: File, mimeType: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
