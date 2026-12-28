package com.hfutplus.companion.data.update

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseParserTest {
    private val sha = "a".repeat(64)

    @Test
    fun parsesApkAssetAndDigest() {
        val release = GitHubReleaseParser.parse(
            raw = """
                {
                  "tag_name": "v0.13.0",
                  "name": "v0.13.0",
                  "body": "## Changes\n- 新增应用内更新",
                  "html_url": "https://github.com/begin-raining/HFUTPlus/releases/tag/v0.13.0",
                  "published_at": "2026-12-28T06:00:00Z",
                  "assets": [
                    {
                      "name": "app-debug.apk",
                      "size": 25397176,
                      "content_type": "application/vnd.android.package-archive",
                      "url": "https://api.github.com/repos/begin-raining/HFUTPlus/releases/assets/123",
                      "browser_download_url": "https://github.com/begin-raining/HFUTPlus/releases/download/v0.13.0/app-debug.apk",
                      "digest": "sha256:$sha"
                    }
                  ]
                }
            """.trimIndent(),
            repo = "begin-raining/HFUTPlus",
        )

        assertEquals("v0.13.0", release.tagName)
        assertEquals("0.13.0", release.versionName)
        assertTrue(release.notes.contains("新增应用内更新"))
        assertEquals(25397176L, release.apk?.sizeBytes)
        assertEquals(sha, release.apk?.sha256)
        assertEquals("app-debug.apk", release.apk?.name)
    }

    @Test
    fun prefersStableApkOverPreviewApk() {
        val asset = GitHubReleaseParser.pickApkAsset(
            listOf(
                GitHubAssetDto(
                    name = "HFUTBox-preview.apk",
                    size = 1,
                    browser_download_url = "https://github.com/x/y/releases/download/v1/preview.apk",
                ),
                GitHubAssetDto(
                    name = "app-debug.apk",
                    size = 2,
                    browser_download_url = "https://github.com/x/y/releases/download/v1/app-debug.apk",
                ),
            ),
        )

        assertEquals("app-debug.apk", asset?.name)
    }

    @Test
    fun missingOrMalformedDigestIsRejected() {
        val release = GitHubReleaseParser.parse(
            raw = """
                {
                  "tag_name": "v0.13.0",
                  "html_url": "https://github.com/begin-raining/HFUTPlus/releases/tag/v0.13.0",
                  "assets": [
                    {
                      "name": "app-debug.apk",
                      "size": 123,
                      "browser_download_url": "https://github.com/begin-raining/HFUTPlus/releases/download/v0.13.0/app-debug.apk",
                      "digest": "sha256:bad"
                    }
                  ]
                }
            """.trimIndent(),
            repo = "begin-raining/HFUTPlus",
        )

        assertEquals("", release.apk?.sha256)
    }

    @Test
    fun onlyAllowsGitHubHttpsUpdateHosts() {
        val client = GitHubReleaseClient()

        assertTrue(client.isAllowedUpdateUrl("https://github.com/x/y/releases/download/v1/app.apk".toHttpUrl()))
        assertTrue(client.isAllowedUpdateUrl("https://release-assets.githubusercontent.com/x".toHttpUrl()))
        assertFalse(client.isAllowedUpdateUrl("http://github.com/x".toHttpUrl()))
        assertFalse(client.isAllowedUpdateUrl("https://github.com.evil.example/x".toHttpUrl()))
        assertFalse(client.isAllowedUpdateUrl("https://example.com/x".toHttpUrl()))
    }
}
