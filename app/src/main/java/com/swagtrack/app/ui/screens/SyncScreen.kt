package com.swagtrack.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.swagtrack.app.BuildConfig
import com.swagtrack.app.data.local.SyncSettings
import com.swagtrack.app.sync.BackupExporter
import com.swagtrack.app.sync.SyncMode
import com.swagtrack.app.ui.SwagViewModel
import com.swagtrack.app.ui.components.OneUiFocusBlock
import com.swagtrack.app.ui.components.OneUiScreenHeader
import com.swagtrack.app.ui.components.OneUiSwitchBar
import com.swagtrack.app.ui.theme.LocalOneUiColors
import com.swagtrack.app.util.AppUpdateManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SyncScreen(
    settings: SyncSettings,
    isBusy: Boolean,
    isCheckingUpdate: Boolean,
    updateStatusText: String,
    viewModel: SwagViewModel,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val ext = LocalOneUiColors.current

    var webAppUrl by remember { mutableStateOf(settings.webAppUrl) }
    var syncSecret by remember { mutableStateOf(settings.syncSecret) }
    var showGuide by remember { mutableStateOf(settings.webAppUrl.isBlank()) }

    LaunchedEffect(settings.webAppUrl, settings.syncSecret) {
        if (webAppUrl.isBlank() && settings.webAppUrl.isNotBlank()) webAppUrl = settings.webAppUrl
        if (syncSecret.isBlank() && settings.syncSecret.isNotBlank()) syncSecret = settings.syncSecret
    }

    val timeFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
    val lastSyncLabel = if (settings.lastSyncTime > 0L) {
        "${settings.lastSyncMessage} (${timeFmt.format(Date(settings.lastSyncTime))})"
    } else {
        settings.lastSyncMessage
    }

    val isBetaBuild = remember { AppUpdateManager.isCurrentBuildPreRelease() }
    val buildChannelLabel = if (isBetaBuild) "Beta" else "Official"
    val subscriptionLabel = if (settings.includeBetaReleases) {
        "Subscribed to Beta + Official releases"
    } else {
        "Subscribed to Official releases only"
    }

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
                title = "Sync & Settings",
                subtitle = "Google Sheets backup, app updates & sharing",
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        // Primary Sync Control Focus Block
        item {
            OneUiFocusBlock {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (settings.webAppUrl.isNotBlank()) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = if (settings.webAppUrl.isNotBlank()) ext.garageAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.webAppUrl.isNotBlank()) "Google Sheet Connected" else "Connect Google Sheet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = lastSyncLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText
                        )
                    }
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = { viewModel.syncNow(SyncMode.TWO_WAY) },
                    enabled = !isBusy && settings.webAppUrl.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.CloudSync, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sync Now (2-Way + Drive Photos)")
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.syncNow(SyncMode.PULL_FROM_SHEET) },
                        enabled = !isBusy && settings.webAppUrl.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pull Sheet", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = { viewModel.syncNow(SyncMode.PUSH_TO_SHEET) },
                        enabled = !isBusy && settings.webAppUrl.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Push App", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (settings.sheetUrl.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(settings.sheetUrl)))
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Live Google Sheet")
                    }
                }
            }
        }

        // App Updates (SiteVault-inspired GitHub Releases updater + Beta channel)
        item {
            OneUiFocusBlock {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Updates", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "SwagTrack v${BuildConfig.VERSION_NAME} [$buildChannelLabel] (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText
                        )
                    }
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Running $buildChannelLabel build • $subscriptionLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (settings.includeBetaReleases) ext.reservedAccent else ext.subtleText,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = updateStatusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )

                Spacer(Modifier.height(12.dp))

                OneUiSwitchBar(
                    title = "Auto-check for updates",
                    subtitle = "Check GitHub Releases automatically when SwagTrack opens",
                    checked = settings.checkUpdatesOnLaunch,
                    onCheckedChange = { viewModel.setCheckUpdatesOnLaunch(it) }
                )

                Spacer(Modifier.height(8.dp))

                OneUiSwitchBar(
                    title = "Include Beta versions",
                    subtitle = "Opt in to pre-release beta builds before official release",
                    checked = settings.includeBetaReleases,
                    onCheckedChange = { viewModel.setIncludeBetaReleases(it) }
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.checkForUpdatesManual() },
                    enabled = !isCheckingUpdate,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.NewReleases, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isCheckingUpdate) "Checking..." else "Check for Updates Now")
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateManager.GITHUB_RELEASES_URL))
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Releases", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateManager.GITHUB_REPO_URL))
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("GitHub", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Share with Coworkers Focus Block
        item {
            OneUiFocusBlock {
                Text("Share with Coworkers", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Share SwagTrack with fellow Field Sales Managers so they can track their own garage & car swag.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = {
                        context.startActivity(
                            Intent.createChooser(AppUpdateManager.buildShareAppIntent(), "Share SwagTrack")
                        )
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share App Download Link", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Apps Script Connection Config Focus Block
        item {
            OneUiFocusBlock {
                Text("Apps Script Web App Connection", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Works across your Fold 8, S26 Ultra, and Tab S10+ — syncs all devices to the same live Google Sheet & Drive photo folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = webAppUrl,
                    onValueChange = { webAppUrl = it },
                    label = { Text("Apps Script Web App URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = syncSecret,
                    onValueChange = { syncSecret = it },
                    label = { Text("Secret Passphrase (optional)") },
                    placeholder = { Text("Matches SYNC_SECRET in your script") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSyncConfig(webAppUrl, syncSecret, settings.sheetUrl)
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text("Save URL")
                    }
                    Button(
                        onClick = {
                            viewModel.testSyncConnection(webAppUrl, syncSecret) {}
                        },
                        enabled = !isBusy && webAppUrl.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1.2f).height(44.dp)
                    ) {
                        Text("Test & Connect")
                    }
                }
            }
        }

        // 2-Minute Setup Guide Focus Block
        item {
            OneUiFocusBlock {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2-Minute Google Sheet Setup", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { showGuide = !showGuide },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(if (showGuide) "Hide" else "Show Steps", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (showGuide) {
                    Spacer(Modifier.height(10.dp))
                    val steps = listOf(
                        "1. Open sheets.new on your phone, tablet, or PC and create a blank sheet (e.g. \"SwagTrack Inventory\").",
                        "2. Tap Extensions → Apps Script, clear the default code, and paste the SwagTrack script below.",
                        "3. Click Deploy → New deployment → Web app → Execute as: Me → Who has access: Anyone → Deploy.",
                        "4. Copy the Web App URL (ends in /exec) and paste it above, then tap Test & Connect.",
                        "5. SwagTrack automatically creates 4 formatted tabs (Inventory, Reservations_IOUs, Activity_Log, Orders) plus a \"SwagTrack Photos\" folder in Google Drive — and manual edits in Google Sheets sync right back to the app!"
                    )
                    steps.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = {
                        val scriptText = runCatching {
                            context.assets.open("SwagTrackSync.gs").bufferedReader().use { it.readText() }
                        }.getOrDefault("")
                        if (scriptText.isNotBlank()) {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("SwagTrackSync.gs", scriptText))
                            viewModel.emitMessage("Copied SwagTrackSync.gs to clipboard!")
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy Google Apps Script Code")
                }
            }
        }

        // Offline Local / Manual Google Drive Export Focus Block
        item {
            OneUiFocusBlock {
                Text("Offline Export & Manual Drive Backup", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Export a snapshot anytime and save directly to Google Drive, Samsung My Files, or share with your manager.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            viewModel.exportCsv { file ->
                                val intent = BackupExporter.buildShareIntent(context, file, "text/csv")
                                context.startActivity(Intent.createChooser(intent, "Export Inventory CSV"))
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.TableChart, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.exportJson { file ->
                                val intent = BackupExporter.buildShareIntent(context, file, "application/json")
                                context.startActivity(Intent.createChooser(intent, "Save Full Backup JSON"))
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("JSON Backup")
                    }
                }
            }
        }
    }
}
