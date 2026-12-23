package com.swagtrack.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.swagtrack.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkExpectedSize: Long,
    val isPreRelease: Boolean
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

private data class GitHubReleaseDto(
    @SerializedName("tag_name") val tagName: String = "",
    @SerializedName("name") val name: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("html_url") val htmlUrl: String? = null,
    @SerializedName("draft") val draft: Boolean = false,
    @SerializedName("prerelease") val prerelease: Boolean = false,
    @SerializedName("assets") val assets: List<GitHubAssetDto>? = null
)

private data class GitHubAssetDto(
    @SerializedName("name") val name: String = "",
    @SerializedName("browser_download_url") val browserDownloadUrl: String = "",
    @SerializedName("size") val size: Long = 0L
)

object AppUpdateManager {

    const val GITHUB_REPO_URL = "https://github.com/wasney/SwagTrack"
    const val GITHUB_RELEASES_URL = "https://github.com/wasney/SwagTrack/releases"
    const val GITHUB_LATEST_RELEASE_URL = "https://github.com/wasney/SwagTrack/releases/latest"
    private const val RELEASES_API_URL = "https://api.github.com/repos/wasney/SwagTrack/releases?per_page=30"

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun isPreReleaseVersion(version: String = BuildConfig.VERSION_NAME): Boolean {
        val v = version.lowercase(Locale.US)
        return v.contains("-beta") || v.contains("-pre") || v.contains("-alpha") || v.contains("-rc")
    }

    fun isCurrentBuildPreRelease(): Boolean = isPreReleaseVersion(BuildConfig.VERSION_NAME)

    suspend fun checkForUpdate(
        includePreReleases: Boolean,
        currentVersion: String = BuildConfig.VERSION_NAME,
        apiUrl: String = RELEASES_API_URL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SwagTrack-Android/$currentVersion")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion, null)
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("GitHub returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                selectBestUpdate(body, includePreReleases, currentVersion)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Could not reach GitHub.")
        }
    }

    internal fun selectBestUpdate(
        jsonBody: String,
        includePreReleases: Boolean,
        currentVersion: String
    ): UpdateCheckResult {
        val releases = try {
            gson.fromJson(jsonBody, Array<GitHubReleaseDto>::class.java)?.toList().orEmpty()
        } catch (e: Exception) {
            return UpdateCheckResult.Error("Could not parse GitHub Releases response.")
        }

        var bestRelease: GitHubReleaseInfo? = null
        for (dto in releases) {
            if (dto.draft) continue
            val isPre = dto.prerelease || isPreReleaseVersion(dto.tagName)
            if (isPre && !includePreReleases) continue

            val parsed = parseReleaseWithApk(dto, isPre) ?: continue
            if (bestRelease == null || compareVersions(parsed.versionName, bestRelease.versionName) > 0) {
                bestRelease = parsed
            }
        }

        if (bestRelease == null) {
            return UpdateCheckResult.UpToDate(currentVersion, null)
        }

        val cmp = compareVersions(bestRelease.versionName, currentVersion)
        return if (cmp > 0) {
            UpdateCheckResult.UpdateAvailable(bestRelease)
        } else {
            UpdateCheckResult.UpToDate(currentVersion, bestRelease.tagName)
        }
    }

    private fun parseReleaseWithApk(dto: GitHubReleaseDto, isPre: Boolean): GitHubReleaseInfo? {
        val tagName = dto.tagName.trim()
        if (tagName.isEmpty()) return null
        val assets = dto.assets.orEmpty()
        val apkAssets = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        }
        val chosenApk = apkAssets.firstOrNull {
            it.name.endsWith("-release.apk", ignoreCase = true)
        } ?: apkAssets.firstOrNull() ?: return null

        val cleanVersion = tagName.removePrefix("v").removePrefix("V")
        return GitHubReleaseInfo(
            tagName = tagName,
            versionName = cleanVersion,
            title = dto.name?.takeIf { it.isNotBlank() } ?: "SwagTrack $tagName",
            notes = dto.body?.takeIf { it.isNotBlank() } ?: "No release notes provided.",
            htmlUrl = dto.htmlUrl?.takeIf { it.isNotBlank() } ?: GITHUB_RELEASES_URL,
            apkName = chosenApk.name,
            apkDownloadUrl = chosenApk.browserDownloadUrl,
            apkExpectedSize = chosenApk.size,
            isPreRelease = isPre
        )
    }

    /** Hands off the direct GitHub Release APK download to the browser (avoids Play Protect / Auto Blocker dropper flags). */
    fun openReleaseDownloadInBrowser(context: Context, release: GitHubReleaseInfo): Boolean {
        val targetUrl = release.apkDownloadUrl.ifBlank { release.htmlUrl }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Toast.makeText(
                context,
                "Downloading ${release.apkName} in browser — tap it when finished to update.",
                Toast.LENGTH_LONG
            ).show()
            true
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open browser: ${e.message}", Toast.LENGTH_LONG).show()
            false
        }
    }

    fun buildShareAppIntent(): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "SwagTrack Android App")
            putExtra(
                Intent.EXTRA_TEXT,
                "Check out SwagTrack — an Android app built for Samsung Galaxy phones, foldables, and tablets to track garage & car swag, IOUs, Outlook order PDFs, and Google Sheets sync.\n\nDownload the latest APK: $GITHUB_LATEST_RELEASE_URL"
            )
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    /** SemVer comparison where stable > pre-release and beta.10 > beta.2. */
    fun compareVersions(candidate: String, current: String): Int {
        val candClean = candidate.removePrefix("v").removePrefix("V")
        val currClean = current.removePrefix("v").removePrefix("V")

        val candBase = candClean.substringBefore('-')
        val currBase = currClean.substringBefore('-')
        val candPre = candClean.substringAfter('-', "")
        val currPre = currClean.substringAfter('-', "")

        val cParts = candBase.split('.').map { it.toIntOrNull() ?: 0 }
        val uParts = currBase.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(cParts.size, uParts.size)

        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val u = uParts.getOrElse(i) { 0 }
            if (c != u) return c.compareTo(u)
        }

        if (candPre.isEmpty() && currPre.isEmpty()) return 0
        if (candPre.isEmpty()) return 1
        if (currPre.isEmpty()) return -1

        val cPreTokens = candPre.split('.', '-')
        val uPreTokens = currPre.split('.', '-')
        val preMax = maxOf(cPreTokens.size, uPreTokens.size)
        for (i in 0 until preMax) {
            val ct = cPreTokens.getOrNull(i) ?: return -1
            val ut = uPreTokens.getOrNull(i) ?: return 1
            val ci = ct.toIntOrNull()
            val ui = ut.toIntOrNull()
            val cmp = when {
                ci != null && ui != null -> ci.compareTo(ui)
                ci != null -> -1
                ui != null -> 1
                else -> ct.compareTo(ut, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}
