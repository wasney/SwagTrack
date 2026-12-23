package com.swagtrack.app

import com.swagtrack.app.util.AppUpdateManager
import com.swagtrack.app.util.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun compareVersionsOrdersStableAndPrereleaseSemverCorrectly() {
        assertTrue(AppUpdateManager.compareVersions("1.2.0", "1.2.0-beta.10") > 0)
        assertTrue(AppUpdateManager.compareVersions("1.2.0-beta.10", "1.2.0-beta.2") > 0)
        assertTrue(AppUpdateManager.compareVersions("1.2.0-beta.2", "1.2.0-beta.1") > 0)
        assertTrue(AppUpdateManager.compareVersions("1.2.0-beta.1", "1.1.1") > 0)
        assertEquals(0, AppUpdateManager.compareVersions("v1.1.0", "1.1.0"))
        assertTrue(AppUpdateManager.compareVersions("1.0.0", "1.1.0") < 0)
        assertTrue(AppUpdateManager.compareVersions("1.1.0", "1.2.0-beta.1") < 0)
    }

    @Test
    fun isPreReleaseVersionDetectsCommonTags() {
        assertFalse(AppUpdateManager.isPreReleaseVersion("1.1.0"))
        assertTrue(AppUpdateManager.isPreReleaseVersion("1.2.0-beta.1"))
        assertTrue(AppUpdateManager.isPreReleaseVersion("2.0.0-RC.1"))
        assertTrue(AppUpdateManager.isPreReleaseVersion("1.1.0-alpha.2"))
        assertTrue(AppUpdateManager.isPreReleaseVersion("1.1.0-pre"))
    }

    @Test
    fun selectBestUpdateFiltersDraftsMissingApksAndRespectsBetaToggle() {
        val releasesJson = """
            [
              {
                "tag_name": "v2.0.0",
                "name": "Draft Release",
                "body": "Should be ignored",
                "html_url": "https://github.com/wasney/SwagTrack/releases/tag/v2.0.0",
                "draft": true,
                "prerelease": false,
                "assets": [
                  {
                    "name": "SwagTrack-v2.0.0-release.apk",
                    "browser_download_url": "https://example.com/v2.apk",
                    "size": 1000
                  }
                ]
              },
              {
                "tag_name": "v1.3.0",
                "name": "No APK attached",
                "body": "Should be ignored",
                "html_url": "https://github.com/wasney/SwagTrack/releases/tag/v1.3.0",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "notes.txt",
                    "browser_download_url": "https://example.com/notes.txt",
                    "size": 100
                  }
                ]
              },
              {
                "tag_name": "v1.2.0-beta.1",
                "name": "SwagTrack v1.2.0-beta.1 (Beta)",
                "body": "Beta build notes",
                "html_url": "https://github.com/wasney/SwagTrack/releases/tag/v1.2.0-beta.1",
                "draft": false,
                "prerelease": true,
                "assets": [
                  {
                    "name": "SwagTrack-v1.2.0-beta.1-debug.apk",
                    "browser_download_url": "https://example.com/beta-debug.apk",
                    "size": 25000000
                  },
                  {
                    "name": "SwagTrack-v1.2.0-beta.1-release.apk",
                    "browser_download_url": "https://example.com/beta-release.apk",
                    "size": 24000000
                  }
                ]
              },
              {
                "tag_name": "v1.1.0",
                "name": "SwagTrack v1.1.0",
                "body": "Official release",
                "html_url": "https://github.com/wasney/SwagTrack/releases/tag/v1.1.0",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "SwagTrack-v1.1.0-release.apk",
                    "browser_download_url": "https://example.com/1.1.0-release.apk",
                    "size": 23000000
                  }
                ]
              }
            ]
        """.trimIndent()

        // Stable-only channel on v1.0.0 picks v1.1.0 (skips v1.2.0-beta.1, draft, and no-APK release)
        val stableResult = AppUpdateManager.selectBestUpdate(releasesJson, includePreReleases = false, currentVersion = "1.0.0")
        assertTrue(stableResult is UpdateCheckResult.UpdateAvailable)
        assertEquals("v1.1.0", (stableResult as UpdateCheckResult.UpdateAvailable).release.tagName)
        assertFalse(stableResult.release.isPreRelease)

        // Beta channel on v1.1.0 picks v1.2.0-beta.1 and prefers -release.apk asset
        val betaResult = AppUpdateManager.selectBestUpdate(releasesJson, includePreReleases = true, currentVersion = "1.1.0")
        assertTrue(betaResult is UpdateCheckResult.UpdateAvailable)
        val betaRel = (betaResult as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v1.2.0-beta.1", betaRel.tagName)
        assertTrue(betaRel.isPreRelease)
        assertEquals("SwagTrack-v1.2.0-beta.1-release.apk", betaRel.apkName)

        // Stable-only channel on v1.1.0 reports UpToDate
        val upToDateStable = AppUpdateManager.selectBestUpdate(releasesJson, includePreReleases = false, currentVersion = "1.1.0")
        assertTrue(upToDateStable is UpdateCheckResult.UpToDate)
        assertEquals("v1.1.0", (upToDateStable as UpdateCheckResult.UpToDate).latestTag)

        // Beta channel on v1.2.0-beta.1 reports UpToDate
        val upToDateBeta = AppUpdateManager.selectBestUpdate(releasesJson, includePreReleases = true, currentVersion = "1.2.0-beta.1")
        assertTrue(upToDateBeta is UpdateCheckResult.UpToDate)
        assertEquals("v1.2.0-beta.1", (upToDateBeta as UpdateCheckResult.UpToDate).latestTag)
    }
}
