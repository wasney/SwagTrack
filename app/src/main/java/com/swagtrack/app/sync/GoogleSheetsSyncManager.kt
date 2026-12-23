package com.swagtrack.app.sync

import android.content.Context
import androidx.room.withTransaction
import com.google.gson.Gson
import com.swagtrack.app.data.local.SettingsStore
import com.swagtrack.app.data.local.SwagTrackDatabase
import com.swagtrack.app.data.model.ActivityLog
import com.swagtrack.app.data.model.IncomingOrder
import com.swagtrack.app.data.model.Reservation
import com.swagtrack.app.data.model.SwagItem
import com.swagtrack.app.util.PhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

enum class SyncMode(val actionName: String) {
    TWO_WAY("sync"),
    PUSH_TO_SHEET("push"),
    PULL_FROM_SHEET("pull")
}

data class SyncResult(
    val success: Boolean,
    val message: String,
    val sheetUrl: String = "",
    val itemsSynced: Int = 0,
    val photosUploaded: Int = 0
)

private data class PhotoUploadDto(
    val itemId: String,
    val fileName: String,
    val base64: String
)

private data class SyncRequestDto(
    val action: String,
    val secret: String,
    val items: List<SwagItem>? = null,
    val reservations: List<Reservation>? = null,
    val activityLogs: List<ActivityLog>? = null,
    val orders: List<IncomingOrder>? = null,
    val photoUploads: List<PhotoUploadDto>? = null
)

private data class SyncResponseDto(
    val ok: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val sheetName: String? = null,
    val sheetUrl: String? = null,
    val syncedAt: Long? = null,
    val uploadedPhotos: Map<String, String>? = null,
    val items: List<SwagItem>? = null,
    val reservations: List<Reservation>? = null,
    val activityLogs: List<ActivityLog>? = null,
    val orders: List<IncomingOrder>? = null
)

class GoogleSheetsSyncManager(
    private val context: Context,
    private val db: SwagTrackDatabase,
    private val settingsStore: SettingsStore
) {
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(webAppUrl: String, secret: String): SyncResult =
        withContext(Dispatchers.IO) {
            val cleanUrl = webAppUrl.trim()
            if (!cleanUrl.startsWith("https://")) {
                return@withContext SyncResult(false, "URL must start with https://script.google.com/...")
            }
            try {
                val body = gson.toJson(SyncRequestDto(action = "ping", secret = secret.trim()))
                    .toRequestBody(jsonMediaType)
                val req = Request.Builder().url(cleanUrl).post(body).build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext SyncResult(false, "HTTP ${resp.code}: Check that Web App access is set to 'Anyone'")
                    }
                    val parsed = gson.fromJson(raw, SyncResponseDto::class.java)
                    if (parsed?.ok == true) {
                        settingsStore.updateSyncConfig(cleanUrl, secret, parsed.sheetUrl.orEmpty())
                        SyncResult(
                            success = true,
                            message = parsed.message ?: "Connected to ${parsed.sheetName ?: "Google Sheet"}",
                            sheetUrl = parsed.sheetUrl.orEmpty()
                        )
                    } else {
                        SyncResult(false, parsed?.error ?: "Unexpected response from Apps Script")
                    }
                }
            } catch (e: Exception) {
                SyncResult(false, "Connection failed: ${e.localizedMessage ?: e.javaClass.simpleName}")
            }
        }

    suspend fun performSync(mode: SyncMode = SyncMode.TWO_WAY): SyncResult =
        withContext(Dispatchers.IO) {
            val config = settingsStore.getCurrent()
            if (config.webAppUrl.isBlank()) {
                return@withContext SyncResult(
                    success = false,
                    message = "Paste your Google Apps Script Web App URL in Sync Settings first."
                )
            }

            try {
                val localItems = db.swagItemDao().getAllIncludingDeleted()
                val localReservations = db.reservationDao().getAll()
                val localLogs = db.activityLogDao().getAll()
                val localOrders = db.incomingOrderDao().getAllOrders()

                // Collect up to 8 new local photos per sync batch to keep request fast
                val photoUploads = if (mode != SyncMode.PULL_FROM_SHEET) {
                    localItems
                        .filter { !it.isDeleted && it.localPhotoPath.isNotBlank() && (it.photoNeedsUpload || it.drivePhotoUrl.isBlank()) }
                        .take(8)
                        .mapNotNull { item ->
                            val b64 = PhotoStorage.encodeFileToBase64(item.localPhotoPath) ?: return@mapNotNull null
                            val safeName = (item.sku.ifBlank { item.name.take(24) })
                                .replace(Regex("[^A-Za-z0-9_-]"), "_") + ".jpg"
                            PhotoUploadDto(itemId = item.id, fileName = safeName, base64 = b64)
                        }
                } else emptyList()

                val requestDto = SyncRequestDto(
                    action = mode.actionName,
                    secret = config.syncSecret,
                    items = localItems,
                    reservations = localReservations,
                    activityLogs = localLogs,
                    orders = localOrders,
                    photoUploads = photoUploads
                )

                val req = Request.Builder()
                    .url(config.webAppUrl)
                    .post(gson.toJson(requestDto).toRequestBody(jsonMediaType))
                    .build()

                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext SyncResult(false, "Sync failed (HTTP ${resp.code})")
                    }
                    val parsed = gson.fromJson(raw, SyncResponseDto::class.java)
                    if (parsed == null || !parsed.ok) {
                        return@withContext SyncResult(false, parsed?.error ?: "Invalid response from Google Sheet")
                    }

                    val localById = localItems.associateBy { it.id }
                    val uploadedMap = parsed.uploadedPhotos.orEmpty()

                    db.withTransaction {
                        parsed.items?.let { remoteItems ->
                            val mergedToSave = remoteItems.map { remote ->
                                val local = localById[remote.id]
                                val driveUrl = uploadedMap[remote.id]
                                    ?: remote.drivePhotoUrl.ifBlank { local?.drivePhotoUrl.orEmpty() }
                                remote.copy(
                                    localPhotoPath = local?.localPhotoPath.orEmpty(),
                                    drivePhotoUrl = driveUrl,
                                    photoNeedsUpload = if (driveUrl.isNotBlank()) false else (local?.photoNeedsUpload ?: false)
                                )
                            }
                            db.swagItemDao().upsertAll(mergedToSave)
                        }
                        parsed.reservations?.let { db.reservationDao().upsertAll(it) }
                        parsed.activityLogs?.let { db.activityLogDao().upsertAll(it) }
                        parsed.orders?.let { orders ->
                            orders.forEach { db.incomingOrderDao().upsertOrder(it) }
                        }
                    }

                    val now = System.currentTimeMillis()
                    val count = parsed.items?.count { !it.isDeleted } ?: 0
                    val msg = "Synced $count items" +
                        if (uploadedMap.isNotEmpty()) " • ${uploadedMap.size} photos backed up to Drive" else ""
                    settingsStore.updateLastSync(now, msg, parsed.sheetUrl)

                    SyncResult(
                        success = true,
                        message = msg,
                        sheetUrl = parsed.sheetUrl.orEmpty(),
                        itemsSynced = count,
                        photosUploaded = uploadedMap.size
                    )
                }
            } catch (e: Exception) {
                SyncResult(false, "Sync error: ${e.localizedMessage ?: e.javaClass.simpleName}")
            }
        }
}
